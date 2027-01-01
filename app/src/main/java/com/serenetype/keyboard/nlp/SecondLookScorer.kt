package com.serenetype.keyboard.nlp

import java.util.Locale

data class SecondLookResult(
    val replacement: String,
    val gain: Int,
)

/**
 * Retroactively re-evaluates the previous word once the following word is known.
 * Useful for short ambiguous words where left context alone cannot distinguish candidates
 * (e.g., "я е знаю" -> "я не знаю").
 */
object SecondLookScorer {

    private val SKIP_SHORT_RU = setOf("ж", "б")

    fun evaluate(
        prevTypedRaw: String,
        prevShownRaw: String,
        nextWordRaw: String,
        lang: String,
        isKnownWord: (String) -> Boolean,
        wordFrequency: (String) -> Int,
        candidatesFor: (String) -> List<Pair<String, Int>>,
        leftScore: (String) -> Int,
        rightScore: (candidate: String, nextWord: String) -> Int,
        trust: AdaptiveContextTrust,
        minGain: Int = 1200,
        minRightGain: Int = 500,
    ): SecondLookResult? {
        if (prevTypedRaw.isEmpty() || prevShownRaw.isEmpty() || nextWordRaw.isEmpty()) return null
        if (prevTypedRaw.length > 20 || prevTypedRaw.any { it.isDigit() }) return null
        if (prevTypedRaw.length > 1 && prevTypedRaw.all { it.isUpperCase() }) return null
        if (!LayoutCorrectionHelper.hasPlainCaseShape(prevTypedRaw)) return null

        val typed = prevTypedRaw.lowercase(Locale.ROOT)
        val shown = prevShownRaw.lowercase(Locale.ROOT)
        val next = nextWordRaw.lowercase(Locale.ROOT)
        if (lang == "ru" && typed in SKIP_SHORT_RU) return null
        if (lang == "en" && (typed.length < 3 || typed == shown)) return null

        val typedKnown = isKnownWord(typed)
        val typedFreq = wordFrequency(typed)
        // High-frequency longer known words rarely turn out to be slips.
        val freqGuard = when (typed.length) {
            in 0..2 -> Int.MAX_VALUE
            3 -> 4500
            4, 5 -> 3500
            else -> 1800
        }
        if (typedKnown && typed == shown && typedFreq >= freqGuard) return null

        val baseLeft = leftScore(shown)
        val baseRight = rightScore(shown, next)
        val baseTotal = baseLeft + baseRight

        var bestCand: String? = null
        var bestGain = 0

        for ((rawCand, editPenalty) in candidatesFor(typed)) {
            val cand = rawCand.lowercase(Locale.ROOT)
            if (cand == shown || cand.isEmpty() || !isKnownWord(cand)) continue
            if (trust.isProtectedSemanticChange(typed, cand, lang)) continue
            if (lang == "en" && (cand == typed || trust.isSameEnglishLemmaPair(cand, shown))) continue

            val candLeft = leftScore(cand)
            val candRight = rightScore(cand, next)
            val rightDelta = candRight - baseRight
            // Require genuine independent evidence from the following word.
            if (rightDelta < minRightGain) continue

            val totalGain = (candLeft + candRight - editPenalty) - baseTotal
            if (totalGain >= minGain && totalGain > bestGain) {
                bestGain = totalGain
                bestCand = cand
            }
        }

        val winner = bestCand ?: return null
        val cased = when {
            prevShownRaw[0].isUpperCase() -> winner.replaceFirstChar { it.uppercase(Locale.ROOT) }
            else -> winner
        }
        return SecondLookResult(replacement = cased, gain = bestGain)
    }
}
