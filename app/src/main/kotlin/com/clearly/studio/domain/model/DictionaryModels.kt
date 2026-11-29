package com.clearly.studio.domain.model

import kotlinx.serialization.Serializable

enum class DictionarySource {
    OFFLINE_CACHE,
    OFFLINE_STARTER,
    ONLINE_FREE_DICTIONARY,
    ONLINE_JISHO
}

@Serializable
data class DictionarySense(
    val partOfSpeech: String,
    val definition: String,
    val example: String? = null,
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList()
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
    val lookedUpAtMs: Long = System.currentTimeMillis()
)

sealed interface DictionaryLookupResult {
    data class Found(val entry: DictionaryEntry) : DictionaryLookupResult
    data class NotFound(
        val query: String,
        val searchedOnline: Boolean,
        val offlineNote: String? = null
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
    val isLookupEligible: Boolean
)
