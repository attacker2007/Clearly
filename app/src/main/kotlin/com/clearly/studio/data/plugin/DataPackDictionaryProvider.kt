package com.clearly.studio.data.plugin

import com.clearly.studio.domain.model.DictionaryEntry
import com.clearly.studio.domain.model.DictionarySense
import com.clearly.studio.domain.model.DictionarySource
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.provider.DictionaryProvider
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

@Serializable
data class DictionaryPackTermJson(
    val word: String,
    val reading: String? = null,
    val phonetic: String? = null,
    val kanjiInfo: String? = null,
    val pos: String = "",
    val definition: String,
    val example: String? = null
)

@Serializable
data class DictionaryPackJson(
    val packVersion: String = "1.0.0",
    val language: String = "ja",
    val providerName: String = "Dictionary Pack",
    val entries: List<DictionaryPackTermJson> = emptyList()
)

/**
 * Dynamic offline dictionary provider backed by downloadable plugin data packs
 * or user-imported glossaries (JSON, Yomitan term_bank JSON, CSV, TSV).
 */
class DataPackDictionaryProvider(
    override val id: String,
    override val displayName: String,
    override val supportedLanguages: Set<ReadingLanguage>,
    entries: List<DictionaryEntry> = emptyList()
) : DictionaryProvider {
    override val isOnline: Boolean = false

    @Volatile
    private var index: Map<String, DictionaryEntry> = buildIndex(entries)

    fun replaceEntries(entries: List<DictionaryEntry>) {
        index = buildIndex(entries)
    }

    fun entryCount(): Int = index.size

    override suspend fun lookup(
        word: String,
        language: ReadingLanguage,
        contextSnippet: String?
    ): DictionaryEntry? {
        val cleaned = word.trim()
        if (cleaned.isEmpty()) return null
        return index[cleaned] ?: index[cleaned.lowercase()]
    }

    private fun buildIndex(entries: List<DictionaryEntry>): Map<String, DictionaryEntry> {
        val map = LinkedHashMap<String, DictionaryEntry>()
        for (entry in entries) {
            map[entry.headword] = entry
            map[entry.headword.lowercase()] = entry
            entry.readingKana?.takeIf { it.isNotBlank() }?.let { reading ->
                if (!map.containsKey(reading)) map[reading] = entry
            }
        }
        return map
    }

    companion object {
        fun parseClearlyPackJson(
            rawJson: String,
            providerId: String,
            json: Json
        ): Pair<String, List<DictionaryEntry>>? {
            val pack = runCatching { json.decodeFromString<DictionaryPackJson>(rawJson) }.getOrNull()
                ?: return null
            val lang = ReadingLanguage.fromCode(pack.language)
            val list = pack.entries.map { term ->
                DictionaryEntry(
                    query = term.word,
                    headword = term.word,
                    language = lang,
                    phonetic = term.phonetic,
                    readingKana = term.reading,
                    kanjiInfo = term.kanjiInfo,
                    senses = listOf(
                        DictionarySense(
                            partOfSpeech = term.pos,
                            definition = term.definition,
                            example = term.example
                        )
                    ),
                    source = DictionarySource.PLUGIN,
                    providerId = providerId,
                    providerName = pack.providerName
                )
            }
            return pack.providerName to list
        }

        /**
         * Parses user-imported glossary text in any of:
         * - Clearly DictionaryPackJson (`{"entries":[...]}`)
         * - Yomitan `term_bank_*.json` array (`[["word","reading","pos","",0,["def1","def2"],...], ...]`)
         * - TSV / CSV (`word\tmeaning[\treading\tpos]`)
         */
        fun parseCustomGlossary(
            rawContent: String,
            providerId: String,
            providerName: String,
            defaultLanguage: ReadingLanguage,
            json: Json
        ): List<DictionaryEntry> {
            val trimmed = rawContent.trim()
            if (trimmed.isEmpty()) return emptyList()

            // 1. Clearly JSON pack
            if (trimmed.startsWith("{")) {
                parseClearlyPackJson(trimmed, providerId, json)?.let { return it.second }
            }

            // 2. Yomitan term_bank JSON array
            if (trimmed.startsWith("[")) {
                val root = runCatching { json.parseToJsonElement(trimmed) }.getOrNull() as? JsonArray
                if (root != null) {
                    val parsed = root.mapNotNull { el ->
                        val row = el as? JsonArray ?: return@mapNotNull null
                        val term = row.getOrNull(0)?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                        if (term.isEmpty()) return@mapNotNull null
                        val reading = row.getOrNull(1)?.jsonPrimitive?.contentOrNull?.trim()?.ifBlank { null }
                        val pos = row.getOrNull(2)?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                        val defsEl = row.getOrNull(5)
                        val defs = when (defsEl) {
                            is JsonArray -> defsEl.mapNotNull { it.jsonPrimitive.contentOrNull }.joinToString("; ")
                            else -> defsEl?.jsonPrimitive?.contentOrNull.orEmpty()
                        }
                        if (defs.isBlank()) return@mapNotNull null
                        DictionaryEntry(
                            query = term,
                            headword = term,
                            language = defaultLanguage,
                            readingKana = reading,
                            senses = listOf(DictionarySense(partOfSpeech = pos, definition = defs)),
                            source = DictionarySource.PLUGIN,
                            providerId = providerId,
                            providerName = providerName
                        )
                    }
                    if (parsed.isNotEmpty()) return parsed
                }
            }

            // 3. TSV / CSV lines
            val entries = mutableListOf<DictionaryEntry>()
            trimmed.lineSequence().forEach { line ->
                val l = line.trim()
                if (l.isEmpty() || l.startsWith("#")) return@forEach
                val parts = if (l.contains('\t')) l.split('\t') else l.split(',')
                if (parts.size < 2) return@forEach
                val word = parts[0].trim().trim('"')
                val meaning = parts[1].trim().trim('"')
                if (word.isEmpty() || meaning.isEmpty()) return@forEach
                if (word.equals("word", ignoreCase = true) && meaning.equals("meaning", ignoreCase = true)) {
                    return@forEach
                }
                val reading = parts.getOrNull(2)?.trim()?.trim('"')?.ifBlank { null }
                val pos = parts.getOrNull(3)?.trim()?.trim('"').orEmpty()
                entries.add(
                    DictionaryEntry(
                        query = word,
                        headword = word,
                        language = defaultLanguage,
                        readingKana = reading,
                        senses = listOf(DictionarySense(partOfSpeech = pos, definition = meaning)),
                        source = DictionarySource.PLUGIN,
                        providerId = providerId,
                        providerName = providerName
                    )
                )
            }
            return entries
        }
    }
}
