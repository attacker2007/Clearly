package com.clearly.studio.data.dictionary

import com.clearly.studio.data.local.db.DictionaryCacheDao
import com.clearly.studio.data.local.db.DictionaryCacheEntity
import com.clearly.studio.domain.model.DictionaryEntry
import com.clearly.studio.domain.model.DictionaryLookupResult
import com.clearly.studio.domain.model.DictionarySense
import com.clearly.studio.domain.model.DictionarySource
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.model.TranslationResult
import com.clearly.studio.domain.provider.DictionaryProvider
import com.clearly.studio.domain.provider.TranslationProvider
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
    override val id: String = PROVIDER_ID
    override val displayName: String = "Free Dictionary (EN)"
    override val isOnline: Boolean = true
    override val supportedLanguages: Set<ReadingLanguage> = setOf(ReadingLanguage.ENGLISH)

    override suspend fun lookup(
        word: String,
        language: ReadingLanguage,
        contextSnippet: String?
    ): DictionaryEntry? =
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
            source = DictionarySource.ONLINE_FREE_DICTIONARY,
            providerId = id,
            providerName = displayName
        )
    }

    companion object {
        const val PROVIDER_ID = "free_dictionary"
    }
}

class JishoDictionaryApiProvider(
    private val httpClient: OkHttpClient,
    private val json: Json
) : DictionaryProvider {
    override val id: String = PROVIDER_ID
    override val displayName: String = "Jisho (JA → EN)"
    override val isOnline: Boolean = true
    override val supportedLanguages: Set<ReadingLanguage> = setOf(ReadingLanguage.JAPANESE)

    override suspend fun lookup(
        word: String,
        language: ReadingLanguage,
        contextSnippet: String?
    ): DictionaryEntry? =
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
            source = DictionarySource.ONLINE_JISHO,
            providerId = id,
            providerName = displayName
        )
    }

    companion object {
        const val PROVIDER_ID = "jisho"
    }
}

/**
 * Multi-language online dictionary backed by Wiktionary REST API.
 * Supports English, Japanese, Spanish, French, and future ReadingLanguages.
 */
class WiktionaryDictionaryApiProvider(
    private val httpClient: OkHttpClient,
    private val json: Json
) : DictionaryProvider {
    override val id: String = PROVIDER_ID
    override val displayName: String = "Wiktionary (Multi-language)"
    override val isOnline: Boolean = true
    override val supportedLanguages: Set<ReadingLanguage> = ReadingLanguage.entries.toSet()

    private val htmlTagRegex = Regex("<[^>]+>")

    override suspend fun lookup(
        word: String,
        language: ReadingLanguage,
        contextSnippet: String?
    ): DictionaryEntry? = withContext(Dispatchers.IO) {
        val cleaned = word.trim()
        val encoded = URLEncoder.encode(cleaned, StandardCharsets.UTF_8.name()).replace("+", "%20")
        val request = Request.Builder()
            .url("https://en.wiktionary.org/api/rest_v1/page/definition/$encoded")
            .header("Accept", "application/json")
            .header("User-Agent", "ClearlyStudio/0.2 (Android)")
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext null
            val body = response.body?.string() ?: return@withContext null
            parseResponse(cleaned, language, body)
        }
    }

    internal fun parseResponse(
        query: String,
        language: ReadingLanguage,
        rawJson: String
    ): DictionaryEntry? {
        val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() as? JsonObject ?: return null
        val langEntries = root[language.code]?.jsonArray
            ?: root["en"]?.jsonArray
            ?: return null

        val senses = mutableListOf<DictionarySense>()
        for (entryEl in langEntries.take(3)) {
            val entryObj = entryEl as? JsonObject ?: continue
            val pos = entryObj["partOfSpeech"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val defs = entryObj["definitions"]?.jsonArray ?: continue
            for (defEl in defs.take(2)) {
                val defObj = defEl as? JsonObject ?: continue
                val rawDef = defObj["definition"]?.jsonPrimitive?.contentOrNull ?: continue
                val cleanDef = rawDef.replace(htmlTagRegex, "").replace("&nbsp;", " ").trim()
                if (cleanDef.isBlank()) continue
                val example = defObj["examples"]?.jsonArray
                    ?.firstOrNull()?.jsonPrimitive?.contentOrNull
                    ?.replace(htmlTagRegex, "")
                    ?.trim()
                senses.add(
                    DictionarySense(
                        partOfSpeech = pos,
                        definition = cleanDef,
                        example = example
                    )
                )
            }
        }

        if (senses.isEmpty()) return null
        return DictionaryEntry(
            query = query,
            headword = query,
            language = language,
            senses = senses,
            source = DictionarySource.ONLINE_WIKTIONARY,
            providerId = id,
            providerName = displayName
        )
    }

    companion object {
        const val PROVIDER_ID = "wiktionary"
    }
}

