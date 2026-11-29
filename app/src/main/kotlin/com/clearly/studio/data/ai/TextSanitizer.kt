package com.clearly.studio.data.ai

/**
 * Cleans up LLM output where models occasionally emit literal \uXXXX Unicode escapes
 * (including double-escaped \\uXXXX) or literal \n sequences instead of actual UTF-8 text.
 */
object TextSanitizer {

    private val unicodeEscapeRegex = Regex("""\\+u([0-9a-fA-F]{4})""")

    fun sanitizeGeneratedText(raw: String): String {
        if (raw.isEmpty()) return raw
        var result = decodeUnicodeEscapes(raw)
        // If the text contains literal \n sequences and no real newlines (common in malformed JSON fallback), decode them
        if (!result.contains('\n') && result.contains("\\n")) {
            result = result
                .replace("\\r\\n", "\n")
                .replace("\\n", "\n")
                .replace("\\t", "\t")
        }
        return result.trim()
    }

    fun decodeUnicodeEscapes(input: String): String {
        if (!input.contains("\\u") && !input.contains("\\U")) return input
        var current = input
        // Run up to 2 passes to handle double-escaped sequences like \\u65e5
        repeat(2) {
            if (!current.contains("\\u")) return current
            val sb = StringBuilder(current.length)
            var i = 0
            while (i < current.length) {
                val match = unicodeEscapeRegex.matchAt(current, i)
                if (match != null) {
                    val codePoint = match.groupValues[1].toInt(16)
                    sb.append(codePoint.toChar())
                    i = match.range.last + 1
                } else {
                    sb.append(current[i])
                    i++
                }
            }
            current = sb.toString()
        }
        return current
    }
}
