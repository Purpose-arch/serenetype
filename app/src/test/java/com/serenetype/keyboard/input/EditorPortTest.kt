package com.serenetype.keyboard.input

import android.view.inputmethod.InputConnection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class EditorPortTest {

    @Test
    fun `batchEdit always calls endBatchEdit even when block throws`() {
        val calls = mutableListOf<String>()
        val ic = Proxy.newProxyInstance(
            InputConnection::class.java.classLoader,
            arrayOf(InputConnection::class.java)
        ) { _, method, _ ->
            calls += method.name
            when (method.name) {
                "beginBatchEdit", "endBatchEdit", "commitText", "deleteSurroundingText", "finishComposingText" -> true
                "getTextBeforeCursor" -> "hello"
                else -> null
            }
        } as InputConnection

        val port = InputConnectionEditorPort(ic)
        var threw = false
        try {
            port.batchEdit {
                assertEquals("hello", port.getTextBeforeCursor(10))
                throw IllegalStateException("boom")
            }
        } catch (_: IllegalStateException) {
            threw = true
        }
        assertTrue(threw)
        assertEquals(listOf("beginBatchEdit", "getTextBeforeCursor", "endBatchEdit"), calls)
        assertFalse(calls.isEmpty())
    }
}
