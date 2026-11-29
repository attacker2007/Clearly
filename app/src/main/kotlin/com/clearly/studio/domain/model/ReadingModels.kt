package com.clearly.studio.domain.model

enum class ReadingLanguage(
    val code: String,
    val nativeName: String,
    val englishName: String,
    val isRtl: Boolean = false
) {
    ENGLISH("en", "English", "English"),
    JAPANESE("ja", "日本語", "Japanese"),
    ARABIC("ar", "العربية", "Arabic", isRtl = true),
    SPANISH("es", "Español", "Spanish"),
    FRENCH("fr", "Français", "French");

    companion object {
        fun fromCode(code: String): ReadingLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH

        fun fromCodeOrNull(code: String): ReadingLanguage? =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) }
    }
}

enum class ProficiencyLevel(
    val id: String,
    val language: ReadingLanguage,
    val displayLabel: String,
    val framework: String
) {
    // English - IELTS
    IELTS_4("ielts_4", ReadingLanguage.ENGLISH, "IELTS Band 4", "IELTS"),
    IELTS_5("ielts_5", ReadingLanguage.ENGLISH, "IELTS Band 5", "IELTS"),
    IELTS_6("ielts_6", ReadingLanguage.ENGLISH, "IELTS Band 6", "IELTS"),
    IELTS_7("ielts_7", ReadingLanguage.ENGLISH, "IELTS Band 7", "IELTS"),
    IELTS_8("ielts_8", ReadingLanguage.ENGLISH, "IELTS Band 8", "IELTS"),
    IELTS_9("ielts_9", ReadingLanguage.ENGLISH, "IELTS Band 9", "IELTS"),

    // English - CEFR
    CEFR_A1("cefr_a1", ReadingLanguage.ENGLISH, "CEFR A1", "CEFR"),
    CEFR_A2("cefr_a2", ReadingLanguage.ENGLISH, "CEFR A2", "CEFR"),
    CEFR_B1("cefr_b1", ReadingLanguage.ENGLISH, "CEFR B1", "CEFR"),
    CEFR_B2("cefr_b2", ReadingLanguage.ENGLISH, "CEFR B2", "CEFR"),
    CEFR_C1("cefr_c1", ReadingLanguage.ENGLISH, "CEFR C1", "CEFR"),
    CEFR_C2("cefr_c2", ReadingLanguage.ENGLISH, "CEFR C2", "CEFR"),

    // Japanese - JLPT
    JLPT_N5("jlpt_n5", ReadingLanguage.JAPANESE, "JLPT N5", "JLPT"),
    JLPT_N4("jlpt_n4", ReadingLanguage.JAPANESE, "JLPT N4", "JLPT"),
    JLPT_N3("jlpt_n3", ReadingLanguage.JAPANESE, "JLPT N3", "JLPT"),
    JLPT_N2("jlpt_n2", ReadingLanguage.JAPANESE, "JLPT N2", "JLPT"),
    JLPT_N1("jlpt_n1", ReadingLanguage.JAPANESE, "JLPT N1", "JLPT"),

    // Arabic - CEFR
    AR_A1("ar_a1", ReadingLanguage.ARABIC, "CEFR A1", "CEFR"),
    AR_A2("ar_a2", ReadingLanguage.ARABIC, "CEFR A2", "CEFR"),
    AR_B1("ar_b1", ReadingLanguage.ARABIC, "CEFR B1", "CEFR"),
    AR_B2("ar_b2", ReadingLanguage.ARABIC, "CEFR B2", "CEFR"),
    AR_C1("ar_c1", ReadingLanguage.ARABIC, "CEFR C1", "CEFR"),
    AR_C2("ar_c2", ReadingLanguage.ARABIC, "CEFR C2", "CEFR"),

    // Spanish - CEFR / DELE
    ES_A1("es_a1", ReadingLanguage.SPANISH, "CEFR A1", "CEFR"),
    ES_A2("es_a2", ReadingLanguage.SPANISH, "CEFR A2", "CEFR"),
    ES_B1("es_b1", ReadingLanguage.SPANISH, "CEFR B1", "CEFR"),
    ES_B2("es_b2", ReadingLanguage.SPANISH, "CEFR B2", "CEFR"),
    ES_C1("es_c1", ReadingLanguage.SPANISH, "CEFR C1", "CEFR"),
    ES_C2("es_c2", ReadingLanguage.SPANISH, "CEFR C2", "CEFR"),

    // French - CEFR / DELF-DALF
    FR_A1("fr_a1", ReadingLanguage.FRENCH, "CEFR A1", "CEFR"),
    FR_A2("fr_a2", ReadingLanguage.FRENCH, "CEFR A2", "CEFR"),
    FR_B1("fr_b1", ReadingLanguage.FRENCH, "CEFR B1", "CEFR"),
    FR_B2("fr_b2", ReadingLanguage.FRENCH, "CEFR B2", "CEFR"),
    FR_C1("fr_c1", ReadingLanguage.FRENCH, "CEFR C1", "CEFR"),
    FR_C2("fr_c2", ReadingLanguage.FRENCH, "CEFR C2", "CEFR");

    companion object {
        fun forLanguage(language: ReadingLanguage): List<ProficiencyLevel> =
            entries.filter { it.language == language }

        fun defaultFor(language: ReadingLanguage): ProficiencyLevel =
            when (language) {
                ReadingLanguage.ENGLISH -> IELTS_7
                ReadingLanguage.JAPANESE -> JLPT_N3
                ReadingLanguage.ARABIC -> AR_B1
                ReadingLanguage.SPANISH -> ES_B1
                ReadingLanguage.FRENCH -> FR_B1
            }

        fun fromId(id: String): ProficiencyLevel =
            entries.firstOrNull { it.id == id } ?: IELTS_7
    }
}

