package com.clearly.studio.data.repository

import com.clearly.studio.data.local.db.DictionaryCacheDao
import com.clearly.studio.data.local.db.ReadingPassageDao
import com.clearly.studio.data.local.db.ReadingPassageEntity
import com.clearly.studio.data.local.db.RecordingDao
import com.clearly.studio.data.local.db.RecordingEntity
import com.clearly.studio.data.local.db.VocabularyDao
import com.clearly.studio.data.local.db.VocabularyEntity
import com.clearly.studio.data.local.preferences.SettingsDataStore
import com.clearly.studio.domain.model.AiProviderConfig
import com.clearly.studio.domain.model.AppSettings
import com.clearly.studio.domain.model.PassageSource
import com.clearly.studio.domain.model.ProficiencyLevel
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.model.ReadingPassage
import com.clearly.studio.domain.model.Recording
import com.clearly.studio.domain.model.RecordingSortOrder
import com.clearly.studio.domain.model.RecordingType
import com.clearly.studio.domain.model.StorageSummary
import com.clearly.studio.domain.model.SyncState
import com.clearly.studio.domain.model.ThemeMode
import com.clearly.studio.domain.model.VideoQualityPreset
import com.clearly.studio.domain.model.VocabularyItem
import com.clearly.studio.domain.repository.ReadingRepository
import com.clearly.studio.domain.repository.RecordingRepository
import com.clearly.studio.domain.repository.SettingsRepository
import com.clearly.studio.domain.repository.VocabularyRepository
import com.clearly.studio.domain.storage.MediaStorageManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class RecordingRepositoryImpl(
    private val dao: RecordingDao,
    private val storageManager: MediaStorageManager
) : RecordingRepository {

    override fun observeRecordings(
        query: String,
        sortOrder: RecordingSortOrder
    ): Flow<List<Recording>> {
        val baseFlow = when (sortOrder) {
            RecordingSortOrder.DATE_DESC -> dao.observeAllByDateDesc()
            RecordingSortOrder.DATE_ASC -> dao.observeAllByDateAsc()
            RecordingSortOrder.NAME_ASC -> dao.observeAllByNameAsc()
        }
        val trimmed = query.trim()
        return baseFlow.map { entities ->
            entities
                .filter { trimmed.isEmpty() || it.name.contains(trimmed, ignoreCase = true) }
                .map { it.toDomain() }
        }
    }

    override fun observeRecordingsForPassage(passageId: Long): Flow<List<Recording>> =
        dao.observeByPassageId(passageId).map { list -> list.map { it.toDomain() } }

    override suspend fun getRecording(id: Long): Recording? = dao.getById(id)?.toDomain()

    override suspend fun insertRecording(recording: Recording): Long =
        dao.insert(recording.toEntity())

    override suspend fun renameRecording(id: Long, newName: String) {
        val cleaned = newName.trim()
        if (cleaned.isNotEmpty()) {
            dao.updateName(id, cleaned, System.currentTimeMillis())
        }
    }

    override suspend fun deleteRecording(recording: Recording): Boolean {
        storageManager.deleteMedia(recording.contentUri, recording.filePath)
        dao.deleteById(recording.id)
        return true
    }

    override suspend fun verifyMediaExists(recording: Recording): Boolean =
        storageManager.checkMedia(recording.contentUri, recording.filePath).exists
}

