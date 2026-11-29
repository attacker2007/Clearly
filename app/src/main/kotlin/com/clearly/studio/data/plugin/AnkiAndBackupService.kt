package com.clearly.studio.data.plugin

import com.clearly.studio.domain.model.PassageSource
import com.clearly.studio.domain.model.ProficiencyLevel
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.model.ReadingPassage
import com.clearly.studio.domain.model.VocabularyItem
import com.clearly.studio.domain.plugin.InstalledPluginRecord
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class BackupPassageDto(
    val title: String,
    val content: String,
    val languageCode: String,
    val proficiencyLevelId: String,
    val source: String,
    val topic: String? = null,
    val isBookmarked: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class BackupVocabDto(
    val word: String,
    val reading: String? = null,
    val meaning: String,
    val partOfSpeech: String? = null,
    val languageCode: String,
    val passageTitle: String? = null,
    val savedAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class ClearlyBackupArchive(
    val schemaVersion: Int = 1,
    val exportedAtMs: Long = System.currentTimeMillis(),
    val passages: List<BackupPassageDto> = emptyList(),
    val vocabulary: List<BackupVocabDto> = emptyList(),
    val installedPlugins: List<InstalledPluginRecord> = emptyList()
)

object AnkiAndBackupService {

    /**
     * Generates an Anki-importable UTF-8 TSV file:
     * Column 1: Word | Column 2: Reading/IPA | Column 3: Meaning | Column 4: POS | Column 5: Tags
     */
    fun exportVocabularyToAnkiTsv(items: List<VocabularyItem>): String {
        val sb = StringBuilder()
        sb.appendLine("#separator:tab")
        sb.appendLine("#html:false")
        sb.appendLine("#columns:Word\tReading\tMeaning\tPartOfSpeech\tTags")
        items.forEach { item ->
            val word = sanitizeTab(item.word)
            val reading = sanitizeTab(item.reading.orEmpty())
            val meaning = sanitizeTab(item.meaning)
            val pos = sanitizeTab(item.partOfSpeech.orEmpty())
            val tag = "clearly ${item.language.code}"
            sb.appendLine("$word\t$reading\t$meaning\t$pos\t$tag")
        }
        return sb.toString()
    }

    fun exportBackupJson(
        passages: List<ReadingPassage>,
        vocabulary: List<VocabularyItem>,
        installedPlugins: List<InstalledPluginRecord>,
        json: Json
    ): String {
        val archive = ClearlyBackupArchive(
            passages = passages.map {
                BackupPassageDto(
                    title = it.title,
                    content = it.content,
                    languageCode = it.language.code,
                    proficiencyLevelId = it.proficiencyLevel.id,
                    source = it.source.name,
                    topic = it.topic,
                    isBookmarked = it.isBookmarked,
                    createdAtMs = it.createdAtMs
                )
            },
            vocabulary = vocabulary.map {
                BackupVocabDto(
                    word = it.word,
                    reading = it.reading,
                    meaning = it.meaning,
                    partOfSpeech = it.partOfSpeech,
                    languageCode = it.language.code,
                    passageTitle = it.passageTitle,
                    savedAtMs = it.savedAtMs
                )
            },
            installedPlugins = installedPlugins
        )
        return json.encodeToString(archive)
    }

    fun parseBackupJson(rawJson: String, json: Json): ClearlyBackupArchive? =
        runCatching { json.decodeFromString<ClearlyBackupArchive>(rawJson) }.getOrNull()

    fun BackupPassageDto.toDomain(): ReadingPassage = ReadingPassage(
        title = title,
        content = content,
        language = ReadingLanguage.fromCode(languageCode),
        proficiencyLevel = ProficiencyLevel.fromId(proficiencyLevelId),
        source = runCatching { PassageSource.valueOf(source) }.getOrDefault(PassageSource.CUSTOM),
        topic = topic,
        isBookmarked = isBookmarked,
        createdAtMs = createdAtMs,
        updatedAtMs = createdAtMs
    )

    fun BackupVocabDto.toDomain(): VocabularyItem = VocabularyItem(
        word = word,
        reading = reading,
        meaning = meaning,
        partOfSpeech = partOfSpeech,
        language = ReadingLanguage.fromCode(languageCode),
        passageTitle = passageTitle,
        savedAtMs = savedAtMs
    )

    private fun sanitizeTab(value: String): String =
        value.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim()
}
