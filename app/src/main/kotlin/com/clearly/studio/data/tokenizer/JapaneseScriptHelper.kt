package com.clearly.studio.data.tokenizer

import com.clearly.studio.domain.model.TextToken

enum class JapaneseDisplayMode {
    STANDARD,
    WITH_FURIGANA,
    HIRAGANA,
    KATAKANA,
    ROMAJI
}

data class RubySegment(
    val base: String,
    val reading: String? = null,
    val lookupText: String = base,
    val isLookupEligible: Boolean = false
)

/**
 * Offline-capable Japanese script helper supporting:
 * - Parsing inline furigana annotations (`漢字[かんじ]` or `漢字（かんじ）`)
 * - Automatic reading hints for common kanji vocabulary when annotations aren't present
 * - Converting between Kanji, Furigana, Hiragana, Katakana, and Hepburn Romaji
 */
object JapaneseScriptHelper {

    // Matches a kanji run (optionally with 々) followed by [kana] or （kana）
    private val rubyBracketRegex = Regex("""([\u4E00-\u9FFF\u3400-\u4DBF々]+)\[([\u3040-\u309F\u30A0-\u30FFー]+)]""")
    private val rubyParenRegex = Regex("""([\u4E00-\u9FFF\u3400-\u4DBF々]+)[（(]([\u3040-\u309F\u30A0-\u30FFー]+)[）)]""")

    private val commonKanjiReadings: Map<String, String> = mapOf(
        "半導体" to "はんどうたい",
        "量子計算" to "りょうしけいさん",
        "人工知能" to "じんこうちのう",
        "機械学習" to "きかいがくしゅう",
        "情報技術" to "じょうほうぎじゅつ",
        "日本語" to "にほんご",
        "日本" to "にほん",
        "社会" to "しゃかい",
        "技術" to "ぎじゅつ",
        "科学" to "かがく",
        "研究" to "けんきゅう",
        "開発" to "かいはつ",
        "歴史" to "れきし",
        "世界" to "せかい",
        "人間" to "にんげん",
        "環境" to "かんきょう",
        "問題" to "もんだい",
        "影響" to "えいきょう",
        "変化" to "へんか",
        "構造" to "こうぞう",
        "機能" to "きのう",
        "方法" to "ほうほう",
        "結果" to "けっか",
        "理由" to "りゆう",
        "目的" to "もくてき",
        "意味" to "いみ",
        "経験" to "けいけん",
        "知識" to "ちしき",
        "学習" to "がくしゅう",
        "理解" to "りかい",
        "説明" to "せつめい",
        "表現" to "ひょうげん",
        "可能" to "かのう",
        "必要" to "ひつよう",
        "重要" to "じゅうよう",
        "簡単" to "かんたん",
        "複雑" to "ふくざつ",
        "正確" to "せいかく",
        "自然" to "しぜん",
        "現代" to "げんだい",
        "未来" to "みらい",
        "過去" to "かこ",
        "現在" to "げんざい",
        "時間" to "じかん",
        "場所" to "ばしょ",
        "生活" to "せいかつ",
        "仕事" to "しごと",
        "会社" to "かいしゃ",
        "学校" to "がっこう",
        "大学" to "だいがく",
        "経済" to "けいざい",
        "政治" to "せいじ",
        "文化" to "ぶんか",
        "教育" to "きょういく",
        "医療" to "いりょう",
        "安全" to "あんぜん",
        "自由" to "じゆう",
        "責任" to "せきにん",
        "情報" to "じょうほう",
        "通信" to "つうしん",
        "計算" to "けいさん",
        "設計" to "せっけい",
        "製造" to "せいぞう",
        "利用" to "りよう",
        "活用" to "かつよう",
        "進化" to "しんか",
        "発展" to "はってん",
        "成長" to "せいちょう",
        "改善" to "かいぜん",
        "解決" to "かいけつ",
        "発見" to "はっけん",
        "発明" to "はつめい",
        "実験" to "じっけん",
        "観察" to "かんさつ",
        "分析" to "ぶんせき",
        "比較" to "ひかく",
        "選択" to "せんたく",
        "判断" to "はんだん",
        "決定" to "けってい",
        "行動" to "こうどう",
        "習慣" to "しゅうかん",
        "目標" to "もくひょう",
        "努力" to "どりょく",
        "成功" to "せいこう",
        "失敗" to "しっぱい",
        "課題" to "かだい",
        "特徴" to "とくちょう",
        "効果" to "こうか",
        "価値" to "かち",
        "関係" to "かんけい",
        "状態" to "じょうたい",
        "状況" to "じょうきょう",
        "条件" to "じょうけん",
        "基準" to "きじゅん",
        "原則" to "げんそく",
        "理論" to "りろん",
        "概念" to "がいねん",
        "要素" to "ようそ",
        "部分" to "ぶぶん",
        "全体" to "ぜんたい",
        "中心" to "ちゅうしん",
        "基礎" to "きそ",
        "応用" to "おうよう",
        "実用" to "じつよう",
        "効率" to "こうりつ",
        "品質" to "ひんしつ",
        "速度" to "そくど",
        "規模" to "きぼ",
        "範囲" to "はんい",
        "限界" to "げんかい",
        "可能性" to "かのうせい",
        "必要性" to "ひつようせい",
        "重要性" to "じゅうようせい",
        "多様性" to "たようせい",
        "持続可能" to "じぞくかのう",
        "文章" to "ぶんしょう",
        "練習" to "れんしゅう",
        "毎日" to "まいにち",
        "今日" to "きょう",
        "明日" to "あした",
        "昨日" to "きのう",
        "言葉" to "ことば",
        "読書" to "どくしょ",
        "会話" to "かいわ",
        "発音" to "はつおん",
        "辞書" to "じしょ",
        "単語" to "たんご",
        "文法" to "ぶんぽう",
        "漢字" to "かんじ"
    )

