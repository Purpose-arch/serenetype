package com.serenetype.keyboard.nlp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Curated regression benchmark covering typos, layout slips, accidental spaces,
 * phonetic folding, and negative-control traps where autocorrect must hold back.
 */
class CorrectionBenchmarkTest {

    private val ruDict = mapOf(
        "привет" to 8000,
        "как" to 9000,
        "дела" to 6000,
        "пожалуйста" to 7000,
        "просто" to 4500,
        "прост" to 300,
        "она" to 1200,
        "на" to 9500,
        "улице" to 2000,
        "мир" to 5500,
        "ещё" to 6000,
        "неправославный" to 50,
        "православный" to 2200,
        "интерфейсик" to 20,
        "интерфейс" to 3200,
    )

    private val ukDict = mapOf("привіт" to 5000, "що" to 9000, "все" to 8000)
    private val enDict = mapOf("hello" to 8000, "world" to 7500, "to" to 9500, "the" to 9900)

    private fun isKnown(word: String, lang: String): Boolean = when (lang) {
        "ru" -> ruDict.containsKey(word)
        "uk" -> ukDict.containsKey(word)
        "en" -> enDict.containsKey(word)
        else -> false
    }

    @Test
    fun layoutBenchmarkCoversPositiveAndTrapCases() {
        assertEquals("привет", LayoutCorrectionHelper.detectWrongLayout("ghbdtn", "en", "ru", ::isKnown))
        assertEquals("hello", LayoutCorrectionHelper.detectWrongLayout("руддщ", "ru", "en", ::isKnown))
        assertEquals("що", LayoutCorrectionHelper.detectWrongLayout("oj", "en", "uk", ::isKnown))
        assertEquals("(мир)", LayoutCorrectionHelper.detectWrongLayout("(vbh)", "en", "ru", ::isKnown))
        // Trap cases that must stay untouched.
        assertNull(LayoutCorrectionHelper.detectWrongLayout("to`", "en", "ru", ::isKnown))
        assertNull(LayoutCorrectionHelper.detectWrongLayout("iPhone", "en", "ru", ::isKnown))
        assertNull(LayoutCorrectionHelper.detectWrongLayout("ghb", "en", "ru", ::isKnown))
        assertNull(LayoutCorrectionHelper.detectWrongLayout("ghbdtn2", "en", "ru", ::isKnown))
    }

    @Test
    fun spaceRepairBenchmark() {
        assertEquals(
            SpaceRepairSuggestion(2, "привет", "accidental_split_join"),
            SpaceRepairHelper.suggestRepair(null, "пр", "ивет", "ru", { it in ruDict }, { ruDict[it] ?: 0 }),
        )
        assertEquals(
            SpaceRepairSuggestion(3, "просто на улице", "boundary_shift"),
            SpaceRepairHelper.suggestRepair("прост", "она", "улице", "ru", { it in ruDict }, { ruDict[it] ?: 0 }),
        )
    }

    @Test
    fun semanticProtectionAndPhoneticFoldBenchmark() {
        val trust = AdaptiveContextTrust()
        assertTrue(trust.isProtectedSemanticChange("неправославный", "православный", "ru"))
        assertTrue(trust.isProtectedSemanticChange("интерфейсик", "интерфейс", "ru"))
        assertFalse(trust.isProtectedSemanticChange("првиет", "привет", "ru"))
        assertEquals(
            BitParallelDistance.phoneticKeyRu("пожалуста"),
            BitParallelDistance.phoneticKeyRu("пажалуста"),
        )
    }
}
