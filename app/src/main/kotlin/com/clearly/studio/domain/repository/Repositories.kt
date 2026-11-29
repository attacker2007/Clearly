package com.clearly.studio.domain.repository

import com.clearly.studio.domain.model.AiProviderConfig
import com.clearly.studio.domain.model.AppSettings
import com.clearly.studio.domain.model.DictionaryEntry
import com.clearly.studio.domain.model.DictionaryLookupResult
import com.clearly.studio.domain.model.ProficiencyLevel
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.model.ReadingPassage
import com.clearly.studio.domain.model.Recording
import com.clearly.studio.domain.model.RecordingSortOrder
import com.clearly.studio.domain.model.StorageSummary
import com.clearly.studio.domain.model.ThemeMode
import com.clearly.studio.domain.model.VideoQualityPreset
import com.clearly.studio.domain.model.VocabularyItem
import kotlinx.coroutines.flow.Flow

interface RecordingRepository {
    fun observeRecordings(
        query: String = "",
        sortOrder: RecordingSortOrder = RecordingSortOrder.DATE_DESC
    ): Flow<List<Recording>>

    fun observeRecordingsForPassage(passageId: Long): Flow<List<Recording>>
    suspend fun getRecording(id: Long): Recording?
    suspend fun insertRecording(recording: Recording): Long
    suspend fun renameRecording(id: Long, newName: String)
    suspend fun deleteRecording(recording: Recording): Boolean
    suspend fun verifyMediaExists(recording: Recording): Boolean
}

interface ReadingRepository {
    fun observePassages(query: String = "", bookmarkedOnly: Boolean = false): Flow<List<ReadingPassage>>
    fun observePassage(id: Long): Flow<ReadingPassage?>
    suspend fun getPassage(id: Long): ReadingPassage?
    suspend fun findDuplicatePassage(title: String, content: String, language: ReadingLanguage): ReadingPassage? = null
    suspend fun insertPassage(passage: ReadingPassage): Long
    suspend fun renamePassage(id: Long, newTitle: String)
    suspend fun toggleBookmark(id: Long, isBookmarked: Boolean)
    suspend fun updateReadingPosition(id: Long, scrollPosition: Int)
    suspend fun markOpened(id: Long)
    suspend fun deletePassage(id: Long)
}

interface VocabularyRepository {
    fun observeVocabulary(language: ReadingLanguage? = null, query: String = ""): Flow<List<VocabularyItem>>
    suspend fun saveWord(item: VocabularyItem): Long
    suspend fun isWordSaved(word: String, language: ReadingLanguage): Boolean
    suspend fun deleteWord(id: Long)
}

interface DictionaryRepository {
    suspend fun lookup(
        word: String,
        language: ReadingLanguage,
        allowOnline: Boolean,
        contextSnippet: String? = null,
        enabledProviderIds: Set<String> = emptySet(),
        defaultProviderId: String? = null,
        targetLanguage: ReadingLanguage? = null
    ): DictionaryLookupResult

    fun availableProviders(): List<com.clearly.studio.domain.provider.DictionaryProvider> = emptyList()
    fun observeRecentLookups(limit: Int = 30): Flow<List<DictionaryEntry>>
    suspend fun clearCache()
}

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setThemePaletteId(paletteId: String)
    suspend fun setUiLanguageTag(tag: String)
    suspend fun setDefaultLanguage(language: ReadingLanguage)
    suspend fun setMainLanguage(language: ReadingLanguage)
    suspend fun setDefaultProficiency(level: ProficiencyLevel)
    suspend fun setVideoQuality(quality: VideoQualityPreset)
    suspend fun setReaderFontSize(sizeSp: Float)
    suspend fun setReaderLineHeight(multiplier: Float)
    suspend fun setOnlineDictionaryFallback(enabled: Boolean)
    suspend fun setEnabledDictionaryIds(ids: Set<String>)
    suspend fun setDefaultDictionaryId(id: String)
    suspend fun addSavedTopic(topic: String)
    suspend fun removeSavedTopic(topic: String)
    suspend fun updateAiConfig(config: AiProviderConfig)
    suspend fun getStorageSummary(): StorageSummary
}