    /**
     * Strips inline furigana brackets (`漢字[かんじ]` -> `漢字`) for clean standard reading.
     */
    fun stripFurigana(text: String): String {
        val noBrackets = rubyBracketRegex.replace(text) { it.groupValues[1] }
        return rubyParenRegex.replace(noBrackets) { it.groupValues[1] }
    }

    /**
     * Parses a paragraph into RubySegments with optional readings for kanji.
     * Supports both explicit `漢字[かんじ]` annotations and fallback readings for common kanji compounds.
     */
    fun parseToRubySegments(
        paragraph: String,
        tokenizer: RuleBasedJapaneseTokenizer = RuleBasedJapaneseTokenizer()
    ): List<RubySegment> {
        if (paragraph.isEmpty()) return emptyList()
        val result = mutableListOf<RubySegment>()
        var cursor = 0

        val allMatches = (rubyBracketRegex.findAll(paragraph) + rubyParenRegex.findAll(paragraph))
            .sortedBy { it.range.first }
            .toList()

        // Filter out overlapping matches
        val nonOverlapping = mutableListOf<MatchResult>()
        for (m in allMatches) {
            if (nonOverlapping.isEmpty() || m.range.first > nonOverlapping.last().range.last) {
                nonOverlapping.add(m)
            }
        }

        for (match in nonOverlapping) {
            if (match.range.first > cursor) {
                val plainChunk = paragraph.substring(cursor, match.range.first)
                result.addAll(tokenizePlainChunkWithHints(plainChunk, tokenizer))
            }
            val kanji = match.groupValues[1]
            val reading = katakanaToHiragana(match.groupValues[2])
            result.add(
                RubySegment(
                    base = kanji,
                    reading = reading,
                    lookupText = kanji,
                    isLookupEligible = true
                )
            )
            cursor = match.range.last + 1
        }

        if (cursor < paragraph.length) {
            result.addAll(tokenizePlainChunkWithHints(paragraph.substring(cursor), tokenizer))
        }

        return result
    }

