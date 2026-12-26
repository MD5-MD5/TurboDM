package com.turbodm.app.browser

import android.net.Uri
import com.turbodm.app.data.model.DownloadCategory
import com.turbodm.app.engine.FilenameUtils

data class SniffedResource(
    val url: String,
    val fileName: String,
    val category: DownloadCategory,
    val referer: String?,
    val isStreamPlaylist: Boolean = false,
    val detectedAtMs: Long = System.currentTimeMillis()
)

object MediaSniffer {

    private val sniffableExtensions = setOf(
        "mp4", "mkv", "webm", "avi", "mov", "flv", "3gp", "m4v", "m3u8",
        "mp3", "m4a", "flac", "aac", "ogg", "opus", "wav",
        "apk", "xapk", "apks",
        "zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "iso",
        "pdf", "epub", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
        "exe", "msi", "dmg", "deb"
    )

    private val ignoredExtensions = setOf(
        "js", "mjs", "css", "html", "htm", "php", "asp", "aspx", "jsp",
        "png", "jpg", "jpeg", "gif", "webp", "svg", "ico", "woff", "woff2", "ttf", "json", "xml", "map"
    )

    fun sniffFromUrl(url: String?, referer: String?): SniffedResource? {
        if (url.isNullOrBlank() || !DownloadInterceptor.isHttpUrl(url)) return null
        if (PopupBlocker.isAdOrTrackerUrl(url, isMainFrame = false)) return null

        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
        val path = uri.path?.lowercase().orEmpty()
        val lastSeg = uri.lastPathSegment?.lowercase().orEmpty()
        val ext = lastSeg.substringAfterLast('.', "")

        if (ext in ignoredExtensions) return null
        if (
            path.contains("/blob/") ||
            path.contains("/tree/") ||
            path.contains("/watch/") ||
            path.contains("/embed/")
        ) {
            return null
        }

        val lowerUrl = url.lowercase()
        val matchedExt = when {
            ext in sniffableExtensions -> ext
            lowerUrl.contains(".m3u8?") -> "m3u8"
            lowerUrl.contains(".mp4?") -> "mp4"
            lowerUrl.contains(".mp3?") -> "mp3"
            lowerUrl.contains(".mkv?") -> "mkv"
            lowerUrl.contains(".webm?") -> "webm"
            lowerUrl.contains(".apk?") -> "apk"
            lowerUrl.contains(".zip?") -> "zip"
            lowerUrl.contains("mime=video%2fmp4") || lowerUrl.contains("mime=video/mp4") -> "mp4"
            lowerUrl.contains("mime=audio%2f") || lowerUrl.contains("mime=audio/") -> "m4a"
            else -> null
        } ?: return null

        val fileName = FilenameUtils.deriveFileName(
            url = url,
            contentDisposition = null,
            mimeType = null
        ).let { derived ->
            if (derived.contains('.')) derived else "$derived.$matchedExt"
        }

        return SniffedResource(
            url = url,
            fileName = fileName,
            category = DownloadCategory.detect(fileName, null),
            referer = referer,
            isStreamPlaylist = matchedExt == "m3u8"
        )
    }
}
