package com.clearly.studio.data.dictionary

import com.clearly.studio.domain.model.DictionaryEntry
import com.clearly.studio.domain.model.DictionarySense
import com.clearly.studio.domain.model.DictionarySource
import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.provider.DictionaryProvider

/**
 * Offline context-aware abbreviation & acronym dictionary.
 * When multiple expansions exist for an abbreviation (e.g., ML, API, OS, RAM, AI),
 * it scores each sense against keywords in the surrounding passage context so the
 * most relevant meaning appears first.
 */
class ContextAwareAbbreviationProvider : DictionaryProvider {
    override val id: String = PROVIDER_ID
    override val displayName: String = "Context Abbreviations"
    override val isOnline: Boolean = false
    override val supportedLanguages: Set<ReadingLanguage> = ReadingLanguage.entries.toSet()

    private data class ContextualExpansion(
        val domain: String,
        val expansion: String,
        val definition: String,
        val contextKeywords: Set<String>
    )

    private val entries: Map<String, List<ContextualExpansion>> = mapOf(
        "ai" to listOf(
            ContextualExpansion(
                domain = "Computing & Technology",
                expansion = "Artificial Intelligence",
                definition = "Computer systems capable of performing tasks that typically require human intelligence such as learning, reasoning, and perception.",
                contextKeywords = setOf("model", "neural", "data", "algorithm", "machine", "software", "computer", "training", "llm", "robot", "tech")
            ),
            ContextualExpansion(
                domain = "Medicine & Biology",
                expansion = "Aortic Insufficiency / Artificial Insemination",
                definition = "In cardiology, leakage of the aortic valve; in reproductive medicine, assisted introduction of sperm.",
                contextKeywords = setOf("heart", "valve", "cardiac", "patient", "clinical", "medical", "hospital", "doctor")
            )
        ),
        "ml" to listOf(
            ContextualExpansion(
                domain = "Computing & Data Science",
                expansion = "Machine Learning",
                definition = "A subfield of artificial intelligence focused on algorithms that learn patterns from data without being explicitly programmed.",
                contextKeywords = setOf("ai", "model", "neural", "algorithm", "data", "training", "computer", "prediction", "software")
            ),
            ContextualExpansion(
                domain = "Science & Medicine",
                expansion = "Milliliter (mL)",
                definition = "A metric unit of volume equal to one thousandth of a liter (1 cubic centimeter).",
                contextKeywords = setOf("dose", "dosage", "liquid", "solution", "water", "mg", "blood", "chemistry", "laboratory", "liter", "volume")
            )
        ),
        "api" to listOf(
            ContextualExpansion(
                domain = "Software Engineering",
                expansion = "Application Programming Interface",
                definition = "A defined set of protocols and endpoints enabling different software components or services to communicate.",
                contextKeywords = setOf("software", "server", "http", "json", "rest", "code", "endpoint", "request", "client", "app", "web", "sdk")
            ),
            ContextualExpansion(
                domain = "Pharmacology & Medicine",
                expansion = "Active Pharmaceutical Ingredient",
                definition = "The biologically active substance in a medication responsible for its intended therapeutic effect.",
                contextKeywords = setOf("drug", "medicine", "tablet", "clinical", "pharma", "patient", "dose", "compound", "formulation")
            )
        ),
        "os" to listOf(
            ContextualExpansion(
                domain = "Computing",
                expansion = "Operating System",
                definition = "System software that manages computer hardware, memory, processes, and provides services for applications.",
                contextKeywords = setOf("computer", "kernel", "android", "linux", "windows", "macos", "software", "memory", "process", "cpu", "device")
            ),
            ContextualExpansion(
                domain = "Ophthalmology",
                expansion = "Oculus Sinister (Left Eye)",
                definition = "Medical abbreviation used in eye prescriptions and exams to denote the left eye.",
                contextKeywords = setOf("eye", "vision", "lens", "retina", "ophthalmology", "prescription", "od", "patient")
            )
        ),
        "ram" to listOf(
            ContextualExpansion(
                domain = "Computer Architecture",
                expansion = "Random Access Memory",
                definition = "Volatile high-speed working memory used by a computer to store active programs and data.",
                contextKeywords = setOf("memory", "cpu", "processor", "computer", "hardware", "byte", "gb", "cache", "chip", "semiconductor")
            ),
            ContextualExpansion(
                domain = "Finance & Risk",
                expansion = "Risk Assessment Matrix",
                definition = "A structured table used to evaluate the likelihood and severity of operational or financial risks.",
                contextKeywords = setOf("risk", "finance", "audit", "management", "compliance", "business", "impact")
            )
        ),
        "cpu" to listOf(
            ContextualExpansion(
                domain = "Computer Architecture",
                expansion = "Central Processing Unit",
                definition = "The primary processor in a computer that executes instructions, arithmetic, and control logic.",
                contextKeywords = setOf("processor", "chip", "core", "clock", "memory", "ram", "gpu", "semiconductor", "computer")
            )
        ),
        "gpu" to listOf(
            ContextualExpansion(
                domain = "Computer Architecture",
                expansion = "Graphics Processing Unit",
                definition = "A specialized parallel processor originally designed for rendering graphics and widely used for AI and scientific computing.",
                contextKeywords = setOf("graphics", "parallel", "ai", "training", "matrix", "shader", "render", "chip", "compute")
            )
        ),
        "llm" to listOf(
            ContextualExpansion(
                domain = "Artificial Intelligence",
                expansion = "Large Language Model",
                definition = "A deep neural network trained on massive text corpora to understand and generate human language.",
                contextKeywords = setOf("ai", "language", "token", "transformer", "prompt", "text", "neural", "model", "nlp")
            ),
            ContextualExpansion(
                domain = "Law & Academia",
                expansion = "Master of Laws (LL.M.)",
                definition = "An internationally recognized postgraduate academic degree in law.",
                contextKeywords = setOf("law", "legal", "university", "degree", "attorney", "court", "bar")
            )
        ),
        "nlp" to listOf(
            ContextualExpansion(
                domain = "Artificial Intelligence",
                expansion = "Natural Language Processing",
                definition = "The branch of AI concerned with enabling computers to analyze, understand, and generate human language.",
                contextKeywords = setOf("language", "text", "ai", "model", "speech", "token", "translation", "linguistics")
            )
        ),
        "gdp" to listOf(
            ContextualExpansion(
                domain = "Economics",
                expansion = "Gross Domestic Product",
                definition = "The total monetary value of all finished goods and services produced within a country's borders in a given period.",
                contextKeywords = setOf("economy", "economic", "growth", "inflation", "market", "country", "trade", "fiscal", "finance")
            )
        ),
        "dna" to listOf(
            ContextualExpansion(
                domain = "Molecular Biology",
                expansion = "Deoxyribonucleic Acid",
                definition = "The double-stranded molecule carrying the genetic instructions for the development and functioning of living organisms.",
                contextKeywords = setOf("gene", "genetic", "cell", "biology", "sequence", "rna", "protein", "chromosome", "mutation")
            )
        ),
        "rna" to listOf(
            ContextualExpansion(
                domain = "Molecular Biology",
                expansion = "Ribonucleic Acid",
                definition = "A nucleic acid essential in coding, decoding, regulation, and expression of genes.",
                contextKeywords = setOf("dna", "gene", "cell", "protein", "mrna", "biology", "vaccine", "transcription")
            )
        ),
        "mri" to listOf(
            ContextualExpansion(
                domain = "Medical Imaging",
                expansion = "Magnetic Resonance Imaging",
                definition = "A non-invasive diagnostic imaging technique using strong magnetic fields and radio waves to produce detailed body scans.",
                contextKeywords = setOf("brain", "scan", "hospital", "medical", "patient", "imaging", "clinical", "radiology", "magnetic")
            )
        ),
        "iot" to listOf(
            ContextualExpansion(
                domain = "Technology",
                expansion = "Internet of Things",
                definition = "A network of physical devices embedded with sensors and software that exchange data over the internet.",
                contextKeywords = setOf("sensor", "device", "network", "smart", "embedded", "wireless", "edge", "connected")
            )
        ),
        "http" to listOf(
            ContextualExpansion(
                domain = "Networking & Web",
                expansion = "Hypertext Transfer Protocol",
                definition = "The foundational application-layer protocol used for transmitting web pages and API data across the internet.",
                contextKeywords = setOf("web", "server", "url", "browser", "request", "api", "network", "internet", "https")
            )
        ),
        "json" to listOf(
            ContextualExpansion(
                domain = "Software Engineering",
                expansion = "JavaScript Object Notation",
                definition = "A lightweight, human-readable text format for storing and exchanging structured data.",
                contextKeywords = setOf("data", "api", "format", "parse", "schema", "web", "object", "key", "value")
            )
        ),
        "sql" to listOf(
            ContextualExpansion(
                domain = "Databases",
                expansion = "Structured Query Language",
                definition = "A domain-specific language used for managing and querying relational databases.",
                contextKeywords = setOf("database", "table", "query", "row", "index", "relational", "data", "schema")
            )
        ),
        "sdk" to listOf(
            ContextualExpansion(
                domain = "Software Engineering",
                expansion = "Software Development Kit",
                definition = "A collection of libraries, tools, and documentation used to build applications for a specific platform.",
                contextKeywords = setOf("android", "developer", "app", "library", "api", "build", "platform", "code")
            )
        ),
        "ui" to listOf(
            ContextualExpansion(
                domain = "Design & Software",
                expansion = "User Interface",
                definition = "The visual layout and interactive controls through which a person interacts with a software application or device.",
                contextKeywords = setOf("design", "screen", "button", "app", "layout", "ux", "user", "visual", "interface")
            )
        ),
        "ux" to listOf(
            ContextualExpansion(
                domain = "Design & Software",
                expansion = "User Experience",
                definition = "The overall quality, usability, and satisfaction a person experiences when interacting with a product or system.",
                contextKeywords = setOf("design", "user", "usability", "ui", "product", "workflow", "interface", "accessibility")
            )
        ),
        "jlpt" to listOf(
            ContextualExpansion(
                domain = "Japanese Language",
                expansion = "Japanese-Language Proficiency Test",
                definition = "A standardized international examination certifying Japanese language proficiency across five levels from N5 (beginner) to N1 (advanced).",
                contextKeywords = setOf("japanese", "kanji", "n5", "n4", "n3", "n2", "n1", "study", "exam", "日本語")
            )
        ),
        "ielts" to listOf(
            ContextualExpansion(
                domain = "English Language",
                expansion = "International English Language Testing System",
                definition = "A standardized English proficiency test scored on a 9-band scale for study, work, and migration.",
                contextKeywords = setOf("english", "band", "reading", "speaking", "exam", "academic", "proficiency")
            )
        ),
        "cefr" to listOf(
            ContextualExpansion(
                domain = "Language Education",
                expansion = "Common European Framework of Reference for Languages",
                definition = "An international standard describing language ability on a six-point scale from A1 (beginner) to C2 (mastery).",
                contextKeywords = setOf("language", "a1", "a2", "b1", "b2", "c1", "c2", "proficiency", "level")
            )
        ),
        "e.g." to listOf(
            ContextualExpansion(
                domain = "General & Academic Writing",
                expansion = "Exempli gratia (For example)",
                definition = "Latin abbreviation used to introduce one or more illustrative examples.",
                contextKeywords = emptySet()
            )
        ),
        "i.e." to listOf(
            ContextualExpansion(
                domain = "General & Academic Writing",
                expansion = "Id est (That is / In other words)",
                definition = "Latin abbreviation used to clarify or restate a preceding statement more precisely.",
                contextKeywords = emptySet()
            )
        ),
        "etc." to listOf(
            ContextualExpansion(
                domain = "General Writing",
                expansion = "Et cetera (And so forth)",
                definition = "Latin abbreviation indicating that similar items continue beyond those listed.",
                contextKeywords = emptySet()
            )
        ),
        "vs." to listOf(
            ContextualExpansion(
                domain = "General Writing",
                expansion = "Versus (Against / In contrast to)",
                definition = "Used to indicate opposition or comparison between two alternatives.",
                contextKeywords = emptySet()
            )
        ),
        "dr." to listOf(
            ContextualExpansion(
                domain = "Titles & Academia",
                expansion = "Doctor",
                definition = "Honorific title for a medical physician or holder of a doctoral degree (such as a PhD).",
                contextKeywords = setOf("hospital", "patient", "research", "professor", "university", "medical", "phd")
            )
        ),
        "phd" to listOf(
            ContextualExpansion(
                domain = "Academia",
                expansion = "Doctor of Philosophy",
                definition = "The highest academic research degree awarded by universities across most fields.",
                contextKeywords = setOf("university", "research", "thesis", "academic", "professor", "degree")
            )
        ),
        "un" to listOf(
            ContextualExpansion(
                domain = "International Relations",
                expansion = "United Nations",
                definition = "An intergovernmental organization dedicated to international peace, security, and cooperation.",
                contextKeywords = setOf("international", "treaty", "diplomacy", "global", "climate", "nations", "security", "council")
            )
        ),
        "who" to listOf(
            ContextualExpansion(
                domain = "Public Health",
                expansion = "World Health Organization",
                definition = "A specialized agency of the United Nations responsible for international public health.",
                contextKeywords = setOf("health", "disease", "medical", "vaccine", "pandemic", "global", "hospital", "public")
            )
        ),
        "eu" to listOf(
            ContextualExpansion(
                domain = "Politics & Economics",
                expansion = "European Union",
                definition = "A political and economic union of European member states.",
                contextKeywords = setOf("europe", "trade", "policy", "regulation", "parliament", "euro", "member", "economy")
            )
        ),
        "nasa" to listOf(
            ContextualExpansion(
                domain = "Space & Aerospace",
                expansion = "National Aeronautics and Space Administration",
                definition = "The United States civil space agency responsible for space exploration and aeronautics research.",
                contextKeywords = setOf("space", "rocket", "orbit", "mars", "moon", "satellite", "astronomy", "mission")
            )
        ),
        "cmos" to listOf(
            ContextualExpansion(
                domain = "Semiconductors",
                expansion = "Complementary Metal-Oxide-Semiconductor",
                definition = "A widely used fabrication technology for constructing low-power integrated circuits and microprocessors.",
                contextKeywords = setOf("chip", "transistor", "silicon", "semiconductor", "circuit", "voltage", "wafer", "ic")
            )
        ),
        "fpga" to listOf(
            ContextualExpansion(
                domain = "Hardware Engineering",
                expansion = "Field-Programmable Gate Array",
                definition = "An integrated circuit whose hardware logic can be reconfigured by engineers after manufacturing.",
                contextKeywords = setOf("hardware", "chip", "logic", "circuit", "verilog", "asic", "processor", "semiconductor")
            )
        ),
        "asic" to listOf(
            ContextualExpansion(
                domain = "Hardware Engineering",
                expansion = "Application-Specific Integrated Circuit",
                definition = "A custom-designed microchip built for a single specialized purpose rather than general-purpose computing.",
                contextKeywords = setOf("chip", "hardware", "fpga", "semiconductor", "accelerator", "silicon", "circuit")
            )
        )
    )

