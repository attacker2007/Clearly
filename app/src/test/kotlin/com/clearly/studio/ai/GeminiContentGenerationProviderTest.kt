package com.clearly.studio.ai

import com.clearly.studio.data.ai.GeminiContentGenerationProvider
import com.clearly.studio.domain.model.AiProviderConfig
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
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiContentGenerationProviderTest {

    private val provider = GeminiContentGenerationProvider(
        httpClient = OkHttpClient(),
        json = Json { ignoreUnknownKeys = true; isLenient = true }
    )

    @Test
    fun returnsNotConfiguredWhenNoKeyOrProxy() = runTest {
        val result = provider.generatePassage(
            request = GenerationRequest(
                language = ReadingLanguage.ENGLISH,
                proficiencyLevel = ProficiencyLevel.IELTS_7,
                length = ReadingLength.SHORT,
                topic = "Quantum computing"
            ),
            config = AiProviderConfig(apiKey = "", customProxyUrl = "")
        )
        assertTrue(result is GenerationResult.Error)
        assertEquals(GenerationErrorReason.NOT_CONFIGURED, (result as GenerationResult.Error).reason)
    }

    @Test
    fun buildsCalibratedPromptForJapaneseJlpt() {
        val prompt = provider.buildPrompt(
            GenerationRequest(
                language = ReadingLanguage.JAPANESE,
                proficiencyLevel = ProficiencyLevel.JLPT_N2,
                length = ReadingLength.MEDIUM,
                topic = "半導体技術"
            )
        )
        assertTrue(prompt.contains("JLPT N2"))
        assertTrue(prompt.contains("半導体技術"))
        assertTrue(prompt.contains("750 to 1150 Japanese characters"))
    }

    @Test
    fun parsesStandardGeminiJsonResponse() {
        val raw = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "{\"title\":\"Lithography Scaling\",\"content\":\"Extreme ultraviolet lithography enables modern transistor density.\"}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val result = provider.parseGeminiResponse(raw, "Semiconductors")
        assertTrue(result is GenerationResult.Success)
        val payload = (result as GenerationResult.Success).payload
        assertEquals("Lithography Scaling", payload.title)
        assertTrue(payload.content.contains("Extreme ultraviolet"))
    }
}
