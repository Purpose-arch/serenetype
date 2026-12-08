package com.serenetype.keyboard.nlp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NeuralContextEngineTest {

    @Test
    fun `retroactive correction fixes но to не before negatable verb`() {
        val fixed = NeuralContextEngine.checkRetroactiveCorrection(
            prevWord = "но",
            currentWord = "знаю",
            earlierWord = "я",
            lang = "ru"
        ) { w1, w2 ->
            when {
                w1 == "не" && w2 == "знаю" -> 420
                w1 == "но" && w2 == "знаю" -> 20
                else -> 0
            }
        }
        assertEquals("не", fixed)
    }

    @Test
    fun `retroactive correction preserves capitalization and skips valid contrast`() {
        val fixedCap = NeuralContextEngine.checkRetroactiveCorrection(
            prevWord = "Но",
            currentWord = "хочу",
            earlierWord = null,
            lang = "ru"
        ) { w1, w2 -> if (w1 == "не" && w2 == "хочу") 300 else 10 }
        assertEquals("Не", fixedCap)

        val noFix = NeuralContextEngine.checkRetroactiveCorrection(
            prevWord = "но",
            currentWord = "потом",
            earlierWord = "да",
            lang = "ru"
        ) { _, _ -> 100 }
        assertNull(noFix)
    }

    @Test
    fun `long context scorer boosts Russian negation and adjective agreement`() {
        val boost = NeuralContextEngine.scoreLongContext("знаю", listOf("я", "вообще", "не"), "ru")
        assertTrue(boost > 0.5f)
    }
}
