package com.serenetype.keyboard.nlp

import com.serenetype.keyboard.data.NeuralModelManager

/**
 * 2-word Joint Beam Search (Viterbi) Phrase Decoder.
 *
 * Re-evaluates the top-K spatial/lexical candidates of the previous committed word
 * jointly with the top-K candidates of the current word using:
 * - Spatial + lexical unigram scores
 * - Corpus/user/neural bigram & trigram transitions
 * - GrammarContextScorer & NeuralContextEngine (including bidirectional SNLM v2 context)
 */
object PhraseBeamDecoder {

    data class JointDecodeResult(
        val prevWord: String,
        val currWord: String,
        val scoreDelta: Int,
    )

    fun decodeJoint(
        prevWordCommitted: String,
        prevCandidates: List<Pair<String, Int>>,
        currWordTyped: String,
        currCandidates: List<Pair<String, Int>>,
        earlierWord: String?,
        lang: String,
        bigramScore: (String, String) -> Int,
        trigramScore: (String, String, String) -> Int = { _, _, _ -> 0 },
        minJointGain: Int = 1150,
    ): JointDecodeResult? {
        if (prevWordCommitted.isBlank() || currWordTyped.isBlank()) return null
        if (prevCandidates.isEmpty() || currCandidates.isEmpty()) return null

        val prevLower = prevWordCommitted.lowercase()
        val currLower = currWordTyped.lowercase()
        val earlierLower = earlierWord?.trim()?.lowercase()?.ifEmpty { null }

        val prevPool = buildPool(prevLower, prevCandidates, limit = 4)
        val currPool = buildPool(currLower, currCandidates, limit = 4)
        if (prevPool.size <= 1 && currPool.size <= 1) return null

        val model = NeuralModelManager.loadedModel

        fun pairScore(pWord: String, pBase: Int, cWord: String, cBase: Int): Int {
            val bg = bigramScore(pWord, cWord)
            val tri = if (earlierLower != null) trigramScore(earlierLower, pWord, cWord) else 0
            val gram = GrammarContextScorer.score(cWord, lang, pWord, earlierLower)
            val hist = if (earlierLower != null) listOf(earlierLower, pWord) else listOf(pWord)
            val fwdNeural = (NeuralContextEngine.scoreLongContext(cWord, hist, lang) * 650f).toInt()
            val bidirNeural = if (model != null) {
                (model.scoreContext(prev2 = "", prev1 = earlierLower ?: "", candidate = pWord, nextWord = cWord) * 450f).toInt()
            } else 0
            return pBase + cBase + bg + tri + gram + fwdNeural + bidirNeural
        }

        val baselinePrev = prevPool.firstOrNull { it.first == prevLower } ?: return null
        val baselineCurr = currPool.firstOrNull { it.first == currLower } ?: return null
        val baselineScore = pairScore(baselinePrev.first, baselinePrev.second, baselineCurr.first, baselineCurr.second)

        var bestPrev = baselinePrev.first
        var bestCurr = baselineCurr.first
        var bestScore = baselineScore

        for ((pWord, pBase) in prevPool) {
            for ((cWord, cBase) in currPool) {
                val sc = pairScore(pWord, pBase, cWord, cBase)
                if (sc > bestScore) {
                    bestScore = sc
                    bestPrev = pWord
                    bestCurr = cWord
                }
            }
        }

        if (bestPrev == prevLower && bestCurr == currLower) return null
        val gain = bestScore - baselineScore
        if (gain < minJointGain) return null

        return JointDecodeResult(
            prevWord = preserveCase(prevWordCommitted, bestPrev),
            currWord = preserveCase(currWordTyped, bestCurr),
            scoreDelta = gain,
        )
    }

    private fun buildPool(
        anchorLower: String,
        candidates: List<Pair<String, Int>>,
        limit: Int,
    ): List<Pair<String, Int>> {
        val out = LinkedHashMap<String, Int>(limit + 1)
        for ((w, sc) in candidates) {
            val lw = w.lowercase()
            if (lw !in out || sc > out[lw]!!) {
                out[lw] = sc
            }
            if (out.size >= limit && anchorLower in out) break
        }
        if (anchorLower !in out) {
            val fallbackBase = out.values.firstOrNull() ?: 12000
            out[anchorLower] = fallbackBase
        }
        return out.entries.take(limit).map { it.key to it.value }
    }

    private fun preserveCase(original: String, target: String): String {
        return when {
            original.length > 1 && original.all { !it.isLetter() || it.isUpperCase() } && original.any { it.isLetter() } ->
                target.uppercase()
            original.firstOrNull()?.isUpperCase() == true ->
                target.lowercase().replaceFirstChar { it.uppercase() }
            else -> target.lowercase()
        }
    }
}
