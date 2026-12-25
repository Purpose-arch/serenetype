package com.serenetype.keyboard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EnterQuickActionsConfigTest {
    @Test
    fun defaults_areValidAndContainCoreActions() {
        val cfg = KeyboardConfig()
        assertTrue(cfg.enterQuickActionsEnabled)
        assertTrue(cfg.enterQuickActionsDelayMs in 160..450)
        val validIds = TopBarButton.entries.map { it.id }.toSet()
        assertTrue(cfg.enterQuickActions.isNotEmpty())
        assertTrue(cfg.enterQuickActions.all { it in validIds })
    }

    @Test
    fun csvParsing_filtersInvalidAndDeduplicates() {
        val validIds = TopBarButton.entries.map { it.id }.toSet()
        val raw = "TRANSLATE, INVALID, COPY, TRANSLATE, PASTE"
        val parsed = raw.split(",").map { it.trim() }.filter { it in validIds }.distinct()
        assertEquals(listOf("TRANSLATE", "COPY", "PASTE"), parsed)
    }

    @Test
    fun translateDoneAnim_includesGlyphMorphAndScanBeam() {
        assertEquals(TranslateDoneAnim.GLYPH_MORPH, TranslateDoneAnim.fromId("glyph_morph"))
        assertEquals(TranslateDoneAnim.SCAN_BEAM, TranslateDoneAnim.fromId("scan_beam"))
    }
}
