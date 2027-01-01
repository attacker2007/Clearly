package com.clearly.studio.data.ai

import com.clearly.studio.domain.model.AiProviderConfig
import com.clearly.studio.domain.model.AiProviderType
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

class OpenAiCompatibleGenerationProvider(
    private val httpClient: OkHttpClient,
    private val json: Json
) : ContentGenerationProvider {

    override val providerName: String = "OpenAI-Compatible"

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
        val systemPrompt =
            "You are an expert language educator and technical writer. " +
                "Always respond with a valid JSON object containing exactly two string fields: \"title\" and \"content\"."
        when (val raw = executeChatCompletion(systemPrompt, buildPrompt(request), config)) {
            is RawHttpResult.Success -> parseResponse(raw.body, request.topic)
            is RawHttpResult.Failure -> GenerationResult.Error(raw.reason, raw.details)
        }
    }

    override suspend fun generateSpeakingGuidance(
        request: SpeakingGuidanceRequest,
        config: AiProviderConfig
    ): SpeakingGuidanceResult = withContext(Dispatchers.IO) {
        val systemPrompt =
            "You are an expert speaking coach and language educator. " +
                "Always respond with a valid JSON object containing exactly three fields: \"title\" (string), \"prompt\" (string), and \"talkingPoints\" (array of strings)."
        when (val raw = executeChatCompletion(systemPrompt, buildSpeakingGuidancePrompt(request), config)) {
            is RawHttpResult.Success -> parseSpeakingGuidanceResponse(raw.body)
            is RawHttpResult.Failure -> SpeakingGuidanceResult.Error(raw.reason, raw.details)
        }
    }

    private fun executeChatCompletion(
        systemPrompt: String,
        userPrompt: String,
        config: AiProviderConfig
    ): RawHttpResult {
        val baseUrl = config.openAiBaseUrl.trim().trimEnd('/')
        val apiKey = config.openAiApiKey.trim()
        val model = config.openAiModelName.trim()

        if (baseUrl.isBlank() || apiKey.isBlank() || model.isBlank()) {
            return RawHttpResult.Failure(GenerationErrorReason.NOT_CONFIGURED)
        }

        val endpoint = if (baseUrl.endsWith("/chat/completions")) {
            baseUrl
        } else {
            "$baseUrl/chat/completions"
        }

        val bodyJson = buildJsonObject {
            put("model", model)
            put("temperature", 0.85)
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                add(buildJsonObject {
                    put("role", "user")
                    put("content", userPrompt)
                })
            })
        }.toString()

        val httpRequest = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .header("X-Title", "Clearly")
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

        val messageContent = root["choices"]?.jsonArray
            ?.firstOrNull()?.jsonObject
            ?.get("message")?.jsonObject
            ?.get("content")?.jsonPrimitive?.contentOrNull
            ?: return SpeakingGuidanceResult.Error(GenerationErrorReason.INVALID_RESPONSE)

        val payload = AiPromptBuilder.parseSpeakingGuidanceJson(messageContent, json)
            ?: return SpeakingGuidanceResult.Error(GenerationErrorReason.INVALID_RESPONSE)
        return SpeakingGuidanceResult.Success(payload)
    }

    internal fun parseResponse(rawBody: String, fallbackTopic: String): GenerationResult {
        val root = runCatching { json.parseToJsonElement(rawBody) }.getOrNull() as? JsonObject
            ?: return GenerationResult.Error(GenerationErrorReason.INVALID_RESPONSE)

        val messageContent = root["choices"]?.jsonArray
            ?.firstOrNull()?.jsonObject
            ?.get("message")?.jsonObject
            ?.get("content")?.jsonPrimitive?.contentOrNull
            ?: return GenerationResult.Error(GenerationErrorReason.INVALID_RESPONSE)

        val cleanedText = messageContent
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

class CompositeContentGenerationProvider(
    private val geminiProvider: GeminiContentGenerationProvider,
    private val openAiProvider: OpenAiCompatibleGenerationProvider
) : ContentGenerationProvider {

    override val providerName: String = "Multi-Provider"

    override suspend fun generatePassage(
        request: GenerationRequest,
        config: AiProviderConfig
    ): GenerationResult = when (config.providerType) {
        AiProviderType.GEMINI -> geminiProvider.generatePassage(request, config)
        AiProviderType.OPENAI_COMPATIBLE -> openAiProvider.generatePassage(request, config)
    }

    override suspend fun generateSpeakingGuidance(
        request: SpeakingGuidanceRequest,
        config: AiProviderConfig
    ): SpeakingGuidanceResult = when (config.providerType) {
        AiProviderType.GEMINI -> geminiProvider.generateSpeakingGuidance(request, config)
        AiProviderType.OPENAI_COMPATIBLE -> openAiProvider.generateSpeakingGuidance(request, config)
    }
}
