package com.clearly.studio.data.plugin

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

data class ExtractedArticle(
    val title: String,
    val content: String,
    val sourceUrl: String
)

/**
 * Lightweight reader-mode HTML extractor for the Web Article Importer plugin.
 */
class WebArticleExtractor(
    private val httpClient: OkHttpClient
) {
    suspend fun fetchArticle(url: String): ExtractedArticle? = withContext(Dispatchers.IO) {
        val cleanedUrl = url.trim()
        if (!cleanedUrl.startsWith("http://") && !cleanedUrl.startsWith("https://")) return@withContext null

        val request = Request.Builder()
            .url(cleanedUrl)
            .header("User-Agent", "ClearlyStudio/0.2 (Android)")
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val html = response.body?.string() ?: return@use null
                extractFromHtml(html, cleanedUrl)
            }
        }.getOrNull()
    }

    internal fun extractFromHtml(html: String, sourceUrl: String): ExtractedArticle? {
        val titleMatch = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)
        val title = decodeEntities(titleMatch?.groupValues?.get(1)?.trim().orEmpty())
            .ifBlank { sourceUrl.substringAfter("://").substringBefore("/") }

        val cleaned = html
            .replace(Regex("""<script\b[^>]*>.*?</script>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("""<style\b[^>]*>.*?</style>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("""<(nav|header|footer|aside|noscript)\b[^>]*>.*?</\1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")

        val paragraphMatches = Regex("""<(p|h1|h2|h3)\b[^>]*>(.*?)</\1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .findAll(cleaned)

        val paragraphs = paragraphMatches.mapNotNull { match ->
            val rawInner = match.groupValues[2]
                .replace(Regex("""<[^>]+>"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
            val decoded = decodeEntities(rawInner)
            decoded.takeIf { it.length >= 25 }
        }.toList()

        if (paragraphs.isEmpty()) return null
        return ExtractedArticle(
            title = title,
            content = paragraphs.joinToString("\n\n"),
            sourceUrl = sourceUrl
        )
    }

    private fun decodeEntities(text: String): String = text
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&nbsp;", " ")
        .replace("&#x27;", "'")
}
