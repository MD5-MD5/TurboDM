package com.turbodm.app.engine

import com.turbodm.app.data.db.ChunkEntity
import com.turbodm.app.data.db.DownloadDao
import com.turbodm.app.data.db.DownloadEntity
import com.turbodm.app.data.model.DownloadStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

class DownloadEngine(
    private val client: OkHttpClient,
    private val dao: DownloadDao,
    private val prober: FileProber,
    private val storageSaver: StorageSaver,
    private val speedLimiter: SpeedLimiter
) {
    private val bufferSize = 32 * 1024
    private val minChunkSizeBytes = 64L * 1024L
    private val maxRetryAttempts = 5
    private val persistIntervalMs = 400L

    suspend fun execute(
        taskId: Long,
        onFinished: (DownloadStatus) -> Unit
    ) {
        val initialTask = dao.getById(taskId) ?: return
        var activeDownload = initialTask

        try {
            val existingChunks = dao.getChunks(taskId)
            val partFile = if (activeDownload.tempFilePath.isNotBlank()) {
                File(activeDownload.tempFilePath)
            } else {
                storageSaver.getPartialFile(taskId)
            }

            // Probe server metadata on first run or if previous metadata is missing
            if (existingChunks.isEmpty() || activeDownload.totalBytes <= 0L) {
                dao.updateStatus(taskId, DownloadStatus.PROBING.name)
                val probe = prober.probe(
                    url = activeDownload.finalUrl.ifBlank { activeDownload.url },
                    userAgent = activeDownload.userAgent,
                    referer = activeDownload.referer,
                    cookies = activeDownload.cookies
                )
                partFile.parentFile?.mkdirs()
                dao.updateProbeMetadata(
                    id = taskId,
                    finalUrl = probe.finalUrl,
                    totalBytes = probe.contentLength,
                    supportsRanges = probe.supportsRanges,
                    mimeType = probe.mimeType,
                    tempFilePath = partFile.absolutePath
                )
                activeDownload = dao.getById(taskId) ?: return
            }

            dao.updateStatus(taskId, DownloadStatus.DOWNLOADING.name, errorMessage = null)

            if (activeDownload.supportsRanges && activeDownload.totalBytes > 0L) {
                downloadMultiPart(activeDownload, partFile)
            } else {
                downloadSingleStream(activeDownload, partFile)
            }

            // Move completed file into public Downloads/TurboDM/<Category>/
            val saved = storageSaver.saveCompletedFile(
                sourceFile = partFile,
                desiredFileName = activeDownload.fileName,
                mimeType = activeDownload.mimeType,
                category = activeDownload.category
            )
            val finalSize = partFile.length().coerceAtLeast(activeDownload.totalBytes)
            runCatching { partFile.delete() }

            dao.markCompleted(
                id = taskId,
                status = DownloadStatus.COMPLETED.name,
                downloadedBytes = finalSize,
                totalBytes = finalSize,
                savedUri = saved.uriString,
                savedDisplayPath = saved.displayPath
            )
            onFinished(DownloadStatus.COMPLETED)
        } catch (cancel: CancellationException) {
            val latest = dao.getById(taskId)
            if (latest != null && latest.status != DownloadStatus.CANCELLED && latest.status != DownloadStatus.COMPLETED) {
                dao.updateStatus(taskId, DownloadStatus.PAUSED.name, speed = 0L, activeThreads = 0)
            }
            throw cancel
        } catch (error: Exception) {
            dao.updateStatus(
                id = taskId,
                status = DownloadStatus.FAILED.name,
                speed = 0L,
                activeThreads = 0,
                errorMessage = error.message ?: "Download failed"
            )
            onFinished(DownloadStatus.FAILED)
        }
    }

    private suspend fun downloadMultiPart(
        task: DownloadEntity,
        partFile: File
    ) = coroutineScope {
        val totalBytes = task.totalBytes
        withContext(Dispatchers.IO) {
            partFile.parentFile?.mkdirs()
            if (!partFile.exists() || partFile.length() != totalBytes) {
                RandomAccessFile(partFile, "rw").use { raf ->
                    raf.setLength(totalBytes)
                }
            }
        }

        val chunks = dao.getChunks(task.id).ifEmpty {
            val created = createChunkPlan(
                downloadId = task.id,
                totalBytes = totalBytes,
                requestedThreads = task.connectionCount.coerceIn(1, 32)
            )
            dao.insertChunks(created)
            dao.getChunks(task.id)
        }

        val alreadyDownloaded = chunks.sumOf { it.downloadedBytes }
        val totalDownloaded = AtomicLong(alreadyDownloaded)
        val activeThreads = AtomicInteger(0)

        // Background ticker updating aggregate speed and progress in Room
        val tickerJob = launch(Dispatchers.IO) {
            var lastBytes = totalDownloaded.get()
            var lastTime = System.currentTimeMillis()
            while (isActive) {
                delay(500L)
                val now = System.currentTimeMillis()
                val current = totalDownloaded.get()
                val elapsedMs = (now - lastTime).coerceAtLeast(1L)
                val speed = ((current - lastBytes).coerceAtLeast(0L) * 1000L) / elapsedMs
                lastBytes = current
                lastTime = now
                dao.updateProgress(
                    id = task.id,
                    downloadedBytes = current.coerceAtMost(totalBytes),
                    speed = speed,
                    activeThreads = activeThreads.get()
                )
            }
        }

        try {
            val jobs = chunks.filter { !it.completed }.map { chunk ->
                async(Dispatchers.IO) {
                    activeThreads.incrementAndGet()
                    try {
                        downloadChunkWithRetry(task, partFile, chunk, totalDownloaded)
                    } finally {
                        activeThreads.decrementAndGet()
                    }
                }
            }
            jobs.awaitAll()
        } finally {
            tickerJob.cancel()
        }
    }

    private suspend fun downloadChunkWithRetry(
        task: DownloadEntity,
        partFile: File,
        initialChunk: ChunkEntity,
        totalDownloaded: AtomicLong
    ) = withContext(Dispatchers.IO) {
        var cursor = initialChunk.currentOffset.coerceIn(initialChunk.startByte, initialChunk.endByte + 1L)
        if (cursor > initialChunk.endByte) {
            dao.updateChunkOffset(initialChunk.id, cursor, completed = true)
            return@withContext
        }

        var attempt = 0
        while (cursor <= initialChunk.endByte) {
            if (!isActive) {
                dao.updateChunkOffset(initialChunk.id, cursor, completed = false)
                throw CancellationException("Chunk paused")
            }

            try {
                val request = buildDownloadRequest(task)
                    .header("Range", "bytes=$cursor-${initialChunk.endByte}")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (response.code == 429 || response.code >= 500) {
                        throw IOException("Server returned HTTP ${response.code}")
                    }
                    if (response.code != 206 && !(response.code == 200 && initialChunk.startByte == 0L && cursor == 0L)) {
                        throw IOException("Expected HTTP 206 for range request, received ${response.code}")
                    }
                    val body = response.body ?: throw IOException("Empty response body for chunk ${initialChunk.chunkIndex}")
                    val input = body.byteStream()
                    val buffer = ByteArray(bufferSize)
                    var lastPersistTime = System.currentTimeMillis()

                    RandomAccessFile(partFile, "rw").use { raf ->
                        raf.seek(cursor)
                        while (isActive && cursor <= initialChunk.endByte) {
                            val remaining = (initialChunk.endByte - cursor + 1L).coerceAtMost(buffer.size.toLong()).toInt()
                            val read = input.read(buffer, 0, remaining)
                            if (read == -1) break
                            if (read > 0) {
                                speedLimiter.acquire(read)
                                raf.write(buffer, 0, read)
                                cursor += read.toLong()
                                totalDownloaded.addAndGet(read.toLong())

                                val now = System.currentTimeMillis()
                                if (now - lastPersistTime >= persistIntervalMs) {
                                    dao.updateChunkOffset(initialChunk.id, cursor, completed = false)
                                    lastPersistTime = now
                                }
                            }
                        }
                    }
                }

                if (cursor > initialChunk.endByte) {
                    dao.updateChunkOffset(initialChunk.id, cursor, completed = true)
                    return@withContext
                } else if (!isActive) {
                    dao.updateChunkOffset(initialChunk.id, cursor, completed = false)
                    throw CancellationException("Chunk paused")
                } else {
                    throw IOException("Connection closed early at byte $cursor of ${initialChunk.endByte}")
                }
            } catch (cancel: CancellationException) {
                dao.updateChunkOffset(initialChunk.id, cursor, completed = cursor > initialChunk.endByte)
                throw cancel
            } catch (e: IOException) {
                dao.updateChunkOffset(initialChunk.id, cursor, completed = false)
                attempt++
                if (attempt >= maxRetryAttempts) {
                    throw IOException("Chunk ${initialChunk.chunkIndex + 1} failed after $maxRetryAttempts retries: ${e.message}", e)
                }
                val backoffMs = (1000L shl (attempt - 1)).coerceAtMost(16_000L)
                delay(backoffMs)
            }
        }
    }

    private suspend fun downloadSingleStream(
        task: DownloadEntity,
        partFile: File
    ) = coroutineScope {
        val totalDownloaded = AtomicLong(0L)
        val tickerJob = launch(Dispatchers.IO) {
            var lastBytes = 0L
            var lastTime = System.currentTimeMillis()
            while (isActive) {
                delay(500L)
                val now = System.currentTimeMillis()
                val current = totalDownloaded.get()
                val elapsedMs = (now - lastTime).coerceAtLeast(1L)
                val speed = ((current - lastBytes).coerceAtLeast(0L) * 1000L) / elapsedMs
                lastBytes = current
                lastTime = now
                dao.updateProgress(
                    id = task.id,
                    downloadedBytes = current,
                    speed = speed,
                    activeThreads = 1
                )
            }
        }

        try {
            withContext(Dispatchers.IO) {
                partFile.parentFile?.mkdirs()
                var attempt = 0
                while (true) {
                    try {
                        val existingLength = if (partFile.exists()) partFile.length().coerceAtLeast(0L) else 0L
                        val requestBuilder = buildDownloadRequest(task)
                        if (existingLength > 0L) {
                            requestBuilder.header("Range", "bytes=$existingLength-")
                        }
                        client.newCall(requestBuilder.build()).execute().use { response ->
                            if (!response.isSuccessful && response.code != 416) {
                                throw IOException("Server returned HTTP ${response.code}")
                            }
                            if (response.code == 416 && existingLength > 0L) {
                                // Already downloaded completely
                                totalDownloaded.set(existingLength)
                                return@withContext
                            }
                            val body = response.body ?: throw IOException("Empty response body")
                            val input = body.byteStream()
                            val buffer = ByteArray(bufferSize)
                            val appendMode = response.code == 206 && existingLength > 0L
                            var written = if (appendMode) existingLength else 0L
                            totalDownloaded.set(written)

                            FileOutputStream(partFile, appendMode).use { output ->
                                while (isActive) {
                                    val read = input.read(buffer)
                                    if (read == -1) break
                                    if (read > 0) {
                                        speedLimiter.acquire(read)
                                        output.write(buffer, 0, read)
                                        written += read.toLong()
                                        totalDownloaded.set(written)
                                    }
                                }
                            }
                            if (!isActive) {
                                throw CancellationException("Download paused")
                            }
                        }
                        return@withContext
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (e: IOException) {
                        attempt++
                        if (attempt >= maxRetryAttempts) {
                            throw e
                        }
                        delay((1000L shl (attempt - 1)).coerceAtMost(16_000L))
                    }
                }
            }
        } finally {
            tickerJob.cancel()
        }
    }

    private fun createChunkPlan(
        downloadId: Long,
        totalBytes: Long,
        requestedThreads: Int
    ): List<ChunkEntity> {
        val maxChunksBySize = (totalBytes / minChunkSizeBytes).toInt().coerceAtLeast(1)
        val chunkCount = requestedThreads.coerceIn(1, 32).coerceAtMost(maxChunksBySize)
        val baseSize = totalBytes / chunkCount
        val remainder = totalBytes % chunkCount

        val chunks = ArrayList<ChunkEntity>(chunkCount)
        var start = 0L
        for (index in 0 until chunkCount) {
            val size = baseSize + if (index < remainder) 1L else 0L
            val end = start + size - 1L
            chunks.add(
                ChunkEntity(
                    downloadId = downloadId,
                    chunkIndex = index,
                    startByte = start,
                    endByte = end,
                    currentOffset = start,
                    completed = false
                )
            )
            start = end + 1L
        }
        return chunks
    }

    private fun buildDownloadRequest(task: DownloadEntity): Request.Builder {
        val builder = Request.Builder()
            .url(task.finalUrl.ifBlank { task.url })
            .header("Accept-Encoding", "identity")
            .header("User-Agent", task.userAgent.ifBlank { "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36" })
        if (!task.referer.isNullOrBlank()) {
            builder.header("Referer", task.referer)
        }
        if (!task.cookies.isNullOrBlank()) {
            builder.header("Cookie", task.cookies)
        }
        return builder
    }
}
