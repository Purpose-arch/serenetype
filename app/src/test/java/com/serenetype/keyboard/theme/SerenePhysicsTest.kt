package com.serenetype.keyboard.theme

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SerenePhysicsTest {
    @Test
    fun dockSpring_settlesToTargetWithoutDiverging() {
        val spring = DockSpring(0f)
        spring.springTo(100f, SereneDockPhysics.FollowSpring)
        var steps = 0
        while (spring.step(1f / 60f) && steps < 240) {
            steps++
        }
        assertFalse("Spring should settle within 4s", spring.isRunning)
        assertEquals(100f, spring.value, 0.01f)
        assertEquals(0f, spring.velocity, 0.01f)
    }

    @Test
    fun rubberBand_isZeroAtOriginAndBoundedByLimit() {
        assertEquals(0f, SereneDockPhysics.rubberBand(0f, 12f), 0.0001f)
        val pos = SereneDockPhysics.rubberBand(500f, 12f)
        val neg = SereneDockPhysics.rubberBand(-500f, 12f)
        assertTrue("Positive overshoot stays below limit", pos in 0f..12f)
        assertTrue("Negative overshoot mirrors positive", abs(pos + neg) < 0.0001f)
    }

    @Test
    fun jellyTarget_stretchesOnSpeedAndSquashesOnBrake() {
        val stretch = SereneDockPhysics.jellyTarget(velocity = 8f, acceleration = 10f)
        val squash = SereneDockPhysics.jellyTarget(velocity = 1f, acceleration = -80f)
        assertTrue("High velocity should stretch", stretch > 0f)
        assertTrue("Strong braking should squash", squash < 0f)
        assertTrue(stretch in -0.18f..0.24f)
        assertTrue(squash in -0.18f..0.24f)
    }

    @Test
    fun projectFlingIndex_clampsToAdjacentSlot() {
        val idxRight = SereneDockPhysics.projectFlingIndex(
            targetPos = 1.2f,
            velocityPxPerSec = 9000f,
            slotWidthPx = 42f,
            currentIndex = 1,
            lastIndex = 5,
        )
        assertEquals(2, idxRight)

        val idxLeft = SereneDockPhysics.projectFlingIndex(
            targetPos = 0.0f,
            velocityPxPerSec = -9000f,
            slotWidthPx = 42f,
            currentIndex = 0,
            lastIndex = 5,
        )
        assertEquals(0, idxLeft)
    }

    @Test
    fun prismPopupPhysics_openAndReturnConverge() {
        val card = Rect(0f, 0f, 240f, 44f)
        val anchor = Rect(190f, 60f, 240f, 100f)

        val openStart = PrismPopupPhysics.computeOpenFrame(0.0, card, anchor, 22f, 2.75f, fastPopup = true)
        val openSettled = PrismPopupPhysics.computeOpenFrame(0.45, card, anchor, 22f, 2.75f, fastPopup = true)
        assertTrue(openStart.contentAlpha < openSettled.contentAlpha)
        assertEquals(1f, openSettled.contentAlpha, 0.01f)
        assertEquals(card.center.x, openSettled.platter.center.x, 1.5f)

        val closeEnd = PrismPopupPhysics.computeReturnFrame(
            timeS = PrismPopupPhysics.POPUP_DISMISS_DURATION_S,
            card = card,
            anchor = anchor,
            cardRadiusPx = 22f,
            density = 2.75f,
            startOpening = openSettled,
            fastPopup = true,
        )
        assertEquals(0f, closeEnd.contentAlpha, 0.02f)
    }
}
