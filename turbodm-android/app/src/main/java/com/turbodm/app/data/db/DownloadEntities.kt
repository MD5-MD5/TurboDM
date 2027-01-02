package com.turbodm.app.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.turbodm.app.data.model.DownloadCategory
import com.turbodm.app.data.model.DownloadStatus

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val url: String,
    val finalUrl: String,
    val fileName: String,
    val mimeType: String?,
    val categoryName: String,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val statusName: String,
    val connectionCount: Int,
    val activeThreads: Int,
    val supportsRanges: Boolean,
    val speedBytesPerSec: Long,
    val userAgent: String,
    val referer: String?,
    val cookies: String?,
    val tempFilePath: String,
    val savedUri: String?,
    val savedDisplayPath: String?,
    val errorMessage: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val completedAt: Long?
) {
    val status: DownloadStatus
        get() = DownloadStatus.fromName(statusName)

    val category: DownloadCategory
        get() = DownloadCategory.fromName(categoryName)

    val progressFraction: Float
        get() = if (totalBytes > 0L) {
            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else if (status == DownloadStatus.COMPLETED) {
            1f
        } else {
            0f
        }

    val etaSeconds: Long?
        get() = if (totalBytes > downloadedBytes && speedBytesPerSec > 0L) {
            (totalBytes - downloadedBytes) / speedBytesPerSec
        } else {
            null
        }
}

@Entity(
    tableName = "download_chunks",
    foreignKeys = [
        ForeignKey(
            entity = DownloadEntity::class,
            parentColumns = ["id"],
            childColumns = ["downloadId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["downloadId"])]
)
data class ChunkEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val downloadId: Long,
    val chunkIndex: Int,
    val startByte: Long,
    val endByte: Long,
    val currentOffset: Long,
    val completed: Boolean
) {
    val lengthBytes: Long
        get() = if (endByte >= startByte) endByte - startByte + 1L else 0L

    val downloadedBytes: Long
        get() = if (completed) {
            lengthBytes
        } else {
            (currentOffset - startByte).coerceAtLeast(0L)
        }

    val progressFraction: Float
        get() = if (lengthBytes > 0L) {
            (downloadedBytes.toFloat() / lengthBytes.toFloat()).coerceIn(0f, 1f)
        } else if (completed) {
            1f
        } else {
            0f
        }
}

data class DownloadWithChunks(
    @Embedded val task: DownloadEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "downloadId"
    )
    val chunks: List<ChunkEntity>
)

@Entity(
    tableName = "bookmark_folders",
    indices = [Index(value = ["parentFolderId"])]
)
data class BookmarkFolderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val parentFolderId: Long? = null,
    val createdAt: Long
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val url: String,
    val createdAt: Long,
    val folderId: Long? = null
)

@Entity(
    tableName = "browsing_history",
    indices = [Index(value = ["visitedAt"]), Index(value = ["url"], unique = true)]
)
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val url: String,
    val host: String,
    val visitedAt: Long
)

@Entity(tableName = "saved_tabs")
data class SavedTabEntity(
    @PrimaryKey
    val id: Long,
    val title: String,
    val url: String,
    val isDesktopMode: Boolean,
    val isActive: Boolean,
    val position: Int,
    val updatedAt: Long
)
