package com.serenetype.keyboard.nlp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpaceRepairHelperTest {

    private val freqs = mapOf(
        "привет" to 5000,
        "прост" to 300,
        "она" to 1200,
        "просто" to 4500,
        "на" to 8000,
        "улице" to 1800,
        "пар" to 900,
        "кинг" to 700,
        "паркинг" to 1200,
    )

    @Test
    fun joinsAccidentalSplitInsideWord() {
        val fix = SpaceRepairHelper.suggestRepair(
            prev2 = null,
            prev1 = "Пр",
            current = "ивет",
            lang = "ru",
            isKnownWord = { it in freqs },
            wordFrequency = { freqs[it] ?: 0 },
        )
        assertEquals(SpaceRepairSuggestion(2, "Привет", "accidental_split_join"), fix)
    }

    @Test
    fun doesNotJoinTwoValidWordsOrTitleCasedSecondToken() {
        assertNull(
            SpaceRepairHelper.suggestRepair(
                prev2 = null,
                prev1 = "пар",
                current = "кинг",
                lang = "ru",
                isKnownWord = { it in freqs },
                wordFrequency = { freqs[it] ?: 0 },
            )
        )
        assertNull(
            SpaceRepairHelper.suggestRepair(
                prev2 = null,
                prev1 = "пр",
                current = "Ивет",
                lang = "ru",
                isKnownWord = { it in freqs },
                wordFrequency = { freqs[it] ?: 0 },
            )
        )
    }

    @Test
    fun repairsSingleCharacterBoundaryShiftOntoShortPreposition() {
        val fix = SpaceRepairHelper.suggestRepair(
            prev2 = "прост",
            prev1 = "она",
            current = "улице",
            lang = "ru",
            isKnownWord = { it in freqs },
            wordFrequency = { freqs[it] ?: 0 },
        )
        assertEquals(SpaceRepairSuggestion(3, "просто на улице", "boundary_shift"), fix)
    }
}
