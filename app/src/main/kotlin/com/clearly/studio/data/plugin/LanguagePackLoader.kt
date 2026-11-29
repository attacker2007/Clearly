package com.clearly.studio.data.plugin

import com.clearly.studio.domain.language.ReadingLanguagePack
import com.clearly.studio.domain.language.UiLanguageOption
import com.clearly.studio.domain.model.ReadingLanguage
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class LanguagePackJson(
    val packVersion: String = "1.0.0",
    val code: String,
    val nativeName: String,
    val englishName: String = nativeName,
    val isRtl: Boolean = false,
    val aiPromptInstruction: String? = null
)

data class ParsedLanguagePack(
    val code: String,
    val readingLanguage: ReadingLanguage?,
    val uiOption: UiLanguageOption,
    val readingPackOverride: ReadingLanguagePack?
)

object LanguagePackLoader {
    fun parse(rawJson: String, json: Json): ParsedLanguagePack? {
        val dto = runCatching { json.decodeFromString<LanguagePackJson>(rawJson) }.getOrNull()
            ?: return null
        val code = dto.code.trim().lowercase()
        if (code.isEmpty()) return null

        val readingLang = ReadingLanguage.fromCodeOrNull(code)
        val uiOption = UiLanguageOption(
            tag = code,
            nativeLabel = dto.nativeName,
            isRtl = dto.isRtl
        )
        val overridePack = if (readingLang != null && !dto.aiPromptInstruction.isNullOrBlank()) {
            ReadingLanguagePack(
                language = readingLang,
                lengthGuidance = { len ->
                    if (readingLang == ReadingLanguage.JAPANESE) {
                        "${len.approxCharsJa.first} to ${len.approxCharsJa.last} Japanese characters"
                    } else {
                        "${len.approxWordsEn.first} to ${len.approxWordsEn.last} ${dto.englishName} words"
                    }
                },
                promptInstruction = { level ->
                    dto.aiPromptInstruction.replace("{level}", level.displayLabel)
                }
            )
        } else {
            null
        }
        return ParsedLanguagePack(
            code = code,
            readingLanguage = readingLang,
            uiOption = uiOption,
            readingPackOverride = overridePack
        )
    }
}
