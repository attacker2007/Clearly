package com.clearly.studio.data.plugin

import com.clearly.studio.data.tokenizer.JapaneseScriptHelper
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.provider.TranslationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface FullTextTranslationResult {
    data class Success(val translatedParagraphs: List<String>) : FullTextTranslationResult
    data class Error(val message: String) : FullTextTranslationResult
}

/**
 * Full-text passage translator used by the optional `clearly.plugin.full-text-translator` plugin.
 * Translates paragraph by paragraph with automatic chunking to respect API length limits.
 */
class FullTextTranslationService(
    private val translationProvider: TranslationProvider?
) {
    suspend fun translateParagraphs(
        paragraphs: List<String>,
        sourceLanguage: ReadingLanguage,
        targetLanguage: ReadingLanguage
    ): FullTextTranslationResult = withContext(Dispatchers.IO) {
        val provider = translationProvider
            ?: return@withContext FullTextTranslationResult.Error("No translation provider available.")
        if (sourceLanguage == targetLanguage) {
            return@withContext FullTextTranslationResult.Error(
                "Passage is already in your main language (${targetLanguage.nativeName})."
            )
        }
        if (paragraphs.isEmpty()) {
            return@withContext FullTextTranslationResult.Error("No text to translate.")
        }

        val translated = mutableListOf<String>()
        var successCount = 0
        for (rawPara in paragraphs) {
            val cleanPara = if (sourceLanguage == ReadingLanguage.JAPANESE) {
                JapaneseScriptHelper.stripFurigana(rawPara)
            } else {
                rawPara
            }.trim()

            if (cleanPara.isEmpty()) {
                translated.add("")
                continue
            }

            val chunks = chunkParagraph(cleanPara, maxChunkChars = 420)
            val translatedChunks = mutableListOf<String>()
            for (chunk in chunks) {
                val res = runCatching {
                    provider.translate(chunk, sourceLanguage, targetLanguage)
                }.getOrNull()
                if (res != null && res.translatedText.isNotBlank()) {
                    translatedChunks.add(res.translatedText.trim())
                    successCount++
                } else {
                    translatedChunks.add(chunk)
                }
            }
            translated.add(translatedChunks.joinToString(" "))
        }

        if (successCount == 0) {
            FullTextTranslationResult.Error("Unable to reach the translation service. Check your internet connection.")
        } else {
            FullTextTranslationResult.Success(translated)
        }
    }

    internal fun chunkParagraph(text: String, maxChunkChars: Int = 420): List<String> {
        if (text.length <= maxChunkChars) return listOf(text)
        val chunks = mutableListOf<String>()
        var remaining = text
        while (remaining.length > maxChunkChars) {
            val window = remaining.substring(0, maxChunkChars)
            val splitAt = listOf(
                window.lastIndexOf('。'),
                window.lastIndexOf('.'),
                window.lastIndexOf('!'),
                window.lastIndexOf('?'),
                window.lastIndexOf('！'),
                window.lastIndexOf('？'),
                window.lastIndexOf(' ')
            ).maxOrNull()?.takeIf { it > maxChunkChars / 3 } ?: (maxChunkChars - 1)
            chunks.add(remaining.substring(0, splitAt + 1).trim())
            remaining = remaining.substring(splitAt + 1).trim()
        }
        if (remaining.isNotEmpty()) chunks.add(remaining)
        return chunks
    }
}
