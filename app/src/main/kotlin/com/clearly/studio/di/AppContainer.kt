package com.clearly.studio.di

import android.content.Context
import com.clearly.studio.data.ai.CompositeContentGenerationProvider
import com.clearly.studio.data.ai.GeminiContentGenerationProvider
import com.clearly.studio.data.ai.OpenAiCompatibleGenerationProvider
import com.clearly.studio.data.dictionary.CompositeDictionaryRepository
import com.clearly.studio.data.dictionary.ContextAwareAbbreviationProvider
import com.clearly.studio.data.dictionary.FreeDictionaryApiProvider
import com.clearly.studio.data.dictionary.JishoDictionaryApiProvider
import com.clearly.studio.data.dictionary.MyMemoryTranslationProvider
import com.clearly.studio.data.dictionary.OfflineStarterDictionaryProvider
import com.clearly.studio.data.dictionary.WiktionaryDictionaryApiProvider
import com.clearly.studio.data.local.db.ClearlyDatabase
import com.clearly.studio.data.local.preferences.SettingsDataStore
import com.clearly.studio.data.plugin.FullTextTranslationService
import com.clearly.studio.data.plugin.PluginManager
import com.clearly.studio.data.plugin.StreakTracker
import com.clearly.studio.data.plugin.WebArticleExtractor
import com.clearly.studio.data.repository.ReadingRepositoryImpl
import com.clearly.studio.data.repository.RecordingRepositoryImpl
import com.clearly.studio.data.repository.SettingsRepositoryImpl
import com.clearly.studio.data.repository.VocabularyRepositoryImpl
import com.clearly.studio.data.storage.AndroidMediaStorageManager
import com.clearly.studio.data.tokenizer.PassageTextTokenizer
import com.clearly.studio.data.tokenizer.RuleBasedJapaneseTokenizer
import com.clearly.studio.domain.plugin.ClearlyPlugin
import com.clearly.studio.domain.plugin.PluginRegistry
import com.clearly.studio.domain.provider.ContentGenerationProvider
import com.clearly.studio.domain.provider.DictionaryProvider
import com.clearly.studio.domain.provider.TranslationProvider
import com.clearly.studio.domain.repository.DictionaryRepository
import com.clearly.studio.domain.repository.ReadingRepository
import com.clearly.studio.domain.repository.RecordingRepository
import com.clearly.studio.domain.repository.SettingsRepository
import com.clearly.studio.domain.repository.VocabularyRepository
import com.clearly.studio.domain.storage.MediaStorageManager
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    val pluginRegistry: PluginRegistry = PluginRegistry().apply {
        register(
            object : ClearlyPlugin {
                override val id = "core.dictionaries"
                override val name = "Core Dictionaries"
                override val version = "1.0.0"
                override val description = "Offline starter lexicon, Free Dictionary (EN), Jisho (JA), and Wiktionary (Multi-language)."
                override fun dictionaryProviders(): List<DictionaryProvider> = listOf(
                    OfflineStarterDictionaryProvider(),
                    FreeDictionaryApiProvider(httpClient, json),
                    JishoDictionaryApiProvider(httpClient, json),
                    WiktionaryDictionaryApiProvider(httpClient, json)
                )
            }
        )
        register(
            object : ClearlyPlugin {
                override val id = "core.abbreviations"
                override val name = "Context Abbreviations"
                override val version = "1.0.0"
                override val description = "Context-aware abbreviation and acronym definitions ranked by surrounding text."
                override fun dictionaryProviders(): List<DictionaryProvider> = listOf(
                    ContextAwareAbbreviationProvider()
                )
            }
        )
        register(
            object : ClearlyPlugin {
                override val id = "core.translation"
                override val name = "Cross-Language Translation"
                override val version = "1.0.0"
                override val description = "Translates words and phrases from any reading language to your main language."
                override fun translationProviders(): List<TranslationProvider> = listOf(
                    MyMemoryTranslationProvider(httpClient, json)
                )
            }
        )
    }

    val database: ClearlyDatabase = ClearlyDatabase.create(appContext)
    val settingsDataStore: SettingsDataStore = SettingsDataStore(appContext)
    val mediaStorageManager: MediaStorageManager = AndroidMediaStorageManager(appContext)

    val recordingRepository: RecordingRepository = RecordingRepositoryImpl(
        dao = database.recordingDao(),
        storageManager = mediaStorageManager
    )

    val readingRepository: ReadingRepository = ReadingRepositoryImpl(
        dao = database.readingPassageDao()
    )

    val vocabularyRepository: VocabularyRepository = VocabularyRepositoryImpl(
        dao = database.vocabularyDao()
    )

    val pluginManager: PluginManager = PluginManager(
        context = appContext,
        httpClient = httpClient,
        json = json
    )

    val webArticleExtractor: WebArticleExtractor = WebArticleExtractor(httpClient)

    val fullTextTranslationService: FullTextTranslationService = FullTextTranslationService(
        translationProvider = pluginRegistry.translationProviders().firstOrNull()
    )

    val streakTracker: StreakTracker = StreakTracker(
        context = appContext,
        json = json
    )

    val dictionaryRepository: DictionaryRepository = CompositeDictionaryRepository(
        cacheDao = database.dictionaryCacheDao(),
        offlineProviders = pluginRegistry.offlineDictionaryProviders(),
        onlineProviders = pluginRegistry.onlineDictionaryProviders(),
        json = json,
        translationProvider = pluginRegistry.translationProviders().firstOrNull(),
        dynamicOfflineProviders = { pluginManager.activeDictionaryProviders() }
    )

    val settingsRepository: SettingsRepository = SettingsRepositoryImpl(
        dataStore = settingsDataStore,
        recordingDao = database.recordingDao(),
        readingDao = database.readingPassageDao(),
        vocabularyDao = database.vocabularyDao(),
        dictionaryCacheDao = database.dictionaryCacheDao(),
        storageManager = mediaStorageManager
    )

    val contentGenerationProvider: ContentGenerationProvider =
        CompositeContentGenerationProvider(
            geminiProvider = GeminiContentGenerationProvider(httpClient, json),
            openAiProvider = OpenAiCompatibleGenerationProvider(httpClient, json)
        )

    val textTokenizer: PassageTextTokenizer =
        PassageTextTokenizer(RuleBasedJapaneseTokenizer())
}
