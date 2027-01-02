package com.turbodm.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {

    @Transaction
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAllWithChunks(): Flow<List<DownloadWithChunks>>

    @Transaction
    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    suspend fun getWithChunks(id: Long): DownloadWithChunks?

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE statusName IN (:statuses) ORDER BY createdAt ASC")
    suspend fun getByStatuses(statuses: List<String>): List<DownloadEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDownload(entity: DownloadEntity): Long

    @Update
    suspend fun updateDownload(entity: DownloadEntity)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteDownloadById(id: Long)

    @Query(
        """
        UPDATE downloads 
        SET statusName = :status, 
            speedBytesPerSec = :speed, 
            activeThreads = :activeThreads,
            errorMessage = :errorMessage,
            updatedAt = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun updateStatus(
        id: Long,
        status: String,
        speed: Long = 0L,
        activeThreads: Int = 0,
        errorMessage: String? = null,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query(
        """
        UPDATE downloads
        SET downloadedBytes = :downloadedBytes,
            speedBytesPerSec = :speed,
            activeThreads = :activeThreads,
            updatedAt = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun updateProgress(
        id: Long,
        downloadedBytes: Long,
        speed: Long,
        activeThreads: Int,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query(
        """
        UPDATE downloads
        SET finalUrl = :finalUrl,
            totalBytes = :totalBytes,
            supportsRanges = :supportsRanges,
            mimeType = COALESCE(:mimeType, mimeType),
            tempFilePath = :tempFilePath,
            updatedAt = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun updateProbeMetadata(
        id: Long,
        finalUrl: String,
        totalBytes: Long,
        supportsRanges: Boolean,
        mimeType: String?,
        tempFilePath: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query(
        """
        UPDATE downloads
        SET statusName = :status,
            downloadedBytes = :downloadedBytes,
            totalBytes = :totalBytes,
            speedBytesPerSec = 0,
            activeThreads = 0,
            savedUri = :savedUri,
            savedDisplayPath = :savedDisplayPath,
            errorMessage = NULL,
            completedAt = :completedAt,
            updatedAt = :completedAt
        WHERE id = :id
        """
    )
    suspend fun markCompleted(
        id: Long,
        status: String,
        downloadedBytes: Long,
        totalBytes: Long,
        savedUri: String,
        savedDisplayPath: String,
        completedAt: Long = System.currentTimeMillis()
    )

    @Query("SELECT * FROM download_chunks WHERE downloadId = :downloadId ORDER BY chunkIndex ASC")
    suspend fun getChunks(downloadId: Long): List<ChunkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChunks(chunks: List<ChunkEntity>)

    @Query("DELETE FROM download_chunks WHERE downloadId = :downloadId")
    suspend fun deleteChunksForDownload(downloadId: Long)

    @Query(
        """
        UPDATE download_chunks
        SET currentOffset = :currentOffset,
            completed = :completed
        WHERE id = :chunkId
        """
    )
    suspend fun updateChunkOffset(chunkId: Long, currentOffset: Long, completed: Boolean)

    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun observeBookmarks(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks")
    suspend fun getAllBookmarks(): List<BookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity): Long

    @Query("UPDATE bookmarks SET title = :title, folderId = :folderId WHERE id = :id")
    suspend fun updateBookmark(id: Long, title: String, folderId: Long?)

    @Query("UPDATE bookmarks SET folderId = :folderId WHERE id = :id")
    suspend fun moveBookmarkToFolder(id: Long, folderId: Long?)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmark(id: Long)

    @Query("DELETE FROM bookmarks WHERE url = :url")
    suspend fun deleteBookmarkByUrl(url: String)

    @Query("DELETE FROM bookmarks WHERE folderId = :folderId")
    suspend fun deleteBookmarksInFolder(folderId: Long)

    @Query("SELECT COUNT(*) FROM bookmarks WHERE url = :url")
    suspend fun countBookmarkByUrl(url: String): Int

    @Query("SELECT * FROM bookmark_folders ORDER BY name COLLATE NOCASE ASC")
    fun observeBookmarkFolders(): Flow<List<BookmarkFolderEntity>>

    @Query("SELECT * FROM bookmark_folders")
    suspend fun getAllBookmarkFolders(): List<BookmarkFolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmarkFolder(folder: BookmarkFolderEntity): Long

    @Query("UPDATE bookmark_folders SET name = :name WHERE id = :id")
    suspend fun renameBookmarkFolder(id: Long, name: String)

    @Query("DELETE FROM bookmark_folders WHERE id = :id")
    suspend fun deleteBookmarkFolderById(id: Long)

    @Query("SELECT * FROM browsing_history ORDER BY visitedAt DESC LIMIT 120")
    fun observeHistory(): Flow<List<HistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(entry: HistoryEntity)

    @Query("DELETE FROM browsing_history WHERE host = :host")
    suspend fun deleteHistoryForHost(host: String)

    @Query("DELETE FROM browsing_history")
    suspend fun clearHistory()

    @Query("SELECT * FROM saved_tabs ORDER BY position ASC")
    suspend fun getSavedTabs(): List<SavedTabEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedTabs(tabs: List<SavedTabEntity>)

    @Query("DELETE FROM saved_tabs")
    suspend fun clearSavedTabs()

    @Transaction
    suspend fun replaceSavedTabs(tabs: List<SavedTabEntity>) {
        clearSavedTabs()
        if (tabs.isNotEmpty()) {
            upsertSavedTabs(tabs)
        }
    }

    @Query("UPDATE downloads SET statusName = 'PAUSED', speedBytesPerSec = 0, activeThreads = 0 WHERE statusName IN ('DOWNLOADING', 'PROBING')")
    suspend fun pauseInterruptedDownloads()
}
