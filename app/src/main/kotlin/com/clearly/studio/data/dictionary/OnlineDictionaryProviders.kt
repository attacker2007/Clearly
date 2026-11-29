package com.clearly.studio.data.dictionary

import com.clearly.studio.data.local.db.DictionaryCacheDao
import com.clearly.studio.data.local.db.DictionaryCacheEntity
import com.clearly.studio.domain.model.DictionaryEntry
import com.clearly.studio.domain.model.DictionaryLookupResult
import com.clearly.studio.domain.model.DictionarySense
import com.clearly.studio.domain.model.DictionarySource
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.provider.DictionaryProvider
import com.clearly.studio.domain.repository.DictionaryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class FreeDictionaryApiProvider(
    private val httpClient: OkHttpClient,
    private val json: Json
) : DictionaryProvider {
    override val isOnline: Boolean = true

    override fun supports(language: ReadingLanguage): Boolean = language == ReadingLanguage.ENGLISH

    override suspend fun lookup(word: String, language: ReadingLanguage): DictionaryEntry? =
        withContext(Dispatchers.IO) {
            val encoded = URLEncoder.encode(word.trim().lowercase(), StandardCharsets.UTF_8.name())
            val request = Request.Builder()
                .url("https://api.dictionaryapi.dev/api/v2/entries/en/$encoded")
                .header("Accept", "application/json")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body?.string() ?: return@withContext null
                parseResponse(word, body)
            }
        }

    internal fun parseResponse(query: String, rawJson: String): DictionaryEntry? {
        val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() as? JsonArray ?: return null
        val first = root.firstOrNull() as? JsonObject ?: return null

        val headword = first["word"]?.jsonPrimitive?.contentOrNull ?: query
        val phonetic = first["phonetic"]?.jsonPrimitive?.contentOrNull
            ?: first["phonetics"]?.jsonArray
                ?.mapNotNull { (it as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull }
                ?.firstOrNull { it.isNotBlank() }

        val senses = mutableListOf<DictionarySense>()
        val meanings = first["meanings"]?.jsonArray ?: emptyList()
        for (meaningEl in meanings) {
            val meaningObj = meaningEl as? JsonObject ?: continue
            val pos = meaningObj["partOfSpeech"]?.jsonPrimitive?.contentOrNull ?: ""
            val meaningSynonyms = meaningObj["synonyms"]?.jsonArray
                ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                ?.distinct()
                ?.take(6)
                ?: emptyList()
            val meaningAntonyms = meaningObj["antonyms"]?.jsonArray
                ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                ?.distinct()
                ?.take(6)
                ?: emptyList()

            val definitions = meaningObj["definitions"]?.jsonArray ?: emptyList()
            for (defEl in definitions.take(3)) {
                val defObj = defEl as? JsonObject ?: continue
                val defText = defObj["definition"]?.jsonPrimitive?.contentOrNull ?: continue
                val example = defObj["example"]?.jsonPrimitive?.contentOrNull
                val defSyns = defObj["synonyms"]?.jsonArray
                    ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                    ?: emptyList()
                val defAnts = defObj["antonyms"]?.jsonArray
                    ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                    ?: emptyList()

                senses.add(
                    DictionarySense(
                        partOfSpeech = pos,
                        definition = defText,
                        example = example,
                        synonyms = (defSyns + meaningSynonyms).distinct().take(6),
                        antonyms = (defAnts + meaningAntonyms).distinct().take(6)
                    )
                )
            }
        }

        if (senses.isEmpty()) return null
        return DictionaryEntry(
            query = query,
            headword = headword,
            language = ReadingLanguage.ENGLISH,
            phonetic = phonetic,
            senses = senses,
            source = DictionarySource.ONLINE_FREE_DICTIONARY
        )
    }
}

