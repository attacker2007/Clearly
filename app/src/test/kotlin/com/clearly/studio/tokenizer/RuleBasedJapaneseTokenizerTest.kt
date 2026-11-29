package com.clearly.studio.tokenizer

import com.clearly.studio.data.tokenizer.PassageTextTokenizer
import com.clearly.studio.data.tokenizer.RuleBasedJapaneseTokenizer
import com.clearly.studio.domain.model.ReadingLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleBasedJapaneseTokenizerTest {

    private val jaTokenizer = RuleBasedJapaneseTokenizer()
    private val passageTokenizer = PassageTextTokenizer(jaTokenizer)

    @Test
    fun japaneseTokenizationSplitsWordsWithoutSpaces() {
        val sentence = "半導体は現代の技術と社会に重要な影響を与えます。"
        val tokens = jaTokenizer.tokenize(sentence)
        val lookupWords = tokens.filter { it.isLookupEligible }.map { it.text }

        assertTrue(lookupWords.contains("半導体"))
        assertTrue(lookupWords.contains("現代"))
        assertTrue(lookupWords.contains("技術"))
        assertTrue(lookupWords.contains("社会"))
        assertTrue(lookupWords.contains("重要"))
        assertTrue(lookupWords.contains("影響"))
        // Reconstructing all token texts reproduces original text losslessly
        assertEquals(sentence, tokens.joinToString("") { it.text })
    }

    @Test
    fun japanesePunctuationIsNotLookupEligible() {
        val tokens = jaTokenizer.tokenize("研究が進む。")
        val period = tokens.last()
        assertEquals("。", period.text)
        assertFalse(period.isLookupEligible)
    }

    @Test
    fun englishTokenizationPreservesWhitespaceAndPunctuation() {
        val text = "Modern semiconductor architecture is resilient."
        val tokens = passageTokenizer.tokenizeParagraph(text, ReadingLanguage.ENGLISH)
        val words = tokens.filter { it.isLookupEligible }.map { it.text }

        assertEquals(listOf("Modern", "semiconductor", "architecture", "is", "resilient"), words)
        assertEquals(text, tokens.joinToString("") { it.text })
    }
}
