package com.serenetype.keyboard.input

import android.view.inputmethod.ExtractedText
import android.view.inputmethod.InputConnection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class EditorWindowCacheTest {

    private fun fakeIc(
        before: String,
        after: String = "",
        selStart: Int = before.length,
        selEnd: Int = before.length,
        calls: MutableList<String> = mutableListOf()
    ): InputConnection = Proxy.newProxyInstance(
        InputConnection::class.java.classLoader,
        arrayOf(InputConnection::class.java)
    ) { _, method, _ ->
        calls += method.name
        when (method.name) {
            "getTextBeforeCursor" -> before
            "getTextAfterCursor" -> after
            "getExtractedText" -> ExtractedText().apply {
                selectionStart = selStart
                selectionEnd = selEnd
                text = before + after
            }
            else -> null
        }
    } as InputConnection

    @Test
    fun `commit and delete update sliding window accurately`() {
        val cache = EditorWindowCache(maxBefore = 16, maxAfter = 16)
        assertFalse(cache.isValid)

        cache.onSelectionMoved(0, 0, null)
        assertFalse(cache.isValid)

        cache.syncFromConnection(fakeIc(before = "hello", after = " world"))
        assertTrue(cache.isValid)
        cache.onCommitText("!")
        assertEquals("hello!", cache.getBefore(16, null))
        cache.onDeleteSurrounding(2)
        assertEquals("hell", cache.getBefore(16, null))
    }

    @Test
    fun `onCommitText invalidates cache when replacing active selection`() {
        val cache = EditorWindowCache(maxBefore = 32, maxAfter = 32)
        cache.syncFromConnection(fakeIc(before = "hello ", after = "world", selStart = 2, selEnd = 6))
        assertTrue(cache.isValid)

        cache.onCommitText("X")
        assertFalse(cache.isValid)
        assertEquals(-1, cache.cursorStart)
        assertEquals(-1, cache.cursorEnd)
    }

    @Test
    fun `syncFromConnection skips optional IPC calls when disabled`() {
        val calls = mutableListOf<String>()
        val cache = EditorWindowCache()
        cache.syncFromConnection(
            fakeIc(before = "abc", after = "def", calls = calls),
            fetchAfter = false,
            fetchExtracted = false
        )
        assertTrue(cache.isValid)
        assertEquals("abc", cache.getBefore(10, null))
        assertEquals(listOf("getTextBeforeCursor"), calls)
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
