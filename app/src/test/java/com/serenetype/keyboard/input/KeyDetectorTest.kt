package com.serenetype.keyboard.input

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyDetectorTest {

    @Test
    fun sacredCore_neverOverriddenByStrongPriors() {
        val detector = KeyDetector()
        detector.updateKeyBounds("a", Rect(0f, 0f, 100f, 100f))
        detector.updateKeyBounds("s", Rect(100f, 0f, 200f, 100f))

        // Center of 'a' (50, 50) must always return 'a' even with massive prior for 's'
        val result = detector.detectKey(
            rootPos = Offset(50f, 50f),
            priors = mapOf('s' to 1.0f, 'a' to 0.01f),
            alphaWeight = 2.35f,
            biasXProvider = { 0f },
            biasYProvider = { 0f }
        )
        assertNotNull(result)
        assertEquals("a", result!!.first)
    }

    @Test
    fun borderArbitration_usesPriorsInOuterZone() {
        val detector = KeyDetector()
        detector.updateKeyBounds("a", Rect(0f, 0f, 100f, 100f))
        detector.updateKeyBounds("s", Rect(100f, 0f, 200f, 100f))

        // Exactly on the border (100, 50) with strong prior for 's'
        val result = detector.detectKey(
            rootPos = Offset(100f, 50f),
            priors = mapOf('s' to 0.95f, 'a' to 0.01f),
            alphaWeight = 2.35f,
            biasXProvider = { 0f },
            biasYProvider = { 0f }
        )
        assertNotNull(result)
        assertEquals("s", result!!.first)
    }

    @Test
    fun isMajorEnoughMove_respectsHysteresis() {
        val detector = KeyDetector()
        val rect = Rect(100f, 100f, 200f, 200f)
        assertFalse(detector.isMajorEnoughMove(rect, Offset(205f, 150f)))
        assertTrue(detector.isMajorEnoughMove(rect, Offset(220f, 150f)))
    }
}
