package com.serenetype.keyboard.gesture

import kotlin.math.max
import kotlin.math.min

/**
 * Pure-Kotlin CTC/Viterbi Gaussian Key-Emission Scorer for Glide Typing.
 * Models each resampled trajectory point as a 2D Gaussian emission over keyboard keys
 * and finds the optimal monotonic character-sequence alignment through the swipe.
 */
object NeuralGlideScorer {

    /**
     * Computes average per-frame monotonic Viterbi Gaussian emission cost (lower = better match).
     * Returns a cost in [0f, 5f].
     */
    fun computeCtcViterbiCost(
        word: String,
        path: List<GlidePoint>,
        keys: Map<Char, KeyGeometry>,
        avgKeyWidthPx: Float,
        pointWeights: FloatArray? = null
    ): Float {
        if (word.isEmpty() || path.size < 2 || avgKeyWidthPx <= 1f) return 0f

        val chars = ArrayList<KeyGeometry>(word.length)
        for (i in word.indices) {
            val ch = word[i]
            if (isIgnoredGlideChar(ch)) continue
            val g = keys[ch] ?: keys[fallbackBaseChar(ch)] ?: return 5f
            chars.add(g)
        }
        val m = chars.size
        val n = path.size
        if (m == 0) return 0f

        val sigmaX = (avgKeyWidthPx * 0.54f).coerceAtLeast(12f)
        val sigmaY = (chars[0].height * 0.58f).coerceAtLeast(14f)

        var prev = FloatArray(m) { Float.POSITIVE_INFINITY }
        var curr = FloatArray(m) { Float.POSITIVE_INFINITY }

        fun emissionCost(p: GlidePoint, g: KeyGeometry): Float {
            val dx = (p.x - g.cx) / sigmaX
            val dy = (p.y - g.cy) / sigmaY
            return min(9.0f, 0.5f * (dx * dx + dy * dy))
        }

        fun frameWeight(i: Int): Float {
            if (i == 0 || i == n - 1) return 1.0f
            val w = pointWeights?.getOrNull(i) ?: 1.0f
            // Downweight fast straight-line transit frames so short words aren't punished for crossing intermediate keys
            return if (w < 0.6f) 0.22f else w
        }

        val w0 = frameWeight(0)
        var totalWeight = w0
        prev[0] = emissionCost(path[0], chars[0]) * w0
        for (i in 1 until n) {
            val p = path[i]
            val wi = frameWeight(i)
            totalWeight += wi
            curr[0] = prev[0] + emissionCost(p, chars[0]) * wi
            for (j in 1 until m) {
                val stay = prev[j]
                val step = prev[j - 1]
                val best = if (stay < step) stay else step
                curr[j] = if (best.isInfinite()) {
                    Float.POSITIVE_INFINITY
                } else {
                    best + emissionCost(p, chars[j]) * wi
                }
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }

        val finalCost = prev[m - 1]
        if (finalCost.isInfinite()) return 5f
        return (finalCost / totalWeight.coerceAtLeast(1f)).coerceIn(0f, 5f)
    }

    private fun isIgnoredGlideChar(ch: Char): Boolean {
        if (ch == '\'' || ch == '’' || ch == '-' || ch == 'ـ') return true
        val code = ch.code
        return (code in 0x064B..0x065F) || code == 0x0670 || (code in 0x0591..0x05C7)
    }

    private fun fallbackBaseChar(ch: Char): Char = when (ch) {
        'ё' -> 'е'
        'ї' -> 'і'
        'є' -> 'е'
        'ґ' -> 'г'
        'á', 'à', 'â', 'ä', 'ã', 'å', 'ą', 'ă', 'æ' -> 'a'
        'é', 'è', 'ê', 'ë', 'ę', 'ě' -> 'e'
        'í', 'ì', 'î', 'ï', 'ı' -> 'i'
        'ó', 'ò', 'ô', 'ö', 'õ', 'ø', 'ő' -> 'o'
        'ú', 'ù', 'û', 'ü', 'ů', 'ű' -> 'u'
        'ý', 'ÿ' -> 'y'
        'ñ', 'ń', 'ň' -> 'n'
        'ç', 'ć', 'č' -> 'c'
        'ş', 'ś', 'š', 'ș', 'ß' -> 's'
        'ğ' -> 'g'
        'ł', 'ľ', 'ĺ' -> 'l'
        'ř', 'ŕ' -> 'r'
        'ź', 'ż', 'ž' -> 'z'
        'ď', 'đ' -> 'd'
        'ť', 'ț', 'ţ' -> 't'
        'أ', 'إ', 'آ', 'ٱ' -> 'ا'
        'ة' -> 'ه'
        'ى' -> 'ي'
        'ك' -> 'ک'
        'ي' -> 'ی'
        else -> ch
    }
}
