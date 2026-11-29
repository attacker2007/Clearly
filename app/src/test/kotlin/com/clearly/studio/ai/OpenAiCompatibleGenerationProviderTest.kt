package com.clearly.studio.ai

import com.clearly.studio.data.ai.OpenAiCompatibleGenerationProvider
import com.clearly.studio.domain.model.AiProviderConfig
import com.clearly.studio.domain.model.AiProviderType
import com.clearly.studio.domain.model.ProficiencyLevel
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.model.ReadingLength
import com.clearly.studio.domain.provider.GenerationErrorReason
import com.clearly.studio.domain.provider.GenerationRequest
import com.clearly.studio.domain.provider.GenerationResult
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenAiCompatibleGenerationProviderTest {

    private val provider = OpenAiCompatibleGenerationProvider(
        httpClient = OkHttpClient(),
        json = Json { ignoreUnknownKeys = true; isLenient = true }
    )

    @Test
    fun returnsNotConfiguredWhenOpenAiKeyMissing() = runTest {
        val config = AiProviderConfig(
            providerType = AiProviderType.OPENAI_COMPATIBLE,
            openAiBaseUrl = AiProviderConfig.DEFAULT_OPENAI_BASE_URL,
            openAiApiKey = "",
            openAiModelName = AiProviderConfig.DEFAULT_OPENAI_MODEL
        )
        assertFalse(config.isConfigured)

        val result = provider.generatePassage(
            request = GenerationRequest(
                language = ReadingLanguage.ENGLISH,
                proficiencyLevel = ProficiencyLevel.CEFR_C1,
                length = ReadingLength.MEDIUM,
                topic = "Zero-knowledge proofs"
            ),
            config = config
        )
        assertTrue(result is GenerationResult.Error)
        assertEquals(GenerationErrorReason.NOT_CONFIGURED, (result as GenerationResult.Error).reason)
    }

    @Test
    fun parsesOpenAiCompatibleChatCompletionsResponse() {
        val raw = """
            {
              "choices": [
                {
                  "message": {
                    "role": "assistant",
                    "content": "```json\n{\"title\":\"Photonic Chips\",\"content\":\"Photonic integrated circuits route light instead of electrons.\"}\n```"
                  }
                }
              ]
            }
        """.trimIndent()

        val result = provider.parseResponse(raw, "Photonics")
        assertTrue(result is GenerationResult.Success)
        val payload = (result as GenerationResult.Success).payload
        assertEquals("Photonic Chips", payload.title)
        assertTrue(payload.content.contains("Photonic integrated circuits"))
    }
}
