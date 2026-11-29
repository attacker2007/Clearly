package com.clearly.studio.data.ai

import com.clearly.studio.domain.model.AiProviderConfig
import com.clearly.studio.domain.model.AiProviderType
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.provider.ContentGenerationProvider
import com.clearly.studio.domain.provider.GeneratedPassagePayload
import com.clearly.studio.domain.provider.GenerationErrorReason
import com.clearly.studio.domain.provider.GenerationRequest
import com.clearly.studio.domain.provider.GenerationResult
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

    override suspend fun generatePassage(
        request: GenerationRequest,
        config: AiProviderConfig
    ): GenerationResult = withContext(Dispatchers.IO) {
        val baseUrl = config.openAiBaseUrl.trim().trimEnd('/')
        val apiKey = config.openAiApiKey.trim()
        val model = config.openAiModelName.trim()

        if (baseUrl.isBlank() || apiKey.isBlank() || model.isBlank()) {
            return@withContext GenerationResult.Error(GenerationErrorReason.NOT_CONFIGURED)
        }

        val endpoint = if (baseUrl.endsWith("/chat/completions")) {
            baseUrl
        } else {
            "$baseUrl/chat/completions"
        }

        val prompt = buildPrompt(request)
        val bodyJson = buildJsonObject {
            put("model", model)
            put("temperature", 0.7)
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "system")
                    put(
                        "content",
                        "You are an expert language educator and technical writer. " +
                            "Always respond with a valid JSON object containing exactly two string fields: \"title\" and \"content\"."
                    )
                })
                add(buildJsonObject {
                    put("role", "user")
                    put("content", prompt)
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

        try {
            httpClient.newCall(httpRequest).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                when (response.code) {
                    in 200..299 -> parseResponse(rawBody, request.topic)
                    401, 403 -> GenerationResult.Error(
                        GenerationErrorReason.UNAUTHORIZED,
                        "HTTP ${response.code}"
                    )
                    429 -> GenerationResult.Error(
                        GenerationErrorReason.QUOTA_EXCEEDED,
                        "HTTP 429"
                    )
                    else -> GenerationResult.Error(
                        GenerationErrorReason.NETWORK_ERROR,
                        "HTTP ${response.code}"
                    )
                }
            }
        } catch (_: SocketTimeoutException) {
            GenerationResult.Error(GenerationErrorReason.TIMEOUT)
        } catch (_: UnknownHostException) {
            GenerationResult.Error(GenerationErrorReason.OFFLINE)
        } catch (e: IOException) {
            GenerationResult.Error(GenerationErrorReason.NETWORK_ERROR, e.localizedMessage)
        } catch (e: Exception) {
            GenerationResult.Error(GenerationErrorReason.INVALID_RESPONSE, e.localizedMessage)
        }
    }

    internal fun buildPrompt(request: GenerationRequest): String {
        val lengthGuidance = when (request.language) {
            ReadingLanguage.ENGLISH ->
                "${request.length.approxWordsEn.first} to ${request.length.approxWordsEn.last} English words"
            ReadingLanguage.JAPANESE ->
                "${request.length.approxCharsJa.first} to ${request.length.approxCharsJa.last} Japanese characters"
        }

        val languageInstruction = when (request.language) {
            ReadingLanguage.ENGLISH ->
                "Write in natural, idiomatic English calibrated to ${request.proficiencyLevel.displayLabel} vocabulary, grammar, and sentence complexity."
            ReadingLanguage.JAPANESE ->
                "Write in natural Japanese calibrated to ${request.proficiencyLevel.displayLabel} vocabulary, kanji density, and grammar complexity. Do not include romaji or English translations inside the passage."
        }

        return """
            Create a single, informative, well-structured reading passage on the subject: "${request.topic}".
            $languageInstruction
            Target length: $lengthGuidance.
            Requirements:
            - Prioritize factual accuracy and explain technical terminology clearly for the target level.
            - Use clear paragraph breaks separated by blank lines (\n\n).
            - Avoid generic filler or meta commentary.
            - Return ONLY a JSON object with fields "title" and "content".
        """.trimIndent()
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
            val title = parsedObj["title"]?.jsonPrimitive?.contentOrNull?.trim()
            val content = parsedObj["content"]?.jsonPrimitive?.contentOrNull?.trim()
            if (!title.isNullOrBlank() && !content.isNullOrBlank()) {
                return GenerationResult.Success(GeneratedPassagePayload(title, content))
            }
        }

        if (cleanedText.length > 40) {
            val lines = cleanedText.lines().filter { it.isNotBlank() }
            val title = lines.firstOrNull()?.take(80) ?: fallbackTopic
            val content = if (lines.size > 1) lines.drop(1).joinToString("\n\n") else cleanedText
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
}
