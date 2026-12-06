package com.hardysaint.webclaw.download

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.hardysaint.webclaw.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DownloadNotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun ensureChannel() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.download_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.download_channel_description)
        }
        manager.createNotificationChannel(channel)
    }

    private fun canNotify(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun showProgress(downloadId: Long, title: String, progressPercent: Int, indeterminate: Boolean) {
        if (!canNotify()) return
        ensureChannel()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(if (indeterminate) "Downloading…" else "Downloading $progressPercent%")
            .setProgress(100, progressPercent.coerceIn(0, 100), indeterminate)
            .setOngoing(true)
            .setSilent(true)
            .build()
        postNotification(downloadId, notification)
    }

    fun showCompleted(downloadId: Long, title: String, fileName: String) {
        if (!canNotify()) return
        ensureChannel()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Downloaded: $title")
            .setContentText(fileName)
            .setAutoCancel(true)
            .build()
        postNotification(downloadId, notification)
    }

    fun showFailed(downloadId: Long, title: String, reason: String) {
        if (!canNotify()) return
        ensureChannel()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Download failed: $title")
            .setContentText(reason)
            .setAutoCancel(true)
            .build()
        postNotification(downloadId, notification)
    }

    @SuppressLint("MissingPermission")
    private fun postNotification(downloadId: Long, notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId(downloadId), notification)
        }
    }

    private fun notificationId(downloadId: Long): Int = 4000 + (downloadId % 10000).toInt()

    companion object {
        const val CHANNEL_ID = "webclaw_downloads"
    }
}