class ReadingRepositoryImpl(
    private val dao: ReadingPassageDao
) : ReadingRepository {

    override fun observePassages(query: String, bookmarkedOnly: Boolean): Flow<List<ReadingPassage>> {
        val baseFlow = if (bookmarkedOnly) dao.observeBookmarked() else dao.observeAll()
        val trimmed = query.trim()
        return baseFlow.map { entities ->
            entities
                .filter {
                    trimmed.isEmpty() ||
                        it.title.contains(trimmed, ignoreCase = true) ||
                        (it.topic?.contains(trimmed, ignoreCase = true) == true)
                }
                .map { it.toDomain() }
        }
    }

    override fun observePassage(id: Long): Flow<ReadingPassage?> =
        dao.observeById(id).map { it?.toDomain() }

    override suspend fun getPassage(id: Long): ReadingPassage? = dao.getById(id)?.toDomain()

    override suspend fun findDuplicatePassage(
        title: String,
        content: String,
        language: ReadingLanguage
    ): ReadingPassage? {
        val normTitle = title.trim()
        val normContent = content.trim()
        val existing = dao.observeAll().first()
        return existing.firstOrNull { entity ->
            (entity.languageCode.equals(language.code, ignoreCase = true) &&
                entity.title.trim().equals(normTitle, ignoreCase = true)) ||
                (normContent.isNotEmpty() && entity.content.trim() == normContent)
        }?.toDomain()
    }

    override suspend fun insertPassage(passage: ReadingPassage): Long =
        dao.insert(passage.toEntity())

    override suspend fun renamePassage(id: Long, newTitle: String) {
        val cleaned = newTitle.trim()
        if (cleaned.isNotEmpty()) {
            dao.updateTitle(id, cleaned, System.currentTimeMillis())
        }
    }

    override suspend fun toggleBookmark(id: Long, isBookmarked: Boolean) {
        dao.updateBookmarked(id, isBookmarked, System.currentTimeMillis())
    }

    override suspend fun updateReadingPosition(id: Long, scrollPosition: Int) {
        dao.updateScrollPosition(id, scrollPosition.coerceAtLeast(0), System.currentTimeMillis())
    }

    override suspend fun markOpened(id: Long) {
        dao.updateLastOpened(id, System.currentTimeMillis())
    }

    override suspend fun deletePassage(id: Long) {
        dao.deleteById(id)
    }
}

class VocabularyRepositoryImpl(
    private val dao: VocabularyDao
) : VocabularyRepository {

    override fun observeVocabulary(language: ReadingLanguage?, query: String): Flow<List<VocabularyItem>> {
        val baseFlow = if (language == null) dao.observeAll() else dao.observeByLanguage(language.code)
        val trimmed = query.trim()
        return baseFlow.map { entities ->
            entities
                .filter {
                    trimmed.isEmpty() ||
                        it.word.contains(trimmed, ignoreCase = true) ||
                        it.meaning.contains(trimmed, ignoreCase = true) ||
                        (it.reading?.contains(trimmed, ignoreCase = true) == true)
                }
                .map { it.toDomain() }
        }
    }

    override suspend fun saveWord(item: VocabularyItem): Long = dao.upsert(item.toEntity())

    override suspend fun isWordSaved(word: String, language: ReadingLanguage): Boolean =
        dao.exists(word.trim(), language.code)

    override suspend fun deleteWord(id: Long) {
        dao.deleteById(id)
    }
}

class SettingsRepositoryImpl(
    private val dataStore: SettingsDataStore,
    private val recordingDao: RecordingDao,
    private val readingDao: ReadingPassageDao,
    private val vocabularyDao: VocabularyDao,
    private val dictionaryCacheDao: DictionaryCacheDao,
    private val storageManager: MediaStorageManager
) : SettingsRepository {

    override val settings: Flow<AppSettings> = dataStore.settingsFlow

    override suspend fun setThemeMode(mode: ThemeMode) = dataStore.setThemeMode(mode)

    override suspend fun setThemePaletteId(paletteId: String) = dataStore.setThemePaletteId(paletteId)

    override suspend fun setUiLanguageTag(tag: String) = dataStore.setUiLanguageTag(tag)

    override suspend fun setDefaultLanguage(language: ReadingLanguage) =
        dataStore.setDefaultLanguage(language)

    override suspend fun setMainLanguage(language: ReadingLanguage) =
        dataStore.setMainLanguage(language)

    override suspend fun setDefaultProficiency(level: ProficiencyLevel) =
        dataStore.setDefaultProficiency(level)

    override suspend fun setVideoQuality(quality: VideoQualityPreset) =
        dataStore.setVideoQuality(quality)

    override suspend fun setReaderFontSize(sizeSp: Float) = dataStore.setReaderFontSize(sizeSp)

    override suspend fun setReaderLineHeight(multiplier: Float) =
        dataStore.setReaderLineHeight(multiplier)

    override suspend fun setOnlineDictionaryFallback(enabled: Boolean) =
        dataStore.setOnlineDictionaryFallback(enabled)

    override suspend fun setEnabledDictionaryIds(ids: Set<String>) =
        dataStore.setEnabledDictionaryIds(ids)

    override suspend fun setDefaultDictionaryId(id: String) =
        dataStore.setDefaultDictionaryId(id)

    override suspend fun addSavedTopic(topic: String) =
        dataStore.addSavedTopic(topic)

    override suspend fun removeSavedTopic(topic: String) =
        dataStore.removeSavedTopic(topic)

    override suspend fun updateAiConfig(config: AiProviderConfig) = dataStore.updateAiConfig(config)

    override suspend fun getStorageSummary(): StorageSummary = StorageSummary(
        audioCount = recordingDao.countByType(RecordingType.AUDIO.name),
        videoCount = recordingDao.countByType(RecordingType.VIDEO.name),
        totalMediaBytes = recordingDao.totalMediaBytes(),
        passageCount = readingDao.count(),
        vocabularyCount = vocabularyDao.count(),
        cachedDictionaryCount = dictionaryCacheDao.count(),
        availableStorageBytes = storageManager.getAvailableStorageBytes(),
        audioLocationDisplay = storageManager.getAudioDirectoryDisplay(),
        videoLocationDisplay = storageManager.getVideoDirectoryDisplay()
    )
}

