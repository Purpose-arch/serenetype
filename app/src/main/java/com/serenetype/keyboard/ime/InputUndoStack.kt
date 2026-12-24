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


internal fun TextInputProcessor.handleBackspace() {
    val config = configProvider()
    hapticHelper.perform(config)
    val ic = icProvider() ?: return

    val glideFull = lastGlideFullCommitted
    if (glideFull != null) {
        lastGlideWord = null
        lastGlideFullCommitted = null
        val beforeGlide = if (editorCache.isValid) editorCache.getBefore(glideFull.length, ic) else runCatching { ic.getTextBeforeCursor(glideFull.length, 0)?.toString() }.getOrNull()
        if (beforeGlide == glideFull) {
            markSelfEdit()
            ic.deleteSurroundingText(glideFull.length, 0)
            editorCache.onDeleteSurrounding(glideFull.length)
            if (undoStack.lastOrNull()?.committed == glideFull) {
                undoStack.removeLast()
            }
            session.resetAll()
            clearCandidates()
            if (!isPasswordProvider() && config.autoCap && shouldAutoCap() && shiftStateProvider() == 0) {
                onShiftStateChange(1)
            }
            return
        }
    }

    val lc = session.lastCorrection
    if (lc != null) {
        val expectedSuffix = lc.correctedWord + lc.separator
        val before = if (editorCache.isValid) editorCache.getBefore(expectedSuffix.length, ic) else runCatching { ic.getTextBeforeCursor(expectedSuffix.length, 0)?.toString() }.getOrNull()
        if (before == expectedSuffix) {
            markSelfEdit()
            ic.withBatchEdit {
            ic.deleteSurroundingText(expectedSuffix.length, 0)
            ic.commitText(lc.originalWord, 1)
            }
            if (undoStack.lastOrNull()?.committed == expectedSuffix) {
                undoStack.removeLast()
            }
            editorCache.onDeleteSurrounding(expectedSuffix.length)
            editorCache.onCommitText(lc.originalWord)
            dictionary.suppressCorrection(lc.originalWord, config.activeLanguage, lc.correctedWord)
            session.restoreWord(lc.originalWord)
            session.lastCorrection = null
            if (config.candidateBarMode != CandidateBarMode.OFF) {
                hasCandidates = true
                onCandidatesChanged(listOf(lc.originalWord, lc.correctedWord))
            } else {
                refreshCandidates()
            }
            return
        }
        session.lastCorrection = null
    }

    pendingSmartSpace = false
    if (autoInsertedSpaceAfterPunct) {
        autoInsertedSpaceAfterPunct = false
        val prev = if (editorCache.isValid) editorCache.getBefore(2, ic) else runCatching { ic.getTextBeforeCursor(2, 0)?.toString() }.getOrNull()
        if (prev != null && prev.length == 2 && prev[0] == ' ') {
            markSelfEdit()
            ic.withBatchEdit {
            ic.deleteSurroundingText(2, 0)
            ic.commitText(prev[1].toString(), 1)
            }
            editorCache.onDeleteSurrounding(2)
            editorCache.onCommitText(prev[1].toString())
            if (undoStack.lastOrNull()?.committed == prev) {
                val last = undoStack.removeLast()
                undoStack.addLast(TextInputProcessor.UndoOp(last.deletedBefore, prev[1].toString()))
            }
            refreshCandidates()
            return
        }
    }
    val selected = runCatching { ic.getSelectedText(0) }.getOrNull()
    markSelfEdit()
    if (!selected.isNullOrEmpty()) {
        session.resetAll()
        clearCandidates()
        ic.commitText("", 1)
        editorCache.invalidate()
        pushUndo(selected.toString(), "")
    } else if (config.activeLanguage == "zh" && session.currentWord.isNotEmpty()) {
        session.dropLastChar()
        markSelfEdit()
        if (session.currentWord.isEmpty()) {
            ic.setComposingText("", 1)
            ic.finishComposingText()
        } else {
            ic.setComposingText(PinyinEngine.formatComposing(session.currentWord), 1)
        }
        refreshCandidates()
    } else {
        session.dropLastChar()
        refreshCandidates()
        val before = if (editorCache.isValid) {
            editorCache.getBefore(16, ic)
        } else {
            runCatching { ic.getTextBeforeCursor(16, 0)?.toString() }.getOrNull()
        }
        if (before == null || before.isNotEmpty()) {
            val deleteCount = if (!before.isNullOrEmpty()) lastGraphemeLength(before) else 1
            val deletedText = if (!before.isNullOrEmpty()) before.takeLast(deleteCount.coerceAtMost(before.length)) else ""
            if (deletedText.isNotEmpty() && deletedText[0].isLetter()) {
                touchBiasStore.revertLast()
            }
            ic.deleteSurroundingText(deleteCount, 0)
            editorCache.onDeleteSurrounding(deleteCount)
            if (deletedText.isNotEmpty()) pushUndo(deletedText, "")
        }
    }
    val shift = shiftStateProvider()
    if (!isPasswordProvider() && config.autoCap && shouldAutoCap() && shift == 0) {
        onShiftStateChange(1)
    } else if (!config.autoCap && shift == 1) {
        onShiftStateChange(0)
    }
}

