package com.turbodm.app.engine

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.turbodm.app.MainActivity
import com.turbodm.app.R
import com.turbodm.app.TurboDMApplication
import com.turbodm.app.browser.DownloadInterceptor
import com.turbodm.app.data.db.DownloadDao
import com.turbodm.app.data.db.DownloadEntity
import com.turbodm.app.data.db.DownloadWithChunks
import com.turbodm.app.data.model.AppSettings
import com.turbodm.app.data.model.CapturedDownload
import com.turbodm.app.data.model.DownloadCategory
import com.turbodm.app.data.model.DownloadStatus
import com.turbodm.app.data.model.ProbeResult
import com.turbodm.app.data.preferences.SettingsRepository
import com.turbodm.app.service.DownloadForegroundService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class DownloadManager(
    private val context: Context,
    private val dao: DownloadDao,
    private val settingsRepository: SettingsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .dispatcher(
            Dispatcher().apply {
                maxRequests = 160
                maxRequestsPerHost = 64
            }
        )
        .connectionPool(ConnectionPool(64, 5, TimeUnit.MINUTES))
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    private val speedLimiter = SpeedLimiter()
    private val prober = FileProber(okHttpClient)
    private val storageSaver = StorageSaver(context)
    private val engine = DownloadEngine(okHttpClient, dao, prober, storageSaver, speedLimiter)

    private val activeJobs = ConcurrentHashMap<Long, Job>()
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    @Volatile
    private var currentSettings: AppSettings = AppSettings()

    @Volatile
    private var isWifiConnected: Boolean = true

    val downloadsFlow: Flow<List<DownloadWithChunks>> = dao.observeAllWithChunks()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            refreshNetworkState()
        }

        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            refreshNetworkState()
        }

        override fun onLost(network: Network) {
            refreshNetworkState()
        }
    }

    init {
        scope.launch {
            dao.pauseInterruptedDownloads()
        }
        scope.launch {
            settingsRepository.settingsFlow.collectLatest { settings ->
                currentSettings = settings
                speedLimiter.setLimitKbPerSec(settings.speedLimitKbPerSec)
                if (settings.wifiOnly && !isWifiConnected) {
                    pauseAll()
                } else {
                    scheduleQueue()
                }
            }
        }
        refreshNetworkState()
        registerNetworkCallback()
    }

    private fun registerNetworkCallback() {
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching {
            connectivityManager.registerNetworkCallback(request, networkCallback)
        }
    }

    private fun refreshNetworkState() {
        val activeNetwork = connectivityManager.activeNetwork
        val capabilities = activeNetwork?.let { connectivityManager.getNetworkCapabilities(it) }
        val wifiNow = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
            capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
        val wasWifi = isWifiConnected
        isWifiConnected = wifiNow

        if (currentSettings.wifiOnly && !wifiNow && activeJobs.isNotEmpty()) {
            pauseAll()
        } else if (wifiNow && !wasWifi && capabilities != null) {
            scheduleQueue()
        }
    }

    suspend fun probeCaptured(captured: CapturedDownload): ProbeResult {
        return prober.probe(
            url = captured.url,
            userAgent = captured.userAgent,
            referer = captured.referer,
            cookies = captured.cookies
        )
    }

    fun enqueueDownload(
        captured: CapturedDownload,
        fileName: String,
        connectionCount: Int
    ) {
        if (!DownloadInterceptor.isHttpUrl(captured.url)) return
        scope.launch {
            val safeName = FilenameUtils.sanitize(fileName)
            val category = DownloadCategory.detect(safeName, captured.mimeType)
            val now = System.currentTimeMillis()
            val entity = DownloadEntity(
                url = captured.url,
                finalUrl = captured.url,
                fileName = safeName,
                mimeType = captured.mimeType,
                categoryName = category.name,
                totalBytes = captured.contentLength.coerceAtLeast(-1L),
                downloadedBytes = 0L,
                statusName = DownloadStatus.QUEUED.name,
                connectionCount = connectionCount.coerceIn(1, 32),
                activeThreads = 0,
                supportsRanges = captured.supportsRanges,
                speedBytesPerSec = 0L,
                userAgent = captured.userAgent,
                referer = captured.referer,
                cookies = captured.cookies,
                tempFilePath = "",
                savedUri = null,
                savedDisplayPath = null,
                errorMessage = null,
                createdAt = now,
                updatedAt = now,
                completedAt = null
            )
            val id = dao.insertDownload(entity)
            val tempFile = storageSaver.getPartialFile(id)
            dao.updateProbeMetadata(
                id = id,
                finalUrl = captured.url,
                totalBytes = captured.contentLength.coerceAtLeast(-1L),
                supportsRanges = captured.supportsRanges,
                mimeType = captured.mimeType,
                tempFilePath = tempFile.absolutePath
            )
            scheduleQueue()
        }
    }

    fun pauseDownload(id: Long) {
        scope.launch {
            activeJobs.remove(id)?.cancel()
            dao.updateStatus(id, DownloadStatus.PAUSED.name, speed = 0L, activeThreads = 0)
            scheduleQueue()
        }
    }

    fun resumeDownload(id: Long) {
        scope.launch {
            val task = dao.getById(id) ?: return@launch
            if (task.status == DownloadStatus.COMPLETED) return@launch
            dao.updateStatus(id, DownloadStatus.QUEUED.name, speed = 0L, activeThreads = 0, errorMessage = null)
            scheduleQueue()
        }
    }

    fun cancelDownload(id: Long) {
        scope.launch {
            activeJobs.remove(id)?.cancel()
            val task = dao.getById(id)
            if (task != null && task.tempFilePath.isNotBlank()) {
                runCatching { File(task.tempFilePath).delete() }
            }
            dao.deleteChunksForDownload(id)
            dao.updateStatus(id, DownloadStatus.CANCELLED.name, speed = 0L, activeThreads = 0)
            scheduleQueue()
        }
    }

    fun deleteDownload(id: Long, deleteFileFromDisk: Boolean = false) {
        scope.launch {
            activeJobs.remove(id)?.cancel()
            val task = dao.getById(id)
            if (task != null) {
                if (task.tempFilePath.isNotBlank()) {
                    runCatching { File(task.tempFilePath).delete() }
                }
                if (deleteFileFromDisk && !task.savedUri.isNullOrBlank()) {
                    runCatching {
                        context.contentResolver.delete(Uri.parse(task.savedUri), null, null)
                    }
                }
            }
            dao.deleteDownloadById(id)
            scheduleQueue()
        }
    }

    fun pauseAll() {
        scope.launch {
            val ids = activeJobs.keys.toList()
            ids.forEach { id ->
                activeJobs.remove(id)?.cancel()
                dao.updateStatus(id, DownloadStatus.PAUSED.name, speed = 0L, activeThreads = 0)
            }
        }
    }

    fun clearCompleted() {
        scope.launch {
            val completed = dao.getByStatuses(
                listOf(DownloadStatus.COMPLETED.name, DownloadStatus.CANCELLED.name)
            )
            completed.forEach { task ->
                if (task.tempFilePath.isNotBlank()) {
                    runCatching { File(task.tempFilePath).delete() }
                }
                dao.deleteDownloadById(task.id)
            }
        }
    }

    private fun scheduleQueue() {
        scope.launch {
            if (currentSettings.wifiOnly && !isWifiConnected) return@launch

            val maxSlots = currentSettings.maxSimultaneousDownloads.coerceIn(1, 5)
            val availableSlots = maxSlots - activeJobs.size
            if (availableSlots <= 0) return@launch

            val queued = dao.getByStatuses(listOf(DownloadStatus.QUEUED.name))
                .filter { !activeJobs.containsKey(it.id) }
                .take(availableSlots)

            if (queued.isEmpty()) return@launch

            runCatching { DownloadForegroundService.start(context) }

            queued.forEach { task ->
                val job = scope.launch {
                    try {
                        engine.execute(task.id) { status ->
                            if (status == DownloadStatus.COMPLETED) {
                                scope.launch { notifyCompleted(task.id) }
                            }
                        }
                    } finally {
                        activeJobs.remove(task.id)
                        scheduleQueue()
                    }
                }
                activeJobs[task.id] = job
            }
        }
    }

    private suspend fun notifyCompleted(taskId: Long) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val task = dao.getById(taskId) ?: return
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(DownloadForegroundService.EXTRA_OPEN_TAB, "downloads")
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            taskId.toInt(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, TurboDMApplication.CHANNEL_COMPLETED)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle("Download complete")
            .setContentText("${task.fileName} · ${task.savedDisplayPath ?: task.category.folderName}")
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(2000 + (taskId % 1000).toInt(), notification)
    }

    fun isWifiOnlyBlocked(): Boolean {
        return currentSettings.wifiOnly && !isWifiConnected
    }
}
