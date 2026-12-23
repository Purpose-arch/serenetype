package com.serenetype.keyboard.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceAudioRecorderTest {

    @Test
    fun `sanitizeTranscript filters whisper hallucination patterns and inline artifacts`() {
        assertEquals("", VoiceAudioRecorder.sanitizeTranscript("[music]"))
        assertEquals("", VoiceAudioRecorder.sanitizeTranscript("(applause)"))
        assertEquals("", VoiceAudioRecorder.sanitizeTranscript("Thank you for watching!"))
        assertEquals("", VoiceAudioRecorder.sanitizeTranscript("Продолжение следует..."))
        assertEquals("", VoiceAudioRecorder.sanitizeTranscript("... ---"))
        assertEquals("hello world", VoiceAudioRecorder.sanitizeTranscript("  hello   [noise]   world  "))
        assertEquals("привет мир", VoiceAudioRecorder.sanitizeTranscript("привет (смех) мир"))
    }

    @Test
    fun `computeRms returns zero for silence and clamps loud audio to one`() {
        assertEquals(0f, VoiceAudioRecorder.computeRms(FloatArray(0)), 0f)
        assertEquals(0f, VoiceAudioRecorder.computeRms(FloatArray(480) { 0f }), 0f)
        val loud = VoiceAudioRecorder.computeRms(FloatArray(480) { 1f })
        assertEquals(1f, loud, 0.0001f)
        val mid = VoiceAudioRecorder.computeRms(FloatArray(480) { 0.08f })
        assertTrue(mid in 0.49f..0.51f)
    }
}
