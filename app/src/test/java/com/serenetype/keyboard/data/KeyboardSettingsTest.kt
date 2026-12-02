package com.serenetype.keyboard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardSettingsTest {

    @Test
    fun `default config enables privacy safeguards and excludes voice button`() {
        val cfg = KeyboardConfig()
        assertEquals(IncognitoMode.AUTO, cfg.incognitoMode)
        assertTrue(cfg.sensitiveOneTimePaste)
        assertTrue(cfg.bilingualSuggestionsEnabled)
        assertTrue(cfg.inlineAutofillEnabled)
        assertFalse(cfg.topBarButtons.contains("VOICE"))
        assertEquals(ThemeMode.IOS_26_GLASS, cfg.themeMode)
    }

    @Test
    fun `mode fromId resolves known values and falls back cleanly`() {
        assertEquals(OneHandedMode.LEFT, OneHandedMode.fromId("left"))
        assertEquals(OneHandedMode.OFF, OneHandedMode.fromId("unknown"))

        assertEquals(SplitKeyboardMode.ON, SplitKeyboardMode.fromId("on"))
        assertEquals(SplitKeyboardMode.AUTO, SplitKeyboardMode.fromId("unknown"))
    }
}