internal fun TextInputProcessor.handleDeleteWord() {
    lastGlideWord = null
    lastGlideFullCommitted = null
    val config = configProvider()
    hapticHelper.perform(config)
    session.resetAll()
    clearCandidates()
    val ic = icProvider() ?: return
    val before = if (editorCache.isValid) editorCache.getBefore(64, ic) else runCatching { ic.getTextBeforeCursor(64, 0)?.toString() }.getOrNull()
    if (before.isNullOrEmpty()) return
    var idx = before.length
    while (idx > 0 && before[idx - 1].isWhitespace()) idx--
    val wordEnd = idx
    while (idx > 0 && !before[idx - 1].isWhitespace()) idx--
    val deletedWord = before.substring(idx, wordEnd).trim()
    if (deletedWord.length >= 2) {
        dictionary.rejectWord(deletedWord, config.activeLanguage)
    }
    val deleteLen = (before.length - idx).coerceAtLeast(1)
    val deletedSlice = before.substring((before.length - deleteLen).coerceAtLeast(0))
    markSelfEdit()
    ic.deleteSurroundingText(deleteLen, 0)
    editorCache.onDeleteSurrounding(deleteLen)
    pushUndo(deletedSlice, "")
    if (!isPasswordProvider() && config.autoCap && shouldAutoCap() && shiftStateProvider() == 0) {
        onShiftStateChange(1)
    }
}

internal fun TextInputProcessor.handleSpaceInput() {
    lastGlideWord = null
    lastGlideFullCommitted = null
    pendingSmartSpace = false
    autoInsertedSpaceAfterPunct = false
    val config = configProvider()
    hapticHelper.perform(config)
    val ic = icProvider() ?: return
    val now = SystemClock.uptimeMillis()
    val isPassword = isPasswordProvider()

    if (!isPassword && config.activeLanguage == "zh" && session.currentWord.isNotEmpty()) {
        val topHanzi = dictionary.suggestPinyin(session.currentWord, maxResults = 1).firstOrNull() ?: session.currentWord
        markSelfEdit()
        ic.commitText(topHanzi, 1)
        editorCache.onCommitText(topHanzi)
        pushUndo("", topHanzi)
        session.finishWord(topHanzi, "")
        clearCandidates()
        lastSpaceTime = now
        return
    }
    val needBefore = !isPassword && (
        config.doubleSpacePeriod ||
            (config.textExpanderEnabled && config.textSnippets.isNotEmpty()) ||
            (!isNoSuggestionsProvider() && config.autocorrectEnabled)
        )
    val before = if (needBefore) {
        if (editorCache.isValid) {
            editorCache.getBefore(64, ic)
        } else {
            runCatching { ic.getTextBeforeCursor(64, 0)?.toString() }.getOrNull() ?: ""
        }
    } else ""

    val prevForDot = if (before.length >= 2 && before.endsWith(" ")) before[before.length - 2] else '\u0000'
    if (!isPassword &&
        config.doubleSpacePeriod &&
        now - lastSpaceTime < 650L &&
        before.length >= 2 &&
        before.endsWith(" ") &&
        !prevForDot.isWhitespace() &&
        prevForDot !in charArrayOf('.', ',', '!', '?', ';', ':', '-', '。', '，', '؟', '।')
    ) {
        val dotStr = when (config.activeLanguage) {
            "zh" -> "。"
            "hi" -> "। "
            else -> ". "
        }
        session.lastCorrection = null
        session.finishWord(null)
        markSelfEdit()
        ic.withBatchEdit {
        ic.deleteSurroundingText(1, 0)
        ic.commitText(dotStr, 1)
        }
        editorCache.onDeleteSurrounding(1)
        editorCache.onCommitText(dotStr)
        pushUndo(" ", dotStr)
        if (config.autoCap && config.activeLanguage !in setOf("ar", "hi", "zh") && shiftStateProvider() != 2) {
            onShiftStateChange(1)
        }
        if (config.candidateBarMode == CandidateBarMode.SEPARATE || config.candidateBarMode == CandidateBarMode.INLINE) {
            refreshCandidates()
        }
    } else {
        commitWithAutocorrect(" ", config, prefetchedBefore = before)
        if (!isPassword && config.autoCap && shiftStateProvider() != 2 && shouldAutoCap()) {
            onShiftStateChange(1)
        }
        if (config.candidateBarMode == CandidateBarMode.SEPARATE || config.candidateBarMode == CandidateBarMode.INLINE) {
            refreshCandidates()
        }
    }
    lastSpaceTime = now
}

internal fun TextInputProcessor.pushUndo(deletedBefore: String, committed: String) {
    markSelfEdit()
    if (isPasswordProvider()) return
    if (deletedBefore.isEmpty() && committed.isEmpty()) return
    redoStack.clear()
    undoStack.addLast(TextInputProcessor.UndoOp(deletedBefore, committed))
    if (undoStack.size > 50) {
        undoStack.removeFirst()
    }
}

internal fun TextInputProcessor.lastGraphemeLength(text: String): Int {
    if (text.length <= 1) return 1
    return synchronized(graphemeIteratorLock) {
        val currentLocale = java.util.Locale.getDefault()
        val existing = graphemeIterator
        val iter = if (existing == null || graphemeIteratorLocale != currentLocale) {
            graphemeIteratorLocale = currentLocale
            BreakIterator.getCharacterInstance(currentLocale).also { graphemeIterator = it }
        } else {
            existing
        }
        iter.setText(text)
        val end = iter.last()
        val prev = iter.previous()
        if (prev != BreakIterator.DONE && end > prev) end - prev else 1
    }
}

