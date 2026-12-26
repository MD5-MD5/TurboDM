package com.turbodm.app.data.model

enum class DownloadStatus {
    QUEUED,
    PROBING,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED;

    companion object {
        fun fromName(value: String): DownloadStatus {
            return entries.firstOrNull { it.name == value } ?: PAUSED
        }
    }
}

enum class DownloadCategory(val label: String, val folderName: String) {
    VIDEOS("Videos", "Videos"),
    MUSIC("Music", "Music"),
    APKS("APKs", "APKs"),
    DOCUMENTS("Documents", "Documents"),
    ARCHIVES("Archives", "Archives"),
    OTHER("Other", "Other");

    companion object {
        fun fromName(value: String): DownloadCategory {
            return entries.firstOrNull { it.name == value } ?: OTHER
        }

        fun detect(fileName: String, mimeType: String?): DownloadCategory {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            val mime = mimeType?.lowercase().orEmpty()
            return when {
                ext in setOf("mp4", "mkv", "webm", "avi", "mov", "flv", "3gp", "m4v", "ts") ||
                    mime.startsWith("video/") -> VIDEOS
                ext in setOf("mp3", "wav", "flac", "aac", "ogg", "m4a", "opus", "wma") ||
                    mime.startsWith("audio/") -> MUSIC
                ext == "apk" || ext == "xapk" || ext == "apks" ||
                    mime == "application/vnd.android.package-archive" -> APKS
                ext in setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "epub", "md") ||
                    mime.startsWith("text/") || mime == "application/pdf" ||
                    mime.contains("document") || mime.contains("spreadsheet") -> DOCUMENTS
                ext in setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "iso", "tgz") ||
                    mime.contains("zip") || mime.contains("compressed") ||
                    mime.contains("archive") || mime.contains("tar") -> ARCHIVES
                else -> OTHER
            }
        }
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED");

    companion object {
        fun fromName(value: String): ThemeMode {
            return entries.firstOrNull { it.name == value } ?: SYSTEM
        }
    }
}

data class CapturedDownload(
    val url: String,
    val suggestedFileName: String,
    val mimeType: String?,
    val contentLength: Long,
    val userAgent: String,
    val referer: String?,
    val cookies: String?,
    val supportsRanges: Boolean = true,
    val isProbing: Boolean = false
)

data class AppSettings(
    val defaultConnections: Int = 16,
    val maxSimultaneousDownloads: Int = 2,
    val wifiOnly: Boolean = false,
    val speedLimitKbPerSec: Int = 0,
    val popupBlockerEnabled: Boolean = true,
    val adBlockerEnabled: Boolean = true,
    val blockExternalApps: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM
)

data class ProbeResult(
    val finalUrl: String,
    val contentLength: Long,
    val supportsRanges: Boolean,
    val mimeType: String?,
    val suggestedFileName: String?
)
