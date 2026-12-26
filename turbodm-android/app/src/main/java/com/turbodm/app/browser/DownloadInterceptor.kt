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

    private val htmlViewerPathSegments = listOf(
        "/blob/",
        "/tree/",
        "/view/",
        "/preview/",
        "/watch/",
        "/player/",
        "/embed/"
    )

    fun isHttpUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase().orEmpty()
        return scheme == "http" || scheme == "https"
    }

    fun looksLikeDownloadUrl(url: String?): Boolean {
        if (!isHttpUrl(url)) return false
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val lower = url.orEmpty().lowercase()

        if (
            lower.contains("download=1") ||
            lower.contains("response-content-disposition=attachment") ||
            lower.contains("dl=1")
        ) {
            return true
        }

        val pathLower = uri.path?.lowercase().orEmpty()
        if (htmlViewerPathSegments.any { segment -> pathLower.contains(segment) }) {
            return false
        }
        if (lower.contains("view=true") || lower.contains("raw=false")) {
            return false
        }

        val lastSegment = uri.lastPathSegment?.lowercase().orEmpty()
        val ext = lastSegment.substringAfterLast('.', "")
        return ext in downloadableExtensions
    }

    fun hasExplicitDownloadExtension(url: String?): Boolean {
        if (!isHttpUrl(url)) return false
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val lastSegment = uri.lastPathSegment?.lowercase().orEmpty()
        val ext = lastSegment.substringAfterLast('.', "")
        return ext in downloadableExtensions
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