private fun RecordingEntity.toDomain() = Recording(
    id = id,
    name = name,
    type = runCatching { RecordingType.valueOf(type) }.getOrDefault(RecordingType.AUDIO),
    contentUri = contentUri,
    filePath = filePath,
    durationMs = durationMs,
    sizeBytes = sizeBytes,
    createdAtMs = createdAtMs,
    updatedAtMs = updatedAtMs,
    mimeType = mimeType,
    passageId = passageId,
    passageTitle = passageTitle,
    syncState = runCatching { SyncState.valueOf(syncState) }.getOrDefault(SyncState.LOCAL_ONLY),
    remoteId = remoteId
)

private fun Recording.toEntity() = RecordingEntity(
    id = id,
    name = name,
    type = type.name,
    contentUri = contentUri,
    filePath = filePath,
    durationMs = durationMs,
    sizeBytes = sizeBytes,
    createdAtMs = createdAtMs,
    updatedAtMs = updatedAtMs,
    mimeType = mimeType,
    passageId = passageId,
    passageTitle = passageTitle,
    syncState = syncState.name,
    remoteId = remoteId
)

private fun ReadingPassageEntity.toDomain() = ReadingPassage(
    id = id,
    title = title,
    content = content,
    language = ReadingLanguage.fromCode(languageCode),
    proficiencyLevel = ProficiencyLevel.fromId(proficiencyLevelId),
    source = runCatching { PassageSource.valueOf(source) }.getOrDefault(PassageSource.CUSTOM),
    topic = topic,
    isBookmarked = isBookmarked,
    scrollPosition = scrollPosition,
    lastOpenedAtMs = lastOpenedAtMs,
    createdAtMs = createdAtMs,
    updatedAtMs = updatedAtMs,
    syncState = runCatching { SyncState.valueOf(syncState) }.getOrDefault(SyncState.LOCAL_ONLY),
    remoteId = remoteId
)

private fun ReadingPassage.toEntity() = ReadingPassageEntity(
    id = id,
    title = title,
    content = content,
    languageCode = language.code,
    proficiencyLevelId = proficiencyLevel.id,
    source = source.name,
    topic = topic,
    isBookmarked = isBookmarked,
    scrollPosition = scrollPosition,
    lastOpenedAtMs = lastOpenedAtMs,
    createdAtMs = createdAtMs,
    updatedAtMs = updatedAtMs,
    syncState = syncState.name,
    remoteId = remoteId
)

private fun VocabularyEntity.toDomain() = VocabularyItem(
    id = id,
    word = word,
    reading = reading,
    meaning = meaning,
    partOfSpeech = partOfSpeech,
    language = ReadingLanguage.fromCode(languageCode),
    passageId = passageId,
    passageTitle = passageTitle,
    savedAtMs = savedAtMs,
    syncState = runCatching { SyncState.valueOf(syncState) }.getOrDefault(SyncState.LOCAL_ONLY),
    remoteId = remoteId
)

private fun VocabularyItem.toEntity() = VocabularyEntity(
    id = id,
    word = word.trim(),
    reading = reading,
    meaning = meaning,
    partOfSpeech = partOfSpeech,
    languageCode = language.code,
    passageId = passageId,
    passageTitle = passageTitle,
    savedAtMs = savedAtMs,
    syncState = syncState.name,
    remoteId = remoteId
)
