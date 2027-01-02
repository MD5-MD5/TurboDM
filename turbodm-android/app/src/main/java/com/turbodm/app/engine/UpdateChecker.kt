package com.turbodm.app.engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.turbodm.app.BuildConfig
import com.turbodm.app.data.model.UpdateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

sealed interface InstallUpdateOutcome {
    data object InstallerLaunched : InstallUpdateOutcome
    data object PermissionRequired : InstallUpdateOutcome
}

object UpdateChecker {

    private const val RELEASES_LIST_API = "https://api.github.com/repos/MD5-MD5/TurboDM/releases?per_page=15"
    private const val RELEASES_LATEST_API = "https://api.github.com/repos/MD5-MD5/TurboDM/releases/latest"
    const val RELEASES_PAGE = "https://github.com/MD5-MD5/TurboDM/releases"

    private val apiClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val downloadClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun checkLatestRelease(): Result<UpdateInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val isPrereleaseChannel = BuildConfig.VERSION_NAME.contains("redesign", ignoreCase = true) ||
                BuildConfig.VERSION_NAME.contains("-", ignoreCase = true)
            // Always check full releases list so -redesign pre-releases are discovered too.
            val candidate = fetchBestReleaseFromList(includePrereleases = true)
                ?: if (!isPrereleaseChannel) fetchSingleLatestRelease() else null
                ?: error("No releases found on GitHub")
            candidate
        }
    }

    private fun fetchBestReleaseFromList(includePrereleases: Boolean): UpdateInfo? {
        val request = Request.Builder()
            .url(RELEASES_LIST_API)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "TurboDM/${BuildConfig.VERSION_NAME}")
            .build()

        apiClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("GitHub returned HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty()
            val array = JSONArray(body)
            var best: UpdateInfo? = null
            var bestTag = ""
            for (i in 0 until array.length()) {
                val json = array.optJSONObject(i) ?: continue
                if (json.optBoolean("draft", false)) continue
                val isPre = json.optBoolean("prerelease", false)
                if (!includePrereleases && isPre) continue
                val tag = json.optString("tag_name", "").trim()
                if (tag.isBlank()) continue
                val parsed = parseReleaseJson(json)
                if (best == null || isNewerVersion(tag, bestTag)) {
                    best = parsed
                    bestTag = tag
                }
            }
            return best
        }
    }

    private fun fetchSingleLatestRelease(): UpdateInfo {
        val request = Request.Builder()
            .url(RELEASES_LATEST_API)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "TurboDM/${BuildConfig.VERSION_NAME}")
            .build()

        apiClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("GitHub returned HTTP ${response.code}")
            }
            val json = JSONObject(response.body?.string().orEmpty())
            return parseReleaseJson(json)
        }
    }

    private fun parseReleaseJson(json: JSONObject): UpdateInfo {
        val tag = json.optString("tag_name", "").trim()
        val htmlUrl = json.optString("html_url", RELEASES_PAGE)
        val releaseNotes = json.optString("body", "").take(400)
        val assets = json.optJSONArray("assets")
        var apkUrl: String? = null
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    val url = asset.optString("browser_download_url", "").takeIf { it.isNotBlank() }
                    if (apkUrl == null || !name.contains("latest", ignoreCase = true)) {
                        apkUrl = url
                    }
                    if (name.contains(tag, ignoreCase = true)) break
                }
            }
        }
        val hasUpdate = tag.isNotBlank() && isNewerVersion(tag, BuildConfig.VERSION_NAME)
        return UpdateInfo(
            latestTag = tag.ifBlank { "v${BuildConfig.VERSION_NAME}" },
            releaseUrl = htmlUrl,
            apkUrl = apkUrl,
            hasUpdate = hasUpdate,
            releaseNotes = releaseNotes
        )
    }

    suspend fun downloadUpdateApk(
        context: Context,
        apkUrl: String,
        tag: String,
        onProgress: (percent: Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val safeTag = tag.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val target = File(updatesDir, "TurboDM-$safeTag.apk")
            val part = File(updatesDir, "TurboDM-$safeTag.apk.part")
            if (part.exists()) part.delete()

            val request = Request.Builder()
                .url(apkUrl)
                .header("User-Agent", "TurboDM/${BuildConfig.VERSION_NAME}")
                .build()

            downloadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("Download failed (HTTP ${response.code})")
                }
                val body = response.body ?: error("Empty update response")
                val total = body.contentLength()
                var downloaded = 0L
                var lastPct = -1

                body.byteStream().use { input ->
                    FileOutputStream(part).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (total > 0L) {
                                val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(pct)
                                }
                            }
                        }
                        output.flush()
                    }
                }
            }

            if (part.length() < 1024L * 1024L) {
                part.delete()
                error("Downloaded APK looks incomplete")
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            onProgress(100)
            target
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Result<InstallUpdateOutcome> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(settingsIntent)
            return@runCatching InstallUpdateOutcome.PermissionRequired
        }

        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        InstallUpdateOutcome.InstallerLaunched
    }

    internal fun isNewerVersion(remoteTag: String, localVersion: String): Boolean {
        val remoteParts = remoteTag.removePrefix("v").removePrefix("V")
            .substringBefore('-').split('.').mapNotNull { it.toIntOrNull() }
        val localParts = localVersion.removePrefix("v").removePrefix("V")
            .substringBefore('-').split('.').mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r != l) return r > l
        }
        return false
    }
}
