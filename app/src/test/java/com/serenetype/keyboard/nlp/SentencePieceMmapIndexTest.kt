package com.serenetype.keyboard.nlp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SentencePieceMmapIndexTest {

    @Test
    fun `loadFromFile builds sidecar idx cache and reloads identical vocab`() {
        val dir = kotlin.io.path.createTempDirectory(prefix = "sp_idx_test").toFile()
        try {
            val vocabFile = File(dir, "test_sp.vocab")
            val sb = StringBuilder()
            sb.append("<unk>\t0.0\n<s>\t0.0\n</s>\t0.0\n")
            sb.append("▁привет\t-1.2\n▁мир\t-1.5\n▁hello\t-1.1\n▁world\t-1.4\n")
            for (i in 0 until 120) {
                sb.append("▁word").append(i).append('\t').append(-2.0 - i * 0.01).append('\n')
            }
            vocabFile.writeText(sb.toString(), Charsets.UTF_8)

            val first = SentencePieceUnigramTokenizer.loadFromFile(vocabFile)
            assertNotNull(first)
            val idxFile = File(dir, "test_sp.vocab.idx")
            assertTrue("Expected binary sidecar index to be created", idxFile.exists())

            val second = SentencePieceUnigramTokenizer.loadFromFile(vocabFile)
            assertNotNull(second)
            assertEquals(first!!.vocabSize, second!!.vocabSize)
            for (id in 0 until first.vocabSize) {
                assertEquals(first.pieceForId(id), second.pieceForId(id))
                assertEquals(first.isWholeWordToken(id), second.isWholeWordToken(id))
                assertEquals(first.wordText(id), second.wordText(id))
            }
        } finally {
            dir.deleteRecursively()
        }
    }
}