enum class ReadingLength(val approxWordsEn: IntRange, val approxCharsJa: IntRange) {
    SHORT(180..280, 350..550),
    MEDIUM(400..600, 750..1150),
    LONG(750..1100, 1400..2100)
}

enum class PassageSource {
    GENERATED,
    CUSTOM
}

data class ReadingPassage(
    val id: Long = 0L,
    val title: String,
    val content: String,
    val language: ReadingLanguage,
    val proficiencyLevel: ProficiencyLevel,
    val source: PassageSource,
    val topic: String? = null,
    val isBookmarked: Boolean = false,
    val scrollPosition: Int = 0,
    val lastOpenedAtMs: Long? = null,
    val createdAtMs: Long,
    val updatedAtMs: Long = createdAtMs,
    val syncState: SyncState = SyncState.LOCAL_ONLY,
    val remoteId: String? = null
)

enum class ReadingTopicPreset(val englishPromptLabel: String) {
    SEMICONDUCTOR_TECHNOLOGY("Semiconductor technology"),
    QUANTUM_COMPUTING("Quantum computing"),
    COMPUTER_ARCHITECTURE("Computer architecture"),
    ARTIFICIAL_INTELLIGENCE("Artificial intelligence"),
    CYBERSECURITY("Cybersecurity and cryptography"),
    SCIENCE_AND_ENGINEERING("Science and engineering"),
    TECHNOLOGY_AND_SOCIETY("Technology and society"),
    ECONOMICS_AND_FINANCE("Economics and finance"),
    MEDICINE_AND_NEUROSCIENCE("Medicine and neuroscience"),
    CLIMATE_AND_ENERGY("Climate and energy systems"),
    SPACE_AND_ASTRONOMY("Space exploration and astronomy"),
    CURRENT_AFFAIRS("Current affairs"),
    HISTORY("History"),
    PHILOSOPHY_AND_ETHICS("Philosophy and ethics"),
    LITERATURE_AND_LINGUISTICS("Literature and linguistics"),
    JAPANESE_CULTURE_AND_SOCIETY("Japanese culture and society"),
    GENERAL_KNOWLEDGE("General knowledge"),
    PERSONAL_DEVELOPMENT("Personal development")
}
