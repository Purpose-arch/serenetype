package com.serenetype.keyboard.nlp

import com.serenetype.keyboard.data.AutocorrectMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AutocorrectRegressionTest {

    @Rule
    @JvmField
    val tempFolder = TemporaryFolder()

    @Test
    fun `handles double-letter extra tap, phonetic errors, and transpositions`() {
        val file = tempFolder.newFile("t9_regression.sdict")
        val words = mapOf(
            "привет" to 12000,
            "корова" to 6000,
            "сегодня" to 11000,
            "hello" to 12000,
            "definitely" to 8000,
            "the" to 15000
        )
        assertTrue(BinaryDict.buildFromWordFreqs(words, file))
        val dict = BinaryDict.open(file)!!

        // Double-letter deletion
        assertEquals(
            "привет",
            dict.findTopCandidates("приветт", emptyList(), emptyMap(), 0f, maxResults = 3).firstOrNull()?.first
        )
        assertEquals(
            "hello",
            dict.findTopCandidates("helllo", emptyList(), emptyMap(), 0f, maxResults = 3).firstOrNull()?.first
        )

        // Phonetic substitution (unstressed vowels о/а, е/и)
        assertTrue(
            dict.findTopCandidates("карова", emptyList(), emptyMap(), 0f, maxResults = 3).any { it.first == "корова" }
        )
        assertTrue(
            dict.findTopCandidates("сигодня", emptyList(), emptyMap(), 0f, maxResults = 3).any { it.first == "сегодня" }
        )

        // Transpositions
        assertEquals(
            "привет",
            dict.findTopCandidates("приевт", emptyList(), emptyMap(), 0f, maxResults = 3).firstOrNull()?.first
        )
        assertEquals(
            "the",
            dict.findTopCandidates("hte", emptyList(), emptyMap(), 0f, maxResults = 3).firstOrNull()?.first
        )
    }

    @Test
    fun `autocorrect mode thresholds scale monotonically`() {
        assertTrue(AutocorrectMode.LIGHT.marginDelta > AutocorrectMode.BALANCED.marginDelta)
        assertTrue(AutocorrectMode.BALANCED.marginDelta > AutocorrectMode.AGGRESSIVE.marginDelta)
        assertEquals(AutocorrectMode.BALANCED, AutocorrectMode.fromId("unknown"))
    }
}
