package com.clearly.studio.data.tokenizer

import com.clearly.studio.domain.model.ReadingLanguage
import com.clearly.studio.domain.model.TextToken
import com.clearly.studio.domain.provider.JapaneseTokenizer

class RuleBasedJapaneseTokenizer : JapaneseTokenizer {

    private val commonTerms: Set<String> = setOf(
        // Technical & academic compounds
        "半導体", "量子計算", "量子コンピュータ", "人工知能", "機械学習", "情報技術",
        "コンピュータ", "テクノロジー", "システム", "アルゴリズム", "ネットワーク",
        "データベース", "ソフトウェア", "ハードウェア", "プロセッサ", "エネルギー",
        "インターネット", "アプリケーション", "スマートフォン", "プログラム",
        // Common multi-char words & compounds
        "日本", "日本語", "社会", "技術", "科学", "研究", "開発", "歴史", "世界",
        "人間", "環境", "問題", "影響", "変化", "構造", "機能", "方法", "結果",
        "理由", "目的", "意味", "経験", "知識", "学習", "理解", "説明", "表現",
        "可能", "必要", "重要", "簡単", "複雑", "正確", "自然", "現代", "未来",
        "過去", "現在", "時間", "場所", "生活", "仕事", "会社", "学校", "大学",
        "経済", "政治", "文化", "教育", "医療", "安全", "自由", "責任", "情報",
        "通信", "計算", "設計", "製造", "利用", "活用", "進化", "発展", "成長",
        "増加", "減少", "改善", "解決", "発見", "発明", "実験", "観察", "分析",
        "比較", "選択", "判断", "決定", "行動", "習慣", "目標", "努力", "成功",
        "失敗", "課題", "特徴", "効果", "価値", "関係", "状態", "状況", "条件",
        "基準", "原則", "理論", "概念", "要素", "部分", "全体", "中心", "基礎",
        "応用", "実用", "効率", "品質", "速度", "規模", "範囲", "限界", "可能性",
        "必要性", "重要性", "多様性", "持続可能", "一般的", "具体的", "基本的",
        "専門的", "科学的", "技術的", "社会的", "歴史的", "個人的", "日常的",
        // Common verbs & adjectives (dictionary / common forms)
        "考える", "学ぶ", "読む", "書く", "話す", "聞く", "見る", "知る", "使う",
        "作る", "行う", "持つ", "なる", "ある", "いる", "できる", "続ける", "始める",
        "終わる", "変わる", "変える", "増える", "減る", "進む", "進める", "高める",
        "深める", "広げる", "求める", "支える", "含む", "示す", "表す", "伝える",
        "大きい", "小さい", "新しい", "古い", "高い", "低い", "長い", "短い",
        "多い", "少ない", "強い", "弱い", "難しい", "易しい", "正しい", "美しい",
        // Common hiragana conjunctions / adverbs
        "しかし", "そのため", "つまり", "たとえば", "また", "さらに", "なぜなら",
        "けれど", "けれども", "ながら", "について", "によって", "において",
        "として", "ために", "ように", "こと", "もの", "ところ", "とき", "これ",
        "それ", "あれ", "どれ", "この", "その", "あの", "どの", "ここ", "そこ"
    )

    private val particles: Set<Char> = setOf(
        'は', 'が', 'を', 'に', 'で', 'と', 'の', 'も', 'へ', 'や', 'か', 'ね', 'よ', 'わ'
    )

    private val multiCharParticles: Set<String> = setOf(
        "から", "まで", "より", "だけ", "ほど", "など", "ので", "のに", "って", "です", "ます", "した", "して", "ている", "ていた", "ない", "だった", "である"
    )

