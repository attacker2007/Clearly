package com.clearly.studio.data.dictionary

import com.clearly.studio.domain.model.DictionaryEntry
import com.clearly.studio.domain.model.DictionarySense
import com.clearly.studio.domain.model.DictionarySource
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.provider.DictionaryProvider

/**
 * Bundled lightweight offline starter lexicon for instant offline lookup of common
 * academic, technical, and everyday vocabulary in English and Japanese.
 * Full offline dictionaries (e.g. WordNet / JMdict) require large external data packs
 * and are not bundled into the base APK; online providers automatically populate the
 * local Room cache for offline reuse.
 */
class OfflineStarterDictionaryProvider : DictionaryProvider {
    override val id: String = PROVIDER_ID
    override val displayName: String = "Offline Starter Lexicon"
    override val isOnline: Boolean = false
    override val supportedLanguages: Set<ReadingLanguage> = setOf(
        ReadingLanguage.ENGLISH,
        ReadingLanguage.JAPANESE
    )

    override suspend fun lookup(
        word: String,
        language: ReadingLanguage,
        contextSnippet: String?
    ): DictionaryEntry? {
        val normalized = word.trim().lowercase()
        return when (language) {
            ReadingLanguage.ENGLISH -> englishEntries[normalized]
            ReadingLanguage.JAPANESE -> japaneseEntries[word.trim()]
            else -> null
        }
    }

    companion object {
        const val PROVIDER_ID = "offline_starter"
    }

    private val englishEntries: Map<String, DictionaryEntry> = listOf(
        en(
            word = "semiconductor",
            phonetic = "/ˌsɛm.i.kənˈdʌk.tər/",
            senses = listOf(
                DictionarySense(
                    partOfSpeech = "noun",
                    definition = "A solid substance whose electrical conductivity lies between that of a conductor and an insulator, controllable by doping or electric fields.",
                    example = "Silicon remains the dominant semiconductor in modern integrated circuits.",
                    synonyms = listOf("microchip material", "solid-state material"),
                    antonyms = listOf("insulator")
                )
            )
        ),
        en(
            word = "architecture",
            phonetic = "/ˈɑːr.kɪ.tɛk.tʃər/",
            senses = listOf(
                DictionarySense(
                    partOfSpeech = "noun",
                    definition = "The conceptual structure and logical organization of a system, building, or computer.",
                    example = "Modern processor architecture balances instruction throughput with power efficiency.",
                    synonyms = listOf("structure", "design", "framework"),
                    antonyms = emptyList()
                )
            )
        ),
        en(
            word = "quantum",
            phonetic = "/ˈkwɒn.təm/",
            senses = listOf(
                DictionarySense(
                    partOfSpeech = "noun",
                    definition = "A discrete, indivisible quantity of energy or physical property proportional to frequency.",
                    example = "Quantum bits exploit superposition to represent multiple states simultaneously.",
                    synonyms = listOf("discrete unit", "packet"),
                    antonyms = listOf("continuum")
                )
            )
        ),
        en(
            word = "ubiquitous",
            phonetic = "/juːˈbɪk.wɪ.təs/",
            senses = listOf(
                DictionarySense(
                    partOfSpeech = "adjective",
                    definition = "Present, appearing, or found everywhere.",
                    example = "Portable computing devices have become ubiquitous in daily life.",
                    synonyms = listOf("omnipresent", "pervasive", "universal"),
                    antonyms = listOf("rare", "scarce")
                )
            )
        ),
        en(
            word = "resilient",
            phonetic = "/rɪˈzɪl.jənt/",
            senses = listOf(
                DictionarySense(
                    partOfSpeech = "adjective",
                    definition = "Able to withstand or recover quickly from difficult conditions or disruptions.",
                    example = "A resilient supply chain adapts rapidly to regional shortages.",
                    synonyms = listOf("robust", "adaptable", "durable"),
                    antonyms = listOf("fragile", "vulnerable")
                )
            )
        ),
        en(
            word = "coherence",
            phonetic = "/koʊˈhɪə.rəns/",
            senses = listOf(
                DictionarySense(
                    partOfSpeech = "noun",
                    definition = "The quality of being logical, consistent, and forming a unified whole; in physics, a constant phase relationship between waves.",
                    example = "Maintaining qubit coherence long enough to complete a calculation is a central engineering challenge.",
                    synonyms = listOf("consistency", "unity", "clarity"),
                    antonyms = listOf("incoherence", "fragmentation")
                )
            )
        ),
        en(
            word = "pragmatic",
            phonetic = "/præɡˈmæt.ɪk/",
            senses = listOf(
                DictionarySense(
                    partOfSpeech = "adjective",
                    definition = "Dealing with things sensibly and realistically based on practical rather than purely theoretical considerations.",
                    example = "Engineers took a pragmatic approach to balancing latency and memory usage.",
                    synonyms = listOf("practical", "realistic", "sensible"),
                    antonyms = listOf("idealistic", "impractical")
                )
            )
        ),
        en(
            word = "eloquent",
            phonetic = "/ˈɛl.ə.kwənt/",
            senses = listOf(
                DictionarySense(
                    partOfSpeech = "adjective",
                    definition = "Fluent, clear, and persuasive in speaking or writing.",
                    example = "Regular vocal practice helps speakers become more concise and eloquent.",
                    synonyms = listOf("articulate", "expressive", "fluent"),
                    antonyms = listOf("inarticulate", "halting")
                )
            )
        )
    ).associateBy { it.headword.lowercase() }

