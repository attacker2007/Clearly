package com.clearly.studio.data.ai

import com.clearly.studio.domain.model.AiProviderConfig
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

class GeminiContentGenerationProvider(
    private val httpClient: OkHttpClient,
    private val json: Json
) : ContentGenerationProvider {

    override val providerName: String = "Gemini"

    override suspend fun generatePassage(
        request: GenerationRequest,
        config: AiProviderConfig
    ): GenerationResult = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext GenerationResult.Error(GenerationErrorReason.NOT_CONFIGURED)
        }

        val prompt = buildPrompt(request)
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
                put("temperature", 0.7)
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

        try {
            httpClient.newCall(httpRequest).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                when (response.code) {
                    in 200..299 -> parseGeminiResponse(rawBody, request.topic)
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
            You are an expert language educator and technical writer.
            Create a single, informative, well-structured reading passage on the topic: "${request.topic}".
            $languageInstruction
            Target length: $lengthGuidance.
            Requirements:
            - Prioritize factual accuracy and explain technical concepts clearly for the target proficiency level.
            - Use clear paragraph breaks separated by blank lines (\n\n).
            - Avoid generic filler, bullet-point dumps, or meta commentary.
            - Return ONLY a JSON object with exactly two string fields: "title" and "content".
        """.trimIndent()
    }

    internal fun parseGeminiResponse(rawBody: String, fallbackTopic: String): GenerationResult {
        val root = runCatching { json.parseToJsonElement(rawBody) }.getOrNull() as? JsonObject
            ?: return GenerationResult.Error(GenerationErrorReason.INVALID_RESPONSE)

        // Direct proxy response { "title": "...", "content": "..." }
        val directTitle = root["title"]?.jsonPrimitive?.contentOrNull
        val directContent = root["content"]?.jsonPrimitive?.contentOrNull
        if (!directTitle.isNullOrBlank() && !directContent.isNullOrBlank()) {
            return GenerationResult.Success(
                GeneratedPassagePayload(directTitle.trim(), directContent.trim())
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
            val title = parsedObj["title"]?.jsonPrimitive?.contentOrNull?.trim()
            val content = parsedObj["content"]?.jsonPrimitive?.contentOrNull?.trim()
            if (!title.isNullOrBlank() && !content.isNullOrBlank()) {
                return GenerationResult.Success(GeneratedPassagePayload(title, content))
            }
        }

        // Fallback if model returned plain text
        if (cleanedText.length > 40) {
            val lines = cleanedText.lines().filter { it.isNotBlank() }
            val title = lines.firstOrNull()?.take(80) ?: fallbackTopic
            val content = if (lines.size > 1) lines.drop(1).joinToString("\n\n") else cleanedText
            return GenerationResult.Success(GeneratedPassagePayload(title, content))
        }

        return GenerationResult.Error(GenerationErrorReason.INVALID_RESPONSE)
    }
}
