package com.turbodm.app.browser

import android.net.Uri
import android.webkit.CookieManager
import com.turbodm.app.data.model.CapturedDownload
import com.turbodm.app.engine.FilenameUtils

object DownloadInterceptor {

    private val downloadableExtensions = setOf(
        "apk", "xapk", "apks",
        "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "tgz", "iso", "img",
        "mp4", "mkv", "webm", "avi", "mov", "flv", "3gp", "m4v",
        "mp3", "wav", "flac", "aac", "ogg", "m4a", "opus",
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "epub", "csv",
        "exe", "msi", "dmg", "deb", "rpm", "appimage", "bin"
    )

    private val downloadableMimePrefixes = listOf(
        "application/octet-stream",
        "application/vnd.android.package-archive",
        "application/zip",
        "application/x-zip-compressed",
        "application/x-rar-compressed",
        "application/x-7z-compressed",
        "application/x-tar",
        "application/gzip",
        "application/x-bzip2",
        "application/pdf",
        "application/x-msdownload",
        "application/x-apple-diskimage",
        "application/x-iso9660-image",
        "application/epub+zip",
        "audio/",
        "video/"
    )

    fun looksLikeDownloadUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme != "http" && scheme != "https") return false
        val path = uri.lastPathSegment?.lowercase().orEmpty()
        val ext = path.substringAfterLast('.', "")
        if (ext in downloadableExtensions) return true
        val lower = url.lowercase()
        return lower.contains("download=1") ||
            lower.contains("response-content-disposition=attachment") ||
            lower.contains("dl=1")
    }

    fun isDownloadableMime(mimeType: String?): Boolean {
        if (mimeType.isNullOrBlank()) return false
        val normalized = mimeType.substringBefore(';').trim().lowercase()
        if (normalized.startsWith("text/html") || normalized == "application/xhtml+xml") return false
        if (normalized.startsWith("image/")) return false
        return downloadableMimePrefixes.any { prefix -> normalized.startsWith(prefix) }
    }

    fun buildCapturedDownload(
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimeType: String?,
        contentLength: Long,
        referer: String?
    ): CapturedDownload {
        val cookieManager = runCatching { CookieManager.getInstance() }.getOrNull()
        val cookies = cookieManager?.getCookie(url)
        val suggested = FilenameUtils.deriveFileName(
            url = url,
            contentDisposition = contentDisposition,
            mimeType = mimeType
        )
        return CapturedDownload(
            url = url,
            suggestedFileName = suggested,
            mimeType = mimeType,
            contentLength = contentLength.coerceAtLeast(-1L),
            userAgent = userAgent,
            referer = referer,
            cookies = cookies,
            supportsRanges = true,
            isProbing = true
        )
    }
}
