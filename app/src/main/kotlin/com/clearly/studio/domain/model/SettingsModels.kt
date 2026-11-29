package com.clearly.studio.domain.model

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class SyncState {
    LOCAL_ONLY,
    PENDING_SYNC,
    SYNCED
}

enum class AiProviderType {
    GEMINI,
    OPENAI_COMPATIBLE
}

data class AiProviderConfig(
    val providerType: AiProviderType = AiProviderType.GEMINI,
    val apiKey: String = "",
    val modelName: String = DEFAULT_GEMINI_MODEL,
    val customProxyUrl: String = "",
    val openAiBaseUrl: String = DEFAULT_OPENAI_BASE_URL,
    val openAiApiKey: String = "",
    val openAiModelName: String = DEFAULT_OPENAI_MODEL
) {
    val isConfigured: Boolean
        get() = when (providerType) {
            AiProviderType.GEMINI -> apiKey.isNotBlank() || customProxyUrl.isNotBlank()
            AiProviderType.OPENAI_COMPATIBLE ->
                openAiBaseUrl.isNotBlank() && openAiApiKey.isNotBlank() && openAiModelName.isNotBlank()
        }

    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"
        const val DEFAULT_OPENAI_BASE_URL = "https://openrouter.ai/api/v1"
        const val OPENAI_OFFICIAL_BASE_URL = "https://api.openai.com/v1"
        const val DEFAULT_OPENAI_MODEL = "openai/gpt-4o-mini"
    }
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themePaletteId: String = "studio",
    val uiLanguageTag: String = "system",
    val defaultLanguage: ReadingLanguage = ReadingLanguage.ENGLISH,
    val mainLanguage: ReadingLanguage = ReadingLanguage.ENGLISH,
    val defaultEnglishLevel: ProficiencyLevel = ProficiencyLevel.IELTS_7,
    val defaultJapaneseLevel: ProficiencyLevel = ProficiencyLevel.JLPT_N3,
    val videoQuality: VideoQualityPreset = VideoQualityPreset.STANDARD,
    val readerFontSizeSp: Float = 18f,
    val readerLineHeightMultiplier: Float = 1.6f,
    val enableOnlineDictionaryFallback: Boolean = true,
    val enabledDictionaryIds: Set<String> = DEFAULT_ENABLED_DICTIONARIES,
    val defaultDictionaryId: String = DEFAULT_DICTIONARY_ID,
    val savedTopics: List<String> = listOf(DEFAULT_TOPIC),
    val aiConfig: AiProviderConfig = AiProviderConfig()
) {
    fun defaultProficiencyFor(language: ReadingLanguage): ProficiencyLevel = when (language) {
        ReadingLanguage.ENGLISH -> defaultEnglishLevel
        ReadingLanguage.JAPANESE -> defaultJapaneseLevel
        else -> ProficiencyLevel.defaultFor(language)
    }

    companion object {
        const val DEFAULT_TOPIC = "General knowledge"
        const val DEFAULT_DICTIONARY_ID = "free_dictionary"
        val DEFAULT_ENABLED_DICTIONARIES: Set<String> = setOf(
            "offline_starter",
            "abbreviations_context",
            "free_dictionary",
            "jisho",
            "wiktionary"
        )
    }
}

data class StorageSummary(
    val audioCount: Int = 0,
    val videoCount: Int = 0,
    val totalMediaBytes: Long = 0L,
    val passageCount: Int = 0,
    val vocabularyCount: Int = 0,
    val cachedDictionaryCount: Int = 0,
    val availableStorageBytes: Long = 0L,
    val audioLocationDisplay: String = "Recordings/Clearly/Speaking/Audio",
    val videoLocationDisplay: String = "Movies/Clearly/Speaking/Video"
)
