package com.serenetype.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TactileCapsulePhysicsTest {

    @Test
    fun restStateHasZeroOffsetAndUnitScale() {
        val t = computeTactileCapsuleTransform(
            pressed = false,
            dragDeltaX = 120f,
            dragDeltaY = -40f,
            widthPx = 300f,
        )
        assertEquals(0f, t.translationX, 0.0001f)
        assertEquals(0f, t.translationY, 0.0001f)
        assertEquals(1f, t.scaleX, 0.0001f)
        assertEquals(1f, t.scaleY, 0.0001f)
    }

    @Test
    fun pressedStateGrowsAndClampsTanhDragSymmetrically() {
        val right = computeTactileCapsuleTransform(
            pressed = true,
            dragDeltaX = 800f,
            dragDeltaY = 0f,
            widthPx = 240f,
            pressScale = 1.06f,
            maxDragPx = 18f,
            dragFalloffPx = 90f,
        )
        val left = computeTactileCapsuleTransform(
            pressed = true,
            dragDeltaX = -800f,
            dragDeltaY = 0f,
            widthPx = 240f,
            pressScale = 1.06f,
            maxDragPx = 18f,
            dragFalloffPx = 90f,
        )
        assertTrue(right.translationX > 0f && right.translationX <= 18f)
        assertEquals(-right.translationX, left.translationX, 0.0001f)
        assertTrue(right.scaleX > 1.06f)
        assertTrue(right.scaleY < 1.06f)
        // Volume preservation: scaleX * scaleY == pressScale^2
        assertEquals(1.06f * 1.06f, right.scaleX * right.scaleY, 0.0005f)
    }
}
