package com.clearly.studio.domain.language

import com.clearly.studio.domain.model.ProficiencyLevel
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.model.ReadingLength
import com.clearly.studio.domain.model.TextToken

/**
 * Descriptor for a supported reading/text language.
 * Registering a new language pack makes it available to AI generation, tokenization, and the reader.
 */
data class ReadingLanguagePack(
    val language: ReadingLanguage,
    val lengthGuidance: (ReadingLength) -> String,
    val promptInstruction: (ProficiencyLevel) -> String,
    val tokenizer: ((String) -> List<TextToken>)? = null
)

/**
 * Descriptor for a supported UI localization locale.
 */
data class UiLanguageOption(
    val tag: String,
    val nativeLabel: String
)

/**
 * Central registry for both text/reading languages and UI languages.
 * Add a new entry here (plus `values-<code>/strings.xml` for UI languages) to extend Clearly.
 */
object LanguageRegistry {

    const val SYSTEM_UI_LANGUAGE_TAG = "system"

    private val readingPacks = LinkedHashMap<ReadingLanguage, ReadingLanguagePack>()
    private val uiLanguages = mutableListOf(
        UiLanguageOption(SYSTEM_UI_LANGUAGE_TAG, "System"),
        UiLanguageOption("en", "English"),
        UiLanguageOption("ja", "日本語")
    )

    init {
        registerReadingPack(
            ReadingLanguagePack(
                language = ReadingLanguage.ENGLISH,
                lengthGuidance = { len ->
                    "${len.approxWordsEn.first} to ${len.approxWordsEn.last} English words"
                },
                promptInstruction = { level ->
                    "Write in natural, idiomatic English calibrated to ${level.displayLabel} vocabulary, grammar, and sentence complexity."
                }
            )
        )
        registerReadingPack(
            ReadingLanguagePack(
                language = ReadingLanguage.JAPANESE,
                lengthGuidance = { len ->
                    "${len.approxCharsJa.first} to ${len.approxCharsJa.last} Japanese characters"
                },
                promptInstruction = { level ->
                    "Write in natural Japanese using actual UTF-8 Japanese characters (never output \\uXXXX Unicode escapes), calibrated to ${level.displayLabel} vocabulary, kanji density, and grammar complexity. " +
                        "Include concise hiragana reading guides immediately after kanji words using square brackets like 漢字[かんじ] (for example: 日本語[にほんご]の学習[がくしゅう]). " +
                        "Do not include romaji or English translations inside the passage."
                }
            )
        )
        registerReadingPack(
            ReadingLanguagePack(
                language = ReadingLanguage.SPANISH,
                lengthGuidance = { len ->
                    "${len.approxWordsEn.first} to ${len.approxWordsEn.last} Spanish words"
                },
                promptInstruction = { level ->
                    "Write in natural, idiomatic Spanish using actual UTF-8 characters (never output \\uXXXX Unicode escapes), calibrated to ${level.displayLabel} vocabulary, grammar, and sentence complexity."
                }
            )
        )
        registerReadingPack(
            ReadingLanguagePack(
                language = ReadingLanguage.FRENCH,
                lengthGuidance = { len ->
                    "${len.approxWordsEn.first} to ${len.approxWordsEn.last} French words"
                },
                promptInstruction = { level ->
                    "Write in natural, idiomatic French using actual UTF-8 characters (never output \\uXXXX Unicode escapes), calibrated to ${level.displayLabel} vocabulary, grammar, and sentence complexity."
                }
            )
        )
    }

    fun registerReadingPack(pack: ReadingLanguagePack) {
        readingPacks[pack.language] = pack
    }

    fun getReadingPack(language: ReadingLanguage): ReadingLanguagePack =
        readingPacks[language] ?: ReadingLanguagePack(
            language = language,
            lengthGuidance = { len -> "${len.approxWordsEn.first} to ${len.approxWordsEn.last} words" },
            promptInstruction = { level ->
                "Write in natural ${language.englishName} using actual UTF-8 characters calibrated to ${level.displayLabel}."
            }
        )

    fun allReadingPacks(): List<ReadingLanguagePack> = readingPacks.values.toList()

    fun registerUiLanguage(option: UiLanguageOption) {
        if (uiLanguages.none { it.tag.equals(option.tag, ignoreCase = true) }) {
            uiLanguages.add(option)
        }
    }

    fun allUiLanguages(): List<UiLanguageOption> = uiLanguages.toList()
}
