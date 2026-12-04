package com.serenetype.keyboard.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {

    @Test
    fun `ensureReadableContrast boosts low contrast text on dark background`() {
        val darkBg = Color(0xFF18191D)
        val dimText = Color(0xFF222328)
        val adjusted = KeyboardThemeEngine.ensureReadableContrast(dimText, darkBg, minRatio = 4.5f)
        assertTrue(KeyboardThemeEngine.contrastRatio(adjusted, darkBg) >= 4.5f)
    }

    @Test
    fun `ensureReadableContrast boosts low contrast text on light background`() {
        val lightBg = Color(0xFFFFFFFF)
        val paleText = Color(0xFFE5E7EB)
        val adjusted = KeyboardThemeEngine.ensureReadableContrast(paleText, lightBg, minRatio = 4.5f)
        assertTrue(KeyboardThemeEngine.contrastRatio(adjusted, lightBg) >= 4.5f)
    }

    @Test
    fun `fixed light and dark iOS themes ignore system dark mode`() {
        val lightModes = listOf(ThemeMode.IOS_CLASSIC_LIGHT, ThemeMode.IOS_26_LIGHT, ThemeMode.IVORY_SILK)
        lightModes.forEach { mode ->
            val p = KeyboardThemeEngine.resolve(
                context = null,
                config = KeyboardConfig(themeMode = mode),
                isSystemDark = true
            )
            assertTrue("Expected $mode to remain light", p.trayBackground.luminance() > 0.6f)
        }
        val frosted = KeyboardThemeEngine.resolve(
            context = null,
            config = KeyboardConfig(themeMode = ThemeMode.IVORY_SILK, experimentalFrostedBlur = true),
            isSystemDark = true,
            crossWindowBlurActive = true
        )
        assertEquals(Color.Transparent, frosted.trayBackground)
        assertEquals(Color.Transparent, frosted.keyBackground)
        assertEquals(Color.Transparent, frosted.funcKeyBackground)
        assertEquals(Color.Transparent, frosted.enterBackground)
        assertEquals(Color.Transparent, frosted.keyShadow)
        assertTrue(frosted.keyBorder.alpha > 0f)
    }
}
