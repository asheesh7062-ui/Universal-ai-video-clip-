package com.example.core.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.core.notification.NotificationHelper
import com.example.data.local.AppDatabase
import com.example.data.remote.FirebaseCloudRepository

class CloudBackupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val label = inputData.getString(KEY_LABEL) ?: "Scheduled Cloud Backup"
        val db = AppDatabase.getInstance(applicationContext)
        val cloudRepo = FirebaseCloudRepository(
            context = applicationContext,
            projectDao = db.projectDao(),
            subtitleChapterDao = db.subtitleChapterDao()
        )
        val result = cloudRepo.backupAllLocalProjects(label)
        return result.fold(
            onSuccess = { count ->
                NotificationHelper(applicationContext).showCloudBackupComplete(count)
                Result.success(workDataOf(KEY_SYNCED_COUNT to count))
            },
            onFailure = {
                Result.retry()
            }
        )
    }

    companion object {
        const val KEY_LABEL = "backup_label"
        const val KEY_SYNCED_COUNT = "synced_count"
        private const val UNIQUE_WORK_NAME = "universal_ai_clip_cloud_backup"

        fun enqueueNow(context: Context, label: String = "Background Cloud Backup") {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<CloudBackupWorker>()
                .setConstraints(constraints)
                .setInputData(workDataOf(KEY_LABEL to label))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
