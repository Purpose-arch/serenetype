package com.serenetype.keyboard.ime
import com.serenetype.keyboard.data.*

import android.icu.text.BreakIterator
import android.os.SystemClock
import android.text.InputType
import android.content.Intent
import android.view.KeyEvent
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import com.serenetype.keyboard.data.CandidateBarMode
import com.serenetype.keyboard.data.DictionaryEngine
import com.serenetype.keyboard.data.EmojiSearchIndex
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.SmartTapMode
import com.serenetype.keyboard.input.ComposingSession
import com.serenetype.keyboard.input.EditorWindowCache
import com.serenetype.keyboard.input.LastCorrection
import com.serenetype.keyboard.input.InlineMathEvaluator
import com.serenetype.keyboard.input.TextCaseHelper
import com.serenetype.keyboard.input.TouchBiasStore
import com.serenetype.keyboard.gesture.GlidePoint
import com.serenetype.keyboard.gesture.KeyGeometry
import com.serenetype.keyboard.nlp.PinyinEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


internal fun TextInputProcessor.markSelfEdit() {
    selfEditCounter.incrementAndGet()
    lastSelfEditUptimeMs = SystemClock.uptimeMillis()
}

internal fun TextInputProcessor.isExternalSelectionMove(newSelStart: Int = -1, newSelEnd: Int = -1): Boolean {
    if (editorCache.isValid && editorCache.cursorStart >= 0 && newSelStart >= 0) {
        if (newSelStart == newSelEnd &&
            newSelStart == editorCache.cursorStart &&
            newSelEnd == editorCache.cursorEnd
        ) {
            return false
        }
    }
    return SystemClock.uptimeMillis() - lastSelfEditUptimeMs > 180L
}

internal fun TextInputProcessor.syncContextFromCursor() {
    if (isPasswordProvider() || isNoSuggestionsProvider()) return
    val ic = icProvider() ?: return
    editorCache.syncFromConnection(ic)
    val before = editorCache.getBefore(120, ic)
    if (before.isEmpty()) return
    // Only seed context if cursor is after whitespace (or at word boundary)
    val trimmed = before.trimEnd()
    if (trimmed.isEmpty() || trimmed.length == before.length) return
    val lastChar = trimmed.last()
    if (lastChar == '.' || lastChar == '!' || lastChar == '?' || lastChar == '\n') return
    val tokens = ArrayList<String>(2)
    var idx = trimmed.length
    while (idx > 0 && tokens.size < 2) {
        while (idx > 0 && trimmed[idx - 1].isWhitespace()) idx--
        val end = idx
        while (idx > 0 && isContextWordChar(trimmed[idx - 1])) idx--
        if (end > idx) {
            tokens.add(trimmed.substring(idx, end))
        } else {
            break
        }
        if (idx > 0 && (trimmed[idx - 1] == '.' || trimmed[idx - 1] == '!' || trimmed[idx - 1] == '?' || trimmed[idx - 1] == '\n')) {
            break
        }
    }
    val p1 = tokens.getOrNull(0).orEmpty()
    val p2 = tokens.getOrNull(1).orEmpty()
    if (p1.isNotEmpty()) {
        session.seedContext(p2, p1)
    }
}

internal fun TextInputProcessor.onExternalSelectionMoved(newSelStart: Int = -1, newSelEnd: Int = -1) {
    if (newSelStart >= 0) editorCache.onSelectionMoved(newSelStart, newSelEnd, icProvider())
    if (session.currentWord.isNotEmpty() || session.lastCorrection != null || hasCandidates) {
        resetSession(clearUndo = false)
    }
    syncContextFromCursor()
    val cfg = configProvider()
    if (cfg.candidateBarMode == CandidateBarMode.SEPARATE || cfg.candidateBarMode == CandidateBarMode.INLINE) {
        refreshCandidates()
    }
    if (!isPasswordProvider() && cfg.autoCap && shiftStateProvider() != 2) {
        onShiftStateChange(if (shouldAutoCap()) 1 else 0)
    }
}

