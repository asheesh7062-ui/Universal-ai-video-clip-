package com.example.features.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.di.AppContainer
import com.example.data.local.ProjectEntity
import com.example.data.remote.AiTextToVideoPlan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface TextToVideoUiState {
    data object Idle : TextToVideoUiState
    data object Loading : TextToVideoUiState
    data class Success(
        val plan: AiTextToVideoPlan,
        val previewBitmap: Bitmap,
        val savedImageFile: File
    ) : TextToVideoUiState
    data class Error(val message: String) : TextToVideoUiState
}

sealed interface FaceSwapUiState {
    data object Idle : FaceSwapUiState
    data object Loading : FaceSwapUiState
    data class Success(
        val resultBitmap: Bitmap,
        val savedGalleryUri: String? = null
    ) : FaceSwapUiState
    data class Error(val message: String) : FaceSwapUiState
}

class AiToolsViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val _textToVideoState = MutableStateFlow<TextToVideoUiState>(TextToVideoUiState.Idle)
    val textToVideoState: StateFlow<TextToVideoUiState> = _textToVideoState.asStateFlow()

    private val _faceSwapState = MutableStateFlow<FaceSwapUiState>(FaceSwapUiState.Idle)
    val faceSwapState: StateFlow<FaceSwapUiState> = _faceSwapState.asStateFlow()

    fun generateTextToVideo(prompt: String, style: String, aspectRatio: String) {
        if (prompt.isBlank()) {
            _textToVideoState.value = TextToVideoUiState.Error("Please enter a prompt describing your video scene.")
            return
        }
        viewModelScope.launch {
            _textToVideoState.value = TextToVideoUiState.Loading
            val res = container.aiRepository.generateTextToVideoScene(prompt, style, aspectRatio)
            res.fold(
                onSuccess = { (plan, bitmap) ->
                    val savedFile = withContext(Dispatchers.IO) {
                        container.videoTransformerEngine.saveBitmapToLocalFile(bitmap, "ai_scene")
                    }
                    _textToVideoState.value = TextToVideoUiState.Success(plan, bitmap, savedFile)
                },
                onFailure = { e ->
                    _textToVideoState.value = TextToVideoUiState.Error(
                        e.localizedMessage ?: "AI Text-to-Video scene generation failed."
                    )
                }
            )
        }
    }

    fun sendGeneratedSceneToEditor(
        aspectRatio: String,
        onProjectReady: (String) -> Unit
    ) {
        val current = _textToVideoState.value as? TextToVideoUiState.Success ?: return
        viewModelScope.launch {
            val id = "proj_${System.currentTimeMillis()}"
            val durationMs = (current.plan.recommendedDurationSec * 1000L).coerceIn(5000L, 30000L)
            val entity = ProjectEntity(
                id = id,
                title = current.plan.sceneTitle.ifBlank { "AI Generated Scene" },
                mode = "TEXT_TO_VIDEO",
                aspectRatio = aspectRatio,
                resolution = "1080p",
                sourceMediaUri = Uri.fromFile(current.savedImageFile).toString(),
                mediaType = "IMAGE",
                durationMs = durationMs,
                trimStartMs = 0L,
                trimEndMs = durationMs,
                filterPreset = current.plan.filterPreset,
                overlayText = current.plan.sceneTitle,
                notes = "Camera: ${current.plan.cameraMovement}\nNarration: ${current.plan.narrationScript}"
            )
            container.projectDao.upsertProject(entity)
            container.cloudRepository.syncProjectToCloud(entity)
            onProjectReady(id)
        }
    }

    fun runFaceSwap(
        context: Context,
        sourceFaceUri: Uri?,
        targetSceneUri: Uri?,
        styleInstruction: String
    ) {
        if (sourceFaceUri == null || targetSceneUri == null) {
            _faceSwapState.value = FaceSwapUiState.Error("Please select both a Source Face photo and a Target photo.")
            return
        }
        viewModelScope.launch {
            _faceSwapState.value = FaceSwapUiState.Loading
            val bitmaps = withContext(Dispatchers.IO) {
                val src = decodeScaledBitmap(context, sourceFaceUri)
                val tgt = decodeScaledBitmap(context, targetSceneUri)
                src to tgt
            }
            val (srcBmp, tgtBmp) = bitmaps
            if (srcBmp == null || tgtBmp == null) {
                _faceSwapState.value = FaceSwapUiState.Error("Unable to read selected images. Try another photo.")
                return@launch
            }
            val res = container.aiRepository.generateFaceSwapComposite(srcBmp, tgtBmp, styleInstruction)
            res.fold(
                onSuccess = { outBitmap ->
                    _faceSwapState.value = FaceSwapUiState.Success(outBitmap)
                },
                onFailure = { e ->
                    _faceSwapState.value = FaceSwapUiState.Error(
                        e.localizedMessage ?: "Face Swap AI processing failed."
                    )
                }
            )
        }
    }

    fun saveFaceSwapOutput(onSavedToEditor: ((String) -> Unit)? = null) {
        val current = _faceSwapState.value as? FaceSwapUiState.Success ?: return
        viewModelScope.launch {
            val savedGallery = container.videoTransformerEngine.saveBitmapToGallery(
                current.resultBitmap,
                "FaceSwap_${System.currentTimeMillis()}"
            )
            val savedFile = withContext(Dispatchers.IO) {
                container.videoTransformerEngine.saveBitmapToLocalFile(current.resultBitmap, "faceswap")
            }
            _faceSwapState.value = current.copy(savedGalleryUri = savedGallery.getOrNull() ?: savedFile.absolutePath)
            if (onSavedToEditor != null) {
                val id = "proj_${System.currentTimeMillis()}"
                val entity = ProjectEntity(
                    id = id,
                    title = "AI Face Swap Clip",
                    mode = "AUTO",
                    aspectRatio = "9:16",
                    resolution = "1080p",
                    sourceMediaUri = Uri.fromFile(savedFile).toString(),
                    mediaType = "IMAGE",
                    durationMs = 8000L,
                    trimStartMs = 0L,
                    trimEndMs = 8000L
                )
                container.projectDao.upsertProject(entity)
                onSavedToEditor(id)
            }
        }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int = 1024): Bitmap? {
        return try {
            val optsBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, optsBounds)
            }
            var sample = 1
            while (optsBounds.outWidth / sample > maxDim || optsBounds.outHeight / sample > maxDim) {
                sample *= 2
            }
            val optsDecode = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, optsDecode)
            }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        fun provideFactory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { AiToolsViewModel(container) }
        }
    }
}
