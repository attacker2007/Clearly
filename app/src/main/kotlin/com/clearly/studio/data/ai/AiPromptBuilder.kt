package com.clearly.studio.data.ai

import com.clearly.studio.domain.language.LanguageRegistry
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.provider.GeneratedSpeakingGuidancePayload
import com.clearly.studio.domain.provider.GenerationRequest
import com.clearly.studio.domain.provider.SpeakingGuidanceRequest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

internal object AiPromptBuilder {

    private val leadingBulletRegex = Regex("""^\s*(?:[-*•]+|\d+[.)])\s*""")
    private val leadingHeadingRegex = Regex("""^\s*(?:#+\s*|(?i:title)\s*:\s*)""")

    fun buildReadingPassagePrompt(request: GenerationRequest): String {
        val pack = LanguageRegistry.getReadingPack(request.language)
        val lengthGuidance = pack.lengthGuidance(request.length)
        val languageInstruction = pack.promptInstruction(request.proficiencyLevel)

        return """
            You are an expert language educator and technical writer.
            The user selected the subject area: "${request.topic}".
            Choose ONE specific, concrete, and engaging subtopic, phenomenon, case study, mechanism, historical episode, or debate within "${request.topic}" and write a single, informative, well-structured reading passage about that specific subtopic.
            Scope requirements:
            - Do NOT write a generic overview, textbook introduction, or definition explaining what "${request.topic}" is as a field.
            - For example, if the subject area is "Psychology", do NOT write about what psychology is; instead write about a specific concept such as the Zeigarnik effect, cognitive load in decision-making, or how sleep consolidates memory.
            - If the input is already a narrow, specific topic, explore a focused angle, real-world mechanism, or concrete example within it.
            - Make "title" specific to the chosen subtopic rather than repeating the broad subject name.
            $languageInstruction
            Target length: $lengthGuidance.
            Requirements:
            - Prioritize factual accuracy and explain technical concepts clearly for the target proficiency level.
            - Always write actual UTF-8 characters directly; never emit \uXXXX Unicode escape sequences.
            - Use clear paragraph breaks separated by blank lines (\n\n).
            - Avoid generic filler, bullet-point dumps, or meta commentary.
            - Return ONLY a JSON object with exactly two string fields: "title" and "content".
        """.trimIndent()
    }

    fun buildSpeakingGuidancePrompt(request: SpeakingGuidanceRequest): String {
        val cleanedTopic = request.topic?.trim().orEmpty()
        val topicInstruction = if (cleanedTopic.isNotEmpty()) {
            """
                The user selected the subject area: "$cleanedTopic".
                Choose ONE specific, concrete, and engaging speaking topic, scenario, or debate within "$cleanedTopic" for a 1–3 minute spoken response.
                Do NOT ask the speaker to give a generic textbook overview or definition of "$cleanedTopic" as a field.
                For example, if the subject area is "Psychology", do NOT ask "What is psychology?"; instead propose a focused prompt like discussing a time cognitive bias affected a decision or debating whether social media alters attention spans.
            """.trimIndent()
        } else {
            """
                Choose ONE original, engaging, and varied speaking topic suitable for a 1–3 minute spoken response.
                Draw freely from everyday life, technology, culture, personal experiences, society, science, or thoughtful dilemmas.
            """.trimIndent()
        }

        val languageInstruction = when (request.language) {
            ReadingLanguage.JAPANESE ->
                "Write in natural Japanese using actual UTF-8 characters (never output \\uXXXX Unicode escapes, romaji, or bracketed furigana annotations), calibrated to ${request.proficiencyLevel.displayLabel} vocabulary and grammar."
            ReadingLanguage.ARABIC ->
                "Write in natural Modern Standard Arabic using actual UTF-8 Arabic script (never output \\uXXXX Unicode escapes), calibrated to ${request.proficiencyLevel.displayLabel} vocabulary and grammar."
            else ->
                "Write in natural, idiomatic ${request.language.englishName} using actual UTF-8 characters (never output \\uXXXX Unicode escapes), calibrated to ${request.proficiencyLevel.displayLabel} vocabulary and grammar."
        }

        return """
            You are an expert speaking coach and language educator.
            $topicInstruction
            $languageInstruction
            Requirements:
            - "title": a concise, engaging title for the specific speaking topic (4 to 10 words).
            - "prompt": 1 to 2 clear sentences framing the speaking task or question to answer aloud.
            - "talkingPoints": a JSON array of 3 to 4 concise, scannable cues or sub-questions to help structure the response.
            - Always write actual UTF-8 characters directly; never emit \uXXXX Unicode escape sequences.
            - Avoid meta commentary or preamble.
            - Return ONLY a valid JSON object with exactly three fields: "title" (string), "prompt" (string), and "talkingPoints" (array of strings).
        """.trimIndent()
    }

