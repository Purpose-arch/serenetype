package com.serenetype.keyboard.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.RandomAccessFile

class VoiceModelAndVadTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun validateGgmlMagic_acceptsValidGgmlAndGgufHeadersAboveMinSize() {
        val validMagics = listOf("ggml", "ggjt", "ggmf", "ggla", "GGUF")
        validMagics.forEachIndexed { idx, magic ->
            val file = tempFolder.newFile("valid_$idx.bin")
            RandomAccessFile(file, "rw").use { raf ->
                raf.setLength(2L * 1024L * 1024L)
                raf.seek(0)
                raf.write(magic.toByteArray(Charsets.US_ASCII))
            }
            val valid = file.inputStream().use {
                VoiceModelManager.validateGgmlStream(it, file.length())
            }
            assertTrue("Expected $magic to be valid", valid)
        }
    }

    @Test
    fun validateGgmlMagic_rejectsTooSmallOrInvalidHeader() {
        val smallFile = tempFolder.newFile("small.bin")
        smallFile.writeBytes("ggml".toByteArray(Charsets.US_ASCII) + ByteArray(64))
        val smallValid = smallFile.inputStream().use {
            VoiceModelManager.validateGgmlStream(it, smallFile.length())
        }
        assertFalse(smallValid)

        val badMagic = tempFolder.newFile("bad.bin")
        RandomAccessFile(badMagic, "rw").use { raf ->
            raf.setLength(2L * 1024L * 1024L)
            raf.seek(0)
            raf.write("PK\u0003\u0004".toByteArray(Charsets.ISO_8859_1))
        }
        val badValid = badMagic.inputStream().use {
            VoiceModelManager.validateGgmlStream(it, badMagic.length())
        }
        assertFalse(badValid)
    }

    @Test
    fun fallbackVadProbability_distinguishesSilenceFromSpeech() {
        val silence = FloatArray(512) { 0f }
        assertTrue(WhisperNativeBridge.fallbackVadProbability(silence) < 0.05f)

        val speech = FloatArray(512) { idx -> if ((idx / 16) % 2 == 0) 0.15f else -0.15f }
        assertTrue(WhisperNativeBridge.fallbackVadProbability(speech) > 0.4f)
    }

    @Test
    fun sanitizeTranscript_stripsWhisperArtifacts() {
        val raw = "[BLANK_AUDIO]  hello   world  (music)  "
        assertEquals("hello world", VoiceAudioRecorder.sanitizeTranscript(raw))
    }
}
