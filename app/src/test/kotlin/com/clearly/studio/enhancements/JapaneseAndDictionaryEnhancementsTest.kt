package com.clearly.studio.enhancements

import com.clearly.studio.data.ai.TextSanitizer
import com.clearly.studio.data.dictionary.CompositeDictionaryRepository
import com.clearly.studio.data.dictionary.ContextAwareAbbreviationProvider
import com.clearly.studio.data.dictionary.OfflineStarterDictionaryProvider
import com.clearly.studio.data.local.db.DictionaryCacheDao
import com.clearly.studio.data.local.db.DictionaryCacheEntity
import com.clearly.studio.data.tokenizer.JapaneseDisplayMode
import com.clearly.studio.data.tokenizer.JapaneseScriptHelper
import com.clearly.studio.domain.language.LanguageRegistry
import com.clearly.studio.domain.model.DictionaryEntry
import com.clearly.studio.domain.model.DictionaryLookupResult
import com.clearly.studio.domain.model.DictionarySense
import com.clearly.studio.domain.model.DictionarySource
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.model.TranslationResult
import com.clearly.studio.domain.plugin.ClearlyPlugin
import com.clearly.studio.domain.plugin.PluginRegistry
import com.clearly.studio.domain.provider.DictionaryProvider
import com.clearly.studio.domain.provider.TranslationProvider
import com.clearly.studio.ui.theme.ThemeRegistry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JapaneseAndDictionaryEnhancementsTest {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Test
    fun textSanitizerDecodesLiteralAndDoubleEscapedJapaneseUnicode() {
        val escaped = """\u65e5\u672c\u8a9e\u306e\u5b66\u7fd2"""
        assertEquals("日本語の学習", TextSanitizer.sanitizeGeneratedText(escaped))

        val doubleEscaped = """\\u534a\\u5c0e\\u4f53"""
        assertEquals("半導体", TextSanitizer.sanitizeGeneratedText(doubleEscaped))
    }

    @Test
    fun japaneseScriptHelperSupportsFuriganaHiraganaKatakanaAndRomaji() {
        val sample = "日本語[にほんご]の学習[がくしゅう]は大切[たいせつ]です。"
        assertEquals("日本語の学習は大切です。", JapaneseScriptHelper.stripFurigana(sample))

        val segments = JapaneseScriptHelper.parseToRubySegments(sample)
        assertEquals("にほんご", segments.first { it.base == "日本語" }.reading)

        val hira = JapaneseScriptHelper.convertSegmentsToTokens(segments, JapaneseDisplayMode.HIRAGANA)
            .joinToString("") { it.text }
        assertTrue(hira.contains("にほんご"))
        assertTrue(hira.contains("がくしゅう"))

        val kata = JapaneseScriptHelper.convertSegmentsToTokens(segments, JapaneseDisplayMode.KATAKANA)
            .joinToString("") { it.text }
        assertTrue(kata.contains("ニホンゴ"))

        val romaji = JapaneseScriptHelper.convertSegmentsToTokens(segments, JapaneseDisplayMode.ROMAJI)
            .joinToString("") { it.text }
        assertTrue(romaji.contains("nihongo"))
        assertTrue(romaji.contains("gakushuu"))
    }

    @Test
    fun contextAwareAbbreviationRanksMeaningByPassageContext() = runTest {
        val provider = ContextAwareAbbreviationProvider()

        val aiContext = provider.lookup(
            word = "ML",
            language = ReadingLanguage.ENGLISH,
            contextSnippet = "Modern AI neural networks use ML models for data training."
        )
        assertNotNull(aiContext)
        assertTrue(aiContext!!.senses.first().definition.contains("Machine Learning"))

        val medContext = provider.lookup(
            word = "ML",
            language = ReadingLanguage.ENGLISH,
            contextSnippet = "Measure 5 mL of liquid solution for the patient dosage."
        )
        assertNotNull(medContext)
        assertTrue(medContext!!.senses.first().definition.contains("Milliliter"))
    }

    @Test
    fun multiDictionaryRespectsDefaultAndReturnsTranslation() = runTest {
        val fakeDao = InMemoryCacheDao()
        val dictA = FakeDictProvider("dict_a", "Dict A", "Meaning from A")
        val dictB = FakeDictProvider("dict_b", "Dict B", "Meaning from B")
        val fakeTranslator = object : TranslationProvider {
            override val id = "fake_trans"
            override val displayName = "Fake Translate"
            override suspend fun translate(
                text: String,
                sourceLanguage: ReadingLanguage,
                targetLanguage: ReadingLanguage
            ) = TranslationResult(text, "translated-$text", sourceLanguage, targetLanguage, displayName)
        }

        val repo = CompositeDictionaryRepository(
            cacheDao = fakeDao,
            offlineProviders = listOf(OfflineStarterDictionaryProvider()),
            onlineProviders = listOf(dictA, dictB),
            json = json,
            translationProvider = fakeTranslator
        )

        val result = repo.lookup(
            word = "hola",
            language = ReadingLanguage.SPANISH,
            allowOnline = true,
            enabledProviderIds = setOf("dict_a", "dict_b"),
            defaultProviderId = "dict_b",
            targetLanguage = ReadingLanguage.ENGLISH
        )

        assertTrue(result is DictionaryLookupResult.Found)
        val found = result as DictionaryLookupResult.Found
        assertEquals("dict_b", found.entry.providerId)
        assertEquals(2, found.allEntries.size)
        assertEquals("translated-hola", found.translation?.translatedText)
    }

    @Test
    fun registriesExposeBuiltInThemesLanguagesAndPlugins() {
        assertTrue(ThemeRegistry.all().size >= 3)
        // Base app starts with English only (no unwanted languages enabled by default)
        assertTrue(LanguageRegistry.enabledReadingLanguages.value.contains(ReadingLanguage.ENGLISH))
        assertTrue(LanguageRegistry.allReadingPacks().any { it.language == ReadingLanguage.ARABIC })

        // Enabling multiple language packs simultaneously exposes them for both UI & Text
        LanguageRegistry.enableLanguagePack(
            ReadingLanguage.JAPANESE,
            com.clearly.studio.domain.language.UiLanguageOption("ja", "日本語")
        )
        LanguageRegistry.enableLanguagePack(
            ReadingLanguage.ARABIC,
            com.clearly.studio.domain.language.UiLanguageOption("ar", "العربية", isRtl = true)
        )
        assertTrue(LanguageRegistry.allUiLanguages().any { it.tag == "ja" })
        assertTrue(LanguageRegistry.allUiLanguages().any { it.tag == "ar" })
        assertTrue(LanguageRegistry.isRtlLanguageTag("ar"))
        assertTrue(LanguageRegistry.enabledReadingLanguages.value.containsAll(
            listOf(ReadingLanguage.ENGLISH, ReadingLanguage.JAPANESE, ReadingLanguage.ARABIC)
        ))

        // Clean up back to default
        LanguageRegistry.disableLanguagePack(ReadingLanguage.JAPANESE, "ja")
        LanguageRegistry.disableLanguagePack(ReadingLanguage.ARABIC, "ar")

        val registry = PluginRegistry()
        registry.register(
            object : ClearlyPlugin {
                override val id = "test.plugin"
                override val name = "Test Plugin"
                override val version = "0.1.0"
                override val description = "Unit test plugin"
            }
        )
        assertEquals(1, registry.allPlugins().size)
    }

    private class FakeDictProvider(
        override val id: String,
        override val displayName: String,
        private val definition: String
    ) : DictionaryProvider {
        override val isOnline: Boolean = true
        override val supportedLanguages: Set<ReadingLanguage> = ReadingLanguage.entries.toSet()
        override suspend fun lookup(word: String, language: ReadingLanguage, contextSnippet: String?) =
            DictionaryEntry(
                query = word,
                headword = word,
                language = language,
                senses = listOf(DictionarySense("noun", definition)),
                source = DictionarySource.PLUGIN,
                providerId = id,
                providerName = displayName
            )
    }

    private class InMemoryCacheDao : DictionaryCacheDao {
        private val items = MutableStateFlow<List<DictionaryCacheEntity>>(emptyList())
        override suspend fun find(normalizedQuery: String, languageCode: String): DictionaryCacheEntity? =
            items.value.firstOrNull { it.normalizedQuery == normalizedQuery && it.languageCode == languageCode }
        override fun observeRecent(limit: Int): Flow<List<DictionaryCacheEntity>> = items.map { it.take(limit) }
        override suspend fun upsert(entity: DictionaryCacheEntity): Long {
            items.value = items.value + entity
            return items.value.size.toLong()
        }
        override suspend fun clearAll() { items.value = emptyList() }
        override suspend fun count(): Int = items.value.size
    }
}
