package com.serenetype.keyboard.theme

import android.os.PowerManager
import com.serenetype.keyboard.data.RenderQualityMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveRenderPolicyTest {

    @Test
    fun autoModeUsesHighWhenCoolAndNotPowerSave() {
        val policy = resolveRenderQualityPolicy(
            mode = RenderQualityMode.AUTO,
            isPowerSaveMode = false,
            thermalStatus = PowerManager.THERMAL_STATUS_NONE,
        )
        assertEquals(RenderQualityTier.HIGH, policy.tier)
        assertTrue(policy.allowChromaticDispersion)
        assertTrue(policy.allowBackdropBlur)
        assertTrue(policy.allowDualVideoDecoder)
        assertEquals(1.0f, policy.maxSnowfallScale, 0.01f)
    }

    @Test
    fun autoModeDropsToEcoInPowerSaveMode() {
        val policy = resolveRenderQualityPolicy(
            mode = RenderQualityMode.AUTO,
            isPowerSaveMode = true,
            thermalStatus = PowerManager.THERMAL_STATUS_NONE,
        )
        assertEquals(RenderQualityTier.ECO, policy.tier)
        assertFalse(policy.allowChromaticDispersion)
        assertFalse(policy.allowBackdropBlur)
        assertFalse(policy.allowDualVideoDecoder)
        assertTrue(policy.maxSnowfallScale < 0.5f)
    }

    @Test
    fun autoModeDropsToBalancedOnModerateThermal() {
        val policy = resolveRenderQualityPolicy(
            mode = RenderQualityMode.AUTO,
            isPowerSaveMode = false,
            thermalStatus = PowerManager.THERMAL_STATUS_MODERATE,
        )
        assertEquals(RenderQualityTier.BALANCED, policy.tier)
    }

    @Test
    fun autoModeDropsToEcoOnSevereThermal() {
        val policy = resolveRenderQualityPolicy(
            mode = RenderQualityMode.AUTO,
            isPowerSaveMode = false,
            thermalStatus = PowerManager.THERMAL_STATUS_SEVERE,
        )
        assertEquals(RenderQualityTier.ECO, policy.tier)
    }

    @Test
    fun explicitModesOverrideSystemHints() {
        val forcedHigh = resolveRenderQualityPolicy(
            mode = RenderQualityMode.HIGH,
            isPowerSaveMode = true,
            thermalStatus = PowerManager.THERMAL_STATUS_SEVERE,
        )
        assertEquals(RenderQualityTier.HIGH, forcedHigh.tier)

        val forcedEco = resolveRenderQualityPolicy(
            mode = RenderQualityMode.ECO,
            isPowerSaveMode = false,
            thermalStatus = PowerManager.THERMAL_STATUS_NONE,
        )
        assertEquals(RenderQualityTier.ECO, forcedEco.tier)
    }
}