    private fun tokenizePlainChunkWithHints(
        chunk: String,
        tokenizer: RuleBasedJapaneseTokenizer
    ): List<RubySegment> {
        return tokenizer.tokenize(chunk).map { token ->
            val hint = commonKanjiReadings[token.text]
            RubySegment(
                base = token.text,
                reading = hint,
                lookupText = token.text,
                isLookupEligible = token.isLookupEligible
            )
        }
    }

    /**
     * Converts a paragraph to the requested display mode as plain tokens (for STANDARD, HIRAGANA, KATAKANA, ROMAJI).
     */
    fun convertSegmentsToTokens(
        segments: List<RubySegment>,
        mode: JapaneseDisplayMode
    ): List<TextToken> {
        val tokens = mutableListOf<TextToken>()
        var offset = 0
        segments.forEachIndexed { idx, seg ->
            val rendered = when (mode) {
                JapaneseDisplayMode.STANDARD -> seg.base
                JapaneseDisplayMode.WITH_FURIGANA -> seg.base
                JapaneseDisplayMode.HIRAGANA -> katakanaToHiragana(seg.reading ?: seg.base)
                JapaneseDisplayMode.KATAKANA -> hiraganaToKatakana(seg.reading ?: seg.base)
                JapaneseDisplayMode.ROMAJI -> {
                    val kanaSource = seg.reading ?: seg.base
                    val romaji = kanaToRomaji(kanaSource)
                    val needsSpace = idx > 0 && romaji.firstOrNull()?.isLetterOrDigit() == true &&
                        tokens.lastOrNull()?.text?.lastOrNull()?.isLetterOrDigit() == true
                    if (needsSpace) " $romaji" else romaji
                }
            }
            val start = offset
            offset += rendered.length
            tokens.add(
                TextToken(
                    text = rendered,
                    startIndex = start,
                    endIndex = offset,
                    isLookupEligible = seg.isLookupEligible,
                    lookupOverride = seg.lookupText
                )
            )
        }
        return tokens
    }

