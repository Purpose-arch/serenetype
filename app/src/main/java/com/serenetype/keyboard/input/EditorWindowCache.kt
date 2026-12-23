package com.serenetype.keyboard.input

import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection

/**
 * Sliding window cache around the cursor to reduce synchronous InputConnection Binder IPC calls.
 */
class EditorWindowCache(
    private val maxBefore: Int = 128,
    private val maxAfter: Int = 64
) {
    private val beforeBuf = StringBuilder(maxBefore)
    private val afterBuf = StringBuilder(maxAfter)

    var cursorStart: Int = -1
        private set
    var cursorEnd: Int = -1
        private set
    var isValid: Boolean = false
        private set

    fun invalidate() {
        beforeBuf.setLength(0)
        afterBuf.setLength(0)
        cursorStart = -1
        cursorEnd = -1
        isValid = false
    }

    fun syncFromConnection(
        ic: InputConnection?,
        fetchAfter: Boolean = true,
        fetchExtracted: Boolean = true
    ) {
        if (ic == null) {
            invalidate()
            return
        }
        val before = runCatching { ic.getTextBeforeCursor(maxBefore, 0)?.toString() }.getOrNull()
        val after = if (fetchAfter) runCatching { ic.getTextAfterCursor(maxAfter, 0)?.toString() }.getOrNull() else null
        val extracted = if (fetchExtracted) runCatching { ic.getExtractedText(ExtractedTextRequest(), 0) }.getOrNull() else null
        beforeBuf.setLength(0)
        if (before != null) beforeBuf.append(before)
        afterBuf.setLength(0)
        if (after != null) afterBuf.append(after)
        cursorStart = extracted?.selectionStart ?: -1
        cursorEnd = extracted?.selectionEnd ?: -1
        isValid = before != null
    }

    fun getBefore(n: Int, ic: InputConnection?): String {
        if (!isValid && ic != null) {
            syncFromConnection(ic)
        }
        if (!isValid) return ""
        val len = beforeBuf.length
        if (n >= len) return beforeBuf.toString()
        return beforeBuf.substring(len - n, len)
    }

    fun onCommitText(text: String) {
        if (!isValid) return
        if (cursorStart != cursorEnd && cursorStart >= 0 && cursorEnd >= 0) {
            // Selection replacement changes an unknown span before/after the cursor; invalidate safely.
            invalidate()
            return
        }
        beforeBuf.append(text)
        if (beforeBuf.length > maxBefore) {
            beforeBuf.delete(0, beforeBuf.length - maxBefore)
        }
        if (cursorStart >= 0) {
            cursorStart += text.length
            cursorEnd = cursorStart
        }
    }

    fun onDeleteSurrounding(beforeLen: Int, afterLen: Int = 0) {
        if (!isValid) return
        val delB = beforeLen.coerceAtMost(beforeBuf.length)
        if (delB > 0) {
            beforeBuf.delete(beforeBuf.length - delB, beforeBuf.length)
            if (cursorStart >= 0) {
                cursorStart = (cursorStart - delB).coerceAtLeast(0)
                cursorEnd = cursorStart
            }
        }
        val delA = afterLen.coerceAtMost(afterBuf.length)
        if (delA > 0) {
            afterBuf.delete(0, delA)
        }
    }

    fun onSelectionMoved(newSelStart: Int, newSelEnd: Int, ic: InputConnection?) {
        val delta = if (cursorStart >= 0 && newSelStart == newSelEnd && cursorStart == cursorEnd) {
            newSelStart - cursorStart
        } else {
            Int.MIN_VALUE
        }
        if (isValid && delta != Int.MIN_VALUE && kotlin.math.abs(delta) <= 16) {
            if (delta > 0 && delta <= afterBuf.length) {
                val moved = afterBuf.substring(0, delta)
                afterBuf.delete(0, delta)
                beforeBuf.append(moved)
                if (beforeBuf.length > maxBefore) {
                    beforeBuf.delete(0, beforeBuf.length - maxBefore)
                }
                cursorStart = newSelStart
                cursorEnd = newSelEnd
                return
            } else if (delta < 0 && -delta <= beforeBuf.length) {
                val count = -delta
                val moved = beforeBuf.substring(beforeBuf.length - count, beforeBuf.length)
                beforeBuf.delete(beforeBuf.length - count, beforeBuf.length)
                afterBuf.insert(0, moved)
                if (afterBuf.length > maxAfter) {
                    afterBuf.setLength(maxAfter)
                }
                cursorStart = newSelStart
                cursorEnd = newSelEnd
                return
            }
        }
        syncFromConnection(ic)
        cursorStart = newSelStart
        cursorEnd = newSelEnd
    }
}