    override suspend fun lookup(
        word: String,
        language: ReadingLanguage,
        contextSnippet: String?
    ): DictionaryEntry? {
        val raw = word.trim()
        if (raw.isEmpty()) return null
        val lower = raw.lowercase()
        val key = when {
            entries.containsKey(lower) -> lower
            entries.containsKey(lower.trimEnd('.')) -> lower.trimEnd('.')
            entries.containsKey("$lower.") -> "$lower."
            else -> return null
        }

        // Avoid hijacking common English words like "who" unless uppercase or in public health context
        if (key == "who" && raw != "WHO" && !hasContextMatch(entries[key]!!.first(), contextSnippet)) {
            return null
        }

        val candidates = entries[key].orEmpty()
        if (candidates.isEmpty()) return null

        val ranked = rankByContext(candidates, contextSnippet)
        val senses = ranked.map { exp ->
            DictionarySense(
                partOfSpeech = "abbreviation · ${exp.domain}",
                definition = "${exp.expansion} — ${exp.definition}",
                contextDomain = exp.domain
            )
        }

        return DictionaryEntry(
            query = raw,
            headword = raw.uppercase(),
            language = language,
            senses = senses,
            source = DictionarySource.OFFLINE_ABBREVIATIONS,
            providerId = id,
            providerName = displayName
        )
    }

    private fun rankByContext(
        candidates: List<ContextualExpansion>,
        contextSnippet: String?
    ): List<ContextualExpansion> {
        if (contextSnippet.isNullOrBlank() || candidates.size <= 1) return candidates
        val contextLower = contextSnippet.lowercase()
        return candidates.sortedByDescending { candidate ->
            candidate.contextKeywords.count { kw -> contextLower.contains(kw) }
        }
    }

    private fun hasContextMatch(candidate: ContextualExpansion, contextSnippet: String?): Boolean {
        if (contextSnippet.isNullOrBlank()) return false
        val lower = contextSnippet.lowercase()
        return candidate.contextKeywords.any { lower.contains(it) }
    }

    companion object {
        const val PROVIDER_ID = "abbreviations_context"
    }
}
