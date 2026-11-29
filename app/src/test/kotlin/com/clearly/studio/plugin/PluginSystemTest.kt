package com.clearly.studio.plugin

import com.clearly.studio.data.plugin.AnkiAndBackupService
import com.clearly.studio.data.plugin.DataPackDictionaryProvider
import com.clearly.studio.data.plugin.ThemePackLoader
import com.clearly.studio.data.plugin.WebArticleExtractor
import com.clearly.studio.domain.model.PassageSource
import com.clearly.studio.domain.model.ProficiencyLevel
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.model.ReadingPassage
import com.clearly.studio.domain.model.VocabularyItem
import com.clearly.studio.domain.plugin.InstalledPluginRecord
import com.clearly.studio.domain.plugin.ManagedPluginState
import com.clearly.studio.domain.plugin.PluginManifest
import com.clearly.studio.domain.plugin.SemVerComparator
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PluginSystemTest {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Test
    fun semVerComparatorDetectsIndependentPluginUpdates() {
        assertTrue(SemVerComparator.isNewer("1.1.0", "1.0.0"))
        assertTrue(SemVerComparator.isNewer("1.0.1", "1.0.0"))
        assertTrue(SemVerComparator.isNewer("2.0.0", "1.9.9"))
        assertTrue(SemVerComparator.isNewer("1.0.0", "1.0.0-beta.1"))
        assertFalse(SemVerComparator.isNewer("1.0.0", "1.0.0"))
        assertFalse(SemVerComparator.isNewer("0.9.9", "1.0.0"))

        val manifest = PluginManifest(id = "test.plug", name = "Test", version = "1.2.0")
        val installed = InstalledPluginRecord(
            id = "test.plug",
            installedVersion = "1.0.0",
            enabled = true,
            manifest = manifest.copy(version = "1.0.0")
        )
        val state = ManagedPluginState(manifest = manifest, installedRecord = installed)
        assertTrue(state.hasUpdate)
    }

    @Test
    fun dataPackDictionaryParsesClearlyJsonYomitanAndCsv() = runTest {
        val yomitanJson = """
            [
              ["音読", "おんどく", "noun", "", 0, ["reading aloud", "oral reading"], 1, ""]
            ]
        """.trimIndent()
        val yomitanEntries = DataPackDictionaryProvider.parseCustomGlossary(
            rawContent = yomitanJson,
            providerId = "custom_yomitan",
            providerName = "Yomitan",
            defaultLanguage = ReadingLanguage.JAPANESE,
            json = json
        )
        assertEquals(1, yomitanEntries.size)
        assertEquals("音読", yomitanEntries.first().headword)
        assertEquals("おんどく", yomitanEntries.first().readingKana)

        val csv = """
            word,meaning,reading,pos
            algorithm,A step-by-step procedure for solving a problem,/ˈæl.ɡə.rɪ.ðəm/,noun
        """.trimIndent()
        val csvEntries = DataPackDictionaryProvider.parseCustomGlossary(
            rawContent = csv,
            providerId = "custom_csv",
            providerName = "CS Glossary",
            defaultLanguage = ReadingLanguage.ENGLISH,
            json = json
        )
        assertEquals(1, csvEntries.size)

        val provider = DataPackDictionaryProvider(
            id = "custom_csv",
            displayName = "CS Glossary",
            supportedLanguages = setOf(ReadingLanguage.ENGLISH),
            entries = csvEntries
        )
        val hit = provider.lookup("Algorithm", ReadingLanguage.ENGLISH)
        assertNotNull(hit)
        assertTrue(hit!!.senses.first().definition.contains("step-by-step"))
    }

    @Test
    fun themePackLoaderParsesPalettesFromJson() {
        val raw = """
            {
              "packVersion": "1.0.0",
              "palettes": [
                {
                  "id": "custom_ink",
                  "displayName": "Custom Ink",
                  "light": {
                    "primary": "#111111", "onPrimary": "#FFFFFF",
                    "primaryContainer": "#E8E8E8", "onPrimaryContainer": "#111111",
                    "secondary": "#525252", "onSecondary": "#FFFFFF",
                    "background": "#FFFFFF", "onBackground": "#0A0A0A",
                    "surface": "#F7F7F7", "onSurface": "#0A0A0A",
                    "surfaceVariant": "#EFEFEF", "onSurfaceVariant": "#525252",
                    "outline": "#D4D4D4"
                  },
                  "dark": {
                    "primary": "#E5E5E5", "onPrimary": "#000000",
                    "primaryContainer": "#262626", "onPrimaryContainer": "#F5F5F5",
                    "secondary": "#A3A3A3", "onSecondary": "#0A0A0A",
                    "background": "#000000", "onBackground": "#F2F2F2",
                    "surface": "#0B0B0B", "onSurface": "#F2F2F2",
                    "surfaceVariant": "#161616", "onSurfaceVariant": "#A3A3A3",
                    "outline": "#262626"
                  }
                }
              ]
            }
        """.trimIndent()
        val palettes = ThemePackLoader.parsePalettes(raw, json)
        assertEquals(1, palettes.size)
        assertEquals("custom_ink", palettes.first().id)
        assertEquals("Custom Ink", palettes.first().displayName)
    }

    @Test
    fun webArticleExtractorExtractsCleanTitleAndParagraphs() {
        val html = """
            <html>
              <head><title>Quantum Bits Explained</title><style>body{color:red;}</style></head>
              <body>
                <nav><p>Home About Contact Navigation Links Here</p></nav>
                <article>
                  <p>Quantum computing uses superposition and entanglement to process complex calculations.</p>
                  <p>Error correction remains one of the most active research areas in modern hardware.</p>
                </article>
                <script>console.log("ignore me");</script>
              </body>
            </html>
        """.trimIndent()

        val extractor = WebArticleExtractor(OkHttpClient())
        val article = extractor.extractFromHtml(html, "https://example.com/quantum")
        assertNotNull(article)
        assertEquals("Quantum Bits Explained", article!!.title)
        assertTrue(article.content.contains("superposition"))
        assertFalse(article.content.contains("ignore me"))
        assertFalse(article.content.contains("Navigation Links"))
    }

    @Test
    fun ankiExportAndBackupRoundTripPreserveData() {
        val vocab = listOf(
            VocabularyItem(
                word = "音読",
                reading = "おんどく",
                meaning = "reading aloud",
                partOfSpeech = "noun",
                language = ReadingLanguage.JAPANESE,
                savedAtMs = 1000L
            )
        )
        val tsv = AnkiAndBackupService.exportVocabularyToAnkiTsv(vocab)
        assertTrue(tsv.contains("音読\tおんどく\treading aloud\tnoun\tclearly ja"))

        val passages = listOf(
            ReadingPassage(
                title = "Sample",
                content = "Paragraph content.",
                language = ReadingLanguage.ENGLISH,
                proficiencyLevel = ProficiencyLevel.IELTS_7,
                source = PassageSource.CUSTOM,
                createdAtMs = 2000L
            )
        )
        val backupJson = AnkiAndBackupService.exportBackupJson(passages, vocab, emptyList(), json)
        val parsed = AnkiAndBackupService.parseBackupJson(backupJson, json)
        assertNotNull(parsed)
        assertEquals(1, parsed!!.passages.size)
        assertEquals(1, parsed.vocabulary.size)
        assertEquals("Sample", parsed.passages.first().title)
    }

    @Test
    fun languagePackLoaderParsesRtlArabicPack() {
        val raw = """
            {
              "packVersion": "1.0.0",
              "code": "ar",
              "nativeName": "العربية",
              "englishName": "Arabic",
              "isRtl": true,
              "aiPromptInstruction": "Write in natural Modern Standard Arabic calibrated to {level}."
            }
        """.trimIndent()
        val parsed = com.clearly.studio.data.plugin.LanguagePackLoader.parse(raw, json)
        assertNotNull(parsed)
        assertEquals(ReadingLanguage.ARABIC, parsed!!.readingLanguage)
        assertTrue(parsed.uiOption.isRtl)
        assertEquals("العربية", parsed.uiOption.nativeLabel)
    }

    @Test
    fun backupValidationReportsWarningsAndErrorsCleanly() {
        val corrupt = AnkiAndBackupService.parseAndValidateBackup("not json", json)
        assertTrue(corrupt is com.clearly.studio.data.plugin.BackupParseOutcome.Error)

        val futureSchemaWithBadEntry = """
            {
              "schemaVersion": 99,
              "passages": [
                {"title": "Valid", "content": "Hello world.", "languageCode": "zz", "proficiencyLevelId": "ielts_7", "source": "CUSTOM"},
                {"title": "", "content": "Missing title", "languageCode": "en", "proficiencyLevelId": "ielts_7", "source": "CUSTOM"}
              ],
              "vocabulary": []
            }
        """.trimIndent()
        val outcome = AnkiAndBackupService.parseAndValidateBackup(futureSchemaWithBadEntry, json)
        assertTrue(outcome is com.clearly.studio.data.plugin.BackupParseOutcome.Success)
        val success = outcome as com.clearly.studio.data.plugin.BackupParseOutcome.Success
        assertEquals(1, success.archive.passages.size)
        assertTrue(success.warnings.any { it.contains("newer schema") })
        assertTrue(success.warnings.any { it.contains("incomplete passage") })
        assertTrue(success.warnings.any { it.contains("zz") })
    }

    @Test
    fun fullTextTranslationServiceStripsFuriganaAndTranslatesParagraphs() = runTest {
        val fakeProvider = object : com.clearly.studio.domain.provider.TranslationProvider {
            override val id = "fake"
            override val displayName = "Fake"
            override suspend fun translate(
                text: String,
                sourceLanguage: ReadingLanguage,
                targetLanguage: ReadingLanguage
            ) = com.clearly.studio.domain.model.TranslationResult(
                sourceText = text,
                translatedText = "EN:$text",
                sourceLanguage = sourceLanguage,
                targetLanguage = targetLanguage,
                providerName = displayName
            )
        }
        val service = com.clearly.studio.data.plugin.FullTextTranslationService(fakeProvider)
        val res = service.translateParagraphs(
            paragraphs = listOf("日本語[にほんご]の勉強[べんきょう]。", "毎日[まいにち]練習[れんしゅう]します。"),
            sourceLanguage = ReadingLanguage.JAPANESE,
            targetLanguage = ReadingLanguage.ENGLISH
        )
        assertTrue(res is com.clearly.studio.data.plugin.FullTextTranslationResult.Success)
        val translated = (res as com.clearly.studio.data.plugin.FullTextTranslationResult.Success).translatedParagraphs
        assertEquals(2, translated.size)
        assertEquals("EN:日本語の勉強。", translated[0])
        assertFalse(translated[0].contains("["))
    }

    @Test
    fun streakTrackerComputesCurrentAndLongestStreak() {
        val today = java.time.LocalDate.of(2026, 11, 29)
        val dates = setOf(
            "2026-11-20", "2026-11-21", "2026-11-22", "2026-11-23", // 4-day historical best
            "2026-11-27", "2026-11-28", "2026-11-29" // 3-day current streak
        )
        val snap = com.clearly.studio.data.plugin.StreakTracker.computeSnapshot(dates, today)
        assertEquals(3, snap.currentStreakDays)
        assertEquals(4, snap.longestStreakDays)
        assertTrue(snap.practicedToday)
        assertEquals(7, snap.totalPracticeDays)
        assertEquals(listOf(true, false, false, false, true, true, true), snap.last7Days)
    }
}
