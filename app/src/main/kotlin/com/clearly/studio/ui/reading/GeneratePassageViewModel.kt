package com.clearly.studio.ui.reading

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clearly.studio.domain.model.PassageSource
import com.clearly.studio.domain.model.ProficiencyLevel
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.model.ReadingLength
import com.clearly.studio.domain.model.ReadingPassage
import com.clearly.studio.domain.provider.ContentGenerationProvider
import com.clearly.studio.domain.provider.GenerationErrorReason
import com.clearly.studio.domain.provider.GenerationRequest
import com.clearly.studio.domain.provider.GenerationResult
import com.clearly.studio.domain.repository.ReadingRepository
import com.clearly.studio.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GeneratePassageUiState(
    val language: ReadingLanguage = ReadingLanguage.ENGLISH,
    val level: ProficiencyLevel = ProficiencyLevel.IELTS_7,
    val length: ReadingLength = ReadingLength.MEDIUM,
    val topic: String = com.clearly.studio.domain.model.AppSettings.DEFAULT_TOPIC,
    val savedTopics: List<String> = listOf(com.clearly.studio.domain.model.AppSettings.DEFAULT_TOPIC),
    val isLoading: Boolean = false,
    val isAiConfigured: Boolean = false,
    val errorReason: GenerationErrorReason? = null,
    val errorDetails: String? = null,
    val generatedPassageId: Long? = null
)

class GeneratePassageViewModel(
    private val generationProvider: ContentGenerationProvider,
    private val readingRepository: ReadingRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(GeneratePassageUiState())
    val uiState: StateFlow<GeneratePassageUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                _uiState.update { current ->
                    val defaultLevel = settings.defaultProficiencyFor(current.language)
                    current.copy(
                        isAiConfigured = settings.aiConfig.isConfigured,
                        savedTopics = settings.savedTopics,
                        level = if (current.level.language == current.language) current.level else defaultLevel
                    )
                }
            }
        }
    }

    fun selectLanguage(language: ReadingLanguage) {
        viewModelScope.launch {
            val settings = settingsRepository.settings.first()
            val nextLevel = settings.defaultProficiencyFor(language)
            _uiState.update {
                it.copy(
                    language = language,
                    level = nextLevel,
                    errorReason = null
                )
            }
        }
    }

    fun selectLevel(level: ProficiencyLevel) {
        _uiState.update { it.copy(level = level, errorReason = null) }
    }

    fun selectLength(length: ReadingLength) {
        _uiState.update { it.copy(length = length, errorReason = null) }
    }

    fun setTopic(topic: String) {
        _uiState.update { it.copy(topic = topic, errorReason = null) }
    }

    fun saveCurrentTopic() {
        val cleaned = _uiState.value.topic.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            settingsRepository.addSavedTopic(cleaned)
        }
    }

    fun removeSavedTopic(topic: String) {
        viewModelScope.launch {
            settingsRepository.removeSavedTopic(topic)
        }
    }

    fun generate() {
        val current = _uiState.value
        val cleanedTopic = current.topic.trim()
        if (cleanedTopic.isEmpty() || current.isLoading) return

        _uiState.update { it.copy(isLoading = true, errorReason = null, errorDetails = null) }

        viewModelScope.launch {
            val config = settingsRepository.settings.first().aiConfig
            val result = generationProvider.generatePassage(
                request = GenerationRequest(
                    language = current.language,
                    proficiencyLevel = current.level,
                    length = current.length,
                    topic = cleanedTopic
                ),
                config = config
            )

            when (result) {
                is GenerationResult.Success -> {
                    val now = System.currentTimeMillis()
                    val passageId = readingRepository.insertPassage(
                        ReadingPassage(
                            title = result.payload.title,
                            content = result.payload.content,
                            language = current.language,
                            proficiencyLevel = current.level,
                            source = PassageSource.GENERATED,
                            topic = cleanedTopic,
                            createdAtMs = now,
                            updatedAtMs = now
                        )
                    )
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            generatedPassageId = passageId
                        )
                    }
                }
                is GenerationResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorReason = result.reason,
                            errorDetails = result.details
                        )
                    }
                }
            }
        }
    }

    fun consumeGeneratedNavigation() {
        _uiState.update { it.copy(generatedPassageId = null) }
    }
}
