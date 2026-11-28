package com.example.core.di

import android.content.Context
import com.example.core.media.AudioStudioEngine
import com.example.core.media.VideoTransformerEngine
import com.example.core.notification.NotificationHelper
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.AiStudioRepository
import com.example.data.remote.FirebaseCloudRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AppDatabase by lazy { AppDatabase.getInstance(appContext) }
    val projectDao by lazy { database.projectDao() }
    val subtitleChapterDao by lazy { database.subtitleChapterDao() }
    val voiceClipDao by lazy { database.voiceClipDao() }

    val preferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(appContext)
    }

    val notificationHelper: NotificationHelper by lazy {
        NotificationHelper(appContext)
    }

    val cloudRepository: FirebaseCloudRepository by lazy {
        FirebaseCloudRepository(
            context = appContext,
            projectDao = projectDao,
            subtitleChapterDao = subtitleChapterDao
        )
    }

    val aiRepository: AiStudioRepository by lazy {
        AiStudioRepository()
    }

    val videoTransformerEngine: VideoTransformerEngine by lazy {
        VideoTransformerEngine(appContext, notificationHelper)
    }

    val audioStudioEngine: AudioStudioEngine by lazy {
        AudioStudioEngine(appContext)
    }
}
