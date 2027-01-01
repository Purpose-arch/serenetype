package com.serenetype.keyboard.nlp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BitParallelDistanceTest {

    private fun refOsa(a: String, b: String): Int {
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) dp[i][0] = i
        for (j in 0..b.length) dp[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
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
        return dp[a.length][b.length]
    }

    @Test
    fun matchesReferenceDpAcrossRandomStrings() {
        val rng = Random(42)
        val alphabet = "абвгдеёжзиklmn"
        repeat(600) { idx ->
            val lenA = 1 + (idx % 20)
            val lenB = 1 + ((idx / 20) % 24)
            val a = buildString { repeat(lenA) { append(alphabet[rng.nextInt(alphabet.length)]) } }
            val b = buildString { repeat(lenB) { append(alphabet[rng.nextInt(alphabet.length)]) } }
            assertEquals("Mismatch for '$a' vs '$b'", refOsa(a, b), BitParallelDistance.osaDistance(a, b))
        }
    }

    @Test
    fun charMaskPreFilterAndPhoneticKeyWork() {
        val m1 = BitParallelDistance.charMask64("привет")
        val m2 = BitParallelDistance.charMask64("првиет")
        val m3 = BitParallelDistance.charMask64("синхрофазотрон")
        assertTrue(BitParallelDistance.mightBeWithinRadius(m1, 6, m2, 6, 2))
        assertFalse(BitParallelDistance.mightBeWithinRadius(m1, 6, m3, 14, 2))
        assertEquals(
            BitParallelDistance.phoneticKeyRu("пожалуста"),
            BitParallelDistance.phoneticKeyRu("пажалуста"),
        )
    }
}
