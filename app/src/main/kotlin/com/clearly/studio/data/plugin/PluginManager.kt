package com.clearly.studio.data.plugin

import android.content.Context
import com.clearly.studio.domain.language.LanguageRegistry
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.plugin.InstalledPluginRecord
import com.clearly.studio.domain.plugin.ManagedPluginState
import com.clearly.studio.domain.plugin.PluginCatalog
import com.clearly.studio.domain.plugin.PluginIds
import com.clearly.studio.domain.plugin.PluginManifest
import com.clearly.studio.domain.plugin.PluginStoreSnapshot
import com.clearly.studio.domain.provider.DictionaryProvider
import com.clearly.studio.ui.theme.ThemeRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

/**
 * Manages optional, independently versioned plugins:
 * - Persists installed plugin versions, enabled state, and custom community catalog URLs
 *   in `filesDir/plugins/installed_plugins.json`.
 * - Checks remote catalogs (official + user-added community URLs) for per-plugin updates.
 * - Dynamically loads/unloads theme packs and offline dictionary data packs at runtime.
 */
class PluginManager(
    private val context: Context,
    private val httpClient: OkHttpClient,
    private val json: Json
) {
    private val pluginsDir = File(context.filesDir, "plugins").apply { mkdirs() }
    private val packsDir = File(pluginsDir, "packs").apply { mkdirs() }
    private val glossariesDir = File(pluginsDir, "custom_glossaries").apply { mkdirs() }
    private val storeFile = File(pluginsDir, "installed_plugins.json")

    private var storeSnapshot: PluginStoreSnapshot = loadStoreSnapshot()
    private val catalogById = LinkedHashMap<String, PluginManifest>()

    private val activeThemeIdsByPlugin = mutableMapOf<String, List<String>>()
    private val activeLanguageByPlugin = mutableMapOf<String, Pair<ReadingLanguage?, String>>()
    private val dynamicDictionaryProviders = LinkedHashMap<String, DataPackDictionaryProvider>()

    private val _plugins = MutableStateFlow<List<ManagedPluginState>>(emptyList())
    val plugins: StateFlow<List<ManagedPluginState>> = _plugins.asStateFlow()

    private val _enabledPluginIds = MutableStateFlow<Set<String>>(emptySet())
    val enabledPluginIds: StateFlow<Set<String>> = _enabledPluginIds.asStateFlow()

    private val _customCatalogUrls = MutableStateFlow<List<String>>(storeSnapshot.customCatalogUrls)
    val customCatalogUrls: StateFlow<List<String>> = _customCatalogUrls.asStateFlow()

    init {
        loadBundledCatalog()
        // Include any installed community plugins that aren't in the default catalog
        storeSnapshot.installed.forEach { rec ->
            if (!catalogById.containsKey(rec.id)) {
                catalogById[rec.id] = rec.manifest
            }
        }
        applyAllEnabledPlugins()
        emitState()
    }

    fun isEnabled(pluginId: String): Boolean = pluginId in _enabledPluginIds.value

    fun installedRecords(): List<InstalledPluginRecord> = storeSnapshot.installed

    fun activeDictionaryProviders(): List<DictionaryProvider> =
        dynamicDictionaryProviders.values.toList()

    /**
     * Fetches the latest plugin catalog from GitHub + any user-added community catalog URLs,
     * comparing each plugin's remote version independently against its installed version.
     */
    suspend fun checkForUpdates(): Int = withContext(Dispatchers.IO) {
        val urls = listOf(OFFICIAL_CATALOG_URL) + storeSnapshot.customCatalogUrls
        var updatesFound = 0

        for (url in urls.distinct()) {
            val raw = fetchUrlText(url) ?: continue
            val catalog = runCatching { json.decodeFromString<PluginCatalog>(raw) }.getOrNull()
                ?: continue
            for (manifest in catalog.plugins) {
                catalogById[manifest.id] = manifest
            }
        }

        // Also check individual manifestUrl for installed plugins (allows direct 3rd-party updates)
        for (record in storeSnapshot.installed) {
            val manifestUrl = record.manifest.manifestUrl ?: record.sourceUrl ?: continue
            val raw = fetchUrlText(manifestUrl) ?: continue
            val remoteManifest = runCatching { json.decodeFromString<PluginManifest>(raw) }.getOrNull()
                ?: continue
            catalogById[remoteManifest.id] = remoteManifest
        }

        emitState()
        updatesFound = _plugins.value.count { it.hasUpdate }
        updatesFound
    }

    /**
     * Downloads and installs all available updates for currently installed packs & plugins.
     */
    suspend fun updateAllAvailable(): Int = withContext(Dispatchers.IO) {
        val toUpdate = _plugins.value.filter { it.hasUpdate }.map { it.id }
        var updatedCount = 0
        for (id in toUpdate) {
            if (installOrUpdate(id).isSuccess) {
                updatedCount++
            }
        }
        updatedCount
    }

    /**
     * Adds a community plugin catalog URL OR a direct single-plugin `plugin.json` URL.
     */
    suspend fun addCommunityUrl(rawUrl: String): Result<String> = withContext(Dispatchers.IO) {
        val url = rawUrl.trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("URL must start with http:// or https://"))
        }
        val body = fetchUrlText(url)
            ?: return@withContext Result.failure(IllegalStateException("Unable to fetch URL"))

        // Try parsing as a PluginCatalog first
        val catalog = runCatching { json.decodeFromString<PluginCatalog>(body) }.getOrNull()
        if (catalog != null && catalog.plugins.isNotEmpty()) {
            catalog.plugins.forEach { catalogById[it.id] = it }
            if (url !in storeSnapshot.customCatalogUrls) {
                storeSnapshot = storeSnapshot.copy(
                    customCatalogUrls = storeSnapshot.customCatalogUrls + url
                )
                persistStoreSnapshot()
            }
            emitState()
            return@withContext Result.success("Added catalog (${catalog.plugins.size} plugins)")
        }

        // Otherwise try parsing as a single PluginManifest
        val manifest = runCatching { json.decodeFromString<PluginManifest>(body) }.getOrNull()
        if (manifest != null && manifest.id.isNotBlank()) {
            val withSource = manifest.copy(manifestUrl = manifest.manifestUrl ?: url)
            catalogById[withSource.id] = withSource
            emitState()
            return@withContext Result.success("Added plugin: ${withSource.name} v${withSource.version}")
        }

        Result.failure(IllegalArgumentException("URL did not contain a valid Clearly plugin catalog or manifest"))
    }

    /**
     * Installs or updates a single plugin independently, downloading its data pack if applicable
     * (falling back to bundled asset when offline).
     */
    suspend fun installOrUpdate(pluginId: String): Result<InstalledPluginRecord> = withContext(Dispatchers.IO) {
        val manifest = catalogById[pluginId]
            ?: return@withContext Result.failure(IllegalArgumentException("Plugin not found: $pluginId"))

        // Download data pack if defined; fallback to bundled asset if offline
        if (!manifest.dataUrl.isNullOrBlank() || !manifest.bundledAssetPath.isNullOrBlank()) {
            val packFile = dataPackFile(pluginId)
            val remoteData = manifest.dataUrl?.let { fetchUrlText(it) }
            val content = remoteData ?: manifest.bundledAssetPath?.let { readAssetText(it) }
            if (content != null) {
                packFile.parentFile?.mkdirs()
                packFile.writeText(content)
            }
        }

        val now = System.currentTimeMillis()
        val existing = storeSnapshot.installed.firstOrNull { it.id == pluginId }
        val record = InstalledPluginRecord(
            id = manifest.id,
            installedVersion = manifest.version,
            enabled = existing?.enabled ?: true,
            sourceUrl = manifest.manifestUrl,
            installedAtMs = existing?.installedAtMs ?: now,
            updatedAtMs = now,
            manifest = manifest
        )

        storeSnapshot = storeSnapshot.copy(
            installed = storeSnapshot.installed.filterNot { it.id == pluginId } + record
        )
        persistStoreSnapshot()

        if (record.enabled) {
            activatePlugin(record)
        } else {
            deactivatePlugin(pluginId)
        }
        emitState()
        Result.success(record)
    }

    suspend fun setEnabled(pluginId: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        val existing = storeSnapshot.installed.firstOrNull { it.id == pluginId } ?: return@withContext
        val updated = existing.copy(enabled = enabled, updatedAtMs = System.currentTimeMillis())
        storeSnapshot = storeSnapshot.copy(
            installed = storeSnapshot.installed.map { if (it.id == pluginId) updated else it }
        )
        persistStoreSnapshot()

        if (enabled) activatePlugin(updated) else deactivatePlugin(pluginId)
        emitState()
    }

    suspend fun uninstall(pluginId: String) = withContext(Dispatchers.IO) {
        deactivatePlugin(pluginId)
        dataPackFile(pluginId).delete()
        storeSnapshot = storeSnapshot.copy(
            installed = storeSnapshot.installed.filterNot { it.id == pluginId }
        )
        persistStoreSnapshot()
        emitState()
    }

    /**
     * Imports a user-selected CSV, TSV, JSON, or Yomitan term_bank glossary file
     * for the Custom Glossary Importer plugin.
     */
    suspend fun importCustomGlossary(
        fileName: String,
        rawContent: String,
        language: ReadingLanguage
    ): Int = withContext(Dispatchers.IO) {
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "glossary.txt" }
        val providerId = "custom_glossary_${safeName.substringBeforeLast('.')}"
        val entries = DataPackDictionaryProvider.parseCustomGlossary(
            rawContent = rawContent,
            providerId = providerId,
            providerName = safeName.substringBeforeLast('.'),
            defaultLanguage = language,
            json = json
        )
        if (entries.isNotEmpty()) {
            val outFile = File(glossariesDir, "$safeName.${language.code}.glossary")
            outFile.writeText(rawContent)
            reloadCustomGlossaries()
        }
        entries.size
    }

    suspend fun restoreInstalledPlugins(records: List<InstalledPluginRecord>) = withContext(Dispatchers.IO) {
        records.forEach { rec ->
            catalogById[rec.id] = rec.manifest
        }
        val merged = (storeSnapshot.installed + records).associateBy { it.id }.values.toList()
        storeSnapshot = storeSnapshot.copy(installed = merged)
        persistStoreSnapshot()
        applyAllEnabledPlugins()
        emitState()
    }

    private fun applyAllEnabledPlugins() {
        storeSnapshot.installed.filter { it.enabled }.forEach { activatePlugin(it) }
    }

    private fun activatePlugin(record: InstalledPluginRecord) {
        val id = record.id
        when {
            record.manifest.category.equals("LANGUAGE", ignoreCase = true) -> {
                val raw = readPluginDataText(record) ?: return
                val parsed = LanguagePackLoader.parse(raw, json) ?: return
                parsed.readingPackOverride?.let(LanguageRegistry::registerReadingPack)
                LanguageRegistry.enableLanguagePack(parsed.readingLanguage, parsed.uiOption)
                activeLanguageByPlugin[id] = parsed.readingLanguage to parsed.code
            }

            id == PluginIds.COMMUNITY_THEMES || record.manifest.category.equals("THEMES", ignoreCase = true) -> {
                val raw = readPluginDataText(record) ?: return
                val palettes = ThemePackLoader.parsePalettes(raw, json)
                palettes.forEach(ThemeRegistry::register)
                activeThemeIdsByPlugin[id] = palettes.map { it.id }
            }

            id == PluginIds.YOMITAN_IMPORTER -> {
                reloadCustomGlossaries()
            }

            id == PluginIds.JMDICT_PACK || record.manifest.category.equals("DICTIONARY", ignoreCase = true) -> {
                val raw = readPluginDataText(record) ?: return
                val parsed = DataPackDictionaryProvider.parseClearlyPackJson(raw, id, json) ?: return
                val (providerName, entries) = parsed
                val langs = entries.map { it.language }.toSet().ifEmpty { setOf(ReadingLanguage.JAPANESE) }
                dynamicDictionaryProviders[id] = DataPackDictionaryProvider(
                    id = id,
                    displayName = providerName,
                    supportedLanguages = langs,
                    entries = entries
                )
            }
        }
    }

    private fun deactivatePlugin(pluginId: String) {
        activeLanguageByPlugin.remove(pluginId)?.let { (lang, tag) ->
            LanguageRegistry.disableLanguagePack(lang, tag)
        }
        activeThemeIdsByPlugin.remove(pluginId)?.forEach(ThemeRegistry::unregister)
        dynamicDictionaryProviders.remove(pluginId)
        if (pluginId == PluginIds.YOMITAN_IMPORTER) {
            dynamicDictionaryProviders.keys
                .filter { it.startsWith("custom_glossary_") }
                .toList()
                .forEach { dynamicDictionaryProviders.remove(it) }
        }
    }

    private fun reloadCustomGlossaries() {
        glossariesDir.listFiles()?.forEach { file ->
            val raw = runCatching { file.readText() }.getOrNull() ?: return@forEach
            val parts = file.name.removeSuffix(".glossary").split('.')
            val langCode = parts.lastOrNull() ?: "en"
            val baseName = parts.dropLast(1).joinToString(".").substringBeforeLast('.').ifBlank { "Glossary" }
            val providerId = "custom_glossary_$baseName"
            val lang = ReadingLanguage.fromCode(langCode)
            val entries = DataPackDictionaryProvider.parseCustomGlossary(
                rawContent = raw,
                providerId = providerId,
                providerName = baseName,
                defaultLanguage = lang,
                json = json
            )
            if (entries.isNotEmpty()) {
                dynamicDictionaryProviders[providerId] = DataPackDictionaryProvider(
                    id = providerId,
                    displayName = baseName,
                    supportedLanguages = ReadingLanguage.entries.toSet(),
                    entries = entries
                )
            }
        }
    }

    private fun readPluginDataText(record: InstalledPluginRecord): String? {
        val packFile = dataPackFile(record.id)
        if (packFile.exists()) {
            return runCatching { packFile.readText() }.getOrNull()
        }
        return record.manifest.bundledAssetPath?.let { readAssetText(it) }
    }

    private fun dataPackFile(pluginId: String): File =
        File(packsDir, "${pluginId.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.json")

    private fun loadBundledCatalog() {
        val raw = readAssetText("plugins/catalog.json") ?: return
        val catalog = runCatching { json.decodeFromString<PluginCatalog>(raw) }.getOrNull() ?: return
        catalog.plugins.forEach { catalogById[it.id] = it }
    }

    private fun readAssetText(assetPath: String): String? = runCatching {
        context.assets.open(assetPath).bufferedReader().use { it.readText() }
    }.getOrNull()

    private fun fetchUrlText(url: String): String? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("Cache-Control", "no-cache")
            .header("User-Agent", "ClearlyStudio/1.0 (Android)")
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            resp.body?.string()
        }
    }.getOrNull()

    private fun loadStoreSnapshot(): PluginStoreSnapshot {
        if (!storeFile.exists()) return PluginStoreSnapshot()
        return runCatching {
            json.decodeFromString<PluginStoreSnapshot>(storeFile.readText())
        }.getOrDefault(PluginStoreSnapshot())
    }

    private fun persistStoreSnapshot() {
        runCatching {
            storeFile.writeText(json.encodeToString(storeSnapshot))
        }
    }

    private fun emitState() {
        val installedMap = storeSnapshot.installed.associateBy { it.id }
        _plugins.value = catalogById.values.map { manifest ->
            ManagedPluginState(
                manifest = manifest,
                installedRecord = installedMap[manifest.id]
            )
        }
        _enabledPluginIds.value = storeSnapshot.installed
            .filter { it.enabled }
            .map { it.id }
            .toSet()
        _customCatalogUrls.value = storeSnapshot.customCatalogUrls
    }

    companion object {
        const val OFFICIAL_CATALOG_URL =
            "https://raw.githubusercontent.com/attacker2007/Clearly/main/plugins/catalog.json"
    }
}
