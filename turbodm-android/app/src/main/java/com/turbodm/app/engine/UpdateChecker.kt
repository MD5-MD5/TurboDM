package com.turbodm.app.engine

import com.turbodm.app.BuildConfig
import com.turbodm.app.data.model.UpdateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object UpdateChecker {

    private const val RELEASES_API = "https://api.github.com/repos/MD5-MD5/TurboDM/releases/latest"
    const val RELEASES_PAGE = "https://github.com/MD5-MD5/TurboDM/releases/latest"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun checkLatestRelease(): Result<UpdateInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(RELEASES_API)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "TurboDM/${BuildConfig.VERSION_NAME}")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("GitHub returned HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                val json = JSONObject(body)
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
                            apkUrl = asset.optString("browser_download_url", "").takeIf { it.isNotBlank() }
                            if (name.contains("latest", ignoreCase = true)) break
                        }
                    }
                }

                val hasUpdate = tag.isNotBlank() && isNewerVersion(tag, BuildConfig.VERSION_NAME)
                UpdateInfo(
                    latestTag = tag.ifBlank { "v${BuildConfig.VERSION_NAME}" },
                    releaseUrl = htmlUrl,
                    apkUrl = apkUrl,
                    hasUpdate = hasUpdate,
                    releaseNotes = releaseNotes
                )
            }
        }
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
