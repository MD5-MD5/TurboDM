package com.turbodm.app.engine

import android.net.Uri
import android.webkit.MimeTypeMap
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale

object FilenameUtils {

    private val invalidCharsRegex = Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]+")
    private val rfc5987Regex = Regex("filename\\*\\s*=\\s*(?:UTF-8|utf-8)''([^;]+)")
    private val basicFilenameRegex = Regex("filename\\s*=\\s*\"?([^\";]+)\"?")

    fun deriveFileName(
        url: String,
        contentDisposition: String?,
        mimeType: String?
    ): String {
        val fromDisposition = parseContentDisposition(contentDisposition)
        if (!fromDisposition.isNullOrBlank()) {
            return ensureExtension(sanitize(fromDisposition), mimeType)
        }

        val fromUrl = runCatching {
            val uri = Uri.parse(url)
            val segment = uri.lastPathSegment
            if (!segment.isNullOrBlank()) {
                URLDecoder.decode(segment, StandardCharsets.UTF_8.name())
            } else {
                null
            }
        }.getOrNull()

        if (!fromUrl.isNullOrBlank() && fromUrl != "/" && !fromUrl.equals("download", ignoreCase = true)) {
            return ensureExtension(sanitize(fromUrl), mimeType)
        }

        val fallbackBase = "download_${System.currentTimeMillis() / 1000}"
        return ensureExtension(fallbackBase, mimeType)
    }

    fun parseContentDisposition(header: String?): String? {
        if (header.isNullOrBlank()) return null

        rfc5987Regex.find(header)?.groupValues?.getOrNull(1)?.let { encoded ->
            val decoded = runCatching {
                URLDecoder.decode(encoded.trim(), StandardCharsets.UTF_8.name())
            }.getOrNull()
            if (!decoded.isNullOrBlank()) return decoded
        }

        basicFilenameRegex.find(header)?.groupValues?.getOrNull(1)?.let { raw ->
            val trimmed = raw.trim().trim('"')
            if (trimmed.isNotBlank()) return trimmed
        }

        return null
    }

    fun sanitize(name: String): String {
        val cleaned = name
            .replace(invalidCharsRegex, "_")
            .trim()
            .trim('.')
            .take(180)
        return cleaned.ifBlank { "download_${System.currentTimeMillis() / 1000}" }
    }

    private fun ensureExtension(name: String, mimeType: String?): String {
        val dotIndex = name.lastIndexOf('.')
        if (dotIndex > 0 && dotIndex < name.length - 1 && name.length - dotIndex <= 7) {
            return name
        }
        val cleanMime = mimeType?.substringBefore(';')?.trim()?.lowercase(Locale.US)
        if (cleanMime.isNullOrBlank() || cleanMime == "application/octet-stream") {
            return name
        }
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(cleanMime)
        return if (!ext.isNullOrBlank()) "$name.$ext" else name
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "Unknown size"
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.2f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return "0 KB/s"
        val kb = bytesPerSec / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.0f KB/s", kb)
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.2f MB/s", mb)
    }

    fun formatEta(seconds: Long?): String {
        if (seconds == null || seconds < 0L) return "--"
        if (seconds < 60L) return "${seconds}s"
        val mins = seconds / 60L
        val secs = seconds % 60L
        if (mins < 60L) return String.format(Locale.US, "%dm %02ds", mins, secs)
        val hours = mins / 60L
        val remMins = mins % 60L
        return String.format(Locale.US, "%dh %02dm", hours, remMins)
    }
}
