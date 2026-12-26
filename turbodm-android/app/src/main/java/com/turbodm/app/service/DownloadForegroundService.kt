package com.turbodm.app.service

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.turbodm.app.MainActivity
import com.turbodm.app.R
import com.turbodm.app.TurboDMApplication
import com.turbodm.app.data.model.DownloadStatus
import com.turbodm.app.engine.DownloadManager
import com.turbodm.app.engine.FilenameUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class DownloadForegroundService : android.app.Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null
    private lateinit var notificationManager: NotificationManager
    private lateinit var downloadManager: DownloadManager

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        downloadManager = (application as TurboDMApplication).downloadManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE_ALL -> {
                downloadManager.pauseAll()
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }
            ACTION_CANCEL_ALL -> {
                downloadManager.pauseAll()
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }
        }

        val initialNotification = buildNotification(
            activeCount = 1,
            title = "TurboDM is accelerating downloads",
            detail = "Preparing connections...",
            progressPercent = -1
        )

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, initialNotification, fgsType)

        if (observerJob == null) {
            observerJob = serviceScope.launch {
                downloadManager.downloadsFlow.collectLatest { items ->
                    val active = items.filter {
                        it.task.status == DownloadStatus.DOWNLOADING || it.task.status == DownloadStatus.PROBING
                    }
                    val queued = items.filter { it.task.status == DownloadStatus.QUEUED }

                    if (active.isEmpty() && queued.isEmpty()) {
                        stopForegroundAndSelf()
                        return@collectLatest
                    }

                    val totalSpeed = active.sumOf { it.task.speedBytesPerSec }
                    val knownTotals = active.filter { it.task.totalBytes > 0L }
                    val progressPercent = if (knownTotals.isNotEmpty()) {
                        val totalBytes = knownTotals.sumOf { it.task.totalBytes }
                        val downloaded = knownTotals.sumOf { it.task.downloadedBytes }
                        ((downloaded * 100L) / totalBytes.coerceAtLeast(1L)).toInt().coerceIn(0, 100)
                    } else {
                        -1
                    }

                    val activeThreads = active.sumOf { it.task.activeThreads }
                    val title = if (active.size == 1) {
                        active.first().task.fileName
                    } else {
                        "${active.size} active downloads"
                    }
                    val detail = buildString {
                        append(FilenameUtils.formatSpeed(totalSpeed))
                        if (activeThreads > 0) {
                            append(" · $activeThreads threads")
                        }
                        if (queued.isNotEmpty()) {
                            append(" · ${queued.size} queued")
                        }
                    }

                    notificationManager.notify(
                        NOTIFICATION_ID,
                        buildNotification(
                            activeCount = active.size,
                            title = title,
                            detail = detail,
                            progressPercent = progressPercent
                        )
                    )
                }
            }
        }

        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        downloadManager.pauseAll()
        stopForegroundAndSelf()
    }

    override fun onBind(intent: Intent?): android.os.IBinder? = null

    override fun onDestroy() {
        observerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun stopForegroundAndSelf() {
        observerJob?.cancel()
        observerJob = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildNotification(
        activeCount: Int,
        title: String,
        detail: String,
        progressPercent: Int
    ): android.app.Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, "downloads")
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseIntent = Intent(this, DownloadForegroundService::class.java).apply {
            action = ACTION_PAUSE_ALL
        }
        val pausePendingIntent = PendingIntent.getService(
            this,
            1,
            pauseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelIntent = Intent(this, DownloadForegroundService::class.java).apply {
            action = ACTION_CANCEL_ALL
        }
        val cancelPendingIntent = PendingIntent.getService(
            this,
            2,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, TurboDMApplication.CHANNEL_DOWNLOADS)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(title)
            .setContentText(detail)
            .setSubText(if (activeCount > 0) "TurboDM" else null)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(contentPendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .addAction(0, getString(R.string.action_pause_all), pausePendingIntent)
            .addAction(0, getString(R.string.action_cancel_all), cancelPendingIntent)

        if (progressPercent in 0..100) {
            builder.setProgress(100, progressPercent, false)
        } else {
            builder.setProgress(0, 0, true)
        }

        return builder.build()
    }

    companion object {
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.turbodm.app.action.START"
        const val ACTION_PAUSE_ALL = "com.turbodm.app.action.PAUSE_ALL"
        const val ACTION_CANCEL_ALL = "com.turbodm.app.action.CANCEL_ALL"
        const val EXTRA_OPEN_TAB = "open_tab"

        fun start(context: Context) {
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