internal fun TextInputProcessor.onWordFinishedByExternal(commitEmoji: String? = null) {
    pendingSmartSpace = false
    autoInsertedSpaceAfterPunct = false
    lastGlideWord = null
    lastGlideFullCommitted = null
    val hadWord = session.currentWord.isNotEmpty()
    session.finishWord(null)
    session.lastCorrection = null
    clearCandidates()
    if (commitEmoji == null && hadWord) {
        icProvider()?.finishComposingText()
    }
    if (commitEmoji != null) {
        icProvider()?.let { ic ->
            markSelfEdit()
            ic.withBatchEdit {
            ic.finishComposingText()
            ic.commitText(commitEmoji, 1)
            }
            pushUndo("", commitEmoji)
        }
    }
}

internal fun TextInputProcessor.commitBeforeEnter() {
    val config = configProvider()
    if (config.activeLanguage == "zh" && session.currentWord.isNotEmpty()) {
        val raw = session.currentWord
        icProvider()?.let { ic ->
            markSelfEdit()
            ic.withBatchEdit {
            ic.commitText(raw, 1)
            }
            editorCache.onCommitText(raw)
            pushUndo("", raw)
        }
        session.finishWord(null, "\n")
        session.lastCorrection = null
        clearCandidates()
    } else if (!isPasswordProvider() && !isNoSuggestionsProvider() && config.autocorrectEnabled && session.currentWord.isNotEmpty()) {
        commitWithAutocorrect("", config)
        session.finishWord(null, "\n")
        session.lastCorrection = null
    } else {
        onWordFinishedByExternal()
    }
}

internal fun TextInputProcessor.handleEnterAction() {
    val ic = icProvider() ?: return
    val info = editorInfoProvider()
    val action = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
    val isMultiLine = info != null && (info.inputType and InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0

    markSelfEdit()
    if (!isMultiLine && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
        ic.performEditorAction(action)
    } else {
        val now = SystemClock.uptimeMillis()
        val flags = KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER, 0, 0, -1, 0, flags))
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER, 0, 0, -1, 0, flags))
        editorCache.onCommitText("\n")
    }
}


internal fun TextInputProcessor.handleTextEditCommand(cmd: TextEditCommand, select: Boolean) {
    val ic = icProvider() ?: return
    val now = SystemClock.uptimeMillis()
    val meta = if (select) KeyEvent.META_SHIFT_ON else 0
    fun sendKey(keyCode: Int, extraMeta: Int = 0) {
        val m = meta or extraMeta
        markSelfEdit()
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, m))
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0, m))
        editorCache.invalidate()
    }
    when (cmd) {
        TextEditCommand.UP -> sendKey(KeyEvent.KEYCODE_DPAD_UP)
        TextEditCommand.DOWN -> sendKey(KeyEvent.KEYCODE_DPAD_DOWN)
        TextEditCommand.LEFT -> sendKey(KeyEvent.KEYCODE_DPAD_LEFT)
        TextEditCommand.RIGHT -> sendKey(KeyEvent.KEYCODE_DPAD_RIGHT)
        TextEditCommand.WORD_LEFT -> sendKey(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.META_CTRL_ON)
        TextEditCommand.WORD_RIGHT -> sendKey(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.META_CTRL_ON)
        TextEditCommand.HOME -> sendKey(KeyEvent.KEYCODE_MOVE_HOME)
        TextEditCommand.END -> sendKey(KeyEvent.KEYCODE_MOVE_END)
        TextEditCommand.SELECT_ALL -> handleTopAction("SELECT_ALL")
        TextEditCommand.COPY -> handleTopAction("COPY")
        TextEditCommand.CUT -> handleTopAction("CUT")
        TextEditCommand.PASTE -> handleTopAction("PASTE")
        TextEditCommand.UNDO -> handleTopAction("UNDO")
        TextEditCommand.REDO -> handleTopAction("REDO")
        TextEditCommand.BACKSPACE -> handleBackspace()
    }
}

