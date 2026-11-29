package com.clearly.studio.domain.plugin

import kotlinx.serialization.Serializable

object PluginIds {
    const val LANG_JAPANESE = "clearly.lang.ja"
    const val LANG_ARABIC = "clearly.lang.ar"
    const val LANG_SPANISH = "clearly.lang.es"
    const val LANG_FRENCH = "clearly.lang.fr"
    const val JMDICT_PACK = "clearly.plugin.jmdict-pack"
    const val YOMITAN_IMPORTER = "clearly.plugin.yomitan-importer"
    const val SHADOWING_TTS = "clearly.plugin.shadowing-tts"
    const val ARTICLE_IMPORTER = "clearly.plugin.article-importer"
    const val FULL_TEXT_TRANSLATOR = "clearly.plugin.full-text-translator"
    const val ANKI_EXPORT = "clearly.plugin.anki-export"
    const val COMMUNITY_THEMES = "clearly.plugin.community-themes"
    const val LOCAL_BACKUP = "clearly.plugin.local-backup"
    const val STREAK_TRACKER = "clearly.plugin.streak-tracker"
}

@Serializable
data class PluginManifest(
    val id: String,
    val name: String,
    val version: String,
    val minAppVersion: String = "0.2.0",
    val author: String = "Community",
    val category: String = "OTHER",
    val description: String = "",
    val license: String = "MIT",
    val manifestUrl: String? = null,
    val dataUrl: String? = null,
    val bundledAssetPath: String? = null,
    val changelog: String? = null
)

@Serializable
data class PluginCatalog(
    val schemaVersion: Int = 1,
    val catalogName: String = "Clearly Plugin Catalog",
    val updatedAt: String = "",
    val plugins: List<PluginManifest> = emptyList()
)

@Serializable
data class InstalledPluginRecord(
    val id: String,
    val installedVersion: String,
    val enabled: Boolean = true,
    val sourceUrl: String? = null,
    val installedAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = installedAtMs,
    val manifest: PluginManifest
)

@Serializable
data class PluginStoreSnapshot(
    val schemaVersion: Int = 1,
    val installed: List<InstalledPluginRecord> = emptyList(),
    val customCatalogUrls: List<String> = emptyList()
)

data class ManagedPluginState(
    val manifest: PluginManifest,
    val installedRecord: InstalledPluginRecord? = null
) {
    val id: String get() = manifest.id
    val isInstalled: Boolean get() = installedRecord != null
    val isEnabled: Boolean get() = installedRecord?.enabled == true
    val installedVersion: String? get() = installedRecord?.installedVersion
    val availableVersion: String get() = manifest.version
    val hasUpdate: Boolean
        get() = installedRecord != null &&
            SemVerComparator.isNewer(candidate = manifest.version, current = installedRecord.installedVersion)
}

/**
 * Lightweight SemVer comparator so plugins can be versioned and updated independently
 * of the main Clearly app version.
 */
object SemVerComparator {
    fun isNewer(candidate: String, current: String): Boolean = compare(candidate, current) > 0

    fun compare(a: String, b: String): Int {
        val (aCore, aPre) = splitParts(a)
        val (bCore, bPre) = splitParts(b)

        val maxLen = maxOf(aCore.size, bCore.size)
        for (i in 0 until maxLen) {
            val av = aCore.getOrElse(i) { 0 }
            val bv = bCore.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }

        // Release version (no prerelease) is newer than prerelease (e.g. 1.0.0 > 1.0.0-beta.1)
        return when {
            aPre == null && bPre == null -> 0
            aPre == null -> 1
            bPre == null -> -1
            else -> aPre.compareTo(bPre)
        }
    }

    private fun splitParts(raw: String): Pair<List<Int>, String?> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
        val dashIdx = cleaned.indexOf('-')
        val coreStr = if (dashIdx >= 0) cleaned.substring(0, dashIdx) else cleaned
        val preStr = if (dashIdx >= 0) cleaned.substring(dashIdx + 1) else null
        val nums = coreStr.split('.').map { it.toIntOrNull() ?: 0 }
        return nums to preStr
    }
}
