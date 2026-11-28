package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(name = "studio_preferences")

data class StudioSettings(
    val languageCode: String = "en",
    val darkThemeEnabled: Boolean = true,
    val defaultResolution: String = "1080p",
    val defaultFps: Int = 30,
    val autoCloudBackup: Boolean = true,
    val hardwareAcceleration: Boolean = true
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language_code")
        val DARK_THEME = booleanPreferencesKey("dark_theme_enabled")
        val DEFAULT_RESOLUTION = stringPreferencesKey("default_resolution")
        val DEFAULT_FPS = stringPreferencesKey("default_fps")
        val AUTO_CLOUD_BACKUP = booleanPreferencesKey("auto_cloud_backup")
        val HARDWARE_ACCEL = booleanPreferencesKey("hardware_acceleration")
    }

    val settingsFlow: Flow<StudioSettings> = context.studioDataStore.data.map { prefs ->
        StudioSettings(
            languageCode = prefs[Keys.LANGUAGE] ?: "en",
            darkThemeEnabled = prefs[Keys.DARK_THEME] ?: true,
            defaultResolution = prefs[Keys.DEFAULT_RESOLUTION] ?: "1080p",
            defaultFps = (prefs[Keys.DEFAULT_FPS]?.toIntOrNull()) ?: 30,
            autoCloudBackup = prefs[Keys.AUTO_CLOUD_BACKUP] ?: true,
            hardwareAcceleration = prefs[Keys.HARDWARE_ACCEL] ?: true
        )
    }

    suspend fun setLanguage(code: String) {
        context.studioDataStore.edit { it[Keys.LANGUAGE] = code }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setDefaultResolution(res: String) {
        context.studioDataStore.edit { it[Keys.DEFAULT_RESOLUTION] = res }
    }

    suspend fun setDefaultFps(fps: Int) {
        context.studioDataStore.edit { it[Keys.DEFAULT_FPS] = fps.toString() }
    }

    suspend fun setAutoCloudBackup(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.AUTO_CLOUD_BACKUP] = enabled }
    }

    suspend fun setHardwareAcceleration(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.HARDWARE_ACCEL] = enabled }
    }

    suspend fun calculateCacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        folderSize(context.cacheDir) + (context.externalCacheDir?.let { folderSize(it) } ?: 0L)
    }

    suspend fun clearAppCache(): Long = withContext(Dispatchers.IO) {
        deleteChildren(context.cacheDir)
        context.externalCacheDir?.let { deleteChildren(it) }
        calculateCacheSizeBytes()
    }

    private fun folderSize(dir: File): Long {
        if (!dir.exists()) return 0L
        var total = 0L
        dir.listFiles()?.forEach { child ->
            total += if (child.isDirectory) folderSize(child) else child.length()
        }
        return total
    }

    private fun deleteChildren(dir: File) {
        dir.listFiles()?.forEach { child ->
            if (child.isDirectory) deleteChildren(child)
            child.delete()
        }
    }
}