internal fun TextInputProcessor.handleTopAction(actionId: String) {
    val ic = icProvider() ?: return
    when (actionId) {
        "SELECT_ALL" -> {
            val selected = runCatching { ic.getSelectedText(0) }.getOrNull()
            if (!selected.isNullOrEmpty()) {
                val extracted = runCatching {
                    ic.getExtractedText(ExtractedTextRequest(), 0)
                }.getOrNull()
                if (extracted != null && extracted.selectionEnd >= 0) {
                    runCatching { ic.setSelection(extracted.selectionEnd, extracted.selectionEnd) }
                    editorCache.invalidate()
                } else {
                    val now = SystemClock.uptimeMillis()
                    ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT, 0))
                    ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_RIGHT, 0))
                }
            } else {
                ic.performContextMenuAction(android.R.id.selectAll)
            }
        }
        "COPY" -> ic.performContextMenuAction(android.R.id.copy)
        "PASTE" -> {
            if (!ic.performContextMenuAction(android.R.id.paste)) {
                val clip = clipboardHistoryManager.currentPrimaryClipText()
                if (!clip.isNullOrEmpty()) {
                    markSelfEdit()
                    ic.commitText(clip, 1)
                    editorCache.onCommitText(clip)
                    pushUndo("", clip)
                }
            } else {
                editorCache.invalidate()
            }
        }
        "CUT" -> {
            ic.performContextMenuAction(android.R.id.cut)
            editorCache.invalidate()
        }
        "SELECT_WORD" -> {
            val extracted = runCatching { ic.getExtractedText(ExtractedTextRequest(), 0) }.getOrNull()
            val text = extracted?.text?.toString()
            val cursor = extracted?.selectionStart ?: -1
            if (text != null && cursor in 0..text.length) {
                var start = cursor
                var end = cursor
                while (start > 0 && !text[start - 1].isWhitespace()) start--
                while (end < text.length && !text[end].isWhitespace()) end++
                if (end > start) {
                    markSelfEdit()
                    ic.setSelection(start, end)
                }
            }
        }
        "UNDO" -> {
            var handled = false
            if (undoStack.isNotEmpty()) {
                val op = undoStack.last()
                val canRevert = if (op.committed.isEmpty()) {
                    true
                } else {
                    runCatching { ic.getTextBeforeCursor(op.committed.length, 0)?.toString() }.getOrNull() == op.committed
                }
                if (canRevert) {
                    undoStack.removeLast()
                    redoStack.addLast(op)
                    if (redoStack.size > 50) redoStack.removeFirst()
                    markSelfEdit()
                    ic.withBatchEdit {
                    if (op.committed.isNotEmpty()) {
                        ic.deleteSurroundingText(op.committed.length, 0)
                        editorCache.onDeleteSurrounding(op.committed.length)
                    }
                    if (op.deletedBefore.isNotEmpty()) {
                        ic.commitText(op.deletedBefore, 1)
                        editorCache.onCommitText(op.deletedBefore)
                    }
                    }
                    markSelfEdit()
                    session.resetAll()
                    clearCandidates()
                    val cfg = configProvider()
                    if (!isPasswordProvider() && cfg.autoCap && shiftStateProvider() != 2) {
                        onShiftStateChange(if (shouldAutoCap()) 1 else 0)
                    }
                    handled = true
                } else {
                    undoStack.clear()
                    redoStack.clear()
                }
            }
            if (!handled && !ic.performContextMenuAction(android.R.id.undo)) {
                val now = SystemClock.uptimeMillis()
                val meta = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
                ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_Z, 0, meta))
                ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_Z, 0, meta))
            }
        }
        "REDO" -> {
            var handled = false
            if (redoStack.isNotEmpty()) {
                val op = redoStack.last()
                val canReapply = if (op.deletedBefore.isEmpty()) {
                    true
                } else {
                    runCatching { ic.getTextBeforeCursor(op.deletedBefore.length, 0)?.toString() }.getOrNull() == op.deletedBefore
                }
                if (canReapply) {
                    redoStack.removeLast()
                    undoStack.addLast(op)
                    if (undoStack.size > 50) undoStack.removeFirst()
                    markSelfEdit()
                    ic.withBatchEdit {
                    if (op.deletedBefore.isNotEmpty()) {
                        ic.deleteSurroundingText(op.deletedBefore.length, 0)
                        editorCache.onDeleteSurrounding(op.deletedBefore.length)
                    }
                    if (op.committed.isNotEmpty()) {
                        ic.commitText(op.committed, 1)
                        editorCache.onCommitText(op.committed)
                    }
                    }
                    markSelfEdit()
                    session.resetAll()
                    clearCandidates()
                    handled = true
                } else {
                    redoStack.clear()
                }
            }
            if (!handled && !ic.performContextMenuAction(android.R.id.redo)) {
                val now = SystemClock.uptimeMillis()
                val meta = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON or KeyEvent.META_SHIFT_ON
                ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_Z, 0, meta))
                ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_Z, 0, meta))
            }
        }
    }
}