    fun katakanaToHiragana(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val code = ch.code
            if (code in 0x30A1..0x30F6) {
                sb.append((code - 0x60).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun hiraganaToKatakana(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val code = ch.code
            if (code in 0x3041..0x3096) {
                sb.append((code + 0x60).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Converts Hiragana and Katakana text to Hepburn Romaji.
     * Leaves Kanji/Latin/punctuation intact if no reading was supplied.
     */
    fun kanaToRomaji(input: String): String {
        val hira = katakanaToHiragana(input)
        val sb = StringBuilder(hira.length * 2)
        var i = 0
        val n = hira.length

        while (i < n) {
            val ch = hira[i]

            // Sokuon (small tsu): doubles the next consonant
            if (ch == 'っ') {
                val nextRomaji = peekRomaji(hira, i + 1)
                if (!nextRomaji.isNullOrEmpty()) {
                    val first = nextRomaji.first()
                    sb.append(if (nextRomaji.startsWith("ch")) 't' else first)
                }
                i++
                continue
            }

            // Long vowel mark (choonpu)
            if (ch == 'ー') {
                val prev = sb.lastOrNull()
                if (prev != null && prev in "aeiou") {
                    sb.append(prev)
                }
                i++
                continue
            }

            // Check 2-char digraphs first (きゃ, しゃ, ちょ, etc.)
            if (i + 1 < n) {
                val pair = hira.substring(i, i + 2)
                val mappedPair = DIGRAPH_MAP[pair]
                if (mappedPair != null) {
                    sb.append(mappedPair)
                    i += 2
                    continue
                }
            }

            // Single kana
            val mapped = SINGLE_KANA_MAP[ch]
            if (mapped != null) {
                sb.append(mapped)
            } else {
                sb.append(
                    when (ch) {
                        '。' -> ". "
                        '、' -> ", "
                        '！' -> "! "
                        '？' -> "? "
                        '「' -> "\""
                        '」' -> "\""
                        '・' -> " "
                        else -> ch.toString()
                    }
                )
            }
            i++
        }
        return sb.toString()
    }

    private fun peekRomaji(hira: String, index: Int): String? {
        if (index >= hira.length) return null
        if (index + 1 < hira.length) {
            DIGRAPH_MAP[hira.substring(index, index + 2)]?.let { return it }
        }
        return SINGLE_KANA_MAP[hira[index]]
    }

    private val DIGRAPH_MAP: Map<String, String> = mapOf(
        "きゃ" to "kya", "きゅ" to "kyu", "きょ" to "kyo",
        "しゃ" to "sha", "しゅ" to "shu", "しょ" to "sho",
        "ちゃ" to "cha", "ちゅ" to "chu", "ちょ" to "cho",
        "にゃ" to "nya", "にゅ" to "nyu", "にょ" to "nyo",
        "ひゃ" to "hya", "ひゅ" to "hyu", "ひょ" to "hyo",
        "みゃ" to "mya", "みゅ" to "myu", "みょ" to "myo",
        "りゃ" to "rya", "りゅ" to "ryu", "りょ" to "ryo",
        "ぎゃ" to "gya", "ぎゅ" to "gyu", "ぎょ" to "gyo",
        "じゃ" to "ja", "じゅ" to "ju", "じょ" to "jo",
        "びゃ" to "bya", "びゅ" to "byu", "びょ" to "byo",
        "ぴゃ" to "pya", "ぴゅ" to "pyu", "ぴょ" to "pyo",
        "ふぁ" to "fa", "ふぃ" to "fi", "ふぇ" to "fe", "ふぉ" to "fo",
        "てぃ" to "ti", "でぃ" to "di", "うぃ" to "wi", "うぇ" to "we", "うぉ" to "wo",
        "ヴぁ" to "va", "ヴぃ" to "vi", "ヴぇ" to "ve", "ヴぉ" to "vo"
    )

    private val SINGLE_KANA_MAP: Map<Char, String> = mapOf(
        'あ' to "a", 'い' to "i", 'う' to "u", 'え' to "e", 'お' to "o",
        'か' to "ka", 'き' to "ki", 'く' to "ku", 'け' to "ke", 'こ' to "ko",
        'さ' to "sa", 'し' to "shi", 'す' to "su", 'せ' to "se", 'そ' to "so",
        'た' to "ta", 'ち' to "chi", 'つ' to "tsu", 'て' to "te", 'と' to "to",
        'な' to "na", 'に' to "ni", 'ぬ' to "nu", 'ね' to "ne", 'の' to "no",
        'は' to "ha", 'ひ' to "hi", 'ふ' to "fu", 'へ' to "he", 'ほ' to "ho",
        'ま' to "ma", 'み' to "mi", 'む' to "mu", 'め' to "me", 'も' to "mo",
        'や' to "ya", 'ゆ' to "yu", 'よ' to "yo",
        'ら' to "ra", 'り' to "ri", 'る' to "ru", 'れ' to "re", 'ろ' to "ro",
        'わ' to "wa", 'を' to "o", 'ん' to "n",
        'が' to "ga", 'ぎ' to "gi", 'ぐ' to "gu", 'げ' to "ge", 'ご' to "go",
        'ざ' to "za", 'じ' to "ji", 'ず' to "zu", 'ぜ' to "ze", 'ぞ' to "zo",
        'だ' to "da", 'ぢ' to "ji", 'づ' to "zu", 'で' to "de", 'ど' to "do",
        'ば' to "ba", 'び' to "bi", 'ぶ' to "bu", 'べ' to "be", 'ぼ' to "bo",
        'ぱ' to "pa", 'ぴ' to "pi", 'ぷ' to "pu", 'ぺ' to "pe", 'ぽ' to "po",
        'ぁ' to "a", 'ぃ' to "i", 'ぅ' to "u", 'ぇ' to "e", 'ぉ' to "o",
        'ゃ' to "ya", 'ゅ' to "yu", 'ょ' to "yo", 'ゎ' to "wa"
    )
}
