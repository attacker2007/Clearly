package com.clearly.studio.domain.language

import com.clearly.studio.domain.model.ProficiencyLevel
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.model.ReadingLength
import com.clearly.studio.domain.model.TextToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Descriptor for a supported reading/text language.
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
    val nativeLabel: String,
    val isRtl: Boolean = false
)

/**
 * Central registry for both text/reading languages and UI languages.
 *
 * English is always enabled as the built-in base language pack.
 * Additional languages (Japanese, Arabic, Spanish, French, or community language packs)
 * are enabled/disabled dynamically through [PluginManager], so users only see the
 * languages they actually install and can enable multiple at once.
 */
object LanguageRegistry {

    const val SYSTEM_UI_LANGUAGE_TAG = "system"

    private val readingPacks = LinkedHashMap<ReadingLanguage, ReadingLanguagePack>()
    private val enabledReadingSet = LinkedHashSet<ReadingLanguage>().apply {
        add(ReadingLanguage.ENGLISH)
    }

    private val baseUiLanguages = listOf(
        UiLanguageOption(SYSTEM_UI_LANGUAGE_TAG, "System"),
        UiLanguageOption("en", "English")
    )
    private val extraUiLanguages = LinkedHashMap<String, UiLanguageOption>()

    private val _enabledReadingLanguages = MutableStateFlow(enabledReadingSet.toList())
    val enabledReadingLanguages: StateFlow<List<ReadingLanguage>> = _enabledReadingLanguages.asStateFlow()

    private val _enabledUiLanguages = MutableStateFlow(baseUiLanguages)
    val enabledUiLanguages: StateFlow<List<UiLanguageOption>> = _enabledUiLanguages.asStateFlow()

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
                language = ReadingLanguage.ARABIC,
                lengthGuidance = { len ->
                    "${len.approxWordsEn.first} to ${len.approxWordsEn.last} Arabic words"
                },
                promptInstruction = { level ->
                    "Write in natural Modern Standard Arabic (العربية الفصحى) using actual UTF-8 Arabic script (never output \\uXXXX Unicode escapes), calibrated to ${level.displayLabel} vocabulary and grammar complexity."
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

    fun enableLanguagePack(
        language: ReadingLanguage?,
        uiOption: UiLanguageOption?
    ) {
        if (language != null) {
            enabledReadingSet.add(language)
        }
        if (uiOption != null && uiOption.tag != "en" && uiOption.tag != SYSTEM_UI_LANGUAGE_TAG) {
            extraUiLanguages[uiOption.tag.lowercase()] = uiOption
        }
        emitEnabled()
    }

    fun disableLanguagePack(
        language: ReadingLanguage?,
        uiTag: String?
    ) {
        if (language != null && language != ReadingLanguage.ENGLISH) {
            enabledReadingSet.remove(language)
        }
        if (!uiTag.isNullOrBlank()) {
            extraUiLanguages.remove(uiTag.lowercase())
        }
        emitEnabled()
    }

    fun registerUiLanguage(option: UiLanguageOption) {
        if (option.tag != "en" && option.tag != SYSTEM_UI_LANGUAGE_TAG) {
            extraUiLanguages[option.tag.lowercase()] = option
            emitEnabled()
        }
    }

    fun allUiLanguages(): List<UiLanguageOption> = _enabledUiLanguages.value

    fun isRtlLanguageTag(tag: String): Boolean {
        val lower = tag.lowercase()
        if (lower == "ar" || lower == "he" || lower == "fa" || lower == "ur") return true
        return extraUiLanguages[lower]?.isRtl == true
    }

    private fun emitEnabled() {
        _enabledReadingLanguages.value = enabledReadingSet.toList()
        _enabledUiLanguages.value = baseUiLanguages + extraUiLanguages.values.toList()
    }
}