internal fun TextInputProcessor.moveCursor(delta: Int) {
    if (delta == 0) return
    val ic = icProvider() ?: return
    pendingSmartSpace = false
    autoInsertedSpaceAfterPunct = false
    session.resetAll()
    clearCandidates()
    markSelfEdit()

    val keyCode = if (delta > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
    val steps = kotlin.math.abs(delta).coerceAtMost(8)
    val now = SystemClock.uptimeMillis()
    val flags = KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE
    for (i in 0 until steps) {
        val evTime = now + i
        ic.sendKeyEvent(KeyEvent(evTime, evTime, KeyEvent.ACTION_DOWN, keyCode, 0, 0, -1, 0, flags))
        ic.sendKeyEvent(KeyEvent(evTime, evTime, KeyEvent.ACTION_UP, keyCode, 0, 0, -1, 0, flags))
    }
    editorCache.invalidate()
}

internal fun TextInputProcessor.startSwipeWordDelete() {
    swipeDeletedWords.clear()
}

internal fun TextInputProcessor.swipeDeleteWordStep() {
    val ic = icProvider() ?: return
    session.resetAll()
    clearCandidates()
    val before = editorCache.getBefore(64, ic)
    if (before.isEmpty()) return
    var idx = before.length
    while (idx > 0 && before[idx - 1].isWhitespace()) idx--
    while (idx > 0 && !before[idx - 1].isWhitespace()) idx--
    val deleteLen = (before.length - idx).coerceAtLeast(1)
    val deletedSlice = before.substring((before.length - deleteLen).coerceAtLeast(0))
    markSelfEdit()
    ic.deleteSurroundingText(deleteLen, 0)
    editorCache.onDeleteSurrounding(deleteLen)
    swipeDeletedWords.addLast(deletedSlice)
    pushUndo(deletedSlice, "")
}

internal fun TextInputProcessor.swipeRestoreWordStep() {
    val last = if (swipeDeletedWords.isNotEmpty()) swipeDeletedWords.removeLast() else return
    val ic = icProvider() ?: return
    markSelfEdit()
    ic.commitText(last, 1)
    editorCache.onCommitText(last)
    if (undoStack.lastOrNull()?.deletedBefore == last && undoStack.lastOrNull()?.committed.isNullOrEmpty()) {
        undoStack.removeLast()
    }
}


internal inline fun InputConnection.withBatchEdit(block: InputConnection.() -> Unit) {
    beginBatchEdit()
    try {
        block()
    } finally {
        runCatching { endBatchEdit() }
    }
}
