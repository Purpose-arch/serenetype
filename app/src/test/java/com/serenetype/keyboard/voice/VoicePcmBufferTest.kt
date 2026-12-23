package com.serenetype.keyboard.voice

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class VoicePcmBufferTest {

    @Test
    fun `append copyTail copyAll and clear work without overflow`() {
        val buf = VoicePcmBuffer(maxSamples = 6)
        buf.append(floatArrayOf(1f, 2f, 3f))
        buf.append(floatArrayOf(4f, 5f, 6f, 7f, 8f), length = 5)

        assertEquals(6, buf.sampleCount)
        assertArrayEquals(floatArrayOf(1f, 2f, 3f, 4f, 5f, 6f), buf.copyAll(), 0f)
        assertArrayEquals(floatArrayOf(4f, 5f, 6f), buf.copyTail(3), 0f)
        assertArrayEquals(floatArrayOf(1f, 2f, 3f, 4f, 5f, 6f), buf.copyTail(20), 0f)

        buf.clear()
        assertEquals(0, buf.sampleCount)
        assertEquals(0, buf.copyAll().size)
        assertEquals(0, buf.copyTail(4).size)
    }
}
