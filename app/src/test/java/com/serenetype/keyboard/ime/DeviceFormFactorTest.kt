package com.serenetype.keyboard.ime

import com.serenetype.keyboard.data.KeyboardConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceFormFactorTest {

    @Test
    fun phonePortraitKeepsFullKeyHeightsAndNoSplit() {
        val ff = resolveDeviceFormFactor(screenWidthDp = 412, screenHeightDp = 915)
        assertEquals(DevicePosture.PHONE_PORTRAIT, ff.posture)
        assertFalse(ff.isLandscapeCompact)
        assertFalse(ff.isTabletOrFoldable)
        assertEquals(1.0f, ff.keyHeightScale, 0.01f)
        assertEquals(0f, ff.splitGapFraction, 0.01f)
    }

    @Test
    fun phoneLandscapeCompactsHeights() {
        val ff = resolveDeviceFormFactor(screenWidthDp = 915, screenHeightDp = 412)
        assertEquals(DevicePosture.PHONE_LANDSCAPE_COMPACT, ff.posture)
        assertTrue(ff.isLandscapeCompact)
        assertTrue(ff.keyHeightScale < 1.0f)
        val adapted = KeyboardConfig(keyHeightDp = 50f).adaptForDeviceFormFactor(ff)
        assertTrue(adapted.keyHeightDp <= 44f)
    }

    @Test
    fun tabletWidthRecommendsSplitGap() {
        val ff = resolveDeviceFormFactor(screenWidthDp = 900, screenHeightDp = 1200)
        assertEquals(DevicePosture.TABLET_OR_FOLDABLE, ff.posture)
        assertTrue(ff.isTabletOrFoldable)
        assertTrue(ff.splitGapFraction > 0f)
    }
}
