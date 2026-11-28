package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val mode: String = "MANUAL",
    val aspectRatio: String = "16:9",
    val resolution: String = "1080p",
    val sourceMediaUri: String? = null,
    val secondaryClipUri: String? = null,
    val mediaType: String = "VIDEO",
    val durationMs: Long = 30000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 30000L,
    val filterPreset: String = "Original",
    val transitionPreset: String = "Crossfade",
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val overlayText: String = "",
    val musicTrackName: String = "",
    val musicVolume: Float = 0.7f,
    val voiceoverPath: String? = null,
    val exportedFilePath: String? = null,
    val notes: String = "",
    val syncedToCloud: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "subtitles")
data class SubtitleCueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: String,
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val styleName: String = "Bold Pop"
)

@Entity(tableName = "chapters")
data class ChapterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: String,
    val timestampMs: Long,
    val title: String
)

@Entity(tableName = "voice_clips")
data class VoiceClipEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: String,
    val label: String,
    val filePath: String,
    val sourceType: String,
    val durationMs: Long,
    val pitchBoost: Float = 1.0f,
    val noiseReduction: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAtMillis DESC")
    fun observeAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY updatedAtMillis DESC")
    suspend fun getAllProjectsOnce(): List<ProjectEntity>

    @Query("SELECT * FROM projects WHERE id = :projectId LIMIT 1")
    fun observeProject(projectId: String): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :projectId LIMIT 1")
    suspend fun getProjectOnce(projectId: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :projectId")
    suspend fun deleteProjectById(projectId: String)

    @Query("UPDATE projects SET syncedToCloud = :synced WHERE id = :projectId")
    suspend fun updateSyncFlag(projectId: String, synced: Boolean)
}

@Dao
interface SubtitleChapterDao {
    @Query("SELECT * FROM subtitles WHERE projectId = :projectId ORDER BY startMs ASC")
    fun observeSubtitles(projectId: String): Flow<List<SubtitleCueEntity>>

    @Query("SELECT COUNT(*) FROM subtitles WHERE projectId = :projectId")
    suspend fun countSubtitles(projectId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubtitle(cue: SubtitleCueEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubtitles(cues: List<SubtitleCueEntity>)

    @Query("DELETE FROM subtitles WHERE id = :id")
    suspend fun deleteSubtitle(id: Long)

    @Query("DELETE FROM subtitles WHERE projectId = :projectId")
    suspend fun clearSubtitlesForProject(projectId: String)

    @Query("SELECT * FROM chapters WHERE projectId = :projectId ORDER BY timestampMs ASC")
    fun observeChapters(projectId: String): Flow<List<ChapterEntity>>

    @Query("SELECT COUNT(*) FROM chapters WHERE projectId = :projectId")
    suspend fun countChapters(projectId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChapter(chapter: ChapterEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChapters(chapters: List<ChapterEntity>)

    @Query("DELETE FROM chapters WHERE id = :id")
    suspend fun deleteChapter(id: Long)

    @Query("DELETE FROM chapters WHERE projectId = :projectId")
    suspend fun clearChaptersForProject(projectId: String)
}

@Dao
interface VoiceClipDao {
    @Query("SELECT * FROM voice_clips WHERE projectId = :projectId ORDER BY createdAtMillis DESC")
    fun observeVoiceClips(projectId: String): Flow<List<VoiceClipEntity>>

    @Query("SELECT * FROM voice_clips ORDER BY createdAtMillis DESC")
    fun observeAllVoiceClips(): Flow<List<VoiceClipEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVoiceClip(clip: VoiceClipEntity)

    @Query("DELETE FROM voice_clips WHERE id = :id")
    suspend fun deleteVoiceClip(id: Long)
}

@Database(
    entities = [
        ProjectEntity::class,
        SubtitleCueEntity::class,
        ChapterEntity::class,
        VoiceClipEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun subtitleChapterDao(): SubtitleChapterDao
    abstract fun voiceClipDao(): VoiceClipDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "universal_ai_clip_maker.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