    private val japaneseEntries: Map<String, DictionaryEntry> = listOf(
        ja(
            word = "半導体",
            reading = "はんどうたい",
            kanjiInfo = "半 (half) + 導 (conduct/guide) + 体 (body)",
            senses = listOf(
                DictionarySense(
                    partOfSpeech = "noun",
                    definition = "semiconductor",
                    example = "半導体は現代の電子機器に不可欠です。"
                )
            )
        ),
        ja(
            word = "技術",
            reading = "ぎじゅつ",
            kanjiInfo = "技 (skill) + 術 (art/technique)",
            senses = listOf(
                DictionarySense(
                    partOfSpeech = "noun",
                    definition = "technology; engineering; technique; skill",
                    example = "新しい技術が社会を大きく変えています。"
                )
            )
        ),
        ja(
            word = "社会",
            reading = "しゃかい",
            kanjiInfo = "社 (company/society) + 会 (meeting/association)",
            senses = listOf(
                DictionarySense(
                    partOfSpeech = "noun",
                    definition = "society; public; community",
                    example = "技術と社会の関係を考えることが重要です。"
                )
            )
        ),
        ja(
            word = "研究",
            reading = "けんきゅう",
            kanjiInfo = "研 (polish/study) + 究 (research/investigate)",
            senses = listOf(
                DictionarySense(
                    partOfSpeech = "noun, suru-verb",
                    definition = "research; study; investigation",
                    example = "量子計算の研究が世界中で進んでいます。"
                )
            )
        ),
        ja(
            word = "理解",
            reading = "りかい",
            kanjiInfo = "理 (logic/reason) + 解 (untangle/solve)",
            senses = listOf(
                DictionarySense(
                    partOfSpeech = "noun, suru-verb",
                    definition = "understanding; comprehension; appreciation",
                    example = "文章を丁寧に読むことで理解が深まります。"
                )
            )
        ),
        ja(
            word = "重要",
            reading = "じゅうよう",
            kanjiInfo = "重 (heavy/important) + 要 (need/pivot)",
            senses = listOf(
                DictionarySense(
                    partOfSpeech = "na-adjective",
                    definition = "important; essential; significant",
                    example = "毎日少しずつ練習することが重要です。"
                )
            )
        ),
        ja(
            word = "経験",
            reading = "けいけん",
            kanjiInfo = "経 (pass through) + 験 (test/effect)",
            senses = listOf(
                DictionarySense(
                    partOfSpeech = "noun, suru-verb",
                    definition = "experience",
                    example = "実践的な経験が自信につながります。"
                )
            )
        ),
        ja(
            word = "学習",
            reading = "がくしゅう",
            kanjiInfo = "学 (study) + 習 (learn/practice)",
            senses = listOf(
                DictionarySense(
                    partOfSpeech = "noun, suru-verb",
                    definition = "learning; study",
                    example = "静かな環境で語学学習に集中する。"
                )
            )
        )
    ).associateBy { it.headword }

    private fun en(
        word: String,
        phonetic: String,
        senses: List<DictionarySense>
    ) = DictionaryEntry(
        query = word,
        headword = word,
        language = ReadingLanguage.ENGLISH,
        phonetic = phonetic,
        senses = senses,
        source = DictionarySource.OFFLINE_STARTER
    )

    private fun ja(
        word: String,
        reading: String,
        kanjiInfo: String,
        senses: List<DictionarySense>
    ) = DictionaryEntry(
        query = word,
        headword = word,
        language = ReadingLanguage.JAPANESE,
        readingKana = reading,
        kanjiInfo = kanjiInfo,
        senses = senses,
        source = DictionarySource.OFFLINE_STARTER
    )
}
