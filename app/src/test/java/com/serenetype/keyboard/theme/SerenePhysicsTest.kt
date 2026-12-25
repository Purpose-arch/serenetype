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

    @Test
    fun stickyPullPx_isBoundedAndSymmetricAroundCenter() {
        assertEquals(0f, SereneDockPhysics.stickyPullPx(Float.NaN, 100f, 40f), 0.0001f)
        assertEquals(0f, SereneDockPhysics.stickyPullPx(100f, 100f, 40f), 0.0001f)
        val rightPull = SereneDockPhysics.stickyPullPx(touchPos = 300f, pillCenterPos = 100f, cellSizePx = 40f)
        val leftPull = SereneDockPhysics.stickyPullPx(touchPos = -100f, pillCenterPos = 100f, cellSizePx = 40f)
        val maxPull = 40f * SereneDockPhysics.StickyPullMaxFraction
        assertTrue("Pull stays within max fraction", rightPull in 0f..maxPull)
        assertTrue("Pull mirrors symmetrically", abs(rightPull + leftPull) < 0.0001f)
    }

    @Test
    fun stickyPillScale_stretchesAndSquashesWithVelocity() {
        val (sxIdle, syIdle) = SereneDockPhysics.stickyPillScale(velocity = 0f, pressScale = 1.0f)
        assertEquals(1f, sxIdle, 0.0001f)
        assertEquals(1f, syIdle, 0.0001f)

        val (sxFast, syFast) = SereneDockPhysics.stickyPillScale(velocity = 10f, pressScale = 1.04f)
        assertTrue("Fast horizontal motion stretches X", sxFast > 1.04f)
        assertTrue("Fast horizontal motion squashes Y", syFast < 1.04f)

        val (sx2D, sy2D) = SereneDockPhysics.stickyPillScale2D(velocityX = 0f, velocityY = 10f)
        assertTrue("Fast vertical motion squashes X", sx2D < 1f)
        assertTrue("Fast vertical motion stretches Y", sy2D > 1f)
    }

    @Test
    fun resolveEnterQuickActionIndex_handlesVerticalCancelAndHorizontalClamp() {
        // Key is 80px wide, 50px tall. Popup is 260px wide (6 slots * 42 + 20 gap/pad), 44px tall, 10px gap above key.
        val resolve = { x: Float, y: Float ->
            com.serenetype.keyboard.ime.resolveEnterQuickActionIndex(
                pointerXInKey = x,
                pointerYInKey = y,
                keyWidthPx = 80f,
                keyHeightPx = 50f,
                popupWidthPx = 260f,
                popupHeightPx = 44f,
                popupGapPx = 10f,
                popupPadPx = 5f,
                slotStepPx = 42f,
                itemCount = 6,
                verticalCancelMarginPx = 44f,
            )
        }
        // Inside Enter key -> selects rightmost slot
        assertEquals(5, resolve(60f, 25f))
        // Dragged left across popup -> selects leftmost slot
        assertEquals(0, resolve(-170f, -30f))
        // Dragged slightly past left edge -> clamps to 0
        assertEquals(0, resolve(-400f, -30f))
        // Dragged far above popup -> cancels selection (-1)
        assertEquals(-1, resolve(20f, -120f))
        // Dragged far below Enter key -> cancels selection (-1)
        assertEquals(-1, resolve(20f, 110f))
    }
}
