package com.example.data.remote

import androidx.annotation.Keep
import com.example.data.local.ProjectEntity
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val mode: String = "MANUAL",
    val aspectRatio: String = "16:9",
    val resolution: String = "1080p",
    val durationMs: Long = 30000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 30000L,
    val filterPreset: String = "Original",
    val transitionPreset: String = "Crossfade",
    val brightness: Double = 0.0,
    val contrast: Double = 1.0,
    val saturation: Double = 1.0,
    val overlayText: String? = null,
    val musicTrackName: String? = null,
    val sourceMediaUri: String? = null,
    val exportedFilePath: String? = null,
    val subtitleCount: Long = 0L,
    val chapterCount: Long = 0L,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to ownerUid,
            "title" to title.trim().ifEmpty { "Untitled Clip" }.take(120),
            "mode" to normalizeMode(mode),
            "aspectRatio" to normalizeAspect(aspectRatio),
            "resolution" to normalizeResolution(resolution),
            "durationMs" to durationMs.coerceIn(0L, 7200000L),
            "trimStartMs" to trimStartMs.coerceIn(0L, 7200000L),
            "trimEndMs" to trimEndMs.coerceIn(0L, 7200000L),
            "filterPreset" to filterPreset.take(40),
            "transitionPreset" to transitionPreset.take(40),
            "brightness" to brightness.coerceIn(-1.0, 1.0),
            "contrast" to contrast.coerceIn(0.5, 2.0),
            "saturation" to saturation.coerceIn(0.0, 2.0),
            "overlayText" to overlayText?.take(300)?.takeIf { it.isNotBlank() },
            "musicTrackName" to musicTrackName?.take(100)?.takeIf { it.isNotBlank() },
            "sourceMediaUri" to sourceMediaUri?.take(1000)?.takeIf { it.isNotBlank() },
            "exportedFilePath" to exportedFilePath?.take(1000)?.takeIf { it.isNotBlank() },
            "subtitleCount" to subtitleCount.coerceIn(0L, 500L),
            "chapterCount" to chapterCount.coerceIn(0L, 100L),
            "notes" to notes?.take(2000)?.takeIf { it.isNotBlank() },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    fun toUpdateMap(): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "title" to title.trim().ifEmpty { "Untitled Clip" }.take(120),
            "mode" to normalizeMode(mode),
            "aspectRatio" to normalizeAspect(aspectRatio),
            "resolution" to normalizeResolution(resolution),
            "durationMs" to durationMs.coerceIn(0L, 7200000L),
            "trimStartMs" to trimStartMs.coerceIn(0L, 7200000L),
            "trimEndMs" to trimEndMs.coerceIn(0L, 7200000L),
            "filterPreset" to filterPreset.take(40),
            "transitionPreset" to transitionPreset.take(40),
            "brightness" to brightness.coerceIn(-1.0, 1.0),
            "contrast" to contrast.coerceIn(0.5, 2.0),
            "saturation" to saturation.coerceIn(0.0, 2.0),
            "overlayText" to overlayText?.take(300)?.takeIf { it.isNotBlank() },
            "musicTrackName" to musicTrackName?.take(100)?.takeIf { it.isNotBlank() },
            "sourceMediaUri" to sourceMediaUri?.take(1000)?.takeIf { it.isNotBlank() },
            "exportedFilePath" to exportedFilePath?.take(1000)?.takeIf { it.isNotBlank() },
            "subtitleCount" to subtitleCount.coerceIn(0L, 500L),
            "chapterCount" to chapterCount.coerceIn(0L, 100L),
            "notes" to notes?.take(2000)?.takeIf { it.isNotBlank() },
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    fun toLocalEntity(): ProjectEntity {
        val nowMs = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
        val createdMs = createdAt?.toDate()?.time ?: nowMs
        return ProjectEntity(
            id = id.ifBlank { "proj_${System.currentTimeMillis()}" },
            title = title.ifBlank { "Restored Clip" },
            mode = normalizeMode(mode),
            aspectRatio = normalizeAspect(aspectRatio),
            resolution = normalizeResolution(resolution),
            sourceMediaUri = sourceMediaUri,
            durationMs = durationMs,
            trimStartMs = trimStartMs,
            trimEndMs = trimEndMs,
            filterPreset = filterPreset,
            transitionPreset = transitionPreset,
            brightness = brightness.toFloat(),
            contrast = contrast.toFloat(),
            saturation = saturation.toFloat(),
            overlayText = overlayText.orEmpty(),
            musicTrackName = musicTrackName.orEmpty(),
            exportedFilePath = exportedFilePath,
            notes = notes.orEmpty(),
            syncedToCloud = true,
            createdAtMillis = createdMs,
            updatedAtMillis = nowMs
        )
    }

    companion object {
        private val VALID_MODES = setOf("MANUAL", "AUTO", "GAMING", "TEXT_TO_VIDEO", "VOICE_STUDIO")
        private val VALID_ASPECTS = setOf("16:9", "9:16", "1:1", "4:5")
        private val VALID_RES = setOf("720p", "1080p", "4K")

        fun normalizeMode(value: String): String = if (value in VALID_MODES) value else "MANUAL"
        fun normalizeAspect(value: String): String = if (value in VALID_ASPECTS) value else "16:9"
        fun normalizeResolution(value: String): String = if (value in VALID_RES) value else "1080p"

        fun fromLocal(
            entity: ProjectEntity,
            uid: String,
            subtitleCount: Int,
            chapterCount: Int
        ): CloudProject = CloudProject(
            id = entity.id,
            userId = uid,
            title = entity.title,
            mode = normalizeMode(entity.mode),
            aspectRatio = normalizeAspect(entity.aspectRatio),
            resolution = normalizeResolution(entity.resolution),
            durationMs = entity.durationMs,
            trimStartMs = entity.trimStartMs,
            trimEndMs = entity.trimEndMs,
            filterPreset = entity.filterPreset,
            transitionPreset = entity.transitionPreset,
            brightness = entity.brightness.toDouble(),
            contrast = entity.contrast.toDouble(),
            saturation = entity.saturation.toDouble(),
            overlayText = entity.overlayText.takeIf { it.isNotBlank() },
            musicTrackName = entity.musicTrackName.takeIf { it.isNotBlank() },
            sourceMediaUri = entity.sourceMediaUri,
            exportedFilePath = entity.exportedFilePath,
            subtitleCount = subtitleCount.toLong(),
            chapterCount = chapterCount.toLong(),
            notes = entity.notes.takeIf { it.isNotBlank() }
        )
    }
}

