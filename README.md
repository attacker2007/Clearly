# Clearly — Open-Access Speaking & Reading Studio

[![Android](https://img.shields.io/badge/Platform-Android%208.0%2B-3DDC84?logo=android&logoColor=white)](https://github.com/attacker2007/Clearly/releases)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Local-First](https://img.shields.io/badge/Privacy-100%25%20Local--First-284B63)](#privacy--local-first-design)

**Clearly** is a calm, open-access, local-first Android studio for deliberate speaking and reading practice. Built with Kotlin, Jetpack Compose, Material 3, Room, DataStore, CameraX, and AndroidX Media3.

Originally built for personal daily practice and shared openly so anyone can use, study, fork, or extend it — with **no accounts, no gamification, no ads, no analytics, and no automatic cloud uploads**.

---

## Highlights

## Screenshots

> Drop screenshots into `docs/screenshots/` using the filenames below (and optionally copy them to `fastlane/metadata/android/en-US/images/phoneScreenshots/` for F-Droid / IzzyOnDroid).

| Speaking Studio | Reading & Furigana | Multi-Dictionary | Plugin Manager |
|---|---|---|---|
| ![Speaking Studio](docs/screenshots/01_speaking_studio.png) | ![Japanese Reader](docs/screenshots/02_reader_furigana.png) | ![Multi-Dictionary](docs/screenshots/03_dictionary_sheet.png) | ![Plugin Manager](docs/screenshots/04_plugin_manager.png) |

| Tablet / Landscape | Dark / Theme Palette |
|---|---|
| ![Tablet Layout](docs/screenshots/05_tablet_landscape.png) | ![Dark Theme](docs/screenshots/06_dark_theme.png) |

---

### Speaking Studio
- **Audio & Video Recording**: Foreground audio recorder with live waveform, pause/resume, interruption handling, and CameraX 720p/1080p video recording with front/rear switching.
- **Read-Aloud Practice**: Record audio or video directly inside any reading passage and jump between your recording and its linked text without losing playback position.
- **Clean Playback Lifecycle**: Media3 playback pauses cleanly when backgrounded or switching screens, stops when exiting the player, and remembers your position when checking the passage text.

### Reading Studio
- **Distraction-Free Reader**: Adjustable font size and line spacing, Light/Dark themes with multiple color palettes (*Editorial Studio*, *Warm Sepia*, *Quiet Sage*), persistent scroll position, and tap-to-hide chrome.
- **Japanese Reading Guides & Script Modes**: Switch Japanese passages between **Furigana** (kanji with reading guides above), **Kanji**, **Hiragana (ひらがな)**, **Katakana (カタカナ)**, and **Hepburn Romaji** — with automatic Unicode cleanup and kana+romaji dictionary readings.
- **Multi-Dictionary, Context Abbreviations & Translation**:
  - Enable **multiple dictionaries simultaneously** (Offline Starter, Context Abbreviations, Free Dictionary, Jisho, Wiktionary) and choose one as your **Default**.
  - **Context-Aware Abbreviations**: Acronyms and abbreviations (such as `ML`, `API`, `OS`, `RAM`, `AI`, `GDP`, `JLPT`) are ranked using the surrounding passage context.
  - **Cross-Language Translation**: Automatically translate words from any reading language into your chosen **Main Language**.
- **Multi-Language Reading & UI**: Built-in reading support for **English**, **Japanese (日本語)**, **Spanish (Español)**, and **French (Français)**, plus in-app UI language switching (**System**, **English**, **日本語**).
- **Optional AI Passage Generation**: Bring your own **Gemini** or **OpenAI-Compatible** (OpenRouter, OpenAI, self-hosted proxy) key to generate level-calibrated passages. Works 100% offline with custom text and `.txt` imports.

---

## Download & Install

### Direct APK (GitHub Releases)
1. Download the latest `Clearly-v*.apk` from [GitHub Releases](https://github.com/attacker2007/Clearly/releases).
2. Install it on Android 8.0 (API 26) or newer. All releases from `v0.3.1` / `v1.0.0` onward are signed with a consistent release key so future updates install cleanly in-place.

### Automatic Updates with Obtainium
If you use [Obtainium](https://obtainium.imranr.dev/), add this repository URL directly to receive automatic update notifications from GitHub Releases:
```text
https://github.com/attacker2007/Clearly
```

### Optional Language Packs & Plugins
Only **English** is enabled out of the box so the app stays uncluttered. Open **Settings → Manage Optional Plugins** to install, enable, or independently update any of the optional packs below — or paste a community `catalog.json` / `plugin.json` URL:

| Pack / Plugin | Category | What It Adds |
|---|---|---|
| **Japanese Language Pack (日本語)** | Language | Japanese UI + Text (JLPT N5–N1, Furigana, Hiragana, Katakana, Romaji) |
| **Arabic Language Pack (العربية)** | Language | Arabic UI (full RTL layout) + Text (CEFR A1–C2) |
| **Spanish / French Language Packs** | Language | Optional Español / Français reading & translation support |
| **JMdict & Kanji Extended Pack** | Dictionary | Offline Japanese-English study lexicon with kanji breakdowns |
| **Custom Glossary Importer** | Dictionary | Import CSV, TSV, JSON, or Yomitan `term_bank` glossaries locally |
| **TTS & Shadowing Companion** | Speaking | On-device TTS read-aloud in the reader + `0.75x–1.5x` audio speed |
| **Web Article Importer** | Reading | Clean reader-mode text extraction from any web article URL |
| **Full-Text Passage Translator** | Reading | Translate entire passages with Original, Parallel, and Translated views |
| **Anki Exporter & Flashcards** | Vocabulary | Export saved vocabulary to Anki TSV + minimal flashcard review |
| **Community Theme Pack** | Themes | OLED True Black, Nord Frost, Solarized Paper, High Contrast |
| **Local Archive Backup** | Sync | Portable JSON backup & restore with schema/duplicate validation |
| **Daily Streak Builder** | Habits | Optional calm daily practice streak tracker with 7-day consistency dots |

### Testing & Feedback
Testers and contributors are very welcome!
- Found a bug or layout quirk (especially on tablets, foldables, split-screen, or RTL)? [Open a Bug Report](https://github.com/attacker2007/Clearly/issues/new?template=bug_report.yml).
- Want a new language pack, theme, or optional plugin? [Submit a Request](https://github.com/attacker2007/Clearly/issues/new?template=feature_or_plugin_request.yml) or open a PR adding a folder under `plugins/`.

### Optional AI Configuration
1. Open **Settings → AI Text Generation (Optional)**.
2. Choose **Gemini** or **OpenAI-Compatible** (OpenRouter / OpenAI / custom proxy), enter your key and model, and tap **Save**.
3. Credentials are stored locally on your device only.

---

## Extending Clearly

Clearly is structured around lightweight registries so adding new themes, languages, plugins, or features takes minimal code:

### 1. Add a New Theme Palette
Register a `ClearlyThemePalette` (Light + Dark `ColorScheme`) in [`ThemeRegistry.kt`](app/src/main/kotlin/com/clearly/studio/ui/theme/ThemeRegistry.kt) or from a plugin:

```kotlin
ThemeRegistry.register(
    ClearlyThemePalette(
        id = "midnight",
        displayName = "Midnight Ink",
        lightColors = lightColorScheme(/* ... */),
        darkColors = darkColorScheme(/* ... */)
    )
)
```
It appears automatically in **Settings → Appearance → Color palette**.

### 2. Add a New UI Language
1. Copy `app/src/main/res/values/strings.xml` to `app/src/main/res/values-<lang>/strings.xml` and translate the strings.
2. Add one entry to [`LanguageRegistry.kt`](app/src/main/kotlin/com/clearly/studio/domain/language/LanguageRegistry.kt):
   ```kotlin
   LanguageRegistry.registerUiLanguage(UiLanguageOption("es", "Español"))
   ```
It appears immediately in **Settings → Appearance → App language**.

### 3. Add a New Text / Reading Language
1. Add the language enum entry and proficiency levels in [`ReadingModels.kt`](app/src/main/kotlin/com/clearly/studio/domain/model/ReadingModels.kt).
2. Register a `ReadingLanguagePack` in [`LanguageRegistry.kt`](app/src/main/kotlin/com/clearly/studio/domain/language/LanguageRegistry.kt) (prompt instructions, length guidance, and optional custom tokenizer).

### 4. Add a New Plugin (Dictionaries, Translators, Themes, Languages, Features)
Implement [`ClearlyPlugin`](app/src/main/kotlin/com/clearly/studio/domain/plugin/ClearlyPlugin.kt) and register it in [`AppContainer.kt`](app/src/main/kotlin/com/clearly/studio/di/AppContainer.kt):

```kotlin
class MyCustomPlugin : ClearlyPlugin {
    override val id = "community.my_plugin"
    override val name = "My Custom Plugin"
    override val version = "1.0.0"
    override val description = "Adds a custom offline dictionary and theme."

    override fun dictionaryProviders() = listOf(MyDictionaryProvider())
    override fun themePalettes() = listOf(MyCustomPalette)
}
```
All contributed dictionaries, themes, languages, and features are wired automatically into Settings and the Reader.

### 5. Add a New Feature Screen
1. Define a route in [`ClearlyNavGraph.kt`](app/src/main/kotlin/com/clearly/studio/ui/navigation/ClearlyNavGraph.kt) and expose a `FeatureModuleDescriptor` from your `ClearlyPlugin`.
2. Add your ViewModel and Compose screen under `app/src/main/kotlin/com/clearly/studio/ui/<feature>/`.

---

## Architecture

Clean Architecture + MVVM under `com.clearly.studio`:
- `domain/`: Pure models, repository contracts, `LanguageRegistry`, `ClearlyPlugin` / `PluginRegistry`, and provider interfaces.
- `data/`: Room database (`ClearlyDatabase` with exported schemas), DataStore preferences, MediaStore storage, multi-dictionary + context-abbreviation + translation providers, Japanese script/tokenizer engine, and AI providers.
- `service/`: `AudioRecordingService` (foreground mic service) and `AudioPlaybackService` (Media3 `MediaSessionService`).
- `ui/`: Minimalist Jetpack Compose screens, `ThemeRegistry`, ViewModels, and Navigation Compose graph.

---

## Privacy & Local-First Design

- **Audio recordings**: `Recordings/Clearly/Speaking/Audio/` (Android 12+), `Music/Clearly/Speaking/Audio/` (Android 10–11), or app-scoped storage (Android 8–9).
- **Video recordings**: `Movies/Clearly/Speaking/Video/` (Android 10+) or app-scoped storage (Android 8–9).
- **App data**: Local Room database (`clearly_studio.db`) and DataStore (`clearly_settings`).
- **Optional external services**: Free Dictionary API, Jisho API, Wiktionary REST API, MyMemory Translation API, and user-configured Gemini / OpenAI-compatible endpoints. All online lookups can be toggled off in Settings.

---

## Build & Test

Requires **JDK 17** and **Android SDK** (`compileSdk 36`, `targetSdk 35`, `minSdk 26`).

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.

For release & versioning rules, see [VERSIONING.md](VERSIONING.md).
