package com.turbodm.app.engine

import com.turbodm.app.data.model.ProbeResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

class FileProber(private val client: OkHttpClient) {

    private val contentRangeTotalRegex = Regex("bytes\\s+\\d+-\\d+/(\\d+|\\*)", RegexOption.IGNORE_CASE)

    suspend fun probe(
        url: String,
        userAgent: String,
        referer: String?,
        cookies: String?
    ): ProbeResult = withContext(Dispatchers.IO) {
        // Attempt HEAD probe first for minimal overhead
        val headResult = runCatching {
            val request = buildBaseRequest(url, userAgent, referer, cookies)
                .head()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    null
                } else {
                    val contentLength = response.header("Content-Length")?.toLongOrNull() ?: -1L
                    val acceptRanges = response.header("Accept-Ranges")
                    val supportsRanges = acceptRanges.equals("bytes", ignoreCase = true)
                    val mimeType = response.header("Content-Type")?.substringBefore(';')?.trim()
                    val fileName = FilenameUtils.parseContentDisposition(
                        response.header("Content-Disposition")
                    )
                    ProbeResult(
                        finalUrl = response.request.url.toString(),
                        contentLength = contentLength,
                        supportsRanges = supportsRanges && contentLength > 0L,
                        mimeType = mimeType,
                        suggestedFileName = fileName
                    )
                }
            }
        }.getOrNull()

        if (headResult != null && headResult.contentLength > 0L && headResult.supportsRanges) {
            return@withContext headResult
        }

        // Fallback to GET Range: bytes=0-0 (many CDNs reject HEAD or omit Accept-Ranges)
        val rangeResult = runCatching {
            val request = buildBaseRequest(url, userAgent, referer, cookies)
                .addHeader("Range", "bytes=0-0")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                parseRangeResponse(response)
            }
        }.getOrNull()

        if (rangeResult != null) {
            return@withContext ProbeResult(
                finalUrl = rangeResult.finalUrl,
                contentLength = if (rangeResult.contentLength > 0L) rangeResult.contentLength else (headResult?.contentLength ?: -1L),
                supportsRanges = rangeResult.supportsRanges,
                mimeType = rangeResult.mimeType ?: headResult?.mimeType,
                suggestedFileName = rangeResult.suggestedFileName ?: headResult?.suggestedFileName
            )
        }

        return@withContext headResult ?: ProbeResult(
            finalUrl = url,
            contentLength = -1L,
            supportsRanges = false,
            mimeType = null,
            suggestedFileName = null
        )
    }

    private fun parseRangeResponse(response: Response): ProbeResult {
        val finalUrl = response.request.url.toString()
        val mimeType = response.header("Content-Type")?.substringBefore(';')?.trim()
        val fileName = FilenameUtils.parseContentDisposition(response.header("Content-Disposition"))

        if (response.code == 206) {
            val contentRange = response.header("Content-Range")
            val totalFromRange = contentRange?.let { header ->
                contentRangeTotalRegex.find(header)?.groupValues?.getOrNull(1)?.toLongOrNull()
            } ?: -1L
            return ProbeResult(
                finalUrl = finalUrl,
                contentLength = totalFromRange,
                supportsRanges = totalFromRange > 0L,
                mimeType = mimeType,
                suggestedFileName = fileName
            )
        }

        val length = response.header("Content-Length")?.toLongOrNull() ?: -1L
        val acceptRanges = response.header("Accept-Ranges").equals("bytes", ignoreCase = true)
        return ProbeResult(
            finalUrl = finalUrl,
            contentLength = length,
            supportsRanges = acceptRanges && length > 0L,
            mimeType = mimeType,
            suggestedFileName = fileName
        )
    }

    private fun buildBaseRequest(
        url: String,
        userAgent: String,
        referer: String?,
        cookies: String?
    ): Request.Builder {
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "*/*")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Accept-Encoding", "identity")
            .header(
                "User-Agent",
                userAgent.ifBlank {
                    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                }
            )
        if (!referer.isNullOrBlank()) {
            builder.header("Referer", referer)
        }
        if (!cookies.isNullOrBlank()) {
            builder.header("Cookie", cookies)
        }
        return builder
    }
}
