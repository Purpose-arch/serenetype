package com.serenetype.keyboard.nlp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveContextTrustTest {

    @Test
    fun trustIncreasesForAccuratePersonalBigramSource() {
        val trust = AdaptiveContextTrust()
        val before = trust.personalWeightMultiplier(prevSeenCount = 20, isBigram = true)
        repeat(40) {
            trust.observe(prevSeenCount = 20, baseProb = 0.01f, unigramProb = 0.02f, bigramProb = 0.85f)
        }
        val after = trust.personalWeightMultiplier(prevSeenCount = 20, isBigram = true)
        assertTrue("Expected bigram trust multiplier to grow ($before -> $after)", after > before)
    }

    @Test
    fun autoKeepAndManualSwapThresholdsWork() {
        val trust = AdaptiveContextTrust()
        assertEquals(1, trust.recordUndo("превед"))
        assertFalse(trust.shouldAutoKeep("превед"))
        assertEquals(2, trust.recordUndo("превед"))
        assertTrue(trust.shouldAutoKeep("превед"))
        trust.clearUndo("превед")
        assertFalse(trust.shouldAutoKeep("превед"))

        assertNull(trust.promotedSwapFor("щас"))
        trust.recordManualSwap("щас", "сейчас")
        assertNull(trust.promotedSwapFor("щас"))
        trust.recordManualSwap("щас", "сейчас")
        assertEquals("сейчас", trust.promotedSwapFor("щас"))
    }

    @Test
    fun extractsSlipEventsCorrectly() {
        val trust = AdaptiveContextTrust()
        assertEquals(listOf(SlipEvent(SlipKind.TRANSPOSITION, 'и', 'в')), trust.extractSlips("привет", "првиет"))
        assertEquals(listOf(SlipEvent(SlipKind.SUBSTITUTION, 'и', 'м')), trust.extractSlips("привет", "прмвет"))
        assertEquals(listOf(SlipEvent(SlipKind.OMISSION, 'е', ' ')), trust.extractSlips("привет", "привт"))
        assertEquals(listOf(SlipEvent(SlipKind.EXTRA, ' ', 'е')), trust.extractSlips("привет", "привеет"))
        assertTrue(trust.extractSlips("привет", "здравствуй").isEmpty())
    }

    @Test
    fun semanticProtectionGuardsNegationsDiminutivesAndEnglishInflections() {
        val trust = AdaptiveContextTrust()
        assertTrue(trust.isProtectedSemanticChange("неправославный", "православный", "ru"))
        assertTrue(trust.isProtectedSemanticChange("некрасивый", "красивый", "ru"))
        assertTrue(trust.isProtectedSemanticChange("интерфейсик", "интерфейс", "ru"))
        assertFalse(trust.isProtectedSemanticChange("првиет", "привет", "ru"))
        assertTrue(trust.isProtectedSemanticChange("watch", "watches", "en"))
        assertTrue(trust.isProtectedSemanticChange("city", "cities", "en"))
        assertFalse(trust.isProtectedSemanticChange("teh", "the", "en"))
    }

    @Test
    fun exportAndImportJsonPreservesAdaptiveState() {
        val src = AdaptiveContextTrust()
        repeat(20) {
            src.observe(prevSeenCount = 20, baseProb = 0.01f, unigramProb = 0.02f, bigramProb = 0.85f)
        }
        src.recordUndo("превед")
        src.recordUndo("превед")
        src.recordManualSwap("щас", "сейчас")
        src.recordManualSwap("щас", "сейчас")
        src.recordSlip("привет", "првиет")

        val json = src.exportJson()
        val restored = AdaptiveContextTrust()
        restored.importJson(json)

        assertTrue(restored.shouldAutoKeep("превед"))
        assertEquals("сейчас", restored.promotedSwapFor("щас"))
        assertEquals(1, restored.slipCount(SlipEvent(SlipKind.TRANSPOSITION, 'и', 'в')))
        assertEquals(
            src.personalWeightMultiplier(20, isBigram = true),
            restored.personalWeightMultiplier(20, isBigram = true),
            1e-4f,
        )
    }
}
