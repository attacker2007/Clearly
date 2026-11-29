# Clearly — Personal Speaking & Reading Studio

A minimalist, local-first native Android application for personal speaking and reading practice. Built with Kotlin, Jetpack Compose, Material 3, Room, DataStore, CameraX, and AndroidX Media3.

No accounts, no gamification, no ads, no analytics, and no automatic cloud uploads.

## Features

### Speaking Studio
- **Audio Recording**: Start, pause, resume, stop & save, live audio level waveform, optional naming, background foreground-service recording, automatic pause on audio focus interruptions (such as incoming phone calls), and file verification before marking saved.
- **Video Recording**: CameraX live preview, front/rear camera switching, 720p/1080p quality presets, start/pause/resume/stop recording.
- **Recording Library**: Chronological library with audio/video indicators, duration, date/time, file size, missing-file detection, search by name, sort (Newest / Oldest / Name), rename, delete with confirmation, and native Media3 playback (with background audio MediaSession controls).

### Reading Studio
- **Reading Library**: Organizes custom and generated passages with bookmarking, search, rename, and deletion.
- **Custom Reading Materials**: Paste text or import `.txt` files with full paragraph preservation, language, and proficiency tagging. Works 100% offline.
- **Distraction-Free Reader**: Adjustable font size and line spacing, light/dark themes, persistent reading scroll position, and tap-to-hide chrome.
- **Integrated Dictionary & Thesaurus**: Tap any word (or search a phrase) without leaving the passage. Includes rule-based + lexicon-assisted Japanese tokenization for space-free Japanese text, local Room lookup caching, a bundled offline starter lexicon, and optional online fallback.
- **Vocabulary Collection**: Personal reference list storing word, reading/IPA, meaning, part of speech, language, source passage, and date saved.
- **Optional AI Text Generation**: Provider-independent architecture with a Gemini implementation supporting English (IELTS Band 4–9, CEFR A1–C2) and Japanese (JLPT N5–N1), Short/Medium/Long lengths, and preset or custom topics.

## Architecture

Clean Architecture + MVVM structured under `com.clearly.studio`:
- `domain/`: Pure models (including cloud-sync-ready `syncState` / `remoteId` fields), repository contracts, provider interfaces (`ContentGenerationProvider`, `DictionaryProvider`, `JapaneseTokenizer`), and `MediaStorageManager`.
- `data/`: Room database (`ClearlyDatabase` with exported schemas), DataStore preferences (`SettingsDataStore`), MediaStore storage (`AndroidMediaStorageManager`), dictionary providers, Japanese tokenizer, and Gemini REST provider.
- `service/`: `AudioRecordingService` (foreground microphone service) and `AudioPlaybackService` (Media3 `MediaSessionService`).
- `ui/`: Minimalist Compose screens, Material 3 editorial theme, ViewModels, and Navigation Compose graph.

## Local Storage Locations

- **Audio recordings**: `Recordings/Clearly/Speaking/Audio/` (Android 12+), `Music/Clearly/Speaking/Audio/` (Android 10–11), or app-scoped `Speaking/Audio/` (Android 8–9).
- **Video recordings**: `Movies/Clearly/Speaking/Video/` (Android 10+) or app-scoped `Speaking/Video/` (Android 8–9).
- **Structured data**: Local Room database (`clearly_studio.db`) and DataStore (`clearly_settings`).

## External Services (Optional)

All external requests are optional and clearly marked in the UI:
1. **Free Dictionary API** (`api.dictionaryapi.dev`) — English online dictionary fallback (definitions, IPA, examples, synonyms, antonyms).
2. **Jisho API** (`jisho.org/api/v1/search/words`) — Japanese online dictionary fallback (readings, kanji, meanings, JLPT tags).
3. **Gemini API** (`generativelanguage.googleapis.com`) or a user-configured **backend proxy URL** — optional passage generation. No API keys are hardcoded or committed.

### Configuring Gemini API (Optional)
1. Open **Settings** (gear icon) -> **AI Text Generation (Optional)**.
2. Enter your Gemini API key (or a personal backend proxy URL) and optional model name (defaults to `gemini-2.5-flash`).
3. Tap **Save**. Keys are stored locally in DataStore on your device only. Note that a Google AI Pro subscription does not automatically include Gemini API billing.

## Download & Install (Beta)

Download the latest `Clearly-v*.apk` from the [GitHub Releases](https://github.com/attacker2007/Clearly/releases) page and install it on your Android device (Android 8.0 / API 26 or higher).

## Versioning

Clearly follows strict Semantic Versioning with a monotonic `versionCode` managed in `version.properties`. See [VERSIONING.md](VERSIONING.md) for the full beta and stable release rules.

## Build & Test

Requires JDK 17 and Android SDK (compileSdk 36, targetSdk 35, minSdk 26).

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
