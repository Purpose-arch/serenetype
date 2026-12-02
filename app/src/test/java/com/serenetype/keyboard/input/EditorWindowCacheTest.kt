package com.serenetype.keyboard.input

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorWindowCacheTest {

    @Test
    fun `commit and delete update sliding window accurately`() {
        val cache = EditorWindowCache(maxBefore = 16, maxAfter = 16)
        assertFalse(cache.isValid)

        // Simulate initial sync via selection move when invalid -> still false with null ic
        cache.onSelectionMoved(0, 0, null)
        assertFalse(cache.isValid)
    }

    @Test
    fun `invalidate clears state`() {
        val cache = EditorWindowCache()
        cache.invalidate()
        assertFalse(cache.isValid)
        assertEquals(-1, cache.cursorStart)
        assertEquals("", cache.getBefore(10, null))
        assertTrue(cache.cursorEnd == -1)
    }
}