    fun parseSpeakingGuidanceJson(
        rawText: String,
        json: Json
    ): GeneratedSpeakingGuidancePayload? {
        val cleaned = rawText
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        if (cleaned.isEmpty()) return null

        val obj = runCatching { json.parseToJsonElement(cleaned) }.getOrNull() as? JsonObject
        if (obj != null) {
            val payload = parseSpeakingGuidanceObject(obj)
            if (payload != null) return payload
        }

        // Plain-text fallback when the model does not emit valid JSON
        val decoded = TextSanitizer.sanitizeGeneratedText(cleaned)
        val lines = decoded.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.size < 2) return null

        val rawTitle = lines.first()
            .replace(leadingHeadingRegex, "")
            .trim()
            .trim('"', '\'', '“', '”')
            .take(120)
        if (rawTitle.isBlank()) return null

        val bodyLines = lines.drop(1)
        val talkingPoints = mutableListOf<String>()
        val promptLines = mutableListOf<String>()

        for (line in bodyLines) {
            if (leadingBulletRegex.containsMatchIn(line)) {
                val cue = line.replace(leadingBulletRegex, "").trim()
                if (cue.isNotEmpty()) talkingPoints.add(cue)
            } else {
                promptLines.add(line)
            }
        }

        val promptText = promptLines.joinToString(" ").trim()
        if (promptText.isBlank() && talkingPoints.isEmpty()) return null

        return GeneratedSpeakingGuidancePayload(
            title = rawTitle,
            prompt = promptText,
            talkingPoints = talkingPoints
        )
    }

    fun parseSpeakingGuidanceObject(obj: JsonObject): GeneratedSpeakingGuidancePayload? {
        val title = obj["title"]?.jsonPrimitive?.contentOrNull
            ?.let(TextSanitizer::sanitizeGeneratedText)
            ?.trim()
            .orEmpty()

        val prompt = (obj["prompt"] ?: obj["question"] ?: obj["description"])
            ?.let { it as? JsonPrimitive }
            ?.contentOrNull
            ?.let(TextSanitizer::sanitizeGeneratedText)
            ?.trim()
            .orEmpty()

        val rawPointsElement = obj["talkingPoints"] ?: obj["talking_points"] ?: obj["points"]
        val talkingPoints = when (rawPointsElement) {
            is JsonArray -> rawPointsElement.mapNotNull { element ->
                (element as? JsonPrimitive)?.contentOrNull
                    ?.let(TextSanitizer::sanitizeGeneratedText)
                    ?.replace(leadingBulletRegex, "")
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
            }
            is JsonPrimitive -> rawPointsElement.contentOrNull
                ?.let(TextSanitizer::sanitizeGeneratedText)
                ?.lines()
                ?.map { it.replace(leadingBulletRegex, "").trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()
            else -> emptyList()
        }

        if (title.isBlank() || (prompt.isBlank() && talkingPoints.isEmpty())) {
            return null
        }

        return GeneratedSpeakingGuidancePayload(
            title = title,
            prompt = prompt,
            talkingPoints = talkingPoints
        )
    }
}
