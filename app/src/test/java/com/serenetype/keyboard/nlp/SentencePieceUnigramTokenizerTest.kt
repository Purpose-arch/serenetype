package com.serenetype.keyboard.nlp

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SentencePieceUnigramTokenizerTest {

    private fun resolveVocabFile(): File {
        val candidates = listOf(
            File("app/src/offlineModels/assets/models/serene_sp.vocab"),
            File("src/offlineModels/assets/models/serene_sp.vocab"),
            File("app/src/offline/assets/models/serene_sp.vocab"),
            File("src/offline/assets/models/serene_sp.vocab"),
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("serene_sp.vocab not found in test working dir: ${File(".").absolutePath}")
    }

    @Test
    fun loadsVocabAndEncodesRussianAndEnglish() {
        val tokenizer = SentencePieceUnigramTokenizer.loadFromFile(resolveVocabFile())
        assertNotNull(tokenizer)
        tokenizer!!
        assertEquals(32000, tokenizer.vocabSize)

        val ruTokens = tokenizer.encode("привет как дела")
        assertTrue(ruTokens.isNotEmpty())
        assertTrue(ruTokens.all { it >= 4 })

        val enTokens = tokenizer.encode("hello how are you")
        assertTrue(enTokens.isNotEmpty())
        assertTrue(enTokens.all { it >= 4 })
    }

    @Test
    fun encodeHistoryLeftPadsWithBos() {
        val tokenizer = SentencePieceUnigramTokenizer.loadFromFile(resolveVocabFile())!!
        val seq = tokenizer.encodeHistory(listOf("я", "пишу"), maxSeqLen = 32)
        assertEquals(32, seq.size)

        val bosIndex = seq.indexOf(SentencePieceUnigramTokenizer.BOS_ID.toLong())
        assertTrue("BOS token should be present", bosIndex >= 0)
        for (i in 0 until bosIndex) {
            assertEquals("Expected left-padding with PAD_ID=0", 0L, seq[i])
        }
        assertTrue("Expected context tokens after BOS", bosIndex < 31)
    }

    @Test
    fun encodeHistoryTokensAndEncodeTokenIdsToInputMatchEncodeHistory() {
        val tokenizer = SentencePieceUnigramTokenizer.loadFromFile(resolveVocabFile())!!
        val history = listOf("она", "сказала", "что", "скоро", "придет")
        val direct = tokenizer.encodeHistory(history, maxSeqLen = 32)
        val rawTokens = tokenizer.encodeHistoryTokens(history, maxCtxTokens = 31)
        val fromTokens = tokenizer.encodeTokenIdsToInput(rawTokens, maxSeqLen = 32)
        assertArrayEquals(direct, fromTokens)
    }

    @Test
    fun encodeHistoryEmptyProducesBosAtEnd() {
        val tokenizer = SentencePieceUnigramTokenizer.loadFromFile(resolveVocabFile())!!
        val seq = tokenizer.encodeHistory(emptyList(), maxSeqLen = 32)
        assertEquals(32, seq.size)
        for (i in 0 until 31) {
            assertEquals(0L, seq[i])
        }
        assertEquals(SentencePieceUnigramTokenizer.BOS_ID.toLong(), seq[31])
    }
}
