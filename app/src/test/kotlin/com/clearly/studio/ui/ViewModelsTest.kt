package com.clearly.studio.ui

import com.clearly.studio.domain.model.AiProviderConfig
import com.clearly.studio.domain.model.AppSettings
import com.clearly.studio.domain.model.ProficiencyLevel
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.model.ReadingPassage
import com.clearly.studio.domain.model.Recording
import com.clearly.studio.domain.model.RecordingSortOrder
import com.clearly.studio.domain.model.RecordingType
import com.clearly.studio.domain.model.StorageSummary
import com.clearly.studio.domain.model.ThemeMode
import com.clearly.studio.domain.model.VideoQualityPreset
import com.clearly.studio.domain.provider.ContentGenerationProvider
import com.clearly.studio.domain.provider.GeneratedPassagePayload
import com.clearly.studio.domain.provider.GeneratedSpeakingGuidancePayload
import com.clearly.studio.domain.provider.GenerationErrorReason
import com.clearly.studio.domain.provider.GenerationRequest
import com.clearly.studio.domain.provider.GenerationResult
import com.clearly.studio.domain.provider.SpeakingGuidanceRequest
import com.clearly.studio.domain.provider.SpeakingGuidanceResult
import com.clearly.studio.domain.repository.ReadingRepository
import com.clearly.studio.domain.repository.RecordingRepository
import com.clearly.studio.domain.repository.SettingsRepository
import com.clearly.studio.domain.storage.MediaFileCheck
import com.clearly.studio.domain.storage.MediaStorageManager
import com.clearly.studio.domain.storage.PreparedMediaOutput
import com.clearly.studio.ui.reading.GeneratePassageViewModel
import com.clearly.studio.ui.reading.ReadingLibraryViewModel
import com.clearly.studio.ui.speaking.SpeakingGuidanceViewModel
import com.clearly.studio.ui.speaking.SpeakingViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelsTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun speakingViewModelSavesAndValidatesVideoFileSize() = runTest {
        val repo = FakeRecordingRepository()
        val storage = FakeMediaStorageManager(exists = true, sizeBytes = 4096L)
        val vm = SpeakingViewModel(repo, storage)

        val saved = vm.saveVideoRecording(
            name = "Read · Practice 1",
            contentUri = "content://video/1",
            filePath = null,
            durationMs = 5000L,
            passageId = 42L,
            passageTitle = "Practice 1"
        )
        assertNotNull(saved)
        assertEquals(4096L, saved!!.sizeBytes)
        assertEquals(42L, saved.passageId)
        assertEquals("Practice 1", saved.passageTitle)

        // When underlying file is missing or 0 bytes, never mark saved
        val badStorage = FakeMediaStorageManager(exists = false, sizeBytes = 0L)
        val vm2 = SpeakingViewModel(repo, badStorage)
        val failed = vm2.saveVideoRecording("Broken", "content://video/2", null, 5000L)
        assertNull(failed)
    }

    @Test
    fun readingLibrarySavesCustomPassageAndSupportsBookmarkToggle() = runTest {
        val repo = FakeReadingRepository()
        val vm = ReadingLibraryViewModel(repo)

        val id = vm.saveCustomPassage(
            title = "My Essay",
            content = "Paragraph one.\n\nParagraph two.",
            language = ReadingLanguage.ENGLISH,
            level = ProficiencyLevel.IELTS_7
        )
        val saved = repo.getPassage(id)
        assertNotNull(saved)
        assertEquals("My Essay", saved!!.title)

        vm.toggleBookmark(saved)
        advanceUntilIdle()
        assertEquals(true, repo.getPassage(id)!!.isBookmarked)
    }

    @Test
    fun generatePassageViewModelHandlesSuccessAndFailure() = runTest {
        val readingRepo = FakeReadingRepository()
        val settingsRepo = FakeSettingsRepository(
            AppSettings(aiConfig = AiProviderConfig(apiKey = "test-key"))
        )

        val successProvider = object : ContentGenerationProvider {
            override val providerName = "Fake"
            override suspend fun generatePassage(request: GenerationRequest, config: AiProviderConfig) =
                GenerationResult.Success(GeneratedPassagePayload("Quantum Gates", "Qubits evolve unitarily."))
        }
        val vm = GeneratePassageViewModel(successProvider, readingRepo, settingsRepo)
        advanceUntilIdle()
        vm.generate()
        advanceUntilIdle()

        assertNotNull(vm.uiState.value.generatedPassageId)
        assertNull(vm.uiState.value.errorReason)

        val failingProvider = object : ContentGenerationProvider {
            override val providerName = "Fake"
            override suspend fun generatePassage(request: GenerationRequest, config: AiProviderConfig) =
                GenerationResult.Error(GenerationErrorReason.OFFLINE)
        }
        val vmFail = GeneratePassageViewModel(failingProvider, readingRepo, settingsRepo)
        advanceUntilIdle()
        vmFail.generate()
        advanceUntilIdle()

        assertEquals(GenerationErrorReason.OFFLINE, vmFail.uiState.value.errorReason)
    }

    @Test
    fun generatePassageViewModelSavesAndRemovesCustomTopics() = runTest {
        val readingRepo = FakeReadingRepository()
        val settingsRepo = FakeSettingsRepository(AppSettings())
        val provider = object : ContentGenerationProvider {
            override val providerName = "Fake"
            override suspend fun generatePassage(request: GenerationRequest, config: AiProviderConfig) =
                GenerationResult.Error(GenerationErrorReason.NOT_CONFIGURED)
        }
        val vm = GeneratePassageViewModel(provider, readingRepo, settingsRepo)
        advanceUntilIdle()

        assertEquals(listOf(AppSettings.DEFAULT_TOPIC), vm.uiState.value.savedTopics)

        vm.setTopic("Embedded Linux")
        vm.saveCurrentTopic()
        advanceUntilIdle()
        assertEquals(listOf(AppSettings.DEFAULT_TOPIC, "Embedded Linux"), vm.uiState.value.savedTopics)

        vm.removeSavedTopic("Embedded Linux")
        advanceUntilIdle()
        assertEquals(listOf(AppSettings.DEFAULT_TOPIC), vm.uiState.value.savedTopics)
    }

    @Test
    fun speakingGuidanceViewModelGeneratesWithAndWithoutTopic() = runTest {
        val capturedRequests = mutableListOf<SpeakingGuidanceRequest>()
        val settingsRepo = FakeSettingsRepository(
            AppSettings(
                defaultLanguage = ReadingLanguage.ENGLISH,
                defaultEnglishLevel = ProficiencyLevel.IELTS_7,
                defaultJapaneseLevel = ProficiencyLevel.JLPT_N2,
                aiConfig = AiProviderConfig(apiKey = "test-key")
            )
        )
        val provider = object : ContentGenerationProvider {
            override val providerName = "Fake"
            override suspend fun generatePassage(request: GenerationRequest, config: AiProviderConfig) =
                GenerationResult.Error(GenerationErrorReason.NOT_CONFIGURED)

            override suspend fun generateSpeakingGuidance(
                request: SpeakingGuidanceRequest,
                config: AiProviderConfig
            ): SpeakingGuidanceResult {
                capturedRequests.add(request)
                return SpeakingGuidanceResult.Success(
                    GeneratedSpeakingGuidancePayload(
                        title = "Bystander Effect in Daily Life",
                        prompt = "Describe a moment when responsibility felt shared.",
                        talkingPoints = listOf("Set the scene", "What surprised you")
                    )
                )
            }
        }

        val vm = SpeakingGuidanceViewModel(provider, settingsRepo)
        advanceUntilIdle()

        // Blank topic forwards null
        vm.setTopicInput("   ")
        vm.generate()
        advanceUntilIdle()

        assertNull(capturedRequests.last().topic)
        assertEquals("Bystander Effect in Daily Life", vm.uiState.value.guidance?.title)
        assertEquals(2, vm.uiState.value.guidance?.talkingPoints?.size)

        // Optional topic is trimmed and forwarded
        vm.setTopicInput("  Psychology  ")
        vm.generate()
        advanceUntilIdle()
        assertEquals("Psychology", capturedRequests.last().topic)

        // Switching language picks the default proficiency for that language
        vm.selectLanguage(ReadingLanguage.JAPANESE)
        advanceUntilIdle()
        assertEquals(ReadingLanguage.JAPANESE, vm.uiState.value.language)
        assertEquals(ProficiencyLevel.JLPT_N2, vm.uiState.value.level)

        vm.clearGuidance()
        assertNull(vm.uiState.value.guidance)
        assertNull(vm.uiState.value.errorReason)
    }

    @Test
    fun speakingGuidanceViewModelSurfacesProviderErrors() = runTest {
        val settingsRepo = FakeSettingsRepository(
            AppSettings(aiConfig = AiProviderConfig(apiKey = "test-key"))
        )
        val provider = object : ContentGenerationProvider {
            override val providerName = "Fake"
            override suspend fun generatePassage(request: GenerationRequest, config: AiProviderConfig) =
                GenerationResult.Error(GenerationErrorReason.OFFLINE)

            override suspend fun generateSpeakingGuidance(
                request: SpeakingGuidanceRequest,
                config: AiProviderConfig
            ) = SpeakingGuidanceResult.Error(GenerationErrorReason.OFFLINE)
        }

        val vm = SpeakingGuidanceViewModel(provider, settingsRepo)
        advanceUntilIdle()
        vm.generate()
        advanceUntilIdle()

        assertEquals(GenerationErrorReason.OFFLINE, vm.uiState.value.errorReason)
        assertNull(vm.uiState.value.guidance)
    }

    private class FakeRecordingRepository : RecordingRepository {
        private val list = MutableStateFlow<List<Recording>>(emptyList())
        override fun observeRecordings(query: String, sortOrder: RecordingSortOrder): Flow<List<Recording>> = list
        override fun observeRecordingsForPassage(passageId: Long): Flow<List<Recording>> =
            list.map { items -> items.filter { it.passageId == passageId } }
        override suspend fun getRecording(id: Long): Recording? = list.value.firstOrNull { it.id == id }
        override suspend fun insertRecording(recording: Recording): Long {
            val id = (list.value.size + 1).toLong()
            list.value = list.value + recording.copy(id = id)
            return id
        }
        override suspend fun renameRecording(id: Long, newName: String) {
            list.value = list.value.map { if (it.id == id) it.copy(name = newName) else it }
        }
        override suspend fun deleteRecording(recording: Recording): Boolean {
            list.value = list.value.filterNot { it.id == recording.id }
            return true
        }
        override suspend fun verifyMediaExists(recording: Recording): Boolean = true
    }

    private class FakeMediaStorageManager(
        private val exists: Boolean,
        private val sizeBytes: Long
    ) : MediaStorageManager {
        override fun hasEnoughStorage(minBytes: Long) = true
        override fun getAvailableStorageBytes() = 1_000_000_000L
        override fun createMediaOutput(type: RecordingType, baseName: String): PreparedMediaOutput? = null
        override fun finalizeMediaOutput(output: PreparedMediaOutput, type: RecordingType) =
            MediaFileCheck(exists, sizeBytes)
        override fun checkMedia(contentUri: String, filePath: String?) = MediaFileCheck(exists, sizeBytes)
        override fun deleteMedia(contentUri: String, filePath: String?) = true
        override fun getAudioDirectoryDisplay() = "Recordings/Clearly/Speaking/Audio"
        override fun getVideoDirectoryDisplay() = "Movies/Clearly/Speaking/Video"
    }

    private class FakeReadingRepository : ReadingRepository {
        private val list = MutableStateFlow<List<ReadingPassage>>(emptyList())
        override fun observePassages(query: String, bookmarkedOnly: Boolean): Flow<List<ReadingPassage>> = list
        override fun observePassage(id: Long): Flow<ReadingPassage?> = list.map { l -> l.firstOrNull { it.id == id } }
        override suspend fun getPassage(id: Long): ReadingPassage? = list.value.firstOrNull { it.id == id }
        override suspend fun insertPassage(passage: ReadingPassage): Long {
            val id = (list.value.size + 1).toLong()
            list.value = list.value + passage.copy(id = id)
            return id
        }
        override suspend fun renamePassage(id: Long, newTitle: String) {}
        override suspend fun toggleBookmark(id: Long, isBookmarked: Boolean) {
            list.value = list.value.map { if (it.id == id) it.copy(isBookmarked = isBookmarked) else it }
        }
        override suspend fun updateReadingPosition(id: Long, scrollPosition: Int) {}
        override suspend fun markOpened(id: Long) {}
        override suspend fun deletePassage(id: Long) {
            list.value = list.value.filterNot { it.id == id }
        }
    }

    private class FakeSettingsRepository(initial: AppSettings) : SettingsRepository {
        override val settings = MutableStateFlow(initial)
        override suspend fun setThemeMode(mode: ThemeMode) {}
        override suspend fun setThemePaletteId(paletteId: String) {}
        override suspend fun setUiLanguageTag(tag: String) {}
        override suspend fun setDefaultLanguage(language: ReadingLanguage) {}
        override suspend fun setMainLanguage(language: ReadingLanguage) {}
        override suspend fun setDefaultProficiency(level: ProficiencyLevel) {}
        override suspend fun setVideoQuality(quality: VideoQualityPreset) {}
        override suspend fun setReaderFontSize(sizeSp: Float) {}
        override suspend fun setReaderLineHeight(multiplier: Float) {}
        override suspend fun setOnlineDictionaryFallback(enabled: Boolean) {}
        override suspend fun setEnabledDictionaryIds(ids: Set<String>) {}
        override suspend fun setDefaultDictionaryId(id: String) {}
        override suspend fun addSavedTopic(topic: String) {
            val cleaned = topic.trim()
            if (cleaned.isNotEmpty() && settings.value.savedTopics.none { it.equals(cleaned, ignoreCase = true) }) {
                settings.value = settings.value.copy(savedTopics = settings.value.savedTopics + cleaned)
            }
        }
        override suspend fun removeSavedTopic(topic: String) {
            val remaining = settings.value.savedTopics.filterNot { it.equals(topic.trim(), ignoreCase = true) }
            settings.value = settings.value.copy(
                savedTopics = remaining.ifEmpty { listOf(AppSettings.DEFAULT_TOPIC) }
            )
        }
        override suspend fun updateAiConfig(config: AiProviderConfig) {}
        override suspend fun getStorageSummary() = StorageSummary()
    }
}
