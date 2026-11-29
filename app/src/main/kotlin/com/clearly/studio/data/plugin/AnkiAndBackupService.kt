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
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtMs: Long = System.currentTimeMillis(),
    val passages: List<BackupPassageDto> = emptyList(),
    val vocabulary: List<BackupVocabDto> = emptyList(),
    val installedPlugins: List<InstalledPluginRecord> = emptyList()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

sealed interface BackupParseOutcome {
    data class Success(
        val archive: ClearlyBackupArchive,
        val warnings: List<String> = emptyList()
    ) : BackupParseOutcome

    data class Error(val reason: String) : BackupParseOutcome
}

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
        (parseAndValidateBackup(rawJson, json) as? BackupParseOutcome.Success)?.archive

    fun parseAndValidateBackup(rawJson: String, json: Json): BackupParseOutcome {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return BackupParseOutcome.Error("Backup file is empty.")
        }
        if (!trimmed.startsWith("{")) {
            return BackupParseOutcome.Error("File is not a valid JSON backup archive.")
        }

        val parsed = runCatching { json.decodeFromString<ClearlyBackupArchive>(trimmed) }
            .getOrElse { ex ->
                return BackupParseOutcome.Error(
                    "Could not parse backup archive: ${ex.localizedMessage ?: "malformed JSON"}."
                )
            }

        val warnings = mutableListOf<String>()
        if (parsed.schemaVersion > ClearlyBackupArchive.CURRENT_SCHEMA_VERSION) {
            warnings.add(
                "Backup uses a newer schema (v${parsed.schemaVersion}); some newer fields may be skipped."
            )
        } else if (parsed.schemaVersion < 1) {
            warnings.add("Legacy backup schema detected (v${parsed.schemaVersion}); migrated using safe defaults.")
        }

        val validPassages = mutableListOf<BackupPassageDto>()
        var invalidPassageCount = 0
        val unknownLanguages = mutableSetOf<String>()
        parsed.passages.forEach { dto ->
            if (dto.title.isBlank() || dto.content.isBlank()) {
                invalidPassageCount++
            } else {
                if (ReadingLanguage.fromCodeOrNull(dto.languageCode) == null) {
                    unknownLanguages.add(dto.languageCode)
                }
                validPassages.add(dto)
            }
        }
        if (invalidPassageCount > 0) {
            warnings.add("Skipped $invalidPassageCount incomplete passage(s) with missing title or content.")
        }

        val validVocab = mutableListOf<BackupVocabDto>()
        var invalidVocabCount = 0
        parsed.vocabulary.forEach { dto ->
            if (dto.word.isBlank() || dto.meaning.isBlank()) {
                invalidVocabCount++
            } else {
                if (ReadingLanguage.fromCodeOrNull(dto.languageCode) == null) {
                    unknownLanguages.add(dto.languageCode)
                }
                validVocab.add(dto)
            }
        }
        if (invalidVocabCount > 0) {
            warnings.add("Skipped $invalidVocabCount incomplete vocabulary item(s).")
        }

        if (unknownLanguages.isNotEmpty()) {
            warnings.add(
                "Unrecognized language code(s) (${unknownLanguages.joinToString(", ")}) defaulted to English."
            )
        }

        if (validPassages.isEmpty() && validVocab.isEmpty() && parsed.installedPlugins.isEmpty()) {
            return BackupParseOutcome.Error("Backup archive contains no restorable passages, vocabulary, or plugins.")
        }

        return BackupParseOutcome.Success(
            archive = parsed.copy(passages = validPassages, vocabulary = validVocab),
            warnings = warnings
        )
    }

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
