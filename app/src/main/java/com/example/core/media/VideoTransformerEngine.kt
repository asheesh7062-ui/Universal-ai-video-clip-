package com.example.core.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.core.notification.NotificationHelper
import com.example.data.local.ProjectEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.coroutines.resume

private const val TAG = "VideoTransformerEngine"

data class ExportConfig(
    val resolution: String = "1080p",
    val bitrateQuality: String = "High",
    val fps: Int = 30,
    val includeAudio: Boolean = true
)

data class VideoExportOutcome(
    val localFilePath: String,
    val galleryUri: String?,
    val fileSizeBytes: Long
)

class VideoTransformerEngine(
    private val context: Context,
    private val notificationHelper: NotificationHelper
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeTransformer: Transformer? = null

    fun saveBitmapToLocalFile(bitmap: Bitmap, prefix: String): File {
        val dir = File(context.filesDir, "generated").apply { mkdirs() }
        val file = File(dir, "${prefix}_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        return file
    }

    suspend fun saveBitmapToGallery(bitmap: Bitmap, displayName: String): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, "$displayName.png")
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/UniversalAIClipMaker")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(Exception("Could not create MediaStore image entry."))
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    context.contentResolver.update(uri, values, null, null)
                }
                Result.success(uri.toString())
            } catch (e: Exception) {
                Log.e(TAG, "Failed saving bitmap to gallery", e)
                Result.failure(e)
            }
        }

    @OptIn(UnstableApi::class)
    suspend fun exportProject(
        project: ProjectEntity,
        config: ExportConfig,
        onProgress: (Int) -> Unit
    ): Result<VideoExportOutcome> {
        val sourceUriString = project.sourceMediaUri
        if (sourceUriString.isNullOrBlank()) {
            return Result.failure(
                IllegalStateException("Select a video or photo clip in the Editor before exporting MP4.")
            )
        }

        val exportsDir = File(context.filesDir, "exports").apply { mkdirs() }
        val safeName = project.title.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40).ifBlank { "clip" }
        val outFile = File(exportsDir, "${safeName}_${System.currentTimeMillis()}.mp4")
        if (outFile.exists()) outFile.delete()

        return suspendCancellableCoroutine { cont ->
            mainHandler.post {
                try {
                    val videoEffects = buildVideoEffects(project, config)
                    val primaryItem = buildEditedMediaItem(
                        uri = Uri.parse(sourceUriString),
                        isImage = project.mediaType == "IMAGE",
                        trimStartMs = project.trimStartMs,
                        trimEndMs = project.trimEndMs,
                        durationMs = project.durationMs,
                        fps = config.fps,
                        removeAudio = !config.includeAudio,
                        videoEffects = videoEffects
                    )

                    val sequenceItems = mutableListOf(primaryItem)
                    if (!project.secondaryClipUri.isNullOrBlank()) {
                        val secondItem = buildEditedMediaItem(
                            uri = Uri.parse(project.secondaryClipUri),
                            isImage = false,
                            trimStartMs = 0L,
                            trimEndMs = 0L,
                            durationMs = 5000L,
                            fps = config.fps,
                            removeAudio = !config.includeAudio,
                            videoEffects = videoEffects
                        )
                        sequenceItems.add(secondItem)
                    }

                    val sequence = EditedMediaItemSequence.Builder(sequenceItems).build()
                    val composition = Composition.Builder(listOf(sequence)).build()

                    val progressHolder = ProgressHolder()
                    var pollRunnable: Runnable? = null

                    val listener = object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            pollRunnable?.let { mainHandler.removeCallbacks(it) }
                            activeTransformer = null
                            onProgress(100)
                            notificationHelper.showExportComplete(project.title, config.resolution)
                            val galleryUri = copyMp4ToGallery(outFile, "${safeName}_${config.resolution}.mp4")
                            if (cont.isActive) {
                                cont.resume(
                                    Result.success(
                                        VideoExportOutcome(
                                            localFilePath = outFile.absolutePath,
                                            galleryUri = galleryUri,
                                            fileSizeBytes = outFile.length()
                                        )
                                    )
                                )
                            }
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            pollRunnable?.let { mainHandler.removeCallbacks(it) }
                            activeTransformer = null
                            Log.e(TAG, "Media3 Transformer export failed", exportException)
                            if (cont.isActive) {
                                cont.resume(
                                    Result.failure(
                                        Exception(
                                            exportException.localizedMessage
                                                ?: "Video rendering failed (code ${exportException.errorCode})."
                                        )
                                    )
                                )
                            }
                        }
                    }

                    val transformer = Transformer.Builder(context)
                        .setVideoMimeType(MimeTypes.VIDEO_H264)
                        .addListener(listener)
                        .build()

                    activeTransformer = transformer
                    notificationHelper.showExportProgress(project.title, 0)
                    transformer.start(composition, outFile.absolutePath)

                    pollRunnable = object : Runnable {
                        override fun run() {
                            val current = activeTransformer ?: return
                            val state = current.getProgress(progressHolder)
                            if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                                val pct = progressHolder.progress.coerceIn(0, 99)
                                onProgress(pct)
                                notificationHelper.showExportProgress(project.title, pct)
                            }
                            if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                                mainHandler.postDelayed(this, 350L)
                            }
                        }
                    }
                    mainHandler.postDelayed(pollRunnable, 350L)

                    cont.invokeOnCancellation {
                        mainHandler.post {
                            pollRunnable?.let { mainHandler.removeCallbacks(it) }
                            activeTransformer?.cancel()
                            activeTransformer = null
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to start export", e)
                    if (cont.isActive) {
                        cont.resume(Result.failure(e))
                    }
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun buildEditedMediaItem(
        uri: Uri,
        isImage: Boolean,
        trimStartMs: Long,
        trimEndMs: Long,
        durationMs: Long,
        fps: Int,
        removeAudio: Boolean,
        videoEffects: List<Effect>
    ): EditedMediaItem {
        val mediaItemBuilder = MediaItem.Builder().setUri(uri)
        if (!isImage && trimEndMs > trimStartMs) {
            mediaItemBuilder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(trimStartMs.coerceAtLeast(0L))
                    .setEndPositionMs(trimEndMs)
                    .build()
            )
        }
        val editedBuilder = EditedMediaItem.Builder(mediaItemBuilder.build())
            .setRemoveAudio(removeAudio || isImage)
            .setEffects(Effects(emptyList(), videoEffects))

        if (isImage) {
            val safeDurationUs = (durationMs.coerceIn(3000L, 30000L)) * 1000L
            editedBuilder.setDurationUs(safeDurationUs)
            editedBuilder.setFrameRate(fps.coerceIn(24, 60))
        }
        return editedBuilder.build()
    }

    @OptIn(UnstableApi::class)
    private fun buildVideoEffects(project: ProjectEntity, config: ExportConfig): List<Effect> {
        val effects = mutableListOf<Effect>()
        val targetHeight = when (config.resolution) {
            "4K" -> 2160
            "720p" -> 720
            else -> 1080
        }
        effects.add(Presentation.createForHeight(targetHeight))

        val contrastDelta = (project.contrast - 1.0f).coerceIn(-0.9f, 0.9f)
        if (kotlin.math.abs(contrastDelta) > 0.03f) {
            effects.add(Contrast(contrastDelta))
        }

        val satDelta = ((project.saturation - 1.0f) * 100f).coerceIn(-100f, 100f)
        val lightDelta = (project.brightness * 100f).coerceIn(-100f, 100f)
        if (kotlin.math.abs(satDelta) > 2f || kotlin.math.abs(lightDelta) > 2f) {
            effects.add(
                HslAdjustment.Builder()
                    .adjustSaturation(satDelta)
                    .adjustLightness(lightDelta)
                    .build()
            )
        }

        when (project.filterPreset) {
            "Cinema Teal" -> effects.add(
                RgbAdjustment.Builder().setRedScale(0.92f).setGreenScale(1.04f).setBlueScale(1.12f).build()
            )
            "Cyber Neon" -> effects.add(
                RgbAdjustment.Builder().setRedScale(1.10f).setGreenScale(0.95f).setBlueScale(1.18f).build()
            )
            "Warm Sunset" -> effects.add(
                RgbAdjustment.Builder().setRedScale(1.15f).setGreenScale(1.02f).setBlueScale(0.86f).build()
            )
            "Noir Mono" -> effects.add(
                HslAdjustment.Builder().adjustSaturation(-100f).build()
            )
            "Vivid HDR" -> effects.add(
                HslAdjustment.Builder().adjustSaturation(35f).build()
            )
        }
        return effects
    }

    private fun copyMp4ToGallery(sourceFile: File, displayName: String): String? {
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/UniversalAIClipMaker")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: return null
            context.contentResolver.openOutputStream(uri)?.use { out ->
                FileInputStream(sourceFile).use { input -> input.copyTo(out) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
            }
            uri.toString()
        } catch (e: Exception) {
            Log.w(TAG, "Gallery copy skipped or failed: ${e.message}")
            null
        }
    }

    @OptIn(UnstableApi::class)
    fun cancelExport() {
        mainHandler.post {
            activeTransformer?.cancel()
            activeTransformer = null
        }
    }
}