/**
 * Cross-language translation provider using MyMemory public translation API.
 * Translates words or phrases from any reading language to the user's main language.
 */
class MyMemoryTranslationProvider(
    private val httpClient: OkHttpClient,
    private val json: Json
) : TranslationProvider {
    override val id: String = PROVIDER_ID
    override val displayName: String = "MyMemory Translate"

    override suspend fun translate(
        text: String,
        sourceLanguage: ReadingLanguage,
        targetLanguage: ReadingLanguage
    ): TranslationResult? = withContext(Dispatchers.IO) {
        if (sourceLanguage == targetLanguage || text.isBlank()) return@withContext null
        val encoded = URLEncoder.encode(text.trim(), StandardCharsets.UTF_8.name())
        val langPair = "${sourceLanguage.code}|${targetLanguage.code}"
        val request = Request.Builder()
            .url("https://api.mymemory.translated.net/get?q=$encoded&langpair=$langPair")
            .header("Accept", "application/json")
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext null
            val body = response.body?.string() ?: return@withContext null
            parseResponse(text.trim(), sourceLanguage, targetLanguage, body)
        }
    }

    internal fun parseResponse(
        sourceText: String,
        sourceLanguage: ReadingLanguage,
        targetLanguage: ReadingLanguage,
        rawJson: String
    ): TranslationResult? {
        val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() as? JsonObject ?: return null
        val translated = root["responseData"]?.jsonObject
            ?.get("translatedText")?.jsonPrimitive?.contentOrNull
            ?.trim()
            ?.takeIf { it.isNotBlank() && !it.equals(sourceText, ignoreCase = true) }
            ?: return null

        return TranslationResult(
            sourceText = sourceText,
            translatedText = translated,
            sourceLanguage = sourceLanguage,
            targetLanguage = targetLanguage,
            providerName = displayName
        )
    }

    companion object {
        const val PROVIDER_ID = "mymemory_translate"
    }
}

