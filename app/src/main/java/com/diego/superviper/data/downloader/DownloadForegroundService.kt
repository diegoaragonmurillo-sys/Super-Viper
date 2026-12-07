package com.diego.superviper.data.downloader

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.diego.superviper.MainActivity
import com.diego.superviper.SuperViperApp
import com.diego.superviper.domain.model.DownloadItem
import com.diego.superviper.domain.model.DownloadMode

/**
 * Servicio en primer plano que mantiene vivas las descargas en segundo plano
 * y muestra el progreso y resultado en notificaciones del sistema.
 */
class DownloadForegroundService : Service() {

    private var lastNotificationUpdateMillis = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as SuperViperApp

        if (intent?.action == ACTION_CANCEL) {
            app.downloadCoordinator.cancelDownload()
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val foregroundType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }

        ServiceCompat.startForeground(
            this,
            PROGRESS_NOTIFICATION_ID,
            buildProgressNotification(
                title = "Super_Viper",
                text = "Preparando descarga...",
                progressPercent = 0,
                indeterminate = true
            ),
            foregroundType
        )

        app.downloadCoordinator.executeBatch(
            onProgressNotification = { title, text, percent, indeterminate ->
                val now = System.currentTimeMillis()
                if (now - lastNotificationUpdateMillis >= 350L || percent >= 100) {
                    lastNotificationUpdateMillis = now
                    postNotification(
                        PROGRESS_NOTIFICATION_ID,
                        buildProgressNotification(title, text, percent, indeterminate)
                    )
                }
            },
            onFinished = { successText, errorText, lastItem ->
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                if (successText != null) {
                    postNotification(
                        DONE_NOTIFICATION_ID,
                        buildDoneNotification(
                            title = "Descarga completada",
                            text = successText,
                            isError = false,
                            item = lastItem
                        )
                    )
                } else if (errorText != null) {
                    postNotification(
                        DONE_NOTIFICATION_ID,
                        buildDoneNotification(
                            title = "No se pudo completar",
                            text = errorText,
                            isError = true,
                            item = null
                        )
                    )
                }
                stopSelf()
            }
        )

        return START_NOT_STICKY
    }

    private fun buildProgressNotification(
        title: String,
        text: String,
        progressPercent: Int,
        indeterminate: Boolean
    ): Notification {
        val cancelIntent = Intent(this, DownloadForegroundService::class.java).apply {
            action = ACTION_CANCEL
        }
        val cancelPendingIntent = PendingIntent.getService(
            this,
            101,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            this,
            102,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_PROGRESS)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(text)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setProgress(100, progressPercent, indeterminate)
            .setContentIntent(openAppPendingIntent)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Cancelar",
                cancelPendingIntent
            )
            .build()
    }

    private fun buildDoneNotification(
        title: String,
        text: String,
        isError: Boolean,
        item: DownloadItem?
    ): Notification {
        val contentPendingIntent = if (!isError && item != null) {
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(item.fileUri), resolveMimeType(item))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            PendingIntent.getActivity(
                this,
                103,
                viewIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            val openAppIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            PendingIntent.getActivity(
                this,
                104,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        return NotificationCompat.Builder(this, CHANNEL_DONE)
            .setSmallIcon(
                if (isError) android.R.drawable.stat_notify_error
                else android.R.drawable.stat_sys_download_done
            )
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()
    }

    private fun resolveMimeType(item: DownloadItem): String {
        if (item.mode != DownloadMode.IMAGE) return item.mode.mimeType
        val lower = item.fileName.lowercase()
        return when {
            lower.endsWith(".png") -> "image/png"
            lower.endsWith(".webp") -> "image/webp"
            lower.endsWith(".gif") -> "image/gif"
            else -> "image/jpeg"
        }
    }

    private fun postNotification(notificationId: Int, notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(notificationId, notification)
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val progressChannel = NotificationChannel(
            CHANNEL_PROGRESS,
            "Descargas en curso",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Muestra el progreso de las descargas activas"
            setShowBadge(false)
        }
        val doneChannel = NotificationChannel(
            CHANNEL_DONE,
            "Descargas finalizadas",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Notifica cuando termina o falla una descarga"
        }
        manager.createNotificationChannel(progressChannel)
        manager.createNotificationChannel(doneChannel)
    }

    companion object {
        const val ACTION_CANCEL = "com.diego.superviper.action.CANCEL_DOWNLOAD"
        private const val CHANNEL_PROGRESS = "superviper_downloads_progress"
        private const val CHANNEL_DONE = "superviper_downloads_done"
        private const val PROGRESS_NOTIFICATION_ID = 4101
        private const val DONE_NOTIFICATION_ID = 4102
    }
}