@Keep
@IgnoreExtraProperties
data class CloudBackupSnapshot(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "",
    val projectCount: Long = 0L,
    val totalDurationMs: Long = 0L,
    val deviceName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "label" to label.trim().ifEmpty { "Cloud Snapshot" }.take(120),
        "projectCount" to projectCount.coerceIn(0L, 500L),
        "totalDurationMs" to totalDurationMs.coerceIn(0L, 86400000L),
        "deviceName" to deviceName.trim().ifEmpty { "Android Device" }.take(80),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class PublishRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val platform: String = "YOUTUBE",
    val title: String = "",
    val description: String = "",
    val hashtags: List<String> = emptyList(),
    val visibility: String = "PUBLIC",
    val publishStatus: String = "DRAFT",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "projectId" to sanitizeId(projectId),
        "platform" to normalizePlatform(platform),
        "title" to title.trim().ifEmpty { "My Video Clip" }.take(100),
        "description" to description.take(2000),
        "hashtags" to hashtags.map { it.trim().take(40) }.filter { it.isNotEmpty() }.take(15),
        "visibility" to normalizeVisibility(visibility),
        "publishStatus" to normalizeStatus(publishStatus),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    companion object {
        private val PLATFORMS = setOf("YOUTUBE", "YOUTUBE_SHORTS", "FACEBOOK", "FACEBOOK_REELS")
        private val VISIBILITIES = setOf("PUBLIC", "UNLISTED", "PRIVATE")
        private val STATUSES = setOf("DRAFT", "READY", "SHARED")

        fun normalizePlatform(v: String) = if (v in PLATFORMS) v else "YOUTUBE"
        fun normalizeVisibility(v: String) = if (v in VISIBILITIES) v else "PUBLIC"
        fun normalizeStatus(v: String) = if (v in STATUSES) v else "DRAFT"
        fun sanitizeId(raw: String): String {
            val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
            return cleaned.ifBlank { "proj_default" }
        }
    }
}
