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

data class AiProviderConfig(
    val apiKey: String = "",
    val modelName: String = DEFAULT_GEMINI_MODEL,
    val customProxyUrl: String = ""
) {
    val isConfigured: Boolean
        get() = apiKey.isNotBlank() || customProxyUrl.isNotBlank()

    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"
    }
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultLanguage: ReadingLanguage = ReadingLanguage.ENGLISH,
    val defaultEnglishLevel: ProficiencyLevel = ProficiencyLevel.IELTS_7,
    val defaultJapaneseLevel: ProficiencyLevel = ProficiencyLevel.JLPT_N3,
    val videoQuality: VideoQualityPreset = VideoQualityPreset.STANDARD,
    val readerFontSizeSp: Float = 18f,
    val readerLineHeightMultiplier: Float = 1.6f,
    val enableOnlineDictionaryFallback: Boolean = true,
    val aiConfig: AiProviderConfig = AiProviderConfig()
)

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
