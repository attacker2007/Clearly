package com.clearly.studio.data.ai

import com.clearly.studio.domain.model.AiProviderConfig
import com.clearly.studio.domain.provider.ContentGenerationProvider
import com.clearly.studio.domain.provider.GeneratedPassagePayload
import com.clearly.studio.domain.provider.GenerationErrorReason
import com.clearly.studio.domain.provider.GenerationRequest
import com.clearly.studio.domain.provider.GenerationResult
import com.clearly.studio.domain.provider.SpeakingGuidanceRequest
import com.clearly.studio.domain.provider.SpeakingGuidanceResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class GeminiContentGenerationProvider(
    private val httpClient: OkHttpClient,
    private val json: Json
) : ContentGenerationProvider {

    override val providerName: String = "Gemini"

    private sealed interface RawHttpResult {
        data class Success(val body: String) : RawHttpResult
        data class Failure(
            val reason: GenerationErrorReason,
            val details: String? = null
        ) : RawHttpResult
    }

    override suspend fun generatePassage(
        request: GenerationRequest,
        config: AiProviderConfig
    ): GenerationResult = withContext(Dispatchers.IO) {
        when (val raw = executeRequest(buildPrompt(request), config)) {
            is RawHttpResult.Success -> parseGeminiResponse(raw.body, request.topic)
            is RawHttpResult.Failure -> GenerationResult.Error(raw.reason, raw.details)
        }
    }

    override suspend fun generateSpeakingGuidance(
        request: SpeakingGuidanceRequest,
        config: AiProviderConfig
    ): SpeakingGuidanceResult = withContext(Dispatchers.IO) {
        when (val raw = executeRequest(buildSpeakingGuidancePrompt(request), config)) {
            is RawHttpResult.Success -> parseSpeakingGuidanceResponse(raw.body)
            is RawHttpResult.Failure -> SpeakingGuidanceResult.Error(raw.reason, raw.details)
        }
    }

    private fun executeRequest(prompt: String, config: AiProviderConfig): RawHttpResult {
        if (!config.isConfigured) {
            return RawHttpResult.Failure(GenerationErrorReason.NOT_CONFIGURED)
        }

        val bodyJson = buildJsonObject {
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("parts", buildJsonArray {
                        add(buildJsonObject {
                            put("text", prompt)
                        })
                    })
                })
            })
            put("generationConfig", buildJsonObject {
                put("temperature", 0.85)
                put("responseMimeType", "application/json")
            })
        }.toString()

        val endpoint = if (config.customProxyUrl.isNotBlank()) {
            config.customProxyUrl.trim()
        } else {
            val model = config.modelName.trim().ifBlank { AiProviderConfig.DEFAULT_GEMINI_MODEL }
            "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
        }

        val httpRequest = Request.Builder()
            .url(endpoint)
            .apply {
                if (config.apiKey.isNotBlank()) {
                    header("x-goog-api-key", config.apiKey.trim())
                }
            }
            .header("Content-Type", "application/json")
            .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        return try {
            httpClient.newCall(httpRequest).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                when (response.code) {
                    in 200..299 -> RawHttpResult.Success(rawBody)
                    401, 403 -> RawHttpResult.Failure(
                        GenerationErrorReason.UNAUTHORIZED,
                        "HTTP ${response.code}"
                    )
                    429 -> RawHttpResult.Failure(
                        GenerationErrorReason.QUOTA_EXCEEDED,
                        "HTTP 429"
                    )
                    else -> RawHttpResult.Failure(
                        GenerationErrorReason.NETWORK_ERROR,
                        "HTTP ${response.code}"
                    )
                }
            }
        } catch (_: SocketTimeoutException) {
            RawHttpResult.Failure(GenerationErrorReason.TIMEOUT)
        } catch (_: UnknownHostException) {
            RawHttpResult.Failure(GenerationErrorReason.OFFLINE)
        } catch (e: IOException) {
            RawHttpResult.Failure(GenerationErrorReason.NETWORK_ERROR, e.localizedMessage)
        } catch (e: Exception) {
            RawHttpResult.Failure(GenerationErrorReason.INVALID_RESPONSE, e.localizedMessage)
        }
    }

    internal fun buildPrompt(request: GenerationRequest): String =
        AiPromptBuilder.buildReadingPassagePrompt(request)

    internal fun buildSpeakingGuidancePrompt(request: SpeakingGuidanceRequest): String =
        AiPromptBuilder.buildSpeakingGuidancePrompt(request)

    internal fun parseSpeakingGuidanceResponse(rawBody: String): SpeakingGuidanceResult {
        val root = runCatching { json.parseToJsonElement(rawBody) }.getOrNull() as? JsonObject
            ?: return SpeakingGuidanceResult.Error(GenerationErrorReason.INVALID_RESPONSE)

        // Direct proxy response { "title": "...", "prompt": "...", "talkingPoints": [...] }
        val directPayload = AiPromptBuilder.parseSpeakingGuidanceObject(root)
        if (directPayload != null) {
            return SpeakingGuidanceResult.Success(directPayload)
        }

        // Standard Gemini generateContent response
        val candidateText = root["candidates"]?.jsonArray
            ?.firstOrNull()?.jsonObject
            ?.get("content")?.jsonObject
            ?.get("parts")?.jsonArray
            ?.firstOrNull()?.jsonObject
            ?.get("text")?.jsonPrimitive?.contentOrNull
            ?: return SpeakingGuidanceResult.Error(GenerationErrorReason.INVALID_RESPONSE)

        val payload = AiPromptBuilder.parseSpeakingGuidanceJson(candidateText, json)
            ?: return SpeakingGuidanceResult.Error(GenerationErrorReason.INVALID_RESPONSE)
        return SpeakingGuidanceResult.Success(payload)
    }

    internal fun parseGeminiResponse(rawBody: String, fallbackTopic: String): GenerationResult {
        val root = runCatching { json.parseToJsonElement(rawBody) }.getOrNull() as? JsonObject
            ?: return GenerationResult.Error(GenerationErrorReason.INVALID_RESPONSE)

        // Direct proxy response { "title": "...", "content": "..." }
        val directTitle = root["title"]?.jsonPrimitive?.contentOrNull?.let(TextSanitizer::sanitizeGeneratedText)
        val directContent = root["content"]?.jsonPrimitive?.contentOrNull?.let(TextSanitizer::sanitizeGeneratedText)
        if (!directTitle.isNullOrBlank() && !directContent.isNullOrBlank()) {
            return GenerationResult.Success(
                GeneratedPassagePayload(directTitle, directContent)
            )
        }

        // Standard Gemini generateContent response
        val candidateText = root["candidates"]?.jsonArray
            ?.firstOrNull()?.jsonObject
            ?.get("content")?.jsonObject
            ?.get("parts")?.jsonArray
            ?.firstOrNull()?.jsonObject
            ?.get("text")?.jsonPrimitive?.contentOrNull
            ?: return GenerationResult.Error(GenerationErrorReason.INVALID_RESPONSE)

        val cleanedText = candidateText
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val parsedObj = runCatching { json.parseToJsonElement(cleanedText) }.getOrNull() as? JsonObject
        if (parsedObj != null) {
            val title = parsedObj["title"]?.jsonPrimitive?.contentOrNull?.let(TextSanitizer::sanitizeGeneratedText)
            val content = parsedObj["content"]?.jsonPrimitive?.contentOrNull?.let(TextSanitizer::sanitizeGeneratedText)
            if (!title.isNullOrBlank() && !content.isNullOrBlank()) {
                return GenerationResult.Success(GeneratedPassagePayload(title, content))
            }
        }

        // Fallback if model returned plain text
        val decodedFallback = TextSanitizer.sanitizeGeneratedText(cleanedText)
        if (decodedFallback.length > 40) {
            val lines = decodedFallback.lines().filter { it.isNotBlank() }
            val title = lines.firstOrNull()?.take(80) ?: fallbackTopic
            val content = if (lines.size > 1) lines.drop(1).joinToString("\n\n") else decodedFallback
            return GenerationResult.Success(GeneratedPassagePayload(title, content))
        }

        return GenerationResult.Error(GenerationErrorReason.INVALID_RESPONSE)
    }
}