class CompositeDictionaryRepository(
    private val cacheDao: DictionaryCacheDao,
    private val offlineProviders: List<DictionaryProvider>,
    private val onlineProviders: List<DictionaryProvider>,
    private val json: Json,
    private val translationProvider: TranslationProvider? = null,
    private val dynamicOfflineProviders: () -> List<DictionaryProvider> = { emptyList() }
) : DictionaryRepository {

    override fun availableProviders(): List<DictionaryProvider> =
        (offlineProviders + dynamicOfflineProviders() + onlineProviders).distinctBy { it.id }

    override suspend fun lookup(
        word: String,
        language: ReadingLanguage,
        allowOnline: Boolean,
        contextSnippet: String?,
        enabledProviderIds: Set<String>,
        defaultProviderId: String?,
        targetLanguage: ReadingLanguage?
    ): DictionaryLookupResult {
        val cleaned = word.trim()
        if (cleaned.isEmpty()) {
            return DictionaryLookupResult.NotFound(query = "", searchedOnline = false)
        }
        val normalized = if (language == ReadingLanguage.JAPANESE) cleaned else cleaned.lowercase()

        val dynamicProviders = dynamicOfflineProviders()
        val combinedOffline = (offlineProviders + dynamicProviders).distinctBy { it.id }
        val effectiveEnabled = if (enabledProviderIds.isEmpty()) {
            emptySet()
        } else {
            enabledProviderIds + dynamicProviders.map { it.id }
        }
        val allOffline = filterAndOrder(combinedOffline, language, effectiveEnabled, defaultProviderId)
        val allOnline = filterAndOrder(onlineProviders, language, effectiveEnabled, defaultProviderId)

        val collected = mutableListOf<DictionaryEntry>()
        val seenProviderIds = mutableSetOf<String>()

        // 1. Check context-aware abbreviation providers first (since ranking depends on current passage context)
        val contextSensitiveProviders = allOffline.filter { it.id == ContextAwareAbbreviationProvider.PROVIDER_ID }
        val staticOfflineProviders = allOffline.filterNot { it.id == ContextAwareAbbreviationProvider.PROVIDER_ID }

        for (provider in contextSensitiveProviders) {
            val hit = runCatching { provider.lookup(cleaned, language, contextSnippet) }.getOrNull()
            if (hit != null && seenProviderIds.add(hit.providerId)) {
                collected.add(hit)
            }
        }

        // 2. Check local Room cache (instant offline reuse)
        val cachedEntity = cacheDao.find(normalized, language.code)
        if (cachedEntity != null) {
            val cachedEntry = cachedEntity.toDomain(json)
            if (seenProviderIds.add(cachedEntry.providerId)) {
                collected.add(cachedEntry)
            }
        } else {
            // 3. Check bundled static offline starter providers when not cached yet
            for (provider in staticOfflineProviders) {
                val hit = runCatching { provider.lookup(cleaned, language, contextSnippet) }.getOrNull()
                if (hit != null && seenProviderIds.add(hit.providerId)) {
                    collected.add(hit)
                }
            }
        }

        // If we got an instant offline/cache hit and online isn't enabled (or no additional online providers requested), return fast
        var hadNetworkError = false
        var searchedOnline = false
        if (allowOnline && allOnline.isNotEmpty()) {
            // Query enabled online providers (if default is online or multiple dictionaries are enabled)
            val shouldQueryOnline = collected.isEmpty() ||
                (defaultProviderId != null && allOnline.any { it.id == defaultProviderId }) ||
                allOnline.count { it.id in enabledProviderIds } > 1 ||
                (cachedEntity == null)

            if (shouldQueryOnline) {
                searchedOnline = true
                for (provider in allOnline) {
                    try {
                        val hit = provider.lookup(cleaned, language, contextSnippet)
                        if (hit != null && seenProviderIds.add(hit.providerId)) {
                            collected.add(hit)
                        }
                    } catch (_: IOException) {
                        hadNetworkError = true
                    } catch (_: Exception) {
                        hadNetworkError = true
                    }
                }
            }
        }

        // Cross-language translation when reading in a language different from the user's main language
        val translation = if (
            allowOnline &&
            translationProvider != null &&
            targetLanguage != null &&
            targetLanguage != language
        ) {
            runCatching {
                translationProvider?.translate(cleaned, language, targetLanguage)
            }.getOrNull()
        } else {
            null
        }

        if (collected.isNotEmpty()) {
            // Prioritize default dictionary first, then keep natural order
            val ordered = if (!defaultProviderId.isNullOrBlank()) {
                val primary = collected.filter { it.providerId == defaultProviderId }
                val rest = collected.filterNot { it.providerId == defaultProviderId }
                primary + rest
            } else {
                collected
            }

            val primaryEntry = ordered.first()
            if (primaryEntry.source != DictionarySource.OFFLINE_CACHE &&
                primaryEntry.source != DictionarySource.OFFLINE_ABBREVIATIONS
            ) {
                cacheEntry(normalized, primaryEntry)
            }

            return DictionaryLookupResult.Found(
                entry = primaryEntry,
                additionalEntries = ordered.drop(1),
                translation = translation
            )
        }

        // If no dictionary entry was found, but translation succeeded, surface it as a Found entry
        if (translation != null) {
            val transEntry = DictionaryEntry(
                query = cleaned,
                headword = cleaned,
                language = language,
                senses = listOf(
                    DictionarySense(
                        partOfSpeech = "translation · ${language.code.uppercase()} → ${targetLanguage!!.code.uppercase()}",
                        definition = translation.translatedText
                    )
                ),
                source = DictionarySource.ONLINE_TRANSLATION,
                providerId = translationProvider!!.id,
                providerName = translation.providerName
            )
            return DictionaryLookupResult.Found(
                entry = transEntry,
                translation = translation
            )
        }

        if (!allowOnline) {
            return DictionaryLookupResult.NotFound(
                query = cleaned,
                searchedOnline = false,
                offlineNote = "Offline mode: word not in local cache or starter lexicon."
            )
        }

        return if (hadNetworkError) {
            DictionaryLookupResult.Error(
                query = cleaned,
                message = "Unable to reach the online dictionary. Check your internet connection.",
                isOffline = true
            )
        } else {
            DictionaryLookupResult.NotFound(
                query = cleaned,
                searchedOnline = searchedOnline,
                translation = translation
            )
        }
    }

    private fun filterAndOrder(
        providers: List<DictionaryProvider>,
        language: ReadingLanguage,
        enabledProviderIds: Set<String>,
        defaultProviderId: String?
    ): List<DictionaryProvider> {
        val supported = providers.filter { provider ->
            provider.supports(language) &&
                (enabledProviderIds.isEmpty() || provider.id in enabledProviderIds)
        }
        if (defaultProviderId.isNullOrBlank()) return supported
        val defaultFirst = supported.filter { it.id == defaultProviderId }
        val others = supported.filterNot { it.id == defaultProviderId }
        return defaultFirst + others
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
            providerId = "offline_cache",
            providerName = "Offline Cache",
            lookedUpAtMs = lookedUpAtMs
        )
    }
}
