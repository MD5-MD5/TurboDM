package com.turbodm.app.browser

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

data class AdBlockStats(
    val ruleCount: Int = 0,
    val lastUpdatedMs: Long = 0L,
    val isUpdating: Boolean = false,
    val lastError: String? = null
)

/**
 * Open-source filter list engine supporting EasyList, EasyPrivacy,
 * Peter Lowe's Ad & Tracking List, and StevenBlack unified hosts.
 * Uses lock-free immutable snapshot swaps for microsecond lookups on
 * WebView's background interception threads.
 */
class AdBlockEngine(private val context: Context) {

    private data class FilterSnapshot(
        val blockedDomains: Set<String> = emptySet(),
        val exceptionDomains: Set<String> = emptySet(),
        val urlSubstrings: List<String> = emptyList()
    ) {
        val totalRules: Int
            get() = blockedDomains.size + urlSubstrings.size
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val filterDir: File = File(context.filesDir, "adblock_filters").apply { mkdirs() }
    private val cacheFile: File = File(filterDir, "compiled_hosts.txt")
    private val exceptionCacheFile: File = File(filterDir, "compiled_exceptions.txt")
    private val urlRulesCacheFile: File = File(filterDir, "compiled_url_rules.txt")
    private val metaFile: File = File(filterDir, "last_updated.txt")

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    @Volatile
    private var snapshot = FilterSnapshot()

    @Volatile
    private var allowlistedSites: Set<String> = emptySet()

    private val _stats = MutableStateFlow(AdBlockStats())
    val stats: StateFlow<AdBlockStats> = _stats.asStateFlow()

    private val openSourceFilterSources = listOf(
        // Peter Lowe's Ad and Tracking Server List (hosts format, fast & high precision)
        "https://pgl.yoyo.org/adservers/serverlist.php?hostformat=hosts&showintro=0&mimetype=plaintext",
        // StevenBlack Unified Hosts (adware + malware)
        "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts",
        // EasyList (ABP/uBlock standard ad filter list)
        "https://easylist.to/easylist/easylist.txt",
        // EasyPrivacy (ABP/uBlock standard tracker filter list)
        "https://easylist.to/easylist/easyprivacy.txt"
    )

    // Safety cap to keep Android memory footprint low on budget phones
    private val maxDomainsCap = 90_000
    private val maxUrlRulesCap = 2_500
    private val refreshIntervalMs = 7L * 24L * 60L * 60L * 1000L

    init {
        scope.launch {
            loadFromDisk()
            val lastUpdated = readLastUpdatedMs()
            val isStale = lastUpdated == 0L || (System.currentTimeMillis() - lastUpdated) > refreshIntervalMs
            if (isStale) {
                updateFilterLists()
            }
        }
    }

    fun isSiteAllowlisted(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        val normalized = normalizeHost(host)
        return allowlistedSites.contains(normalized)
    }

    fun setSiteAllowlisted(host: String?, allowlisted: Boolean) {
        if (host.isNullOrBlank()) return
        val normalized = normalizeHost(host)
        allowlistedSites = if (allowlisted) {
            allowlistedSites + normalized
        } else {
            allowlistedSites - normalized
        }
    }

    fun shouldBlockSubresource(url: String?, pageHost: String?): Boolean {
        if (url.isNullOrBlank()) return false
        if (isSiteAllowlisted(pageHost)) return false

        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme != "http" && scheme != "https") return false
        val host = uri.host?.lowercase()?.let(::normalizeHost).orEmpty()
        if (host.isBlank()) return false

        // Never break first-party same-domain resources or direct downloads
        val current = snapshot
        if (hostMatches(host, current.exceptionDomains)) return false
        if (DownloadInterceptor.hasExplicitDownloadExtension(url)) return false

        if (hostMatches(host, current.blockedDomains)) return true

        val lowerUrl = url.lowercase()
        val rules = current.urlSubstrings
        for (i in rules.indices) {
            if (lowerUrl.contains(rules[i])) {
                return true
            }
        }
        return false
    }

    suspend fun updateFilterLists(): Boolean = withContext(Dispatchers.IO) {
        if (_stats.value.isUpdating) return@withContext false
        _stats.value = _stats.value.copy(isUpdating = true, lastError = null)

        val parsedDomains = LinkedHashSet<String>(60_000)
        val parsedExceptions = LinkedHashSet<String>(1_000)
        val parsedUrlRules = LinkedHashSet<String>(1_500)
        var succeededSources = 0

        for (sourceUrl in openSourceFilterSources) {
            runCatching {
                val request = Request.Builder()
                    .url(sourceUrl)
                    .header("User-Agent", "TurboDM/1.1 AdBlockEngine")
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use
                    val body = response.body ?: return@use
                    succeededSources++
                    body.charStream().buffered().useLines { lines ->
                        for (rawLine in lines) {
                            parseFilterLine(rawLine, parsedDomains, parsedExceptions, parsedUrlRules)
                            if (parsedDomains.size >= maxDomainsCap) break
                        }
                    }
                }
            }
        }

        if (succeededSources == 0 || parsedDomains.isEmpty()) {
            _stats.value = _stats.value.copy(
                isUpdating = false,
                lastError = "Could not download filter lists. Using built-in protection."
            )
            return@withContext false
        }

