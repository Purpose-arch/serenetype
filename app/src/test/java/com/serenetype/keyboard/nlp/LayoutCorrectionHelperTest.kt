package com.serenetype.keyboard.nlp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutCorrectionHelperTest {

    private val dict = mapOf(
        "ru" to setOf("привет", "как", "дела", "мир", "ещё", "это"),
        "uk" to setOf("привіт", "що", "це"),
        "en" to setOf("hello", "world", "the", "to"),
    )

    private fun isKnown(word: String, lang: String): Boolean =
        dict[lang]?.contains(word) == true

    @Test
    fun detectsEnToRuWithEdgePunctuation() {
        assertEquals("привет", LayoutCorrectionHelper.detectWrongLayout("ghbdtn", "en", "ru", ::isKnown))
        assertEquals("(привет)", LayoutCorrectionHelper.detectWrongLayout("(ghbdtn)", "en", "ru", ::isKnown))
        assertEquals("Привет", LayoutCorrectionHelper.detectWrongLayout("Ghbdtn", "en", "ru", ::isKnown))
        assertEquals("как", LayoutCorrectionHelper.detectWrongLayout("rfr", "en", "ru", ::isKnown))
    }

    @Test
    fun detectsRuToEnAndUk() {
        assertEquals("hello", LayoutCorrectionHelper.detectWrongLayout("руддщ", "ru", "en", ::isKnown))
        assertEquals("що", LayoutCorrectionHelper.detectWrongLayout("oj", "en", "uk", ::isKnown))
    }

    @Test
    fun rejectsDigitsMixedCaseUncommonShortWordsAndKnownEdgePunctuation() {
        assertFalse(LayoutCorrectionHelper.hasPlainCaseShape("iPhone"))
        assertFalse(LayoutCorrectionHelper.hasPlainCaseShape("abc123"))
        assertTrue(LayoutCorrectionHelper.hasPlainCaseShape("Привет"))
        assertTrue(LayoutCorrectionHelper.hasPlainCaseShape("ПРИВЕТ"))
        assertNull(LayoutCorrectionHelper.detectWrongLayout("to`", "en", "ru", ::isKnown))
        assertNull(LayoutCorrectionHelper.detectWrongLayout("ghb", "en", "ru", ::isKnown))
        assertNull(LayoutCorrectionHelper.detectWrongLayout("ghbdtn1", "en", "ru", ::isKnown))
    }

    @Test
    fun swapLayoutTextConvertsFullPhrases() {
        assertEquals("привет мир", LayoutCorrectionHelper.swapLayoutText("ghbdtn vbh", targetLang = "ru"))
        assertEquals("hello", LayoutCorrectionHelper.swapLayoutText("руддщ", targetLang = "en"))
    }
}
