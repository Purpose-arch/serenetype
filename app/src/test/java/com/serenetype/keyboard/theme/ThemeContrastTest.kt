package com.serenetype.keyboard.theme

import androidx.compose.ui.graphics.Color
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
}
