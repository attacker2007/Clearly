package com.clearly.studio.dictionary

import com.clearly.studio.data.dictionary.CompositeDictionaryRepository
import com.clearly.studio.data.dictionary.FreeDictionaryApiProvider
import com.clearly.studio.data.dictionary.JishoDictionaryApiProvider
import com.clearly.studio.data.dictionary.OfflineStarterDictionaryProvider
import com.clearly.studio.data.local.db.DictionaryCacheDao
import com.clearly.studio.data.local.db.DictionaryCacheEntity
import com.clearly.studio.domain.model.DictionaryLookupResult
import com.clearly.studio.domain.model.DictionarySource
import com.clearly.studio.domain.model.ReadingLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DictionaryProvidersTest {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Test
    fun freeDictionaryParsesPhoneticDefinitionSynonymsAndAntonyms() {
        val sampleJson = """
            [
              {
                "word": "resilient",
                "phonetic": "/rɪˈzɪl.jənt/",
                "meanings": [
                  {
                    "partOfSpeech": "adjective",
                    "synonyms": ["robust", "tough"],
                    "antonyms": ["fragile"],
                    "definitions": [
                      {
                        "definition": "Able to recover quickly from difficulties.",
                        "example": "A resilient system recovers gracefully."
                      }
                    ]
                  }
                ]
              }
            ]
        """.trimIndent()

        val provider = FreeDictionaryApiProvider(OkHttpClient(), json)
        val entry = provider.parseResponse("resilient", sampleJson)

        assertNotNull(entry)
        assertEquals("resilient", entry!!.headword)
        assertEquals("/rɪˈzɪl.jənt/", entry.phonetic)
        assertEquals("adjective", entry.senses.first().partOfSpeech)
        assertTrue(entry.senses.first().synonyms.contains("robust"))
        assertTrue(entry.senses.first().antonyms.contains("fragile"))
    }

    @Test
    fun jishoParsesReadingKanjiAndEnglishDefinitions() {
        val sampleJson = """
            {
              "data": [
                {
                  "jlpt": ["jlpt-n3"],
                  "japanese": [
                    { "word": "技術", "reading": "ぎじゅつ" }
                  ],
                  "senses": [
                    {
                      "english_definitions": ["technology", "engineering"],
                      "parts_of_speech": ["Noun"]
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val provider = JishoDictionaryApiProvider(OkHttpClient(), json)
        val entry = provider.parseResponse("技術", sampleJson)

        assertNotNull(entry)
        assertEquals("技術", entry!!.headword)
        assertEquals("ぎじゅつ", entry.readingKana)
        assertTrue(entry.kanjiInfo!!.contains("JLPT N3"))
        assertTrue(entry.senses.first().definition.contains("technology"))
    }

    @Test
    fun compositeRepositoryFindsStarterOfflineAndCachesResult() = runTest {
        val fakeDao = FakeDictionaryCacheDao()
        val repo = CompositeDictionaryRepository(
            cacheDao = fakeDao,
            offlineProviders = listOf(OfflineStarterDictionaryProvider()),
            onlineProviders = emptyList(),
            json = json
        )

        val first = repo.lookup("semiconductor", ReadingLanguage.ENGLISH, allowOnline = false)
        assertTrue(first is DictionaryLookupResult.Found)
        assertEquals(DictionarySource.OFFLINE_STARTER, (first as DictionaryLookupResult.Found).entry.source)

        // Second lookup hits Room cache
        val second = repo.lookup("semiconductor", ReadingLanguage.ENGLISH, allowOnline = false)
        assertTrue(second is DictionaryLookupResult.Found)
        assertEquals(DictionarySource.OFFLINE_CACHE, (second as DictionaryLookupResult.Found).entry.source)

        // Unknown word offline returns NotFound without error
        val missing = repo.lookup("nonexistentwordxyz", ReadingLanguage.ENGLISH, allowOnline = false)
        assertTrue(missing is DictionaryLookupResult.NotFound)
    }

    private class FakeDictionaryCacheDao : DictionaryCacheDao {
        private val items = MutableStateFlow<List<DictionaryCacheEntity>>(emptyList())

        override suspend fun find(normalizedQuery: String, languageCode: String): DictionaryCacheEntity? =
            items.value.firstOrNull { it.normalizedQuery == normalizedQuery && it.languageCode == languageCode }

        override fun observeRecent(limit: Int): Flow<List<DictionaryCacheEntity>> =
            items.map { it.take(limit) }

        override suspend fun upsert(entity: DictionaryCacheEntity): Long {
            items.value = items.value.filterNot {
                it.normalizedQuery == entity.normalizedQuery && it.languageCode == entity.languageCode
            } + entity.copy(id = (items.value.size + 1).toLong())
            return items.value.size.toLong()
        }

        override suspend fun clearAll() {
            items.value = emptyList()
        }

        override suspend fun count(): Int = items.value.size
    }
}
