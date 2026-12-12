package com.example.platform

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

class NotificationHelper(private val context: Context) {

    fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val updatesChannel = NotificationChannel(
                CHANNEL_UPDATES,
                context.getString(R.string.notification_channel_updates_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notification_channel_updates_desc)
            }
            val downloadsChannel = NotificationChannel(
                CHANNEL_DOWNLOADS,
                context.getString(R.string.notification_channel_downloads_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.notification_channel_downloads_desc)
            }
            manager.createNotificationChannel(updatesChannel)
            manager.createNotificationChannel(downloadsChannel)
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

    fun notifySingleUpdate(packageName: String, appName: String, versionTag: String) {
        if (!hasNotificationPermission()) return
        val contentIntent = buildOpenIntent(packageName)
        val notification = NotificationCompat.Builder(context, CHANNEL_UPDATES)
            .setSmallIcon(R.drawable.ic_glow_updater_art)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText("An update is available for $appName. Version $versionTag is ready.")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("An update is available for $appName. Version $versionTag is ready to download and verify.")
            )
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(packageName.hashCode(), notification)
        }
    }

    fun notifyMultipleUpdates(count: Int) {
        if (!hasNotificationPermission() || count <= 1) return
        val contentIntent = buildOpenIntent(null)
        val notification = NotificationCompat.Builder(context, CHANNEL_UPDATES)
            .setSmallIcon(R.drawable.ic_glow_updater_art)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText("$count application updates are available.")
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(ID_MULTIPLE_UPDATES, notification)
        }
    }

    fun notifyDownloadCompleted(packageName: String, appName: String, versionTag: String) {
        if (!hasNotificationPermission()) return
        val contentIntent = buildOpenIntent(packageName)
        val notification = NotificationCompat.Builder(context, CHANNEL_DOWNLOADS)
            .setSmallIcon(R.drawable.ic_glow_updater_art)
            .setContentTitle("$appName ready to install")
            .setContentText("$appName $versionTag APK downloaded and verified.")
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(
                (packageName + "_dl").hashCode(),
                notification
            )
        }
    }

    private fun buildOpenIntent(targetPackage: String?): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (targetPackage != null) {
                putExtra(EXTRA_TARGET_PACKAGE, targetPackage)
            }
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(
            context,
            targetPackage?.hashCode() ?: 0,
            intent,
            flags
        )
    }

    companion object {
        const val CHANNEL_UPDATES = "glow_updates"
        const val CHANNEL_DOWNLOADS = "glow_downloads"
        const val EXTRA_TARGET_PACKAGE = "extra_target_package"
        private const val ID_MULTIPLE_UPDATES = 9001
    }
}
