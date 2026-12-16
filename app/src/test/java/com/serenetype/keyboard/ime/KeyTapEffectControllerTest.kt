package com.serenetype.keyboard.ime

import androidx.datastore.preferences.core.preferencesOf
import com.serenetype.keyboard.data.KeyTapEffectStyle
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.SettingsKeys
import com.serenetype.keyboard.data.SettingsSerializers
import com.serenetype.keyboard.data.toKeyboardConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyTapEffectControllerTest {

    @Test
    fun `custom duration keeps pulses alive until duration elapses`() {
        val controller = KeyTapEffectController()
        controller.defaultDurationSec = 1.8f

        controller.emitTap(120f, 240f)
        assertTrue(controller.hasActivePulses)
        assertEquals(1, controller.activePulseCount)

        // Advance 1.0s (past old 0.78s max, still well within 1.8s)
        repeat(50) { controller.step(0.02f) }
        assertTrue(controller.hasActivePulses)
        assertEquals(1, controller.activePulseCount)

        // Sample wave at tap center — should still produce positive glow/crest
        val sample = WaveReactionSample()
        controller.sampleWaveAt(
            rootX = 120f,
            rootY = 240f,
            density = 2f,
            style = KeyTapEffectStyle.GLOW,
            intensity = 0.8f,
            out = sample,
        )
        assertTrue("Expected positive glow at 1.0s of 1.8s duration", sample.glow > 0.05f)

        // Advance another 0.9s (total 1.9s > 1.8s) — pulse should finish
        repeat(45) { controller.step(0.02f) }
        assertEquals(0, controller.activePulseCount)
        assertFalse(controller.hasActivePulses)
    }

    @Test
    fun `fast typing preserves at least 25 concurrent fading pulses`() {
        val controller = KeyTapEffectController()
        controller.defaultDurationSec = 2.0f

        repeat(25) { idx ->
            controller.emitTap(50f + idx * 12f, 200f)
            controller.step(0.05f)
        }

        // Total elapsed = 1.25s < 2.0s, so all 25 taps should still be active
        assertEquals(25, controller.activePulseCount)
        assertTrue(controller.hasActivePulses)
    }

    @Test
    fun `settings reader coerces keyTapEffectDurationMs within bounds`() {
        val serializers = SettingsSerializers()
        val defaultCfg = preferencesOf().toKeyboardConfig(serializers)
        assertEquals(KeyboardConfig().keyTapEffectDurationMs, defaultCfg.keyTapEffectDurationMs)

        val tooLow = preferencesOf(SettingsKeys.KEY_TAP_EFFECT_DURATION_MS to 50).toKeyboardConfig(serializers)
        assertEquals(200, tooLow.keyTapEffectDurationMs)

        val tooHigh = preferencesOf(SettingsKeys.KEY_TAP_EFFECT_DURATION_MS to 9999).toKeyboardConfig(serializers)
        assertEquals(2500, tooHigh.keyTapEffectDurationMs)

        val valid = preferencesOf(SettingsKeys.KEY_TAP_EFFECT_DURATION_MS to 1650).toKeyboardConfig(serializers)
        assertEquals(1650, valid.keyTapEffectDurationMs)
    }
}
