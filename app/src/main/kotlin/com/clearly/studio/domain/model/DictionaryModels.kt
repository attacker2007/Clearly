package com.clearly.studio.domain.model

import kotlinx.serialization.Serializable

enum class DictionarySource {
    OFFLINE_CACHE,
    OFFLINE_STARTER,
    OFFLINE_ABBREVIATIONS,
    ONLINE_FREE_DICTIONARY,
    ONLINE_JISHO,
    ONLINE_WIKTIONARY,
    ONLINE_TRANSLATION,
    PLUGIN
}

@Serializable
data class DictionarySense(
    val partOfSpeech: String,
    val definition: String,
    val example: String? = null,
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList(),
    val contextDomain: String? = null
)

data class TranslationResult(
    val sourceText: String,
    val translatedText: String,
    val sourceLanguage: ReadingLanguage,
    val targetLanguage: ReadingLanguage,
    val providerName: String
)

data class DictionaryEntry(
    val query: String,
    val headword: String,
    val language: ReadingLanguage,
    val phonetic: String? = null,
    val readingKana: String? = null,
    val kanjiInfo: String? = null,
    val senses: List<DictionarySense>,
    val source: DictionarySource,
    val providerId: String = source.name.lowercase(),
    val providerName: String? = null,
    val lookedUpAtMs: Long = System.currentTimeMillis()
)

sealed interface DictionaryLookupResult {
    data class Found(
        val entry: DictionaryEntry,
        val additionalEntries: List<DictionaryEntry> = emptyList(),
        val translation: TranslationResult? = null
    ) : DictionaryLookupResult {
        val allEntries: List<DictionaryEntry>
            get() = listOf(entry) + additionalEntries
    }

    data class NotFound(
        val query: String,
        val searchedOnline: Boolean,
        val offlineNote: String? = null,
        val translation: TranslationResult? = null
    ) : DictionaryLookupResult

    data class Error(
        val query: String,
        val message: String,
        val isOffline: Boolean = false
    ) : DictionaryLookupResult
}

data class VocabularyItem(
    val id: Long = 0L,
    val word: String,
    val reading: String? = null,
    val meaning: String,
    val partOfSpeech: String? = null,
    val language: ReadingLanguage,
    val passageId: Long? = null,
    val passageTitle: String? = null,
    val savedAtMs: Long,
    val syncState: SyncState = SyncState.LOCAL_ONLY,
    val remoteId: String? = null
)

data class TextToken(
    val text: String,
    val startIndex: Int,
    val endIndex: Int,
    val isLookupEligible: Boolean,
    val lookupOverride: String? = null
) {
    val lookupWord: String
        get() = (lookupOverride ?: text).trim()
}
