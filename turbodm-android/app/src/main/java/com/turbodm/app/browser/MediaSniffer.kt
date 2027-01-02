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
    val detectedAtMs: Long = System.currentTimeMillis(),
    val sizeBytes: Long = -1L,
    val width: Int = 0,
    val height: Int = 0,
    val durationSec: Int = 0,
    val mimeType: String? = null,
    val cookies: String? = null,
    val userAgent: String? = null,
    val title: String? = null,
    val isDirectVideo: Boolean = false
) {
    val formatLabel: String
        get() = MediaSniffer.detectFormatLabel(url = url, fileName = fileName, mimeType = mimeType)

    val resolutionLabel: String?
        get() = MediaSniffer.detectResolutionLabel(
            width = width,
            height = height,
            fileName = fileName,
            url = url
        )

    val resolutionHeightRank: Int
        get() = MediaSniffer.resolutionRank(height = height, resolutionLabel = resolutionLabel)

    val displayName: String
        get() = title?.takeIf { it.isNotBlank() } ?: fileName
}

object MediaSniffer {

    private val sniffableExtensions = setOf(
        "mp4", "mkv", "webm", "avi", "mov", "flv", "3gp", "m4v", "m3u8", "mpd",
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

    private val explicitVideoExtensions = setOf(
        "mp4", "mkv", "webm", "avi", "mov", "flv", "3gp", "m4v"
    )

    private val resolutionHintRegex = Regex(
        pattern = "(?:^|[^0-9])(2160|1440|1080|720|540|480|360|240)p(?:$|[^a-z0-9])",
        option = RegexOption.IGNORE_CASE
    )
    private val dimensionHintRegex = Regex(
        pattern = "(?:^|[^0-9])(3840x2160|2560x1440|1920x1080|1280x720|854x480|640x360|426x240)(?:$|[^0-9])",
        option = RegexOption.IGNORE_CASE
    )
    private val kHintRegex = Regex(
        pattern = "(?:^|[^a-z0-9])(4k|2k)(?:$|[^a-z0-9])",
        option = RegexOption.IGNORE_CASE
    )

    fun normalizeKey(url: String): String = url.substringBefore('#').trim()

    fun detectFormatLabel(url: String, fileName: String, mimeType: String?): String {
        val m = mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        when (m) {
            "video/mp4", "video/x-m4v" -> return "MP4"
            "video/webm" -> return "WEBM"
            "video/x-matroska" -> return "MKV"
            "video/quicktime" -> return "MOV"
            "video/x-msvideo" -> return "AVI"
            "video/x-flv" -> return "FLV"
            "video/3gpp" -> return "3GP"
            "application/vnd.apple.mpegurl", "application/x-mpegurl", "audio/mpegurl" -> return "M3U8"
            "application/dash+xml" -> return "MPD"
            "audio/mpeg" -> return "MP3"
            "audio/mp4" -> return "M4A"
            "audio/webm" -> return "WEBM"
        }
        val fileExt = fileName.substringAfterLast('.', "").lowercase()
        if (fileExt.isNotBlank() && fileExt in sniffableExtensions) return fileExt.uppercase()
        val uri = runCatching { Uri.parse(url) }.getOrNull()
        val urlExt = uri?.lastPathSegment?.substringAfterLast('.', "")?.lowercase().orEmpty()
        if (urlExt.isNotBlank() && urlExt in sniffableExtensions) return urlExt.uppercase()
        val lower = url.lowercase()
        return when {
            lower.contains(".m3u8") -> "M3U8"
            lower.contains(".mpd") -> "MPD"
            lower.contains(".webm") -> "WEBM"
            lower.contains(".mkv") -> "MKV"
            lower.contains(".mov") -> "MOV"
            m.startsWith("video/") -> m.removePrefix("video/").uppercase().take(6).ifBlank { "VIDEO" }
            else -> "VIDEO"
        }
    }

    fun detectResolutionLabel(
        width: Int,
        height: Int,
        fileName: String,
        url: String
    ): String? {
        if (height > 0) {
            return when {
                height >= 2000 -> "2160p"
                height >= 1350 -> "1440p"
                height >= 1000 -> "1080p"
                height >= 680 -> "720p"
                height >= 500 -> "540p"
                height >= 440 -> "480p"
                height >= 320 -> "360p"
                height >= 200 -> "240p"
                else -> "${height}p"
            }
        }
        if (width >= 3600) return "2160p"
        if (width >= 2400) return "1440p"
        if (width >= 1800) return "1080p"
        if (width >= 1200) return "720p"

        val combined = "$fileName $url"
        resolutionHintRegex.find(combined)?.groupValues?.getOrNull(1)?.let { return "${it}p" }
        dimensionHintRegex.find(combined)?.groupValues?.getOrNull(1)?.let { dim ->
            return when (dim.lowercase()) {
                "3840x2160" -> "2160p"
                "2560x1440" -> "1440p"
                "1920x1080" -> "1080p"
                "1280x720" -> "720p"
                "854x480" -> "480p"
                "640x360" -> "360p"
                "426x240" -> "240p"
                else -> null
            }
        }
        kHintRegex.find(fileName)?.groupValues?.getOrNull(1)?.lowercase()?.let { tag ->
            return if (tag == "4k") "2160p" else "1440p"
        }
        return null
    }

    fun resolutionRank(height: Int, resolutionLabel: String?): Int {
        if (height > 0) return height
        val num = resolutionLabel?.removeSuffix("p")?.toIntOrNull()
        return num ?: 0
    }

    fun formatDuration(durationSec: Int): String? {
        if (durationSec <= 0) return null
        val h = durationSec / 3600
        val m = (durationSec % 3600) / 60
        val s = durationSec % 60
        return if (h > 0) {
            "%d:%02d:%02d".format(h, m, s)
        } else {
            "%d:%02d".format(m, s)
        }
    }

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
            lowerUrl.contains(".mpd?") -> "mpd"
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

        val isPlaylist = matchedExt == "m3u8" || matchedExt == "mpd"
        return SniffedResource(
            url = url,
            fileName = fileName,
            category = DownloadCategory.detect(fileName, null),
            referer = referer,
            isStreamPlaylist = isPlaylist,
            isDirectVideo = !isPlaylist && matchedExt in explicitVideoExtensions
        )
    }
}
