package com.clearly.studio.domain.plugin

import com.clearly.studio.domain.language.LanguageRegistry
import com.clearly.studio.domain.language.ReadingLanguagePack
import com.clearly.studio.domain.language.UiLanguageOption
import com.clearly.studio.domain.provider.ContentGenerationProvider
import com.clearly.studio.domain.provider.DictionaryProvider
import com.clearly.studio.domain.provider.TranslationProvider
import com.clearly.studio.ui.theme.ClearlyThemePalette
import com.clearly.studio.ui.theme.ThemeRegistry

/**
 * Lightweight descriptor for an optional feature module contributed by a plugin.
 * Makes it straightforward to register new screens/routes without modifying core navigation.
 */
data class FeatureModuleDescriptor(
    val id: String,
    val title: String,
    val route: String,
    val description: String = ""
)

/**
 * Unified plugin contract for extending Clearly Studio.
 * Implement this interface and register it with [PluginRegistry] to add:
 * - Dictionary providers (offline or online)
 * - Translation providers
 * - AI content generation providers
 * - Custom Light/Dark theme palettes
 * - Text (reading) language packs and UI language options
 * - Feature modules
 */
interface ClearlyPlugin {
    val id: String
    val name: String
    val version: String
    val description: String

    fun dictionaryProviders(): List<DictionaryProvider> = emptyList()
    fun translationProviders(): List<TranslationProvider> = emptyList()
    fun contentGenerationProviders(): List<ContentGenerationProvider> = emptyList()
    fun themePalettes(): List<ClearlyThemePalette> = emptyList()
    fun readingLanguagePacks(): List<ReadingLanguagePack> = emptyList()
    fun uiLanguages(): List<UiLanguageOption> = emptyList()
    fun featureModules(): List<FeatureModuleDescriptor> = emptyList()
}

/**
 * Central registry that wires plugin contributions into Clearly's theme, language,
 * dictionary, translation, and feature registries.
 */
class PluginRegistry {
    private val plugins = LinkedHashMap<String, ClearlyPlugin>()

    fun register(plugin: ClearlyPlugin) {
        plugins[plugin.id] = plugin
        plugin.themePalettes().forEach(ThemeRegistry::register)
        plugin.readingLanguagePacks().forEach(LanguageRegistry::registerReadingPack)
        plugin.uiLanguages().forEach(LanguageRegistry::registerUiLanguage)
    }

    fun allPlugins(): List<ClearlyPlugin> = plugins.values.toList()

    fun offlineDictionaryProviders(): List<DictionaryProvider> =
        plugins.values.flatMap { it.dictionaryProviders() }.filter { !it.isOnline }

    fun onlineDictionaryProviders(): List<DictionaryProvider> =
        plugins.values.flatMap { it.dictionaryProviders() }.filter { it.isOnline }

    fun translationProviders(): List<TranslationProvider> =
        plugins.values.flatMap { it.translationProviders() }

    fun featureModules(): List<FeatureModuleDescriptor> =
        plugins.values.flatMap { it.featureModules() }
}