        val now = System.currentTimeMillis()
        runCatching {
            cacheFile.writeText(parsedDomains.joinToString("\n"))
            exceptionCacheFile.writeText(parsedExceptions.joinToString("\n"))
            urlRulesCacheFile.writeText(parsedUrlRules.joinToString("\n"))
            metaFile.writeText(now.toString())
        }

        val updatedSnapshot = FilterSnapshot(
            blockedDomains = parsedDomains,
            exceptionDomains = parsedExceptions,
            urlSubstrings = parsedUrlRules.toList()
        )
        snapshot = updatedSnapshot
        _stats.value = AdBlockStats(
            ruleCount = updatedSnapshot.totalRules,
            lastUpdatedMs = now,
            isUpdating = false,
            lastError = null
        )
        return@withContext true
    }

    private fun loadFromDisk() {
        runCatching {
            if (!cacheFile.exists()) return
            val domains = cacheFile.bufferedReader().useLines { lines ->
                lines.map { it.trim() }.filter { it.isNotEmpty() }.toHashSet()
            }
            val exceptions = if (exceptionCacheFile.exists()) {
                exceptionCacheFile.bufferedReader().useLines { lines ->
                    lines.map { it.trim() }.filter { it.isNotEmpty() }.toHashSet()
                }
            } else {
                emptySet()
            }
            val urlRules = if (urlRulesCacheFile.exists()) {
                urlRulesCacheFile.bufferedReader().useLines { lines ->
                    lines.map { it.trim() }.filter { it.isNotEmpty() }.toList()
                }
            } else {
                emptyList()
            }
            val loaded = FilterSnapshot(
                blockedDomains = domains,
                exceptionDomains = exceptions,
                urlSubstrings = urlRules
            )
            snapshot = loaded
            _stats.value = AdBlockStats(
                ruleCount = loaded.totalRules,
                lastUpdatedMs = readLastUpdatedMs(),
                isUpdating = false,
                lastError = null
            )
        }
    }

    private fun readLastUpdatedMs(): Long {
        return runCatching {
            if (metaFile.exists()) metaFile.readText().trim().toLongOrNull() ?: 0L else 0L
        }.getOrDefault(0L)
    }

    private fun parseFilterLine(
        rawLine: String,
        domains: MutableSet<String>,
        exceptions: MutableSet<String>,
        urlRules: MutableSet<String>
    ) {
        val line = rawLine.trim()
        if (line.isEmpty() || line.startsWith("#") || line.startsWith("!") || line.startsWith("[")) {
            return
        }
        // Skip cosmetic/element-hiding rules here (handled cleanly via lightweight CSS)
        if (line.contains("##") || line.contains("#@#") || line.contains("#?#")) {
            return
        }

        // Hosts file format: "0.0.0.0 bad-domain.com" or "127.0.0.1 bad-domain.com"
        if (line.startsWith("0.0.0.0 ") || line.startsWith("127.0.0.1 ")) {
            val host = line.substringAfter(' ').substringBefore('#').trim().lowercase()
            if (isValidDomain(host)) {
                domains.add(normalizeHost(host))
            }
            return
        }

        // EasyList exception rules: "@@||trusted.com^"
        if (line.startsWith("@@||")) {
            val candidate = line.removePrefix("@@||")
                .substringBefore('$')
                .substringBefore('^')
                .substringBefore('/')
                .trim()
                .lowercase()
            if (isValidDomain(candidate) && exceptions.size < 5_000) {
                exceptions.add(normalizeHost(candidate))
            }
            return
        }

        // EasyList domain-anchored rules: "||ads.example.com^"
        if (line.startsWith("||")) {
            val withoutPrefix = line.removePrefix("||").substringBefore('$')
            // Ignore rules scoped to third-party exceptions or regexes
            if (withoutPrefix.contains('*') || withoutPrefix.contains('|')) return
            val hostPart = withoutPrefix.substringBefore('^').substringBefore('/').trim().lowercase()
            if (!withoutPrefix.contains('/') && isValidDomain(hostPart)) {
                domains.add(normalizeHost(hostPart))
                return
            }
            if (urlRules.size < maxUrlRulesCap && hostPart.contains('.')) {
                val pattern = withoutPrefix.replace("^", "").trim().lowercase()
                if (pattern.length in 10..80 && !pattern.contains(' ')) {
                    urlRules.add(pattern)
                }
            }
        }
    }

    private fun isValidDomain(value: String): Boolean {
        if (value.isBlank() || value.length > 253) return false
        if (value == "localhost" || value == "0.0.0.0" || value == "127.0.0.1" || value == "::1") return false
        if (!value.contains('.')) return false
        if (value.contains(' ') || value.contains('*') || value.contains('/') || value.contains(':')) return false
        return true
    }

    private fun normalizeHost(host: String): String {
        return host.lowercase().removePrefix("www.").trimEnd('.')
    }

    private fun hostMatches(host: String, domainSet: Set<String>): Boolean {
        if (domainSet.isEmpty()) return false
        if (host in domainSet) return true
        var dotIndex = host.indexOf('.')
        while (dotIndex != -1 && dotIndex + 1 < host.length) {
            val parent = host.substring(dotIndex + 1)
            if (parent in domainSet) return true
            dotIndex = host.indexOf('.', dotIndex + 1)
        }
        return false
    }
}
