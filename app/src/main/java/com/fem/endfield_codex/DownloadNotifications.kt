package com.fem.endfield_codex

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.io.File

/**
 * Live status-bar notifications for app updates and media downloads.
 *
 * - `app_updates` (default importance): update available, update ready to install, failure.
 * - `downloads` (low importance, silent): live progress bars for APK and media downloads.
 *
 * On Android 13+ posting notifications requires the POST_NOTIFICATIONS runtime permission;
 * when it is not granted every method here is a silent no-op (downloads still work in-app).
 */
object DownloadNotifications {
    const val CHANNEL_UPDATES = "app_updates"
    const val CHANNEL_DOWNLOADS = "downloads"
    const val ID_UPDATE_AVAILABLE = 4101
    const val ID_UPDATE_DOWNLOAD = 4102
    private const val ID_MEDIA_BASE = 4300

    fun mediaNotificationId(key: String): Int = ID_MEDIA_BASE + ((key.hashCode() and 0x7FFFFFFF) % 400)

    fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val updates = NotificationChannel(
            CHANNEL_UPDATES,
            "App updates",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "New Endfield Codex releases, download completion and install-ready alerts"
        }
        val downloads = NotificationChannel(
            CHANNEL_DOWNLOADS,
            "Downloads",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Live progress for update APK and media downloads"
        }
        nm.createNotificationChannel(updates)
        nm.createNotificationChannel(downloads)
    }

    private fun openAppIntent(context: Context): PendingIntent {
        val intent = (context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent(context, MainActivity::class.java)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        return PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun cancel(context: Context, id: Int) {
        runCatching { NotificationManagerCompat.from(context).cancel(id) }
    }

    // hasPermission() checks POST_NOTIFICATIONS on Android 13+; the call is also wrapped in runCatching.
    @SuppressLint("MissingPermission")
    private fun post(context: Context, id: Int, builder: NotificationCompat.Builder) {
        if (!hasPermission(context)) return
        ensureChannels(context)
        runCatching { NotificationManagerCompat.from(context).notify(id, builder.build()) }
    }

    private fun progressText(progress: Float?, downloadedBytes: Long, totalBytes: Long): String {
        val pct = progress?.let { (it * 100).toInt().coerceIn(0, 100) }
        return when {
            pct != null && totalBytes > 0L ->
                "$pct% · ${AppUpdateRepository.formatSize(downloadedBytes)} / ${AppUpdateRepository.formatSize(totalBytes)}"
            pct != null -> "$pct%"
            else -> "Downloading…"
        }
    }

    // ------------------------------------------------------------------ app updates

    fun notifyUpdateAvailable(context: Context, version: String, title: String, sizeBytes: Long) {
        ensureChannels(context)
        val size = AppUpdateRepository.formatSize(sizeBytes)
        val text = buildString {
            if (title.isNotBlank() && title != version) append(title)
            if (size.isNotBlank()) {
                if (isNotEmpty()) append(" · ")
                append(size)
            }
            if (isNotEmpty()) append(" · ")
            append("Tap to download in Endfield Codex")
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_UPDATES)
            .setSmallIcon(R.drawable.ic_update)
            .setContentTitle("Update available · $version")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openAppIntent(context))
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        post(context, ID_UPDATE_AVAILABLE, builder)
    }

    fun cancelUpdateAvailable(context: Context) = cancel(context, ID_UPDATE_AVAILABLE)

    fun notifyUpdateProgress(
        context: Context,
        version: String,
        progress: Float?,
        downloadedBytes: Long,
        totalBytes: Long
    ) {
        val builder = NotificationCompat.Builder(context, CHANNEL_DOWNLOADS)
            .setSmallIcon(R.drawable.ic_update)
            .setContentTitle("Downloading Endfield Codex $version")
            .setContentText(progressText(progress, downloadedBytes, totalBytes))
            .setProgress(1000, progress?.let { (it * 1000).toInt().coerceIn(0, 1000) } ?: 0, progress == null)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setContentIntent(openAppIntent(context))
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
        post(context, ID_UPDATE_DOWNLOAD, builder)
    }

    fun notifyUpdateReady(context: Context, version: String, file: File) {
        cancel(context, ID_UPDATE_AVAILABLE)
        ensureChannels(context)
        val canInstall = AppUpdateRepository.canInstallPackages(context)
        val text = if (canInstall) {
            "Endfield Codex $version was downloaded. Tap Install to open the system installer."
        } else {
            "Endfield Codex $version was downloaded. Allow \"Install unknown apps\" to finish installing."
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_UPDATES)
            .setSmallIcon(R.drawable.ic_update)
            .setContentTitle("Update ready to install")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openAppIntent(context))
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        if (canInstall) {
            val intent = AppUpdateRepository.buildInstallIntent(context, file)
            if (intent != null) {
                val pi = PendingIntent.getActivity(
                    context, 101, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(R.drawable.ic_download, "Install", pi)
            }
        } else {
            runCatching {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                val pi = PendingIntent.getActivity(
                    context, 102, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(R.drawable.ic_download, "Allow install", pi)
            }
        }
        post(context, ID_UPDATE_DOWNLOAD, builder)
    }

    fun notifyUpdateFailed(context: Context, version: String, message: String) {
        ensureChannels(context)
        val builder = NotificationCompat.Builder(context, CHANNEL_UPDATES)
            .setSmallIcon(R.drawable.ic_update)
            .setContentTitle("Update download failed")
            .setContentText("Endfield Codex $version: $message")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Endfield Codex $version: $message"))
            .setContentIntent(openAppIntent(context))
            .setAutoCancel(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
        post(context, ID_UPDATE_DOWNLOAD, builder)
    }

    fun cancelUpdateDownload(context: Context) = cancel(context, ID_UPDATE_DOWNLOAD)

    // ------------------------------------------------------------------ media downloads

    fun notifyMediaProgress(context: Context, key: String, title: String, progress: Float?, downloadedBytes: Long, totalBytes: Long) {
        val builder = NotificationCompat.Builder(context, CHANNEL_DOWNLOADS)
            .setSmallIcon(R.drawable.ic_download)
            .setContentTitle("Downloading $title")
            .setContentText(progressText(progress, downloadedBytes, totalBytes))
            .setProgress(1000, progress?.let { (it * 1000).toInt().coerceIn(0, 1000) } ?: 0, progress == null)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setContentIntent(openAppIntent(context))
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
        post(context, mediaNotificationId(key), builder)
    }

    fun notifyMediaDone(context: Context, key: String, title: String) {
        val text = "$title is now available offline."
        val builder = NotificationCompat.Builder(context, CHANNEL_DOWNLOADS)
            .setSmallIcon(R.drawable.ic_download)
            .setContentTitle("Download complete")
            .setContentText(text)
            .setContentIntent(openAppIntent(context))
            .setAutoCancel(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
        post(context, mediaNotificationId(key), builder)
    }

    fun notifyMediaFailed(context: Context, key: String, title: String) {
        val text = "$title could not be downloaded."
        val builder = NotificationCompat.Builder(context, CHANNEL_DOWNLOADS)
            .setSmallIcon(R.drawable.ic_download)
            .setContentTitle("Download failed")
            .setContentText(text)
            .setContentIntent(openAppIntent(context))
            .setAutoCancel(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
        post(context, mediaNotificationId(key), builder)
    }

    fun cancelMedia(context: Context, key: String) = cancel(context, mediaNotificationId(key))
}
