package com.example.features.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.di.AppContainer
import com.example.data.local.ChapterEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.SubtitleCueEntity
import com.example.data.local.VoiceClipEntity
import com.example.data.remote.AiGamingHighlight
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class EditorFeedbackState(
    val isAiBusy: Boolean = false,
    val aiStatusText: String = "",
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val gamingHighlights: List<AiGamingHighlight> = emptyList(),
    val isRecordingVoice: Boolean = false,
    val recordingAmplitude: Float = 0f,
    val generatedVoiceScript: String = ""
)

@OptIn(ExperimentalCoroutinesApi::class)
class EditorViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val _activeProjectId = MutableStateFlow<String?>(null)

    val project: StateFlow<ProjectEntity?> = _activeProjectId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(null)
            else container.projectDao.observeProject(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val subtitles: StateFlow<List<SubtitleCueEntity>> = _activeProjectId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else container.subtitleChapterDao.observeSubtitles(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val chapters: StateFlow<List<ChapterEntity>> = _activeProjectId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else container.subtitleChapterDao.observeChapters(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val voiceClips: StateFlow<List<VoiceClipEntity>> = _activeProjectId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) container.voiceClipDao.observeAllVoiceClips()
            else container.voiceClipDao.observeVoiceClips(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _feedback = MutableStateFlow(EditorFeedbackState())
    val feedback: StateFlow<EditorFeedbackState> = _feedback.asStateFlow()

    init {
        container.audioStudioEngine.initTts()
    }

    fun loadProject(projectId: String) {
        _activeProjectId.value = projectId
        _feedback.value = _feedback.value.copy(errorMessage = null, successMessage = null)
    }

    fun updateProject(transform: (ProjectEntity) -> ProjectEntity) {
        val current = project.value ?: return
        val updated = transform(current).copy(
            updatedAtMillis = System.currentTimeMillis(),
            syncedToCloud = false
        )
        viewModelScope.launch {
            container.projectDao.upsertProject(updated)
        }
    }

    fun syncCurrentProjectToCloud() {
        val current = project.value ?: return
        viewModelScope.launch {
            _feedback.value = _feedback.value.copy(
                isAiBusy = true,
                aiStatusText = "Syncing project to Firebase...",
                errorMessage = null
            )
            val res = container.cloudRepository.syncProjectToCloud(current)
            res.fold(
                onSuccess = {
                    _feedback.value = _feedback.value.copy(
                        isAiBusy = false,
                        successMessage = "Saved & synced to Firebase Cloud!"
                    )
                },
                onFailure = { e ->
                    _feedback.value = _feedback.value.copy(
                        isAiBusy = false,
                        errorMessage = e.localizedMessage ?: "Cloud sync failed."
                    )
                }
            )
        }
    }

    fun runAiAutoEdit(userGoal: String, languageCode: String) {
        val current = project.value ?: return
        viewModelScope.launch {
            _feedback.value = _feedback.value.copy(
                isAiBusy = true,
                aiStatusText = "Gemini AI analyzing smart cuts & color grade...",
                errorMessage = null,
                successMessage = null
            )
            val res = container.aiRepository.generateAutoEditPlan(
                projectTitle = current.title,
                mode = current.mode,
                durationMs = current.durationMs,
                userGoal = userGoal.ifBlank { "Dynamic social clip with crisp color grading" },
                languageCode = languageCode
            )
            res.fold(
                onSuccess = { plan ->
                    val updated = current.copy(
                        mode = "AUTO",
                        trimStartMs = plan.recommendedTrimStartMs,
                        trimEndMs = plan.recommendedTrimEndMs,
                        filterPreset = plan.filterPreset,
                        transitionPreset = plan.transitionPreset,
                        brightness = plan.brightness,
                        contrast = plan.contrast,
                        saturation = plan.saturation,
                        overlayText = plan.overlayText,
                        musicTrackName = plan.musicMood,
                        updatedAtMillis = System.currentTimeMillis(),
                        syncedToCloud = false
                    )
                    container.projectDao.upsertProject(updated)
                    _feedback.value = _feedback.value.copy(
                        isAiBusy = false,
                        successMessage = "AI Auto-Edit Applied: ${plan.summary}"
                    )
                },
                onFailure = { e ->
                    _feedback.value = _feedback.value.copy(
                        isAiBusy = false,
                        errorMessage = e.localizedMessage ?: "AI Auto-Edit failed."
                    )
                }
            )
        }
    }

    fun runGamingHighlightDetection(gameTitle: String, gameplayNotes: String) {
        val current = project.value ?: return
        viewModelScope.launch {
            _feedback.value = _feedback.value.copy(
                isAiBusy = true,
                aiStatusText = "AI scanning gameplay for viral highlights...",
                errorMessage = null,
                successMessage = null
            )
            val res = container.aiRepository.detectGamingHighlights(
                gameTitle = gameTitle.ifBlank { "Competitive FPS / Battle Royale" },
                gameplayNotes = gameplayNotes.ifBlank { "Fast-paced clutch plays and headshots" },
                durationMs = current.durationMs
            )
            res.fold(
                onSuccess = { list ->
                    _feedback.value = _feedback.value.copy(
                        isAiBusy = false,
                        gamingHighlights = list,
                        successMessage = "Found ${list.size} highlight cut windows ready for Shorts/Reels!"
                    )
                },
                onFailure = { e ->
                    _feedback.value = _feedback.value.copy(
                        isAiBusy = false,
                        errorMessage = e.localizedMessage ?: "Highlight detection failed."
                    )
                }
            )
        }
    }

    fun applyGamingHighlight(highlight: AiGamingHighlight) {
        updateProject {
            it.copy(
                mode = "GAMING",
                aspectRatio = "9:16",
                trimStartMs = highlight.startMs,
                trimEndMs = highlight.endMs,
                filterPreset = "Cyber Neon",
                transitionPreset = "Zoom Glitch",
                overlayText = highlight.hypeCaption
            )
        }
        _feedback.value = _feedback.value.copy(
            successMessage = "Applied highlight '${highlight.label}' (9:16 Shorts ready)"
        )
    }

    fun generateAiSubtitlesAndChapters(topicOrScript: String, languageCode: String) {
        val current = project.value ?: return
        viewModelScope.launch {
            _feedback.value = _feedback.value.copy(
                isAiBusy = true,
                aiStatusText = "Generating timed captions & chapters with Gemini AI...",
                errorMessage = null,
                successMessage = null
            )
            val res = container.aiRepository.generateSubtitlesAndChapters(
                topicOrScript = topicOrScript.ifBlank { current.title },
                durationMs = current.durationMs,
                languageCode = languageCode
            )
            res.fold(
                onSuccess = { (subs, chaps) ->
                    container.subtitleChapterDao.clearSubtitlesForProject(current.id)
                    container.subtitleChapterDao.clearChaptersForProject(current.id)
                    container.subtitleChapterDao.insertSubtitles(
                        subs.map {
                            SubtitleCueEntity(
                                projectId = current.id,
                                startMs = it.startMs,
                                endMs = it.endMs,
                                text = it.text
                            )
                        }
                    )
                    container.subtitleChapterDao.insertChapters(
                        chaps.map {
                            ChapterEntity(
                                projectId = current.id,
                                timestampMs = it.timestampMs,
                                title = it.title
                            )
                        }
                    )
                    _feedback.value = _feedback.value.copy(
                        isAiBusy = false,
                        successMessage = "Generated ${subs.size} captions and ${chaps.size} video chapters!"
                    )
                },
                onFailure = { e ->
                    _feedback.value = _feedback.value.copy(
                        isAiBusy = false,
                        errorMessage = e.localizedMessage ?: "Failed to generate subtitles."
                    )
                }
            )
        }
    }

    fun upsertSubtitle(cue: SubtitleCueEntity) {
        viewModelScope.launch { container.subtitleChapterDao.upsertSubtitle(cue) }
    }

    fun deleteSubtitle(id: Long) {
        viewModelScope.launch { container.subtitleChapterDao.deleteSubtitle(id) }
    }

    fun upsertChapter(chapter: ChapterEntity) {
        viewModelScope.launch { container.subtitleChapterDao.upsertChapter(chapter) }
    }

    fun deleteChapter(id: Long) {
        viewModelScope.launch { container.subtitleChapterDao.deleteChapter(id) }
    }

    fun generateAiVoiceScript(topic: String, tone: String, languageCode: String) {
        viewModelScope.launch {
            _feedback.value = _feedback.value.copy(
                isAiBusy = true,
                aiStatusText = "Writing voiceover script with AI...",
                errorMessage = null
            )
            val res = container.aiRepository.generateVoiceoverScript(topic, tone, languageCode)
            res.fold(
                onSuccess = { script ->
                    _feedback.value = _feedback.value.copy(
                        isAiBusy = false,
                        generatedVoiceScript = script,
                        successMessage = "Voiceover script ready!"
                    )
                },
                onFailure = { e ->
                    _feedback.value = _feedback.value.copy(
                        isAiBusy = false,
                        errorMessage = e.localizedMessage ?: "Script generation failed."
                    )
                }
            )
        }
    }

    fun speakTtsPreview(text: String, languageCode: String, pitch: Float, rate: Float) {
        container.audioStudioEngine.speakText(
            text = text,
            languageCode = languageCode,
            pitch = pitch,
            speechRate = rate,
            onError = { msg -> _feedback.value = _feedback.value.copy(errorMessage = msg) }
        )
    }

    fun synthesizeTtsToProject(text: String, languageCode: String, pitch: Float, rate: Float) {
        val projectId = _activeProjectId.value ?: "standalone_voice"
        _feedback.value = _feedback.value.copy(
            isAiBusy = true,
            aiStatusText = "Synthesizing WAV voiceover track...",
            errorMessage = null
        )
        container.audioStudioEngine.synthesizeToWavFile(
            text = text,
            languageCode = languageCode,
            pitch = pitch,
            speechRate = rate
        ) { res ->
            viewModelScope.launch {
                res.fold(
                    onSuccess = { file ->
                        container.voiceClipDao.insertVoiceClip(
                            VoiceClipEntity(
                                projectId = projectId,
                                label = "TTS (${languageCode.uppercase()}) - ${text.take(22)}",
                                filePath = file.absolutePath,
                                sourceType = "TTS",
                                durationMs = (text.length * 65L).coerceAtLeast(1500L),
                                pitchBoost = pitch,
                                noiseReduction = true
                            )
                        )
                        updateProject { it.copy(voiceoverPath = file.absolutePath) }
                        _feedback.value = _feedback.value.copy(
                            isAiBusy = false,
                            successMessage = "Saved TTS audio track to Voice Studio!"
                        )
                    },
                    onFailure = { e ->
                        _feedback.value = _feedback.value.copy(
                            isAiBusy = false,
                            errorMessage = e.localizedMessage ?: "TTS synthesis failed."
                        )
                    }
                )
            }
        }
    }

    fun startVoiceRecording() {
        val res = container.audioStudioEngine.startRecording()
        res.fold(
            onSuccess = {
                _feedback.value = _feedback.value.copy(
                    isRecordingVoice = true,
                    errorMessage = null,
                    successMessage = null
                )
                viewModelScope.launch {
                    while (_feedback.value.isRecordingVoice) {
                        val amp = container.audioStudioEngine.currentAmplitudeNormalized()
                        _feedback.value = _feedback.value.copy(recordingAmplitude = amp)
                        delay(120L)
                    }
                }
            },
            onFailure = { e ->
                _feedback.value = _feedback.value.copy(
                    isRecordingVoice = false,
                    errorMessage = e.localizedMessage ?: "Microphone recording failed."
                )
            }
        )
    }

    fun stopVoiceRecording(noiseReduction: Boolean, pitchBoost: Float) {
        val stopped = container.audioStudioEngine.stopRecording()
        _feedback.value = _feedback.value.copy(isRecordingVoice = false, recordingAmplitude = 0f)
        if (stopped != null) {
            val (file, durationMs) = stopped
            val projectId = _activeProjectId.value ?: "standalone_voice"
            viewModelScope.launch {
                container.voiceClipDao.insertVoiceClip(
                    VoiceClipEntity(
                        projectId = projectId,
                        label = "Mic Voiceover ${file.nameWithoutExtension.takeLast(4)}",
                        filePath = file.absolutePath,
                        sourceType = "MIC",
                        durationMs = durationMs,
                        pitchBoost = pitchBoost,
                        noiseReduction = noiseReduction
                    )
                )
                updateProject { it.copy(voiceoverPath = file.absolutePath) }
                _feedback.value = _feedback.value.copy(
                    successMessage = "Voiceover recorded & attached to project!"
                )
            }
        }
    }

    fun playVoiceClip(path: String) {
        container.audioStudioEngine.playAudioFile(path)
    }

    fun deleteVoiceClip(id: Long) {
        viewModelScope.launch { container.voiceClipDao.deleteVoiceClip(id) }
    }

    override fun onCleared() {
        super.onCleared()
        container.audioStudioEngine.stopPlayback()
        container.audioStudioEngine.stopRecording()
    }

    companion object {
        fun provideFactory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { EditorViewModel(container) }
        }
    }
}
