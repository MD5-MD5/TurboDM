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
    DARK("Dark"),
    AMOLED("AMOLED"),
    LIGHT("Light");

    companion object {
        fun fromName(value: String): ThemeMode {
            return entries.firstOrNull { it.name == value } ?: DARK
        }
    }
}

enum class SearchEngine(val label: String, val searchUrlPrefix: String) {
    GOOGLE("Google", "https://www.google.com/search?q="),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q="),
    BRAVE("Brave", "https://search.brave.com/search?q="),
    BING("Bing", "https://www.bing.com/search?q=");

    companion object {
        fun fromName(value: String): SearchEngine {
            return entries.firstOrNull { it.name == value } ?: GOOGLE
        }
    }
}

enum class DefaultLaunchTab(val label: String, val subtitle: String) {
    SMART("Smart", "Now if downloading, else Browse"),
    NOW("Now", "Always open active downloads"),
    BROWSE("Browse", "Always open browser");

    companion object {
        fun fromName(value: String): DefaultLaunchTab {
            return entries.firstOrNull { it.name == value } ?: SMART
        }
    }
}

enum class SpeedPreset(val label: String, val strands: Int, val subtitle: String) {
    ECO("Eco", 4, "Light battery & data"),
    BALANCED("Balanced", 16, "Fast & reliable"),
    TURBO("Turbo", 32, "Max strands");

    companion object {
        fun fromStrands(count: Int): SpeedPreset? = entries.firstOrNull { it.strands == count }
    }
}

data class VideoVariantOption(
    val url: String,
    val label: String,
    val formatLabel: String,
    val resolutionLabel: String? = null,
    val sizeBytes: Long = -1L,
    val mimeType: String? = null,
    val suggestedFileName: String? = null,
    val cookies: String? = null,
    val referer: String? = null,
    val userAgent: String? = null,
    val isStreamPlaylist: Boolean = false,
    val durationSec: Int = 0
)

data class CapturedDownload(
    val url: String,
    val suggestedFileName: String,
    val mimeType: String?,
    val contentLength: Long,
    val userAgent: String,
    val referer: String?,
    val cookies: String?,
    val supportsRanges: Boolean = true,
    val isProbing: Boolean = false,
    val videoVariants: List<VideoVariantOption> = emptyList()
)

data class AppSettings(
    val defaultConnections: Int = 16,
    val maxSimultaneousDownloads: Int = 2,
    val wifiOnly: Boolean = false,
    val speedLimitKbPerSec: Int = 0,
    val popupBlockerEnabled: Boolean = true,
    val adBlockerEnabled: Boolean = true,
    val blockExternalApps: Boolean = true,
    val videoDownloadButtonEnabled: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val launchTab: DefaultLaunchTab = DefaultLaunchTab.SMART,
    val desktopHosts: Set<String> = emptySet()
)

data class ProbeResult(
    val finalUrl: String,
    val contentLength: Long,
    val supportsRanges: Boolean,
    val mimeType: String?,
    val suggestedFileName: String?
)

data class UpdateInfo(
    val latestTag: String,
    val releaseUrl: String,
    val apkUrl: String?,
    val hasUpdate: Boolean,
    val releaseNotes: String = ""
)
