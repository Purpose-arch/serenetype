package com.serenetype.keyboard.nlp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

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

    @Test
    fun `disambiguates пищу to пишу in forward and retroactive context`() {
        val forward = NeuralContextEngine.checkForwardRealWordCorrection(
            word = "пищу",
            prevWord1 = "я",
            prevWord2 = null,
            lang = "ru"
        ) { cand -> if (cand == "пишу") 1200 else 0 }
        assertEquals("пишу", forward)

        val noFixFood = NeuralContextEngine.checkForwardRealWordCorrection(
            word = "пищу",
            prevWord1 = "ем",
            prevWord2 = null,
            lang = "ru"
        ) { 0 }
        assertNull(noFixFood)

        val retro = NeuralContextEngine.checkRetroactiveCorrection(
            prevWord = "пищу",
            currentWord = "с",
            earlierWord = "сейчас",
            lang = "ru"
        ) { w1, w2 -> if (w1 == "пишу" && w2 == "с") 400 else 0 }
        assertEquals("пишу", retro)
    }

    @Test
    fun `bundled quantized neural v2 model loads and scores context and bigrams accurately`() {
        val modelFile = File("app/src/offlineModels/assets/models/serene_neural_v2.bin")
        if (!modelFile.exists()) return
        val model = NeuralLanguageModel.loadFromFile(modelFile)!!
        val good = model.scoreContext("", "я", "пишу", "с")
        val bad = model.scoreContext("", "я", "пищу", "с")
        assertTrue(good > bad + 1.5f)
        assertTrue(model.scoreBigram("я", "пишу") > model.scoreBigram("я", "пищу"))
        assertTrue(model.scoreBigram("from", "my") >= model.scoreBigram("form", "my"))
    }

    @Test
    fun `retroactive disambiguation handles будит, сем, cant, and ill`() {
        assertEquals(
            "будет",
            NeuralContextEngine.checkRetroactiveCorrection("будит", "хорошо", "все", "ru") { _, _ -> 0 }
        )
        assertEquals(
            "чем",
            NeuralContextEngine.checkRetroactiveCorrection("сем", "дело", "в", "ru") { _, _ -> 0 }
        )
        assertEquals(
            "can't",
            NeuralContextEngine.checkRetroactiveCorrection("cant", "wait", "i", "en") { _, _ -> 0 }
        )
        assertEquals(
            "I'll",
            NeuralContextEngine.checkRetroactiveCorrection("ill", "be", null, "en") { _, _ -> 0 }
        )
    }

    @Test
    fun `phrase beam decoder jointly disambiguates two-word pairs across languages`() {
        val ruJoint = PhraseBeamDecoder.decodeJoint(
            prevWordCommitted = "Пищу",
            prevCandidates = listOf("пищу" to 14000, "пишу" to 13700),
            currWordTyped = "код",
            currCandidates = listOf("код" to 14500),
            earlierWord = null,
            lang = "ru",
            bigramScore = { w1, w2 -> if (w1 == "пишу" && w2 == "код") 2400 else 0 },
            minJointGain = 1000,
        )
        assertNotNull(ruJoint)
        assertEquals("Пишу", ruJoint!!.prevWord)
        assertEquals("код", ruJoint.currWord)

        val enJoint = PhraseBeamDecoder.decodeJoint(
            prevWordCommitted = "form",
            prevCandidates = listOf("form" to 14000, "from" to 13650),
            currWordTyped = "my",
            currCandidates = listOf("my" to 14500),
            earlierWord = null,
            lang = "en",
            bigramScore = { w1, w2 -> if (w1 == "from" && w2 == "my") 2200 else 0 },
            minJointGain = 1000,
        )
        assertNotNull(enJoint)
        assertEquals("from", enJoint!!.prevWord)
        assertEquals("my", enJoint.currWord)
    }
}
