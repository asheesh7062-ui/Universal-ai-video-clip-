package com.example.features.projects

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.di.AppContainer
import com.example.core.worker.CloudBackupWorker
import com.example.data.local.ProjectEntity
import com.example.data.preferences.StudioSettings
import com.example.data.remote.CloudBackupSnapshot
import com.example.data.remote.CloudProject
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

data class CloudActionStatus(
    val isBusy: Boolean = false,
    val message: String? = null,
    val error: String? = null
)

class ProjectsViewModel(
    private val container: AppContainer
) : ViewModel() {

    val localProjects: StateFlow<List<ProjectEntity>> = container.projectDao.observeAllProjects()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val settings: StateFlow<StudioSettings> = container.preferencesRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StudioSettings())

    val cloudProjectsState: StateFlow<CloudUiState<List<CloudProject>>> =
        container.cloudRepository.observeCloudProjects()
            .map<List<CloudProject>, CloudUiState<List<CloudProject>>> { CloudUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(CloudUiState.Error(root.message ?: "Failed to sync cloud projects."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CloudUiState.Loading)

    val backupSnapshotsState: StateFlow<CloudUiState<List<CloudBackupSnapshot>>> =
        container.cloudRepository.observeBackupSnapshots()
            .map<List<CloudBackupSnapshot>, CloudUiState<List<CloudBackupSnapshot>>> { CloudUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(CloudUiState.Error(root.message ?: "Failed to load backup history."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CloudUiState.Loading)

    private val _cloudAction = MutableStateFlow(CloudActionStatus())
    val cloudAction: StateFlow<CloudActionStatus> = _cloudAction.asStateFlow()

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    private val _settingsMessage = MutableStateFlow<String?>(null)
    val settingsMessage: StateFlow<String?> = _settingsMessage.asStateFlow()

    init {
        refreshCacheSize()
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            _cacheSizeBytes.value = container.preferencesRepository.calculateCacheSizeBytes()
        }
    }

    fun clearCache(confirmMessage: String) {
        viewModelScope.launch {
            _cacheSizeBytes.value = container.preferencesRepository.clearAppCache()
            _settingsMessage.value = confirmMessage
        }
    }

    fun clearSettingsMessage() {
        _settingsMessage.value = null
    }

    fun setLanguage(code: String) {
        viewModelScope.launch { container.preferencesRepository.setLanguage(code) }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { container.preferencesRepository.setDarkTheme(enabled) }
    }

    fun setDefaultResolution(res: String) {
        viewModelScope.launch { container.preferencesRepository.setDefaultResolution(res) }
    }

    fun setDefaultFps(fps: Int) {
        viewModelScope.launch { container.preferencesRepository.setDefaultFps(fps) }
    }

    fun setAutoCloudBackup(enabled: Boolean) {
        viewModelScope.launch { container.preferencesRepository.setAutoCloudBackup(enabled) }
    }

    fun createProject(
        title: String,
        mode: String = "MANUAL",
        aspectRatio: String = "16:9",
        sourceMediaUri: String? = null,
        mediaType: String = "VIDEO",
        notes: String = "",
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val id = "proj_${System.currentTimeMillis()}"
            val now = System.currentTimeMillis()
            val entity = ProjectEntity(
                id = id,
                title = title.trim().ifEmpty { "Clip Project" },
                mode = mode,
                aspectRatio = aspectRatio,
                resolution = settings.value.defaultResolution,
                sourceMediaUri = sourceMediaUri,
                mediaType = mediaType,
                durationMs = 30000L,
                trimStartMs = 0L,
                trimEndMs = 30000L,
                notes = notes,
                createdAtMillis = now,
                updatedAtMillis = now
            )
            container.projectDao.upsertProject(entity)
            if (settings.value.autoCloudBackup) {
                container.cloudRepository.syncProjectToCloud(entity)
            }
            onCreated(id)
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            container.projectDao.deleteProjectById(projectId)
            container.subtitleChapterDao.clearSubtitlesForProject(projectId)
            container.subtitleChapterDao.clearChaptersForProject(projectId)
            container.cloudRepository.deleteCloudProject(projectId)
        }
    }

    fun backupAllNow(label: String) {
        viewModelScope.launch {
            _cloudAction.value = CloudActionStatus(isBusy = true)
            val res = container.cloudRepository.backupAllLocalProjects(label)
            res.fold(
                onSuccess = { count ->
                    container.notificationHelper.showCloudBackupComplete(count)
                    _cloudAction.value = CloudActionStatus(
                        isBusy = false,
                        message = "Backed up $count project(s) to Firebase Cloud."
                    )
                },
                onFailure = { err ->
                    _cloudAction.value = CloudActionStatus(
                        isBusy = false,
                        error = err.localizedMessage ?: "Cloud backup failed."
                    )
                }
            )
        }
    }

    fun scheduleBackgroundBackup(context: Context, label: String) {
        CloudBackupWorker.enqueueNow(context, label)
        _cloudAction.value = CloudActionStatus(
            isBusy = false,
            message = "Background Cloud Backup scheduled via WorkManager."
        )
    }

    fun restoreFromCloud() {
        viewModelScope.launch {
            _cloudAction.value = CloudActionStatus(isBusy = true)
            val res = container.cloudRepository.restoreProjectsFromCloud()
            res.fold(
                onSuccess = { count ->
                    _cloudAction.value = CloudActionStatus(
                        isBusy = false,
                        message = "Restored $count project(s) from Firebase Cloud."
                    )
                },
                onFailure = { err ->
                    _cloudAction.value = CloudActionStatus(
                        isBusy = false,
                        error = err.localizedMessage ?: "Restore from cloud failed."
                    )
                }
            )
        }
    }

    companion object {
        fun provideFactory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { ProjectsViewModel(container) }
        }
    }
}
