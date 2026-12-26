package com.turbodm.app.engine

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.turbodm.app.data.model.DownloadCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale

data class SavedFileResult(
    val uriString: String,
    val displayPath: String
)

class StorageSaver(private val context: Context) {

    fun getPartialDir(): File {
        return File(context.filesDir, "partial_downloads").apply {
            if (!exists()) mkdirs()
        }
    }

    fun getPartialFile(downloadId: Long): File {
        return File(getPartialDir(), "task_$downloadId.part")
    }

    suspend fun saveCompletedFile(
        sourceFile: File,
        desiredFileName: String,
        mimeType: String?,
        category: DownloadCategory
    ): SavedFileResult = withContext(Dispatchers.IO) {
        val safeName = FilenameUtils.sanitize(desiredFileName)
        val effectiveMime = resolveMimeType(safeName, mimeType)
        val relativeFolder = "${Environment.DIRECTORY_DOWNLOADS}/TurboDM/${category.folderName}"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveWithMediaStore(sourceFile, safeName, effectiveMime, relativeFolder, category)
        } else {
            saveLegacyPublicOrApp(sourceFile, safeName, effectiveMime, category)
        }
    }

    private fun resolveMimeType(fileName: String, serverMime: String?): String {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        val explicitMime = when (ext) {
            "apk", "xapk", "apks" -> "application/vnd.android.package-archive"
            "zip" -> "application/zip"
            "rar" -> "application/x-rar-compressed"
            "7z" -> "application/x-7z-compressed"
            "tar" -> "application/x-tar"
            "gz", "tgz" -> "application/gzip"
            "iso" -> "application/x-iso9660-image"
            "pdf" -> "application/pdf"
            "epub" -> "application/epub+zip"
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "flac" -> "audio/flac"
            "ogg", "opus" -> "audio/ogg"
            else -> null
        }
        if (explicitMime != null) return explicitMime

        val cleanedServer = serverMime?.substringBefore(';')?.trim()?.lowercase(Locale.US)
        if (
            !cleanedServer.isNullOrBlank() &&
            cleanedServer != "application/octet-stream" &&
            cleanedServer != "binary/octet-stream" &&
            cleanedServer != "text/plain"
        ) {
            return cleanedServer
        }

        if (ext.isNotBlank()) {
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)?.let { return it }
        }
        return cleanedServer?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
    }

    private fun saveWithMediaStore(
        sourceFile: File,
        safeName: String,
        mimeType: String,
        relativeFolder: String,
        category: DownloadCategory
    ): SavedFileResult {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativeFolder)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Unable to create MediaStore download entry for $safeName")

        try {
            resolver.openOutputStream(itemUri)?.use { output ->
                FileInputStream(sourceFile).use { input ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            } ?: throw IOException("Unable to open output stream for $itemUri")

            val publishValues = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            resolver.update(itemUri, publishValues, null, null)

            // Resolve display name in case MediaStore auto-suffixed duplicate filenames
            val actualName = resolver.query(
                itemUri,
                arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else safeName
            } ?: safeName

            return SavedFileResult(
                uriString = itemUri.toString(),
                displayPath = "Downloads/TurboDM/${category.folderName}/$actualName"
            )
        } catch (e: Exception) {
            runCatching { resolver.delete(itemUri, null, null) }
            throw e
        }
    }

    @Suppress("DEPRECATION")
    private fun saveLegacyPublicOrApp(
        sourceFile: File,
        safeName: String,
        mimeType: String,
        category: DownloadCategory
    ): SavedFileResult {
        val publicRoot = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val targetDir = File(publicRoot, "TurboDM/${category.folderName}")
        val writableDir = if (targetDir.exists() || targetDir.mkdirs()) {
            targetDir
        } else {
            val appRoot = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            File(appRoot, "TurboDM/${category.folderName}").apply { mkdirs() }
        }

        val destFile = resolveUniqueFile(writableDir, safeName)
        FileInputStream(sourceFile).use { input ->
            FileOutputStream(destFile).use { output ->
                input.copyTo(output, bufferSize = 64 * 1024)
            }
        }

        MediaScannerConnection.scanFile(
            context,
            arrayOf(destFile.absolutePath),
            arrayOf(mimeType),
            null
        )

        val contentUri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            destFile
        )

        return SavedFileResult(
            uriString = contentUri.toString(),
            displayPath = "Downloads/TurboDM/${category.folderName}/${destFile.name}"
        )
    }

    private fun resolveUniqueFile(dir: File, fileName: String): File {
        var candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val dot = fileName.lastIndexOf('.')
        val base = if (dot > 0) fileName.substring(0, dot) else fileName
        val ext = if (dot > 0) fileName.substring(dot) else ""
        var counter = 1
        while (candidate.exists()) {
            candidate = File(dir, "$base ($counter)$ext")
            counter++
        }
        return candidate
    }
}
