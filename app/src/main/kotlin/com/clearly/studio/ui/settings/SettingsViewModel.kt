package com.clearly.studio.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clearly.studio.domain.model.AiProviderConfig
import com.clearly.studio.domain.model.AppSettings
import com.clearly.studio.domain.model.ProficiencyLevel
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.model.StorageSummary
import com.clearly.studio.domain.model.ThemeMode
import com.clearly.studio.domain.model.VideoQualityPreset
import com.clearly.studio.domain.plugin.ClearlyPlugin
import com.clearly.studio.domain.plugin.PluginRegistry
import com.clearly.studio.domain.provider.DictionaryProvider
import com.clearly.studio.domain.repository.DictionaryRepository
import com.clearly.studio.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val dictionaryRepository: DictionaryRepository,
    private val pluginRegistry: PluginRegistry? = null
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings()
    )

    val availableDictionaries: List<DictionaryProvider> = dictionaryRepository.availableProviders()
    val installedPlugins: List<ClearlyPlugin> = pluginRegistry?.allPlugins().orEmpty()

    private val _storageSummary = MutableStateFlow(StorageSummary())
    val storageSummary: StateFlow<StorageSummary> = _storageSummary.asStateFlow()

    init {
        refreshStorageSummary()
    }

    fun refreshStorageSummary() {
        viewModelScope.launch {
            _storageSummary.value = settingsRepository.getStorageSummary()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setThemePaletteId(paletteId: String) {
        viewModelScope.launch { settingsRepository.setThemePaletteId(paletteId) }
    }

    fun setUiLanguageTag(tag: String) {
        viewModelScope.launch { settingsRepository.setUiLanguageTag(tag) }
    }

    fun setDefaultLanguage(language: ReadingLanguage) {
        viewModelScope.launch { settingsRepository.setDefaultLanguage(language) }
    }

    fun setMainLanguage(language: ReadingLanguage) {
        viewModelScope.launch { settingsRepository.setMainLanguage(language) }
    }

    fun setDefaultProficiency(level: ProficiencyLevel) {
        viewModelScope.launch { settingsRepository.setDefaultProficiency(level) }
    }

    fun setVideoQuality(quality: VideoQualityPreset) {
        viewModelScope.launch { settingsRepository.setVideoQuality(quality) }
    }

    fun setOnlineDictionaryFallback(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setOnlineDictionaryFallback(enabled) }
    }

    fun toggleDictionaryEnabled(providerId: String) {
        val current = settings.value
        val next = if (providerId in current.enabledDictionaryIds) {
            if (current.enabledDictionaryIds.size <= 1) return
            current.enabledDictionaryIds - providerId
        } else {
            current.enabledDictionaryIds + providerId
        }
        viewModelScope.launch {
            settingsRepository.setEnabledDictionaryIds(next)
            if (current.defaultDictionaryId !in next) {
                next.firstOrNull()?.let { settingsRepository.setDefaultDictionaryId(it) }
            }
        }
    }

    fun setDefaultDictionary(providerId: String) {
        viewModelScope.launch { settingsRepository.setDefaultDictionaryId(providerId) }
    }

    fun saveAiConfig(config: AiProviderConfig) {
        viewModelScope.launch {
            settingsRepository.updateAiConfig(config)
        }
    }

    fun clearDictionaryCache() {
        viewModelScope.launch {
            dictionaryRepository.clearCache()
            refreshStorageSummary()
        }
    }
}
