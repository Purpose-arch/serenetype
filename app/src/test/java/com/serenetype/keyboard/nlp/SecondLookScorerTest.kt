package com.serenetype.keyboard.nlp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SecondLookScorerTest {

    private val vocab = mapOf(
        "е" to 200,
        "не" to 9000,
        "те" to 1200,
        "знаю" to 5000,
        "watch" to 4000,
        "watches" to 1800,
        "привет" to 8000,
        "привт" to 0,
    )

    @Test
    fun fixesAmbiguousShortRussianWordUsingRightContext() {
        val trust = AdaptiveContextTrust()
        val result = SecondLookScorer.evaluate(
            prevTypedRaw = "е",
            prevShownRaw = "е",
            nextWordRaw = "знаю",
            lang = "ru",
            isKnownWord = { (vocab[it] ?: 0) > 0 },
            wordFrequency = { vocab[it] ?: 0 },
            candidatesFor = { listOf("не" to 400, "те" to 500) },
            leftScore = { if (it == "не") 800 else 600 },
            rightScore = { cand, next ->
                when {
                    cand == "не" && next == "знаю" -> 2600
                    cand == "те" && next == "знаю" -> 400
                    else -> 500
                }
            },
            trust = trust,
        )
        assertNotNull(result)
        assertEquals("не", result?.replacement)
    }

    @Test
    fun skipsHighFrequencyKnownWordsAndEnglishInflectionPairs() {
        val trust = AdaptiveContextTrust()
        val highFreq = SecondLookScorer.evaluate(
            prevTypedRaw = "привет",
            prevShownRaw = "привет",
            nextWordRaw = "знаю",
            lang = "ru",
            isKnownWord = { (vocab[it] ?: 0) > 0 },
            wordFrequency = { vocab[it] ?: 0 },
            candidatesFor = { listOf("привт" to 200) },
            leftScore = { 1000 },
            rightScore = { _, _ -> 3000 },
            trust = trust,
        )
        assertNull(highFreq)

        val enLemma = SecondLookScorer.evaluate(
            prevTypedRaw = "watchh",
            prevShownRaw = "watch",
            nextWordRaw = "movies",
            lang = "en",
            isKnownWord = { it in vocab },
            wordFrequency = { vocab[it] ?: 0 },
            candidatesFor = { listOf("watches" to 300) },
            leftScore = { 1000 },
            rightScore = { cand, _ -> if (cand == "watches") 3000 else 100 },
            trust = trust,
        )
        assertNull(enLemma)
    }

    @Test
    fun skipsShortParticlesAndAllCapsAbbreviations() {
        val trust = AdaptiveContextTrust()
        assertNull(
            SecondLookScorer.evaluate(
                prevTypedRaw = "ж",
                prevShownRaw = "ж",
                nextWordRaw = "знаю",
                lang = "ru",
                isKnownWord = { true },
                wordFrequency = { 100 },
                candidatesFor = { listOf("не" to 200) },
                leftScore = { 100 },
                rightScore = { cand, _ -> if (cand == "не") 4000 else 100 },
                trust = trust,
            )
        )
        assertNull(
            SecondLookScorer.evaluate(
                prevTypedRaw = "ВСЕ",
                prevShownRaw = "ВСЕ",
                nextWordRaw = "знаю",
                lang = "ru",
                isKnownWord = { true },
                wordFrequency = { 100 },
                candidatesFor = { listOf("не" to 200) },
                leftScore = { 100 },
                rightScore = { cand, _ -> if (cand == "не") 4000 else 100 },
                trust = trust,
            )
        )
    }
}
