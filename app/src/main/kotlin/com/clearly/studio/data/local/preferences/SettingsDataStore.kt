package com.clearly.studio.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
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
        val DEFAULT_LANGUAGE = stringPreferencesKey("default_language")
        val DEFAULT_EN_LEVEL = stringPreferencesKey("default_en_level")
        val DEFAULT_JA_LEVEL = stringPreferencesKey("default_ja_level")
        val VIDEO_QUALITY = stringPreferencesKey("video_quality")
        val READER_FONT_SIZE = floatPreferencesKey("reader_font_size")
        val READER_LINE_HEIGHT = floatPreferencesKey("reader_line_height")
        val ONLINE_DICTIONARY = booleanPreferencesKey("online_dictionary_fallback")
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
            defaultLanguage = prefs[Keys.DEFAULT_LANGUAGE]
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

    suspend fun setDefaultLanguage(language: ReadingLanguage) {
        dataStore.edit { it[Keys.DEFAULT_LANGUAGE] = language.code }
    }

    suspend fun setDefaultProficiency(level: ProficiencyLevel) {
        dataStore.edit {
            when (level.language) {
                ReadingLanguage.ENGLISH -> it[Keys.DEFAULT_EN_LEVEL] = level.id
                ReadingLanguage.JAPANESE -> it[Keys.DEFAULT_JA_LEVEL] = level.id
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
