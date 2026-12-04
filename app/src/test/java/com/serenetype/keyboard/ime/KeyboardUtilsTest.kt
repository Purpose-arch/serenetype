package com.serenetype.keyboard.ime

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerId
import com.serenetype.keyboard.input.ActivePointer
import com.serenetype.keyboard.input.PointerTrackerQueue
import com.serenetype.keyboard.theme.KeyboardThemeEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardUtilsTest {

    @Test
    fun pointerTrackerQueue_fifoReleasesOlderPointers() {
        val queue = PointerTrackerQueue()
        val p1 = ActivePointer(PointerId(1L), "a", "a", Rect(0f, 0f, 50f, 50f), 100L, Offset(25f, 25f), Offset(25f, 25f))
        val p2 = ActivePointer(PointerId(2L), "s", "s", Rect(50f, 0f, 100f, 50f), 120L, Offset(75f, 25f), Offset(75f, 25f))
        queue.add(p1)
        queue.add(p2)

        val released = mutableListOf<String>()
        queue.releaseOlderThan(PointerId(2L)) { released.add(it.keyId) }
        assertEquals(listOf("a"), released)
        assertEquals(1, queue.activeCount)
    }

    @Test
    fun altPopup_clampsWithinContainer() {
        val left = computeAltPopupClampedLeft(
            anchorCenterX = 10f,
            itemCount = 4,
            cellPx = 40f,
            gapPx = 4f,
            padPx = 4f,
            containerWidthPx = 400f,
            marginPx = 8f
        )
        assertEquals(8f, left, 0.01f)
    }

    @Test
    fun quickSymbolPopup_clampsSelectionOutsideBounds() {
        val syms = listOf(".", ",", "?", "!", "@")
        val rect = Rect(20f, 100f, 248f, 152f)
        // Far to the right -> clamps to last item instead of returning -1
        assertEquals(4, computeQuickSymbolIndex(Offset(900f, 126f), rect, syms, padPx = 6f, gapPx = 4f))
        // Far to the left -> clamps to first item
        assertEquals(0, computeQuickSymbolIndex(Offset(-100f, 126f), rect, syms, padPx = 6f, gapPx = 4f))
        // Above or below -> stays clamped horizontally
        assertEquals(4, computeQuickSymbolIndex(Offset(900f, -50f), rect, syms, padPx = 6f, gapPx = 4f))
    }

    @Test
    fun hexColorValidation_andParsing() {
        assertTrue(KeyboardThemeEngine.isValidHexColor("#0A84FF"))
        assertTrue(KeyboardThemeEngine.isValidHexColor("FF18191D"))
        assertFalse(KeyboardThemeEngine.isValidHexColor("#12345"))
        assertFalse(KeyboardThemeEngine.isValidHexColor("#GGGGGG"))

        val parsed = KeyboardThemeEngine.parseHexColor("#000000", Color.Red)
        assertEquals(Color.Black, parsed)
    }
}
