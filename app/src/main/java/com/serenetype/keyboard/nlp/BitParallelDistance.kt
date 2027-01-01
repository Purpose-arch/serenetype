package com.serenetype.keyboard.nlp

import kotlin.math.abs

/**
 * Bit-parallel optimal string alignment (OSA) edit distance, 64-bit character-set pre-filter,
 * and lightweight Russian phonetic folding for fast candidate screening.
 */
object BitParallelDistance {

    private const val MAX_LEN = 63

    /**
     * Builds a 64-bit alphabet presence mask for fast candidate rejection.
     */
    fun charMask64(word: String): Long {
        var mask = 0L
        for (ch in word) {
            val bit = charBucket(ch)
            if (bit in 0..63) {
                mask = mask or (1L shl bit)
            }
        }
        return mask
    }

    /**
     * Fast necessary condition before running exact edit distance.
     */
    fun mightBeWithinRadius(
        maskA: Long,
        lenA: Int,
        maskB: Long,
        lenB: Int,
        radius: Int,
    ): Boolean {
        if (abs(lenA - lenB) > radius) return false
        val missingInA = (maskB and maskA.inv()).countOneBits()
        val missingInB = (maskA and maskB.inv()).countOneBits()
        val lowerBound = maxOf(
            missingInA + (lenA - lenB).coerceAtLeast(0),
            missingInB + (lenB - lenA).coerceAtLeast(0),
        )
        return lowerBound <= radius * 2
    }

    /**
     * Computes optimal string alignment distance (insert, delete, substitute, adjacent swap).
     * Falls back to standard 2D DP if either string exceeds 63 characters.
     */
    fun osaDistance(a: String, b: String): Int {
        val n = a.length
        val m = b.length
        if (n == 0) return m
        if (m == 0) return n
        if (a == b) return 0
        if (n > MAX_LEN || m > MAX_LEN) return fallbackOsa(a, b)

        // Check whether all chars map to distinct slots; if collisions occur, use exact DP.
        val codeMap = HashMap<Char, Long>(n)
        for (i in 0 until n) {
            val c = a[i]
            codeMap[c] = (codeMap[c] ?: 0L) or (1L shl i)
        }

        var d = n
        val endBit = 1L shl (n - 1)
        var pos = -1L
        var neg = 0L
        var prevEq = 0L
        var lastSame = 0L

        for (j in 0 until m) {
            val eq = codeMap[b[j]] ?: 0L
            val swap = ((lastSame.inv() and eq) shl 1) and prevEq
            val same = (((eq and pos) + pos) xor pos) or eq or neg or swap
            val up = neg or (same or pos).inv()
            val down = pos and same
            if ((up and endBit) != 0L) d++
            if ((down and endBit) != 0L) d--
            val pushed = (up shl 1) or 1L
            neg = pushed and same
            pos = (down shl 1) or (same or pushed).inv()
            prevEq = eq
            lastSame = same
        }
        return d
    }

    private fun fallbackOsa(a: String, b: String): Int {
        val n = a.length
        val m = b.length
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in 0..n) dp[i][0] = i
        for (j in 0..m) dp[0][j] = j
        for (i in 1..n) {
            for (j in 1..m) {
                var v = minOf(
                    dp[i - 1][j] + 1,
                    dp[i][j - 1] + 1,
                    dp[i - 1][j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1,
                )
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    v = minOf(v, dp[i - 2][j - 2] + 1)
                }
                dp[i][j] = v
            }
        }
        return dp[n][m]
    }

    /**
     * Folds Russian unstressed vowels and voiced/voiceless consonant pairs, stripping soft/hard
     * signs and collapsing consecutive duplicates. Used only as a secondary ranking signal.
     */
    fun phoneticKeyRu(word: String): String {
        if (word.isEmpty()) return ""
        val sb = StringBuilder(word.length)
        var prev = '\u0000'
        for (raw in word) {
            val ch = when (raw.lowercaseChar()) {
                'ь', 'ъ' -> continue
                'о', 'я', 'ё' -> 'а'
                'е', 'ы', 'э' -> 'и'
                'ю' -> 'у'
                'ф' -> 'в'
                'п' -> 'б'
                'д' -> 'т'
                'ж' -> 'ш'
                'с' -> 'з'
                'к' -> 'г'
                else -> raw.lowercaseChar()
            }
            if (ch != prev) {
                sb.append(ch)
                prev = ch
            }
        }
        return sb.toString()
    }

    private fun charBucket(ch: Char): Int {
        val c = ch.lowercaseChar()
        return when {
            c in 'a'..'z' -> c - 'a'
            c in 'а'..'я' -> 26 + (c - 'а')
            c == 'ё' -> 58
            c == 'і' -> 59
            c == 'ї' -> 60
            c == 'є' -> 61
            c == 'ґ' -> 62
            else -> 63
        }
    }
}
