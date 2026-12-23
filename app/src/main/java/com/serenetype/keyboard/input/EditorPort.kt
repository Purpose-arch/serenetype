package com.serenetype.keyboard.input

import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection

/**
 * Thin abstraction over [InputConnection] allowing input processing and cache logic
 * to be exercised in pure JVM tests without an Android framework dependency.
 */
interface EditorPort {
    fun getTextBeforeCursor(n: Int, flags: Int = 0): String?
    fun getTextAfterCursor(n: Int, flags: Int = 0): String?
    fun getSelectedText(flags: Int = 0): String?
    fun getSelectionRange(): Pair<Int, Int>?
    fun commitText(text: CharSequence, newCursorPosition: Int = 1): Boolean
    fun deleteSurroundingText(beforeLength: Int, afterLength: Int = 0): Boolean
    fun finishComposingText(): Boolean
    fun batchEdit(block: () -> Unit)
}

class InputConnectionEditorPort(
    private val ic: InputConnection
) : EditorPort {
    override fun getTextBeforeCursor(n: Int, flags: Int): String? =
        runCatching { ic.getTextBeforeCursor(n, flags)?.toString() }.getOrNull()

    override fun getTextAfterCursor(n: Int, flags: Int): String? =
        runCatching { ic.getTextAfterCursor(n, flags)?.toString() }.getOrNull()

    override fun getSelectedText(flags: Int): String? =
        runCatching { ic.getSelectedText(flags)?.toString() }.getOrNull()

    override fun getSelectionRange(): Pair<Int, Int>? =
        runCatching { ic.getExtractedText(ExtractedTextRequest(), 0) }
            .getOrNull()
            ?.let { it.selectionStart to it.selectionEnd }

    override fun commitText(text: CharSequence, newCursorPosition: Int): Boolean =
        runCatching { ic.commitText(text, newCursorPosition) }.getOrDefault(false)

    override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean =
        runCatching { ic.deleteSurroundingText(beforeLength, afterLength) }.getOrDefault(false)

    override fun finishComposingText(): Boolean =
        runCatching { ic.finishComposingText() }.getOrDefault(false)

    override fun batchEdit(block: () -> Unit) {
        ic.beginBatchEdit()
        try {
            block()
        } finally {
            runCatching { ic.endBatchEdit() }
        }
    }
}
