package com.clearly.studio.ui.speaking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clearly.studio.domain.model.ProficiencyLevel
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.model.SpeakingGuidance
import com.clearly.studio.domain.provider.ContentGenerationProvider
import com.clearly.studio.domain.provider.GenerationErrorReason
import com.clearly.studio.domain.provider.SpeakingGuidanceRequest
import com.clearly.studio.domain.provider.SpeakingGuidanceResult
import com.clearly.studio.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SpeakingGuidanceUiState(
    val language: ReadingLanguage = ReadingLanguage.ENGLISH,
    val level: ProficiencyLevel = ProficiencyLevel.IELTS_7,
    val topicInput: String = "",
    val isAiConfigured: Boolean = false,
    val isLoading: Boolean = false,
    val errorReason: GenerationErrorReason? = null,
    val errorDetails: String? = null,
    val guidance: SpeakingGuidance? = null
)

class SpeakingGuidanceViewModel(
    private val generationProvider: ContentGenerationProvider,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SpeakingGuidanceUiState())
    val uiState: StateFlow<SpeakingGuidanceUiState> = _uiState.asStateFlow()

    private var initializedFromSettings = false

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                _uiState.update { current ->
                    if (!initializedFromSettings) {
                        initializedFromSettings = true
                        val defaultLang = settings.defaultLanguage
                        current.copy(
                            language = defaultLang,
                            level = settings.defaultProficiencyFor(defaultLang),
                            isAiConfigured = settings.aiConfig.isConfigured
                        )
                    } else {
                        val nextLevel = if (current.level.language == current.language) {
                            current.level
                        } else {
                            settings.defaultProficiencyFor(current.language)
                        }
                        current.copy(
                            isAiConfigured = settings.aiConfig.isConfigured,
                            level = nextLevel
                        )
                    }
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
                    errorReason = null,
                    errorDetails = null
                )
            }
        }
    }

    fun setTopicInput(topic: String) {
        _uiState.update {
            it.copy(
                topicInput = topic,
                errorReason = null,
                errorDetails = null
            )
        }
    }

    fun generate() {
        val current = _uiState.value
        if (current.isLoading) return
        val cleanedTopic = current.topicInput.trim().ifEmpty { null }

        _uiState.update { it.copy(isLoading = true, errorReason = null, errorDetails = null) }

        viewModelScope.launch {
            val config = settingsRepository.settings.first().aiConfig
            val result = generationProvider.generateSpeakingGuidance(
                request = SpeakingGuidanceRequest(
                    language = current.language,
                    proficiencyLevel = current.level,
                    topic = cleanedTopic
                ),
                config = config
            )

            when (result) {
                is SpeakingGuidanceResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            guidance = SpeakingGuidance(
                                title = result.payload.title,
                                prompt = result.payload.prompt,
                                talkingPoints = result.payload.talkingPoints,
                                language = current.language,
                                proficiencyLevel = current.level,
                                topicInput = cleanedTopic
                            )
                        )
                    }
                }
                is SpeakingGuidanceResult.Error -> {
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

    fun clearGuidance() {
        _uiState.update {
            it.copy(
                guidance = null,
                errorReason = null,
                errorDetails = null
            )
        }
    }
}
