package com.clearly.studio.domain.provider

import com.clearly.studio.domain.model.AiProviderConfig
import com.clearly.studio.domain.model.DictionaryEntry
import com.clearly.studio.domain.model.ProficiencyLevel
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.model.ReadingLength
import com.clearly.studio.domain.model.TextToken

data class GenerationRequest(
    val language: ReadingLanguage,
    val proficiencyLevel: ProficiencyLevel,
    val length: ReadingLength,
    val topic: String
)

data class GeneratedPassagePayload(
    val title: String,
    val content: String
)

sealed interface GenerationResult {
    data class Success(val payload: GeneratedPassagePayload) : GenerationResult
    data class Error(
        val reason: GenerationErrorReason,
        val details: String? = null
    ) : GenerationResult
}

data class SpeakingGuidanceRequest(
    val language: ReadingLanguage,
    val proficiencyLevel: ProficiencyLevel,
    val topic: String? = null
)

data class GeneratedSpeakingGuidancePayload(
    val title: String,
    val prompt: String,
    val talkingPoints: List<String>
)

sealed interface SpeakingGuidanceResult {
    data class Success(val payload: GeneratedSpeakingGuidancePayload) : SpeakingGuidanceResult
    data class Error(
        val reason: GenerationErrorReason,
        val details: String? = null
    ) : SpeakingGuidanceResult
}

enum class GenerationErrorReason {
    NOT_CONFIGURED,
    OFFLINE,
    UNAUTHORIZED,
    QUOTA_EXCEEDED,
    TIMEOUT,
    INVALID_RESPONSE,
    NETWORK_ERROR
}

interface ContentGenerationProvider {
    val providerName: String
    suspend fun generatePassage(
        request: GenerationRequest,
        config: AiProviderConfig
    ): GenerationResult

    suspend fun generateSpeakingGuidance(
        request: SpeakingGuidanceRequest,
        config: AiProviderConfig
    ): SpeakingGuidanceResult = SpeakingGuidanceResult.Error(GenerationErrorReason.NOT_CONFIGURED)
}

interface DictionaryProvider {
    val id: String
    val displayName: String
    val isOnline: Boolean
    val supportedLanguages: Set<ReadingLanguage>
    fun supports(language: ReadingLanguage): Boolean = language in supportedLanguages
    suspend fun lookup(
        word: String,
        language: ReadingLanguage,
        contextSnippet: String? = null
    ): DictionaryEntry?
}

interface TranslationProvider {
    val id: String
    val displayName: String
    suspend fun translate(
        text: String,
        sourceLanguage: ReadingLanguage,
        targetLanguage: ReadingLanguage
    ): com.clearly.studio.domain.model.TranslationResult?
}

interface JapaneseTokenizer {
    fun tokenize(text: String): List<TextToken>
}
