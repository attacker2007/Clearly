package com.clearly.studio.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.clearly.studio.domain.model.AiProviderConfig
import com.clearly.studio.domain.model.AppSettings
import com.clearly.studio.domain.model.ProficiencyLevel
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.model.ThemeMode
import com.clearly.studio.domain.model.VideoQualityPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.clearlySettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "clearly_settings"
)

class SettingsDataStore(context: Context) {
    private val dataStore = context.applicationContext.clearlySettingsDataStore

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_PALETTE_ID = stringPreferencesKey("theme_palette_id")
        val UI_LANGUAGE_TAG = stringPreferencesKey("ui_language_tag")
        val DEFAULT_LANGUAGE = stringPreferencesKey("default_language")
        val MAIN_LANGUAGE = stringPreferencesKey("main_language")
        val DEFAULT_EN_LEVEL = stringPreferencesKey("default_en_level")
        val DEFAULT_JA_LEVEL = stringPreferencesKey("default_ja_level")
        val VIDEO_QUALITY = stringPreferencesKey("video_quality")
        val READER_FONT_SIZE = floatPreferencesKey("reader_font_size")
        val READER_LINE_HEIGHT = floatPreferencesKey("reader_line_height")
        val ONLINE_DICTIONARY = booleanPreferencesKey("online_dictionary_fallback")
        val ENABLED_DICTIONARIES = stringSetPreferencesKey("enabled_dictionary_ids")
        val DEFAULT_DICTIONARY = stringPreferencesKey("default_dictionary_id")
        val SAVED_TOPICS = stringPreferencesKey("saved_topics")
        val AI_PROVIDER_TYPE = stringPreferencesKey("ai_provider_type")
        val AI_API_KEY = stringPreferencesKey("ai_api_key")
        val AI_MODEL_NAME = stringPreferencesKey("ai_model_name")
        val AI_PROXY_URL = stringPreferencesKey("ai_proxy_url")
        val OPENAI_BASE_URL = stringPreferencesKey("openai_base_url")
        val OPENAI_API_KEY = stringPreferencesKey("openai_api_key")
        val OPENAI_MODEL_NAME = stringPreferencesKey("openai_model_name")
    }

    val settingsFlow: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            themePaletteId = prefs[Keys.THEME_PALETTE_ID]?.takeIf { it.isNotBlank() } ?: "studio",
            uiLanguageTag = prefs[Keys.UI_LANGUAGE_TAG]?.takeIf { it.isNotBlank() } ?: "system",
            defaultLanguage = prefs[Keys.DEFAULT_LANGUAGE]
                ?.let { ReadingLanguage.fromCode(it) }
                ?: ReadingLanguage.ENGLISH,
            mainLanguage = prefs[Keys.MAIN_LANGUAGE]
                ?.let { ReadingLanguage.fromCode(it) }
                ?: ReadingLanguage.ENGLISH,
            defaultEnglishLevel = prefs[Keys.DEFAULT_EN_LEVEL]
                ?.let { ProficiencyLevel.fromId(it) }
                ?.takeIf { it.language == ReadingLanguage.ENGLISH }
                ?: ProficiencyLevel.IELTS_7,
            defaultJapaneseLevel = prefs[Keys.DEFAULT_JA_LEVEL]
                ?.let { ProficiencyLevel.fromId(it) }
                ?.takeIf { it.language == ReadingLanguage.JAPANESE }
                ?: ProficiencyLevel.JLPT_N3,
            videoQuality = prefs[Keys.VIDEO_QUALITY]
                ?.let { runCatching { VideoQualityPreset.valueOf(it) }.getOrNull() }
                ?: VideoQualityPreset.STANDARD,
            readerFontSizeSp = (prefs[Keys.READER_FONT_SIZE] ?: 18f).coerceIn(14f, 30f),
            readerLineHeightMultiplier = (prefs[Keys.READER_LINE_HEIGHT] ?: 1.6f).coerceIn(1.25f, 2.2f),
            enableOnlineDictionaryFallback = prefs[Keys.ONLINE_DICTIONARY] ?: true,
            enabledDictionaryIds = prefs[Keys.ENABLED_DICTIONARIES]
                ?.takeIf { it.isNotEmpty() }
                ?: AppSettings.DEFAULT_ENABLED_DICTIONARIES,
            defaultDictionaryId = prefs[Keys.DEFAULT_DICTIONARY]
                ?.takeIf { it.isNotBlank() }
                ?: AppSettings.DEFAULT_DICTIONARY_ID,
            savedTopics = prefs[Keys.SAVED_TOPICS]
                ?.lines()
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.distinctBy { it.lowercase() }
                ?.takeIf { it.isNotEmpty() }
                ?: listOf(AppSettings.DEFAULT_TOPIC),
            aiConfig = AiProviderConfig(
                providerType = prefs[Keys.AI_PROVIDER_TYPE]
                    ?.let { runCatching { com.clearly.studio.domain.model.AiProviderType.valueOf(it) }.getOrNull() }
                    ?: com.clearly.studio.domain.model.AiProviderType.GEMINI,
                apiKey = prefs[Keys.AI_API_KEY] ?: "",
                modelName = prefs[Keys.AI_MODEL_NAME]?.takeIf { it.isNotBlank() }
                    ?: AiProviderConfig.DEFAULT_GEMINI_MODEL,
                customProxyUrl = prefs[Keys.AI_PROXY_URL] ?: "",
                openAiBaseUrl = prefs[Keys.OPENAI_BASE_URL]?.takeIf { it.isNotBlank() }
                    ?: AiProviderConfig.DEFAULT_OPENAI_BASE_URL,
                openAiApiKey = prefs[Keys.OPENAI_API_KEY] ?: "",
                openAiModelName = prefs[Keys.OPENAI_MODEL_NAME]?.takeIf { it.isNotBlank() }
                    ?: AiProviderConfig.DEFAULT_OPENAI_MODEL
            )
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setThemePaletteId(paletteId: String) {
        dataStore.edit { it[Keys.THEME_PALETTE_ID] = paletteId }
    }

    suspend fun setUiLanguageTag(tag: String) {
        dataStore.edit { it[Keys.UI_LANGUAGE_TAG] = tag }
    }

    suspend fun setDefaultLanguage(language: ReadingLanguage) {
        dataStore.edit { it[Keys.DEFAULT_LANGUAGE] = language.code }
    }

    suspend fun setMainLanguage(language: ReadingLanguage) {
        dataStore.edit { it[Keys.MAIN_LANGUAGE] = language.code }
    }

    suspend fun setDefaultProficiency(level: ProficiencyLevel) {
        dataStore.edit {
            when (level.language) {
                ReadingLanguage.ENGLISH -> it[Keys.DEFAULT_EN_LEVEL] = level.id
                ReadingLanguage.JAPANESE -> it[Keys.DEFAULT_JA_LEVEL] = level.id
                else -> Unit
            }
        }
    }

    suspend fun setVideoQuality(quality: VideoQualityPreset) {
        dataStore.edit { it[Keys.VIDEO_QUALITY] = quality.name }
    }

    suspend fun setReaderFontSize(sizeSp: Float) {
        dataStore.edit { it[Keys.READER_FONT_SIZE] = sizeSp.coerceIn(14f, 30f) }
    }

    suspend fun setReaderLineHeight(multiplier: Float) {
        dataStore.edit { it[Keys.READER_LINE_HEIGHT] = multiplier.coerceIn(1.25f, 2.2f) }
    }

    suspend fun setOnlineDictionaryFallback(enabled: Boolean) {
        dataStore.edit { it[Keys.ONLINE_DICTIONARY] = enabled }
    }

    suspend fun setEnabledDictionaryIds(ids: Set<String>) {
        if (ids.isEmpty()) return
        dataStore.edit { it[Keys.ENABLED_DICTIONARIES] = ids }
    }

    suspend fun setDefaultDictionaryId(id: String) {
        dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_DICTIONARY] = id
            val current = prefs[Keys.ENABLED_DICTIONARIES] ?: AppSettings.DEFAULT_ENABLED_DICTIONARIES
            prefs[Keys.ENABLED_DICTIONARIES] = current + id
        }
    }

    suspend fun addSavedTopic(topic: String) {
        val cleaned = topic.trim()
        if (cleaned.isEmpty()) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.SAVED_TOPICS]
                ?.lines()
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.takeIf { it.isNotEmpty() }
                ?: listOf(AppSettings.DEFAULT_TOPIC)
            if (current.none { it.equals(cleaned, ignoreCase = true) }) {
                prefs[Keys.SAVED_TOPICS] = (current + cleaned).joinToString("\n")
            }
        }
    }

    suspend fun removeSavedTopic(topic: String) {
        val cleaned = topic.trim()
        if (cleaned.isEmpty()) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.SAVED_TOPICS]
                ?.lines()
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.takeIf { it.isNotEmpty() }
                ?: listOf(AppSettings.DEFAULT_TOPIC)
            val remaining = current.filterNot { it.equals(cleaned, ignoreCase = true) }
            prefs[Keys.SAVED_TOPICS] = (if (remaining.isEmpty()) listOf(AppSettings.DEFAULT_TOPIC) else remaining)
                .joinToString("\n")
        }
    }

    suspend fun updateAiConfig(config: AiProviderConfig) {
        dataStore.edit {
            it[Keys.AI_PROVIDER_TYPE] = config.providerType.name
            it[Keys.AI_API_KEY] = config.apiKey.trim()
            it[Keys.AI_MODEL_NAME] = config.modelName.trim().ifBlank { AiProviderConfig.DEFAULT_GEMINI_MODEL }
            it[Keys.AI_PROXY_URL] = config.customProxyUrl.trim()
            it[Keys.OPENAI_BASE_URL] = config.openAiBaseUrl.trim().ifBlank { AiProviderConfig.DEFAULT_OPENAI_BASE_URL }
            it[Keys.OPENAI_API_KEY] = config.openAiApiKey.trim()
            it[Keys.OPENAI_MODEL_NAME] = config.openAiModelName.trim().ifBlank { AiProviderConfig.DEFAULT_OPENAI_MODEL }
        }
    }
}
