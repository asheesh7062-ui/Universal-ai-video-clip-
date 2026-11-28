package com.example.core.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R

class NotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_EXPORT = "channel_video_export"
        const val CHANNEL_CLOUD = "channel_cloud_backup"
        const val NOTIF_EXPORT_ID = 4101
        const val NOTIF_CLOUD_ID = 4102
    }

    init {
        createChannels()
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val exportChannel = NotificationChannel(
                CHANNEL_EXPORT,
                context.getString(R.string.export_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.export_channel_desc)
            }
            val cloudChannel = NotificationChannel(
                CHANNEL_CLOUD,
                context.getString(R.string.cloud_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.cloud_channel_desc)
            }
            manager.createNotificationChannel(exportChannel)
            manager.createNotificationChannel(cloudChannel)
        }
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showExportProgress(projectTitle: String, progressPercent: Int) {
        if (!hasNotificationPermission()) return
        val builder = NotificationCompat.Builder(context, CHANNEL_EXPORT)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Rendering: $projectTitle")
            .setContentText("$progressPercent% complete")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progressPercent.coerceIn(0, 100), false)
        try {
            NotificationManagerCompat.from(context).notify(NOTIF_EXPORT_ID, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked at runtime
        }
    }

    fun showExportComplete(projectTitle: String, resolution: String) {
        if (!hasNotificationPermission()) return
        val builder = NotificationCompat.Builder(context, CHANNEL_EXPORT)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Export Ready: $projectTitle")
            .setContentText("Saved in $resolution MP4")
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        try {
            NotificationManagerCompat.from(context).notify(NOTIF_EXPORT_ID, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked at runtime
        }
    }

    fun showCloudBackupComplete(projectCount: Int) {
        if (!hasNotificationPermission()) return
        val builder = NotificationCompat.Builder(context, CHANNEL_CLOUD)
            .setSmallIcon(android.R.drawable.stat_sys_upload_done)
            .setContentTitle("Cloud Backup Complete")
            .setContentText("$projectCount projects synced safely to Firebase")
            .setAutoCancel(true)
        try {
            NotificationManagerCompat.from(context).notify(NOTIF_CLOUD_ID, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked at runtime
        }
    }
}
