package com.clearly.studio.ai

import com.clearly.studio.data.ai.GeminiContentGenerationProvider
import com.clearly.studio.domain.model.AiProviderConfig
import com.clearly.studio.domain.model.ProficiencyLevel
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.model.ReadingLength
import com.clearly.studio.domain.provider.GenerationErrorReason
import com.clearly.studio.domain.provider.GenerationRequest
import com.clearly.studio.domain.provider.GenerationResult
import com.clearly.studio.domain.provider.SpeakingGuidanceRequest
import com.clearly.studio.domain.provider.SpeakingGuidanceResult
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

    @Test
    fun readingPromptScopesWithinBroadSubjectArea() {
        val prompt = provider.buildPrompt(
            GenerationRequest(
                language = ReadingLanguage.ENGLISH,
                proficiencyLevel = ProficiencyLevel.IELTS_7,
                length = ReadingLength.MEDIUM,
                topic = "Psychology"
            )
        )
        assertTrue(prompt.contains("within \"Psychology\""))
        assertTrue(prompt.contains("Do NOT write a generic overview"))
        assertTrue(prompt.contains("Zeigarnik effect"))
    }

    @Test
    fun speakingGuidanceReturnsNotConfiguredWhenNoKeyOrProxy() = runTest {
        val result = provider.generateSpeakingGuidance(
            request = SpeakingGuidanceRequest(
                language = ReadingLanguage.ENGLISH,
                proficiencyLevel = ProficiencyLevel.IELTS_7,
                topic = "Psychology"
            ),
            config = AiProviderConfig(apiKey = "", customProxyUrl = "")
        )
        assertTrue(result is SpeakingGuidanceResult.Error)
        assertEquals(GenerationErrorReason.NOT_CONFIGURED, (result as SpeakingGuidanceResult.Error).reason)
    }

    @Test
    fun buildsSpeakingGuidancePromptWithAndWithoutTopic() {
        val withTopic = provider.buildSpeakingGuidancePrompt(
            SpeakingGuidanceRequest(
                language = ReadingLanguage.ENGLISH,
                proficiencyLevel = ProficiencyLevel.IELTS_7,
                topic = "Psychology"
            )
        )
        assertTrue(withTopic.contains("within \"Psychology\""))
        assertTrue(withTopic.contains("What is psychology?"))

        val withoutTopic = provider.buildSpeakingGuidancePrompt(
            SpeakingGuidanceRequest(
                language = ReadingLanguage.JAPANESE,
                proficiencyLevel = ProficiencyLevel.JLPT_N3,
                topic = "   "
            )
        )
        assertTrue(withoutTopic.contains("original, engaging, and varied speaking topic"))
        assertTrue(withoutTopic.contains("JLPT N3"))
        assertTrue(withoutTopic.contains("bracketed furigana"))
    }

    @Test
    fun parsesSpeakingGuidanceStandardDirectAndPlainTextFallback() {
        val standard = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "{\"title\":\"The Paradox of Choice\",\"prompt\":\"Describe a time when having too many options slowed down a decision.\",\"talkingPoints\":[\"What choices you faced\",\"Why it felt overwhelming\",\"How you decided\"]}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()
        val standardResult = provider.parseSpeakingGuidanceResponse(standard)
        assertTrue(standardResult is SpeakingGuidanceResult.Success)
        val standardPayload = (standardResult as SpeakingGuidanceResult.Success).payload
        assertEquals("The Paradox of Choice", standardPayload.title)
        assertEquals(3, standardPayload.talkingPoints.size)

        val direct = """
            {
              "title": "Decision Fatigue",
              "prompt": "Talk about how daily choices affect your focus.",
              "talkingPoints": ["Morning vs evening decisions", "Habits that reduce friction"]
            }
        """.trimIndent()
        val directResult = provider.parseSpeakingGuidanceResponse(direct)
        assertTrue(directResult is SpeakingGuidanceResult.Success)
        assertEquals("Decision Fatigue", (directResult as SpeakingGuidanceResult.Success).payload.title)

        val plainFallback = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "Title: Unfinished Tasks and Memory\nExplain whether leaving a task half-done keeps it on your mind.\n- Describe a recent unfinished task\n- Share how you regained focus"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()
        val fallbackResult = provider.parseSpeakingGuidanceResponse(plainFallback)
        assertTrue(fallbackResult is SpeakingGuidanceResult.Success)
        val fallbackPayload = (fallbackResult as SpeakingGuidanceResult.Success).payload
        assertEquals("Unfinished Tasks and Memory", fallbackPayload.title)
        assertTrue(fallbackPayload.prompt.contains("half-done"))
        assertEquals(2, fallbackPayload.talkingPoints.size)
    }
}