    override fun tokenize(text: String): List<TextToken> {
        if (text.isEmpty()) return emptyList()
        val tokens = mutableListOf<TextToken>()
        var i = 0
        val n = text.length

        while (i < n) {
            val ch = text[i]

            // 1. Whitespace or punctuation
            if (ch.isWhitespace() || isPunctuation(ch)) {
                val start = i
                i++
                tokens.add(TextToken(text.substring(start, i), start, i, isLookupEligible = false))
                continue
            }

            // 2. Longest-match against known dictionary terms (up to 8 chars)
            val matchedTerm = findLongestMatch(text, i, commonTerms, maxLen = 8)
            if (matchedTerm != null) {
                tokens.add(TextToken(matchedTerm, i, i + matchedTerm.length, isLookupEligible = true))
                i += matchedTerm.length
                continue
            }

            // 3. Multi-char grammatical endings / particles
            val matchedGrammar = findLongestMatch(text, i, multiCharParticles, maxLen = 4)
            if (matchedGrammar != null) {
                tokens.add(TextToken(matchedGrammar, i, i + matchedGrammar.length, isLookupEligible = true))
                i += matchedGrammar.length
                continue
            }

            // 4. Script-based segmentation
            val start = i
            when {
                isKanji(ch) -> {
                    while (i < n && isKanji(text[i])) i++
                    // Attach short trailing hiragana okurigana (1-2 chars) if not starting a particle
                    val okuriganaStart = i
                    var okuriganaLen = 0
                    while (
                        i < n &&
                        isHiragana(text[i]) &&
                        okuriganaLen < 2 &&
                        text[i] !in particles &&
                        findLongestMatch(text, i, multiCharParticles, maxLen = 3) == null
                    ) {
                        i++
                        okuriganaLen++
                    }
                    // If the kanji stem itself is 2+ chars and followed by a single hiragana, keep kanji compound clean
                    if (okuriganaStart - start >= 2 && okuriganaLen == 1 && text[okuriganaStart] in setOf('す', 'し', 'さ', 'な', 'だ')) {
                        i = okuriganaStart
                    }
                    tokens.add(TextToken(text.substring(start, i), start, i, isLookupEligible = true))
                }
                isKatakana(ch) -> {
                    while (i < n && (isKatakana(text[i]) || text[i] == 'ー')) i++
                    tokens.add(TextToken(text.substring(start, i), start, i, isLookupEligible = true))
                }
                isHiragana(ch) -> {
                    if (ch in particles) {
                        i++
                        tokens.add(TextToken(text.substring(start, i), start, i, isLookupEligible = true))
                    } else {
                        while (
                            i < n &&
                            isHiragana(text[i]) &&
                            (i == start || text[i] !in particles) &&
                            (i == start || findLongestMatch(text, i, multiCharParticles, maxLen = 3) == null) &&
                            (i - start) < 5
                        ) {
                            i++
                        }
                        tokens.add(TextToken(text.substring(start, i), start, i, isLookupEligible = true))
                    }
                }
                ch.isLetterOrDigit() -> {
                    while (i < n && (text[i].isLetterOrDigit() || text[i] == '\'' || text[i] == '-')) i++
                    tokens.add(TextToken(text.substring(start, i), start, i, isLookupEligible = true))
                }
                else -> {
                    i++
                    tokens.add(TextToken(text.substring(start, i), start, i, isLookupEligible = false))
                }
            }
        }
        return tokens
    }

    private fun findLongestMatch(text: String, start: Int, lexicon: Set<String>, maxLen: Int): String? {
        val limit = minOf(maxLen, text.length - start)
        for (len in limit downTo 2) {
            val candidate = text.substring(start, start + len)
            if (candidate in lexicon) return candidate
        }
        return null
    }

    private fun isKanji(ch: Char): Boolean {
        val code = ch.code
        return (code in 0x4E00..0x9FFF) || (code in 0x3400..0x4DBF) || ch == '々'
    }

    private fun isHiragana(ch: Char): Boolean = ch.code in 0x3040..0x309F

    private fun isKatakana(ch: Char): Boolean = ch.code in 0x30A0..0x30FF

    private fun isPunctuation(ch: Char): Boolean =
        ch in "。、！？「」『』（）()[]{}.,;:!?\"'・—–-…・　"
}

class PassageTextTokenizer(
    private val japaneseTokenizer: JapaneseTokenizer
) {
    fun tokenizeParagraph(paragraph: String, language: ReadingLanguage): List<TextToken> {
        val customTokenizer = com.clearly.studio.domain.language.LanguageRegistry
            .getReadingPack(language)
            .tokenizer
        if (customTokenizer != null) {
            return customTokenizer(paragraph)
        }
        return when (language) {
            ReadingLanguage.JAPANESE -> japaneseTokenizer.tokenize(JapaneseScriptHelper.stripFurigana(paragraph))
            else -> tokenizeSpaceDelimited(paragraph)
        }
    }

    private fun tokenizeSpaceDelimited(text: String): List<TextToken> {
        if (text.isEmpty()) return emptyList()
        val tokens = mutableListOf<TextToken>()
        var i = 0
        val n = text.length
        while (i < n) {
            val start = i
            if (text[i].isLetter()) {
                while (i < n && (text[i].isLetter() || text[i] == '\'' || text[i] == '-' ||
                        (text[i] == '.' && i + 1 < n && text[i + 1].isLetter()))) {
                    i++
                }
                val raw = text.substring(start, i).trim('-', '\'')
                if (raw.isNotEmpty()) {
                    tokens.add(TextToken(text.substring(start, i), start, i, isLookupEligible = true))
                } else {
                    tokens.add(TextToken(text.substring(start, i), start, i, isLookupEligible = false))
                }
            } else {
                while (i < n && !text[i].isLetter()) {
                    i++
                }
                tokens.add(TextToken(text.substring(start, i), start, i, isLookupEligible = false))
            }
        }
        return tokens
    }
}