class JishoDictionaryApiProvider(
    private val httpClient: OkHttpClient,
    private val json: Json
) : DictionaryProvider {
    override val isOnline: Boolean = true

    override fun supports(language: ReadingLanguage): Boolean = language == ReadingLanguage.JAPANESE

    override suspend fun lookup(word: String, language: ReadingLanguage): DictionaryEntry? =
        withContext(Dispatchers.IO) {
            val encoded = URLEncoder.encode(word.trim(), StandardCharsets.UTF_8.name())
            val request = Request.Builder()
                .url("https://jisho.org/api/v1/search/words?keyword=$encoded")
                .header("Accept", "application/json")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body?.string() ?: return@withContext null
                parseResponse(word, body)
            }
        }

    internal fun parseResponse(query: String, rawJson: String): DictionaryEntry? {
        val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() as? JsonObject ?: return null
        val data = root["data"]?.jsonArray ?: return null
        val first = data.firstOrNull() as? JsonObject ?: return null

        val japaneseForms = first["japanese"]?.jsonArray ?: emptyList()
        val firstForm = japaneseForms.firstOrNull() as? JsonObject
        val kanjiWord = firstForm?.get("word")?.jsonPrimitive?.contentOrNull
        val reading = firstForm?.get("reading")?.jsonPrimitive?.contentOrNull
        val headword = kanjiWord ?: reading ?: query

        val jlptTags = first["jlpt"]?.jsonArray
            ?.mapNotNull { it.jsonPrimitive.contentOrNull?.uppercase()?.replace("JLPT-", "JLPT ") }
            ?: emptyList()
        val otherForms = japaneseForms.drop(1).mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            obj["word"]?.jsonPrimitive?.contentOrNull ?: obj["reading"]?.jsonPrimitive?.contentOrNull
        }.distinct().take(3)

        val kanjiNotes = buildList {
            if (!kanjiWord.isNullOrBlank()) {
                val kanjiChars = kanjiWord.filter { it.code in 0x4E00..0x9FFF }
                if (kanjiChars.isNotEmpty()) add("Kanji: $kanjiChars")
            }
            if (jlptTags.isNotEmpty()) add(jlptTags.joinToString(", "))
            if (otherForms.isNotEmpty()) add("Forms: ${otherForms.joinToString(", ")}")
        }.joinToString(" · ").ifBlank { null }

        val senses = mutableListOf<DictionarySense>()
        val rawSenses = first["senses"]?.jsonArray ?: emptyList()
        for (senseEl in rawSenses.take(4)) {
            val senseObj = senseEl as? JsonObject ?: continue
            val defs = senseObj["english_definitions"]?.jsonArray
                ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                ?.joinToString("; ")
                ?: continue
            val pos = senseObj["parts_of_speech"]?.jsonArray
                ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                ?.take(2)
                ?.joinToString(", ")
                ?: ""
            senses.add(
                DictionarySense(
                    partOfSpeech = pos,
                    definition = defs
                )
            )
        }

        if (senses.isEmpty()) return null
        return DictionaryEntry(
            query = query,
            headword = headword,
            language = ReadingLanguage.JAPANESE,
            readingKana = reading,
            kanjiInfo = kanjiNotes,
            senses = senses,
            source = DictionarySource.ONLINE_JISHO
        )
    }
}

class CompositeDictionaryRepository(
    private val cacheDao: DictionaryCacheDao,
    private val offlineProviders: List<DictionaryProvider>,
    private val onlineProviders: List<DictionaryProvider>,
    private val json: Json
) : DictionaryRepository {

    override suspend fun lookup(
        word: String,
        language: ReadingLanguage,
        allowOnline: Boolean
    ): DictionaryLookupResult {
        val cleaned = word.trim()
        if (cleaned.isEmpty()) {
            return DictionaryLookupResult.NotFound(query = "", searchedOnline = false)
        }
        val normalized = if (language == ReadingLanguage.ENGLISH) cleaned.lowercase() else cleaned

        // 1. Check local Room cache first (instant offline)
        cacheDao.find(normalized, language.code)?.let { cached ->
            return DictionaryLookupResult.Found(cached.toDomain(json))
        }

        // 2. Check bundled offline starter providers
        for (provider in offlineProviders) {
            if (!provider.supports(language)) continue
            val hit = runCatching { provider.lookup(cleaned, language) }.getOrNull()
            if (hit != null) {
                cacheEntry(normalized, hit)
                return DictionaryLookupResult.Found(hit)
            }
        }

        // 3. Fallback to online providers if enabled
        if (!allowOnline) {
            return DictionaryLookupResult.NotFound(
                query = cleaned,
                searchedOnline = false,
                offlineNote = "Offline mode: word not in local cache or starter lexicon."
            )
        }

        var hadNetworkError = false
        for (provider in onlineProviders) {
            if (!provider.supports(language)) continue
            try {
                val hit = provider.lookup(cleaned, language)
                if (hit != null) {
                    cacheEntry(normalized, hit)
                    return DictionaryLookupResult.Found(hit)
                }
            } catch (_: IOException) {
                hadNetworkError = true
            } catch (_: Exception) {
                hadNetworkError = true
            }
        }

        return if (hadNetworkError) {
            DictionaryLookupResult.Error(
                query = cleaned,
                message = "Unable to reach the online dictionary. Check your internet connection.",
                isOffline = true
            )
        } else {
            DictionaryLookupResult.NotFound(query = cleaned, searchedOnline = true)
        }
    }

    override fun observeRecentLookups(limit: Int): Flow<List<DictionaryEntry>> =
        cacheDao.observeRecent(limit).map { list -> list.map { it.toDomain(json) } }

    override suspend fun clearCache() {
        cacheDao.clearAll()
    }

    private suspend fun cacheEntry(normalizedQuery: String, entry: DictionaryEntry) {
        cacheDao.upsert(
            DictionaryCacheEntity(
                normalizedQuery = normalizedQuery,
                headword = entry.headword,
                languageCode = entry.language.code,
                phonetic = entry.phonetic,
                readingKana = entry.readingKana,
                kanjiInfo = entry.kanjiInfo,
                sensesJson = json.encodeToString(entry.senses),
                source = entry.source.name,
                lookedUpAtMs = System.currentTimeMillis()
            )
        )
    }

    private fun DictionaryCacheEntity.toDomain(json: Json): DictionaryEntry {
        val senses = runCatching {
            json.decodeFromString<List<DictionarySense>>(sensesJson)
        }.getOrDefault(emptyList())
        return DictionaryEntry(
            query = normalizedQuery,
            headword = headword,
            language = ReadingLanguage.fromCode(languageCode),
            phonetic = phonetic,
            readingKana = readingKana,
            kanjiInfo = kanjiInfo,
            senses = senses,
            source = DictionarySource.OFFLINE_CACHE,
            lookedUpAtMs = lookedUpAtMs
        )
    }
}
