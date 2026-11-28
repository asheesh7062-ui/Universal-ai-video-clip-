package com.example.features.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.di.AppContainer
import com.example.core.media.ExportConfig
import com.example.core.media.VideoExportOutcome
import com.example.data.local.ProjectEntity
import com.example.data.remote.PublishRecord
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Rendering(val progressPercent: Int) : ExportUiState
    data class Success(val outcome: VideoExportOutcome) : ExportUiState
    data class Error(val message: String) : ExportUiState
}

data class SocialPublishUiState(
    val isAiGenerating: Boolean = false,
    val title: String = "",
    val description: String = "",
    val hashtags: List<String> = listOf("#UniversalAIClipMaker", "#Shorts", "#Reels"),
    val platform: String = "YOUTUBE_SHORTS",
    val visibility: String = "PUBLIC",
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class ExportPublishViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val _projectId = MutableStateFlow<String?>(null)

    val project: StateFlow<ProjectEntity?> = _projectId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(null)
            else container.projectDao.observeProject(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val publishHistory: StateFlow<List<PublishRecord>> = container.cloudRepository.observePublishRecords()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _exportState = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
    val exportState: StateFlow<ExportUiState> = _exportState.asStateFlow()

    private val _socialState = MutableStateFlow(SocialPublishUiState())
    val socialState: StateFlow<SocialPublishUiState> = _socialState.asStateFlow()

    fun loadProject(projectId: String) {
        _projectId.value = projectId
        viewModelScope.launch {
            val loaded = container.projectDao.getProjectOnce(projectId)
            if (loaded != null && _socialState.value.title.isBlank()) {
                _socialState.value = _socialState.value.copy(
                    title = loaded.title,
                    description = loaded.notes.ifBlank { "Created with Universal AI Clip Maker" }
                )
            }
        }
    }

    fun startExport(config: ExportConfig) {
        val current = project.value ?: return
        viewModelScope.launch {
            _exportState.value = ExportUiState.Rendering(0)
            val res = container.videoTransformerEngine.exportProject(
                project = current.copy(resolution = config.resolution),
                config = config,
                onProgress = { pct ->
                    _exportState.value = ExportUiState.Rendering(pct)
                }
            )
            res.fold(
                onSuccess = { outcome ->
                    val updated = current.copy(
                        resolution = config.resolution,
                        exportedFilePath = outcome.localFilePath,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                    container.projectDao.upsertProject(updated)
                    container.cloudRepository.syncProjectToCloud(updated)
                    _exportState.value = ExportUiState.Success(outcome)
                },
                onFailure = { e ->
                    _exportState.value = ExportUiState.Error(
                        e.localizedMessage ?: "Export rendering failed."
                    )
                }
            )
        }
    }

    fun cancelExport() {
        container.videoTransformerEngine.cancelExport()
        _exportState.value = ExportUiState.Idle
    }

    fun updateSocialForm(
        title: String = _socialState.value.title,
        description: String = _socialState.value.description,
        platform: String = _socialState.value.platform,
        visibility: String = _socialState.value.visibility,
        hashtags: List<String> = _socialState.value.hashtags
    ) {
        _socialState.value = _socialState.value.copy(
            title = title,
            description = description,
            platform = platform,
            visibility = visibility,
            hashtags = hashtags,
            errorMessage = null
        )
    }

    fun optimizeWithAi(languageCode: String) {
        val current = project.value
        val state = _socialState.value
        viewModelScope.launch {
            _socialState.value = state.copy(isAiGenerating = true, errorMessage = null, statusMessage = null)
            val res = container.aiRepository.generateSocialSeo(
                projectTitle = current?.title ?: state.title.ifBlank { "Video Clip" },
                platform = state.platform,
                notes = current?.notes ?: state.description,
                languageCode = languageCode
            )
            res.fold(
                onSuccess = { seo ->
                    _socialState.value = _socialState.value.copy(
                        isAiGenerating = false,
                        title = seo.title,
                        description = seo.description,
                        hashtags = seo.hashtags,
                        statusMessage = "AI SEO Title, Description & Hashtags applied!"
                    )
                },
                onFailure = { e ->
                    _socialState.value = _socialState.value.copy(
                        isAiGenerating = false,
                        errorMessage = e.localizedMessage ?: "SEO generation failed."
                    )
                }
            )
        }
    }

    fun saveAndShareToSocial(context: Context) {
        val current = project.value
        val state = _socialState.value
        val projectId = current?.id ?: _projectId.value ?: "proj_default"
        viewModelScope.launch {
            val record = PublishRecord(
                projectId = projectId,
                platform = state.platform,
                title = state.title.ifBlank { current?.title ?: "My Clip" },
                description = state.description,
                hashtags = state.hashtags,
                visibility = state.visibility,
                publishStatus = "READY"
            )
            val savedId = container.cloudRepository.savePublishRecord(record)

            val captionBlock = buildString {
                append(record.title)
                if (record.description.isNotBlank()) {
                    append("\n\n")
                    append(record.description)
                }
                if (record.hashtags.isNotEmpty()) {
                    append("\n\n")
                    append(record.hashtags.joinToString(" "))
                }
            }

            val targetPackage = when (state.platform) {
                "YOUTUBE", "YOUTUBE_SHORTS" -> "com.google.android.youtube"
                "FACEBOOK", "FACEBOOK_REELS" -> "com.facebook.katana"
                else -> null
            }

            val exportedFile = current?.exportedFilePath?.let { File(it) }?.takeIf { it.exists() }
            val intent = if (exportedFile != null) {
                val contentUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    exportedFile
                )
                Intent(Intent.ACTION_SEND).apply {
                    type = "video/mp4"
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    putExtra(Intent.EXTRA_SUBJECT, record.title)
                    putExtra(Intent.EXTRA_TEXT, captionBlock)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } else {
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, record.title)
                    putExtra(Intent.EXTRA_TEXT, captionBlock)
                }
            }

            if (targetPackage != null) {
                val pm = context.packageManager
                if (pm.getLaunchIntentForPackage(targetPackage) != null) {
                    intent.setPackage(targetPackage)
                }
            }

            try {
                val chooser = Intent.createChooser(intent, "Publish to ${state.platform.replace('_', ' ')}")
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(chooser)
                savedId.getOrNull()?.let { container.cloudRepository.markPublishRecordShared(it) }
                _socialState.value = _socialState.value.copy(
                    statusMessage = "Opened share sheet & saved publish record to Cloud!"
                )
            } catch (e: Exception) {
                _socialState.value = _socialState.value.copy(
                    errorMessage = e.localizedMessage ?: "No compatible app found to publish."
                )
            }
        }
    }

    companion object {
        fun provideFactory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { ExportPublishViewModel(container) }
        }
    }
}
