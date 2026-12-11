package com.serenetype.keyboard.ime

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

internal class TextInputProcessor(
    private val scope: CoroutineScope,
    private val dictionary: DictionaryEngine,
    private val touchBiasStore: TouchBiasStore,
    private val hapticHelper: HapticHelper,
    private val clipboardHistoryManager: ClipboardHistoryManager,
    private val icProvider: () -> InputConnection?,
    private val editorInfoProvider: () -> EditorInfo?,
    private val configProvider: () -> KeyboardConfig,
    private val isPasswordProvider: () -> Boolean,
    private val isNoSuggestionsProvider: () -> Boolean,
    private val isIncognitoProvider: () -> Boolean = { false },
    private val hasSelectionProvider: () -> Boolean,
    private val onClearSelection: () -> Unit,
    private val shiftStateProvider: () -> Int,
    private val onShiftStateChange: (Int) -> Unit,
    private val onCandidatesChanged: (List<String>) -> Unit,
    private val instantEndCharsProvider: () -> Set<Char>
) {
    private data class UndoOp(val deletedBefore: String, val committed: String)

    private val session = ComposingSession()
    private val editorCache = EditorWindowCache()
    private val undoStack = ArrayDeque<UndoOp>()
    private val redoStack = ArrayDeque<UndoOp>()
    private val swipeDeletedWords = ArrayDeque<String>()
    private val graphemeIterator by lazy { BreakIterator.getCharacterInstance() }
    private var pendingSmartSpace = false
    private var autoInsertedSpaceAfterPunct = false
    private var lastGlideWord: String? = null
    private var lastGlideFullCommitted: String? = null

    private var lastSelfEditUptimeMs: Long = 0L
    private var lastSpaceTime = 0L
    private var candidateJob: Job? = null
    private var candidateGen: Long = 0L
    private var hasCandidates: Boolean = false

    private var cachedPriorsWord: String = ""
    private var cachedPriorsLang: String = ""
    private var cachedPriorsMap: Map<Char, Float> = emptyMap()
    private var keyCentersMap: Map<Char, Pair<Float, Float>> = emptyMap()
    private var avgKeyWidthPx: Float = 0f

    fun markSelfEdit() {
        lastSelfEditUptimeMs = SystemClock.uptimeMillis()
    }

    fun isExternalSelectionMove(newSelStart: Int = -1, newSelEnd: Int = -1): Boolean {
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

    fun updateGeometry(centers: Map<Char, Pair<Float, Float>>, avgW: Float) {
        keyCentersMap = centers
        avgKeyWidthPx = avgW
    }

    fun getNextCharPriors(): Map<Char, Float> {
        val word = session.currentWord
        val cfg = configProvider()
        val lang = cfg.activeLanguage
        return if (!dictionary.isLoaded || cfg.smartTapMode == SmartTapMode.OFF || isPasswordProvider() || word.isEmpty()) {
            emptyMap()
        } else if (word == cachedPriorsWord && lang == cachedPriorsLang) {
            cachedPriorsMap
        } else {
            dictionary.getNextCharPriors(word, lang).also {
                cachedPriorsWord = word
                cachedPriorsLang = lang
                cachedPriorsMap = it
            }
        }
    }

    fun clearCandidates() {
        candidateJob?.cancel()
        candidateGen++
        if (hasCandidates) {
            hasCandidates = false
            onCandidatesChanged(emptyList())
        }
    }

    fun cancelCandidateJob() {
        candidateJob?.cancel()
    }

    fun resetSession(clearUndo: Boolean = false) {
        session.resetAll()
        pendingSmartSpace = false
        autoInsertedSpaceAfterPunct = false
        lastGlideWord = null
        lastGlideFullCommitted = null
        if (clearUndo) {
            editorCache.invalidate()
            undoStack.clear()
            redoStack.clear()
            swipeDeletedWords.clear()
        }
        cachedPriorsWord = ""
        clearCandidates()
    }

    fun syncContextFromCursor() {
        if (isPasswordProvider() || isNoSuggestionsProvider()) return
        val ic = icProvider() ?: return
        editorCache.syncFromConnection(ic)
        val before = editorCache.getBefore(48, ic)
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

    fun onExternalSelectionMoved(newSelStart: Int = -1, newSelEnd: Int = -1) {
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

    fun onWordFinishedByExternal(commitEmoji: String? = null) {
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
                ic.beginBatchEdit()
                ic.finishComposingText()
                ic.commitText(commitEmoji, 1)
                ic.endBatchEdit()
                pushUndo("", commitEmoji)
            }
        }
    }

    fun onPasteText(text: String, isSensitive: Boolean = false) {
        session.resetAll()
        pendingSmartSpace = false
        autoInsertedSpaceAfterPunct = false
        lastGlideWord = null
        lastGlideFullCommitted = null
        clearCandidates()
        icProvider()?.let { ic ->
            markSelfEdit()
            ic.commitText(text, 1)
            editorCache.invalidate()
            if (!isSensitive) pushUndo("", text)
        }
    }

    fun shouldAutoCap(): Boolean {
        if (isPasswordProvider() || isNoSuggestionsProvider()) return false
        if (configProvider().activeLanguage in setOf("ar", "hi", "zh")) return false
        val ic = icProvider() ?: return false
        val info = editorInfoProvider() ?: return false
        if (info.inputType == InputType.TYPE_NULL) return false
        val inputClass = info.inputType and InputType.TYPE_MASK_CLASS
        if (inputClass == InputType.TYPE_CLASS_NUMBER || inputClass == InputType.TYPE_CLASS_PHONE) return false
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        if (variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS ||
            variation == InputType.TYPE_TEXT_VARIATION_URI
        ) return false
        val imeCaps = runCatching { ic.getCursorCapsMode(info.inputType) != 0 }.getOrDefault(false)
        if (imeCaps) return true
        val before = runCatching { ic.getTextBeforeCursor(32, 0)?.toString() }.getOrNull()
            ?: editorCache.getBefore(32, ic)
        if (before.isEmpty() || before.endsWith('\n')) return true
        val trimmed = before.trimEnd()
        if (trimmed.isEmpty()) return true
        val last = trimmed.last()
        if ((last == '.' || last == '!' || last == '?') &&
            (before.last().isWhitespace() || pendingSmartSpace)
        ) {
            return true
        }
        return false
    }

    fun refreshCandidates() {
        candidateJob?.cancel()
        val gen = ++candidateGen
        val cfg = configProvider()
        if (isPasswordProvider() || isNoSuggestionsProvider() || cfg.candidateBarMode == CandidateBarMode.OFF) {
            if (hasCandidates) {
                hasCandidates = false
                onCandidatesChanged(emptyList())
            }
            return
        }
        val word = session.currentWord
        val p1 = session.prevWord1
        val p2 = session.prevWord2
        val lang = cfg.activeLanguage
        if (word.isEmpty()) {
            val ic = icProvider()
            val beforeCursor = if (ic != null) editorCache.getBefore(40, ic) else ""
            val mathEval = InlineMathEvaluator.evaluateBeforeCursor(beforeCursor)
            if (mathEval != null) {
                val mathChip = InlineMathEvaluator.formatCandidateChip(mathEval.second)
                hasCandidates = true
                onCandidatesChanged(listOf(mathChip))
                return
            }
            if (cfg.candidateBarMode == CandidateBarMode.DYNAMIC) {
                if (hasCandidates) {
                    hasCandidates = false
                    onCandidatesChanged(emptyList())
                }
                return
            }
            candidateJob = scope.launch {
                val res = withContext(Dispatchers.Default) {
                    val next = if (p1.isNotEmpty()) {
                        dictionary.suggestNextWords(lang = lang, prevWord1 = p1, prevWord2 = p2, maxResults = 3)
                    } else emptyList()
                    if (next.isNotEmpty()) next else dictionary.suggestStarterWords(lang = lang, maxResults = 3)
                }
                if (gen == candidateGen) {
                    hasCandidates = res.isNotEmpty()
                    onCandidatesChanged(res)
                }
            }
            return
        }
        if (lang == "zh") {
            candidateJob = scope.launch {
                val res = withContext(Dispatchers.Default) {
                    dictionary.suggestPinyin(word, maxResults = 8)
                }
                if (gen == candidateGen) {
                    hasCandidates = res.isNotEmpty()
                    onCandidatesChanged(res)
                }
            }
            return
        }
        val touches = if (session.touchPoints.isNotEmpty()) session.touchPoints.toList() else emptyList()
        val centers = keyCentersMap
        val avgW = avgKeyWidthPx
        candidateJob = scope.launch {
            val res = withContext(Dispatchers.Default) {
                val secLang = if (cfg.bilingualSuggestionsEnabled && cfg.enabledLanguages.size >= 2) {
                    cfg.enabledLanguages.firstOrNull { it != lang }
                } else null
                val base = dictionary.suggestCandidates(
                    word = word,
                    lang = lang,
                    prevWord1 = p1,
                    prevWord2 = p2,
                    touchPoints = touches,
                    keyCenters = centers,
                    avgKeyWidthPx = avgW,
                    maxResults = 3,
                    secondaryLang = secLang,
                    keyBiasX = touchBiasStore::getX,
                    keyBiasY = touchBiasStore::getY,
                )
                val emoji = if (word.length >= 3) EmojiSearchIndex.matchExactKeyword(word) else null
                if (emoji != null && emoji !in base) {
                    (base.take(2) + emoji)
                } else base
            }
            if (gen == candidateGen) {
                hasCandidates = res.isNotEmpty()
                onCandidatesChanged(res)
            }
        }
    }

    fun tryCycleSelectedCase(): Boolean {
        val ic = icProvider() ?: return false
        val selected = runCatching { ic.getSelectedText(0)?.toString() }.getOrNull()
        if (selected.isNullOrEmpty()) return false
        val cycled = TextCaseHelper.cycleCase(selected)
        if (cycled == selected) return false
        val extracted = runCatching { ic.getExtractedText(ExtractedTextRequest(), 0) }.getOrNull()
        val selStart = if (extracted != null && extracted.selectionStart >= 0 && extracted.selectionEnd >= 0) {
            minOf(extracted.selectionStart, extracted.selectionEnd)
        } else -1
        markSelfEdit()
        ic.beginBatchEdit()
        ic.commitText(cycled, 1)
        if (selStart >= 0) {
            ic.setSelection(selStart, selStart + cycled.length)
        }
        ic.endBatchEdit()
        editorCache.invalidate()
        pushUndo(selected, cycled)
        return true
    }

    fun handleCandidateClick(cand: String) {
        val cfg = configProvider()
        hapticHelper.perform(cfg)
        val ic = icProvider() ?: return
        val mathResult = InlineMathEvaluator.parseCandidateResult(cand)
        if (mathResult != null) {
            val before = runCatching { ic.getTextBeforeCursor(40, 0)?.toString() }.getOrNull().orEmpty()
            val eval = InlineMathEvaluator.evaluateBeforeCursor(before)
            if (eval != null) {
                markSelfEdit()
                ic.beginBatchEdit()
                ic.deleteSurroundingText(eval.first.length, 0)
                ic.commitText(eval.second, 1)
                ic.endBatchEdit()
                editorCache.onDeleteSurrounding(eval.first.length)
                editorCache.onCommitText(eval.second)
                pushUndo(eval.first, eval.second)
                clearCandidates()
                return
            }
        }
        val cur = session.currentWord
        val glideWord = lastGlideWord
        lastGlideWord = null
        lastGlideFullCommitted = null
        markSelfEdit()
        ic.beginBatchEdit()
        var deletedCur = ""
        val isZh = cfg.activeLanguage == "zh"
        if (isZh) {
            ic.finishComposingText()
            if (cur.isNotEmpty()) {
                val compLen = PinyinEngine.formatComposing(cur).length
                val before = runCatching { ic.getTextBeforeCursor(compLen, 0)?.toString() }.getOrNull()
                if (before != null && before.replace("'", "").equals(cur, ignoreCase = true)) {
                    ic.deleteSurroundingText(before.length, 0)
                    deletedCur = before
                }
            }
        } else if (cur.isNotEmpty()) {
            val before = runCatching { ic.getTextBeforeCursor(cur.length, 0)?.toString() }.getOrNull()
            if (before != null && before.equals(cur, ignoreCase = true)) {
                ic.deleteSurroundingText(cur.length, 0)
                deletedCur = before
            }
        } else if (!glideWord.isNullOrEmpty()) {
            val before = runCatching { ic.getTextBeforeCursor(glideWord.length, 0)?.toString() }.getOrNull()
            if (before != null && before == glideWord) {
                ic.deleteSurroundingText(glideWord.length, 0)
                deletedCur = before
            }
        }
        val commitStr = if (isZh) cand else "$cand "
        ic.commitText(commitStr, 1)
        ic.endBatchEdit()
        if (deletedCur.isNotEmpty()) editorCache.onDeleteSurrounding(deletedCur.length)
        editorCache.onCommitText(commitStr)
        pushUndo(deletedCur, commitStr)
        if (!isPasswordProvider() && !isIncognitoProvider()) {
            dictionary.learnWord(cand, cfg.activeLanguage, prevWord1 = session.prevWord1, prevWord2 = session.prevWord2)
        }
        session.finishWord(cand, if (isZh) "" else " ")
        session.lastCorrection = null
        if (cfg.candidateBarMode == CandidateBarMode.SEPARATE || cfg.candidateBarMode == CandidateBarMode.INLINE) {
            refreshCandidates()
        } else {
            clearCandidates()
        }
        if (!isPasswordProvider() && cfg.autoCap && shiftStateProvider() != 2 && shouldAutoCap()) {
            onShiftStateChange(1)
        }
    }

    fun handleCharInput(ch: String, touchX: Float?, touchY: Float?) {
        lastGlideWord = null
        lastGlideFullCommitted = null
        val config = configProvider()
        hapticHelper.perform(config)
        val isPassword = isPasswordProvider()
        val isSeparator = ch.length == 1 && when (ch[0]) {
            ',', '.', '!', '?', ';', ':', '，', '。', '？', '！', '、', '،', '؟', '؛', '।' -> true
            else -> false
        }
        if (isSeparator) {
            var prefetched: String? = null
            val endChars = instantEndCharsProvider()
            val sepLast = ch.lastOrNull()
            if (!isPassword && config.textExpanderEnabled && sepLast != null &&
                (sepLast in endChars || sepLast.lowercaseChar() in endChars)
            ) {
                val ic = icProvider()
                val before = if (ic != null) runCatching { ic.getTextBeforeCursor(64, 0)?.toString() }.getOrNull() ?: "" else ""
                prefetched = before
                val combined = before + ch
                val matched = config.textSnippets.firstOrNull { s ->
                    !s.requireSpace && s.trigger.isNotEmpty() &&
                        (combined.endsWith(s.trigger) || (s.trigger == s.trigger.lowercase() && combined.endsWith(s.trigger, ignoreCase = true))) &&
                        (combined.length == s.trigger.length || !combined[combined.length - s.trigger.length - 1].isLetterOrDigit())
                }
                if (matched != null && ic != null) {
                    val deleteBefore = (matched.trigger.length - ch.length).coerceAtLeast(0)
                    val deletedText = if (deleteBefore > 0) before.takeLast(deleteBefore) else ""
                    markSelfEdit()
                    ic.beginBatchEdit()
                    if (deleteBefore > 0) ic.deleteSurroundingText(deleteBefore, 0)
                    ic.commitText(matched.expansion, 1)
                    ic.endBatchEdit()
                    if (deleteBefore > 0) editorCache.onDeleteSurrounding(deleteBefore)
                    editorCache.onCommitText(matched.expansion)
                    pushUndo(deletedText, matched.expansion)
                    session.finishWord(null)
                    session.lastCorrection = null
                    clearCandidates()
                    if (config.autoCap && (ch == "." || ch == "!" || ch == "?") && shiftStateProvider() == 0 && shouldAutoCap()) {
                        onShiftStateChange(1)
                    }
                    return
                }
            }
            if (!isPassword && config.smartPunctuation && session.currentWord.isEmpty()) {
                val ic = icProvider()
                val beforePunct = prefetched ?: (if (ic != null) runCatching { ic.getTextBeforeCursor(4, 0)?.toString() }.getOrNull() else null)
                if (ic != null && beforePunct != null && beforePunct.length >= 2 && beforePunct.last() == ' ') {
                    val prevCh = beforePunct[beforePunct.length - 2]
                    if (prevCh.isLetterOrDigit() || prevCh in charArrayOf(')', '"', '»', '’')) {
                        markSelfEdit()
                        ic.deleteSurroundingText(1, 0)
                        editorCache.onDeleteSurrounding(1)
                        prefetched = beforePunct.dropLast(1)
                    }
                }
            }
            commitWithAutocorrect(ch, config, prefetchedBefore = prefetched)
            if (!isPassword && config.smartPunctuation && config.activeLanguage != "zh") {
                pendingSmartSpace = true
            }
            autoInsertedSpaceAfterPunct = false
            if (!isPassword && config.autoCap && config.activeLanguage !in setOf("ar", "hi", "zh") &&
                (ch == "." || ch == "!" || ch == "?" || ch == "؟" || ch == "।") && shiftStateProvider() != 2
            ) {
                if (config.smartPunctuation || shouldAutoCap()) {
                    onShiftStateChange(1)
                }
            } else if (shiftStateProvider() == 1) {
                onShiftStateChange(0)
            }
            return
        }

        session.lastCorrection = null
        val shift = shiftStateProvider()
        val out = if (shift > 0) ch.uppercase() else ch
        if (!isPassword && config.activeLanguage == "zh" && out.length == 1 && out[0] in 'a'..'z') {
            session.appendChar(out[0], touchX, touchY)
            icProvider()?.let { ic ->
                markSelfEdit()
                val composing = PinyinEngine.formatComposing(session.currentWord)
                ic.setComposingText(composing, 1)
                onClearSelection()
            }
            refreshCandidates()
            if (shift == 1) onShiftStateChange(0)
            return
        }
        if (config.activeLanguage == "zh" && session.currentWord.isNotEmpty()) {
            val topHanzi = dictionary.suggestPinyin(session.currentWord, maxResults = 1).firstOrNull() ?: session.currentWord
            icProvider()?.let { ic ->
                markSelfEdit()
                ic.commitText(topHanzi, 1)
                editorCache.onCommitText(topHanzi)
                pushUndo("", topHanzi)
            }
            session.finishWord(topHanzi, "")
            clearCandidates()
        }
        var insertedSmartSpace = false
        var prefetchedBefore: String? = null
        val endChars = instantEndCharsProvider()
        val outLast = out.lastOrNull()
        val mightExpandInstant = !isPassword && config.textExpanderEnabled && outLast != null &&
            (outLast in endChars || outLast.lowercaseChar() in endChars)
        val mightSmartSpace = pendingSmartSpace && !isPassword && config.smartPunctuation &&
            out.isNotEmpty() && out[0].isLetterOrDigit()

        icProvider()?.let { ic ->
            markSelfEdit()
            val replacedSelection = if (hasSelectionProvider() && !isPassword) {
                runCatching { ic.getSelectedText(0)?.toString() }.getOrNull().orEmpty()
            } else ""
            if ((mightSmartSpace && replacedSelection.isEmpty()) || mightExpandInstant) {
                val fetchLen = if (mightExpandInstant) 64 else 2
                prefetchedBefore = runCatching { ic.getTextBeforeCursor(fetchLen, 0)?.toString() }.getOrNull()
            }
            if (mightSmartSpace && replacedSelection.isEmpty()) {
                val prev = prefetchedBefore
                if (!prev.isNullOrEmpty() && prev.last() in charArrayOf(',', '.', '!', '?', ';', ':')) {
                    insertedSmartSpace = true
                }
            }
            pendingSmartSpace = false
            val committedStr = if (insertedSmartSpace) " $out" else out
            ic.commitText(committedStr, 1)
            if (replacedSelection.isNotEmpty()) {
                editorCache.invalidate()
            } else {
                editorCache.onCommitText(committedStr)
            }
            onClearSelection()
            pushUndo(replacedSelection, committedStr)
            if (prefetchedBefore != null) {
                prefetchedBefore += committedStr
            }
        }
        autoInsertedSpaceAfterPunct = insertedSmartSpace
        val isSingleWordChar = out.length == 1 && (
            out[0].isLetter() ||
                Character.getType(out[0]).let { it == Character.NON_SPACING_MARK.toInt() || it == Character.COMBINING_SPACING_MARK.toInt() } ||
                ((out[0] == '\'' || out[0] == '’') && session.currentWord.isNotEmpty())
            )
        if (isSingleWordChar) {
            session.appendChar(out[0], touchX, touchY)
        } else if (out.length > 1 && out.all { isContextWordChar(it) }) {
            for (c in out) session.appendChar(c, touchX, touchY)
        } else {
            session.finishWord(null)
        }
        refreshCandidates()

        val expanded = if (mightExpandInstant) {
            checkInstantTextExpansion(config, prefetchedBefore)
        } else false
        if (expanded && config.autoCap && shift != 2 && shouldAutoCap()) {
            onShiftStateChange(1)
        } else if (shift == 1) {
            onShiftStateChange(0)
        }
    }



    private fun applyJointPhraseFixIfNeeded(
        ic: InputConnection,
        prevOriginalCase: String,
        prevCandidates: List<Pair<String, Int>>,
        currWord: String,
        currCandidates: List<Pair<String, Int>>,
        earlierWord: String?,
        lang: String,
        autocorrectMode: com.serenetype.keyboard.data.AutocorrectMode,
    ): String? {
        if (prevOriginalCase.isBlank() || prevCandidates.isEmpty() || currCandidates.isEmpty()) return null
        if (isPasswordProvider() || isNoSuggestionsProvider()) return null
        val joint = dictionary.decodeJointPhrase(
            prevWordCommitted = prevOriginalCase,
            prevCandidates = prevCandidates,
            currWordTyped = currWord,
            currCandidates = currCandidates,
            earlierWord = earlierWord,
            lang = lang,
            autocorrectMode = autocorrectMode,
        ) ?: return null
        val before = runCatching { ic.getTextBeforeCursor(80, 0)?.toString() }.getOrNull() ?: return null
        val expectedSuffix = "$prevOriginalCase $currWord"
        val idx = before.lastIndexOf(expectedSuffix, ignoreCase = true)
        if (idx < 0) return null
        val tailAfter = before.substring(idx + expectedSuffix.length)
        if (tailAfter.length > 2) return null
        val deleteCount = before.length - idx
        val replacement = "${joint.prevWord} ${joint.currWord}$tailAfter"
        markSelfEdit()
        ic.beginBatchEdit()
        ic.deleteSurroundingText(deleteCount, 0)
        ic.commitText(replacement, 1)
        ic.endBatchEdit()
        editorCache.invalidate()
        return joint.currWord
    }

    private fun applyRetroactiveFixIfNeeded(
        ic: InputConnection,
        prevWord: String?,
        currentWord: String,
        earlierWord: String?,
        lang: String
    ) {
        if (prevWord.isNullOrBlank() || isPasswordProvider() || isNoSuggestionsProvider()) return
        val fixedPrev = dictionary.checkRetroactiveCorrection(
            prevWord = prevWord,
            currentWord = currentWord,
            earlierWord = earlierWord,
            lang = lang
        ) ?: return
        if (fixedPrev == prevWord) return
        val before = runCatching { ic.getTextBeforeCursor(80, 0)?.toString() }.getOrNull() ?: return
        val expectedSuffix = "$prevWord $currentWord"
        val idx = before.lastIndexOf(expectedSuffix, ignoreCase = true)
        if (idx < 0) return
        val tailAfter = before.substring(idx + expectedSuffix.length)
        if (tailAfter.length > 2) return
        val deleteCount = before.length - idx
        val replacement = "$fixedPrev $currentWord$tailAfter"
        markSelfEdit()
        ic.beginBatchEdit()
        ic.deleteSurroundingText(deleteCount, 0)
        ic.commitText(replacement, 1)
        ic.endBatchEdit()
        editorCache.invalidate()
    }

    fun handleGlideSwipe(
        points: List<GlidePoint>,
        keyGeometries: Map<Char, KeyGeometry>,
        avgKeyWidthPx: Float
    ) {
        if (isPasswordProvider() || isNoSuggestionsProvider()) return
        if (points.size < 2 || keyGeometries.isEmpty() || avgKeyWidthPx <= 1f) return
        val cfg = configProvider()
        if (!cfg.glideTypingEnabled) return
        val lang = cfg.activeLanguage
        if (lang == "zh") return

        if (session.currentWord.isNotEmpty()) {
            onWordFinishedByExternal()
        }
        val shift = shiftStateProvider()
        val p1 = session.prevWord1
        val p2 = session.prevWord2

        scope.launch {
            val (rawCands, glideBeam) = withContext(Dispatchers.Default) {
                dictionary.decodeGlideBeam(
                    rawPoints = points,
                    keyGeometries = keyGeometries,
                    avgKeyWidthPx = avgKeyWidthPx,
                    lang = lang,
                    prevWord1 = p1,
                    prevWord2 = p2,
                    secondaryLanguages = cfg.enabledLanguages,
                    limit = 5,
                    keyBiasX = touchBiasStore::getX,
                    keyBiasY = touchBiasStore::getY,
                )
            }
            if (rawCands.isEmpty()) return@launch
            val ic = icProvider() ?: return@launch
            val autoCapNow = !isPasswordProvider() && cfg.autoCap && shouldAutoCap()
            val casedCands = rawCands.map { w ->
                when {
                    shift == 2 -> w.uppercase()
                    shift == 1 || autoCapNow -> w.lowercase().replaceFirstChar { it.uppercase() }
                    else -> w
                }
            }
            val topWord = casedCands.first()
            val before = runCatching { ic.getTextBeforeCursor(2, 0)?.toString() }.getOrNull().orEmpty()
            val needsLeadingSpace = before.isNotEmpty() &&
                !before.last().isWhitespace() &&
                before.last() !in charArrayOf('(', '\"', '«', '\n', '\'')
            val committed = if (needsLeadingSpace) " $topWord" else topWord

            markSelfEdit()
            ic.beginBatchEdit()
            ic.finishComposingText()
            ic.commitText(committed, 1)
            ic.endBatchEdit()
            onClearSelection()
            editorCache.onCommitText(committed)
            pushUndo("", committed)
            var finalTopWord = topWord
            val jointFixed = applyJointPhraseFixIfNeeded(
                ic = ic,
                prevOriginalCase = session.prevWordOriginalCase,
                prevCandidates = session.prevWordCandidates,
                currWord = topWord,
                currCandidates = glideBeam,
                earlierWord = p2,
                lang = lang,
                autocorrectMode = cfg.autocorrectMode,
            )
            if (jointFixed != null) {
                finalTopWord = jointFixed
            } else {
                applyRetroactiveFixIfNeeded(ic, prevWord = p1, currentWord = topWord, earlierWord = p2, lang = lang)
            }
            lastGlideWord = finalTopWord
            lastGlideFullCommitted = if (needsLeadingSpace) " $finalTopWord" else finalTopWord
            pendingSmartSpace = false
            autoInsertedSpaceAfterPunct = false

            if (!isPasswordProvider() && !isIncognitoProvider()) {
                dictionary.learnWord(finalTopWord, lang, prevWord1 = p1, prevWord2 = p2)
            }
            session.finishWord(finalTopWord, "", beamCandidates = glideBeam)
            if (cfg.candidateBarMode != CandidateBarMode.OFF) {
                val stripCands = casedCands.take(3)
                hasCandidates = stripCands.isNotEmpty()
                onCandidatesChanged(stripCands)
            }
            if (shift == 1) {
                onShiftStateChange(0)
            }
            hapticHelper.perform(cfg, isLightTick = true)
        }
    }

    fun handleBackspace() {
        val config = configProvider()
        hapticHelper.perform(config)
        val ic = icProvider() ?: return

        val glideFull = lastGlideFullCommitted
        if (glideFull != null) {
            lastGlideWord = null
            lastGlideFullCommitted = null
            val beforeGlide = runCatching { ic.getTextBeforeCursor(glideFull.length, 0)?.toString() }.getOrNull()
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
            val before = runCatching { ic.getTextBeforeCursor(expectedSuffix.length, 0)?.toString() }.getOrNull()
            if (before == expectedSuffix) {
                markSelfEdit()
                ic.beginBatchEdit()
                ic.deleteSurroundingText(expectedSuffix.length, 0)
                ic.commitText(lc.originalWord, 1)
                ic.endBatchEdit()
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
            val prev = runCatching { ic.getTextBeforeCursor(2, 0)?.toString() }.getOrNull()
            if (prev != null && prev.length == 2 && prev[0] == ' ') {
                markSelfEdit()
                ic.beginBatchEdit()
                ic.deleteSurroundingText(2, 0)
                ic.commitText(prev[1].toString(), 1)
                ic.endBatchEdit()
                editorCache.onDeleteSurrounding(2)
                editorCache.onCommitText(prev[1].toString())
                if (undoStack.lastOrNull()?.committed == prev) {
                    val last = undoStack.removeLast()
                    undoStack.addLast(UndoOp(last.deletedBefore, prev[1].toString()))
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

    fun handleDeleteWord() {
        lastGlideWord = null
        lastGlideFullCommitted = null
        val config = configProvider()
        hapticHelper.perform(config)
        session.resetAll()
        clearCandidates()
        val ic = icProvider() ?: return
        val before = runCatching { ic.getTextBeforeCursor(64, 0)?.toString() }.getOrNull()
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

    fun handleSpaceInput() {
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
            ic.beginBatchEdit()
            ic.deleteSurroundingText(1, 0)
            ic.commitText(dotStr, 1)
            ic.endBatchEdit()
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

    fun commitBeforeEnter() {
        val config = configProvider()
        if (config.activeLanguage == "zh" && session.currentWord.isNotEmpty()) {
            val raw = session.currentWord
            icProvider()?.let { ic ->
                markSelfEdit()
                ic.beginBatchEdit()
                ic.commitText(raw, 1)
                ic.endBatchEdit()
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

    fun handleEnterAction() {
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


    fun handleTextEditCommand(cmd: TextEditCommand, select: Boolean) {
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

    fun handleTopAction(actionId: String) {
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
                        ic.beginBatchEdit()
                        if (op.committed.isNotEmpty()) {
                            ic.deleteSurroundingText(op.committed.length, 0)
                            editorCache.onDeleteSurrounding(op.committed.length)
                        }
                        if (op.deletedBefore.isNotEmpty()) {
                            ic.commitText(op.deletedBefore, 1)
                            editorCache.onCommitText(op.deletedBefore)
                        }
                        ic.endBatchEdit()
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
                        ic.beginBatchEdit()
                        if (op.deletedBefore.isNotEmpty()) {
                            ic.deleteSurroundingText(op.deletedBefore.length, 0)
                            editorCache.onDeleteSurrounding(op.deletedBefore.length)
                        }
                        if (op.committed.isNotEmpty()) {
                            ic.commitText(op.committed, 1)
                            editorCache.onCommitText(op.committed)
                        }
                        ic.endBatchEdit()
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

    fun moveCursor(delta: Int) {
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

    fun startSwipeWordDelete() {
        swipeDeletedWords.clear()
    }

    fun swipeDeleteWordStep() {
        val ic = icProvider() ?: return
        session.resetAll()
        clearCandidates()
        val before = runCatching { ic.getTextBeforeCursor(64, 0)?.toString() }.getOrNull()
        if (before.isNullOrEmpty()) return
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

    fun swipeRestoreWordStep() {
        val last = if (swipeDeletedWords.isNotEmpty()) swipeDeletedWords.removeLast() else return
        val ic = icProvider() ?: return
        markSelfEdit()
        ic.commitText(last, 1)
        editorCache.onCommitText(last)
        if (undoStack.lastOrNull()?.deletedBefore == last && undoStack.lastOrNull()?.committed.isNullOrEmpty()) {
            undoStack.removeLast()
        }
    }

    private fun pushUndo(deletedBefore: String, committed: String) {
        markSelfEdit()
        if (isPasswordProvider()) return
        if (deletedBefore.isEmpty() && committed.isEmpty()) return
        redoStack.clear()
        undoStack.addLast(UndoOp(deletedBefore, committed))
        if (undoStack.size > 50) {
            undoStack.removeFirst()
        }
    }

    private fun lastGraphemeLength(text: String): Int {
        if (text.length <= 1) return 1
        graphemeIterator.setText(text)
        val end = graphemeIterator.last()
        val prev = graphemeIterator.previous()
        return if (prev != BreakIterator.DONE && end > prev) {
            end - prev
        } else {
            1
        }
    }

    private fun checkInstantTextExpansion(config: KeyboardConfig, prefetchedBefore: String? = null): Boolean {
        if (isPasswordProvider() || !config.textExpanderEnabled || config.textSnippets.isEmpty()) return false
        val ic = icProvider() ?: return false
        val before = prefetchedBefore ?: runCatching { ic.getTextBeforeCursor(64, 0)?.toString() }.getOrNull() ?: return false
        for (snippet in config.textSnippets) {
            val trig = snippet.trigger
            val matches = !snippet.requireSpace && trig.isNotEmpty() &&
                (before.endsWith(trig) || (trig == trig.lowercase() && before.endsWith(trig, ignoreCase = true)))
            if (matches) {
                val boundaryOk = before.length == trig.length || !before[before.length - trig.length - 1].isLetterOrDigit()
                if (boundaryOk) {
                    markSelfEdit()
                    ic.beginBatchEdit()
                    ic.deleteSurroundingText(trig.length, 0)
                    ic.commitText(snippet.expansion, 1)
                    ic.endBatchEdit()
                    editorCache.onDeleteSurrounding(trig.length)
                    editorCache.onCommitText(snippet.expansion)
                    pushUndo(before.takeLast(trig.length), snippet.expansion)
                    session.finishWord(null)
                    session.lastCorrection = null
                    clearCandidates()
                    return true
                }
            }
        }
        return false
    }

    private fun commitWithAutocorrect(
        separator: String,
        config: KeyboardConfig,
        prefetchedBefore: String? = null
    ) {
        val ic = icProvider() ?: return
        if (isPasswordProvider()) {
            session.resetAll()
            clearCandidates()
            markSelfEdit()
            ic.commitText(separator, 1)
            return
        }

        val isNoSugg = isNoSuggestionsProvider()
        val needBefore = (config.textExpanderEnabled && config.textSnippets.isNotEmpty()) ||
            (!isNoSugg && config.autocorrectEnabled)
        val before = prefetchedBefore ?: if (needBefore) {
            runCatching { ic.getTextBeforeCursor(64, 0)?.toString() }.getOrNull() ?: ""
        } else ""

        if (config.textExpanderEnabled && config.textSnippets.isNotEmpty()) {
            for (snippet in config.textSnippets) {
                val trig = snippet.trigger
                if (snippet.requireSpace && trig.isNotEmpty() &&
                    (before.endsWith(trig) || (trig == trig.lowercase() && before.endsWith(trig, ignoreCase = true)))
                ) {
                    val boundaryOk = before.length == trig.length || !before[before.length - trig.length - 1].isLetterOrDigit()
                    if (boundaryOk) {
                        val actualTrig = before.takeLast(trig.length)
                        markSelfEdit()
                        ic.beginBatchEdit()
                        ic.deleteSurroundingText(trig.length, 0)
                        ic.commitText(snippet.expansion + separator, 1)
                        ic.endBatchEdit()
                        editorCache.onDeleteSurrounding(trig.length)
                        editorCache.onCommitText(snippet.expansion + separator)
                        pushUndo(actualTrig, snippet.expansion + separator)
                        session.finishWord(null)
                        session.lastCorrection = null
                        clearCandidates()
                        return
                    }
                }
            }
        }

        val extracted = if (!isNoSugg && before.isNotEmpty()) extractTrailingWord(before) else ""
        val word = if (!isNoSugg) extracted.ifEmpty { session.currentWord } else ""
        val touches = if (session.touchPoints.isNotEmpty()) session.touchPoints else emptyList()
        val p1 = session.prevWord1
        val p2 = session.prevWord2

        val currBeam = if (!isNoSugg && word.length >= 2 && separator == " ") {
            dictionary.getScoredBeamCandidates(
                word = word,
                lang = config.activeLanguage,
                touchPoints = touches,
                keyCenters = keyCentersMap,
                avgKeyWidthPx = avgKeyWidthPx,
                maxResults = 4,
                keyBiasX = touchBiasStore::getX,
                keyBiasY = touchBiasStore::getY,
            )
        } else emptyList()

        if (!isNoSugg && word.isNotEmpty() && config.autocorrectEnabled) {
            val suggestion = dictionary.suggestCorrection(
                word = word,
                lang = config.activeLanguage,
                prevWord1 = p1,
                prevWord2 = p2,
                touchPoints = touches,
                keyCenters = keyCentersMap,
                avgKeyWidthPx = avgKeyWidthPx,
                autocorrectMode = config.autocorrectMode,
                wrongLayoutTargetLang = if (config.bilingualSuggestionsEnabled && config.enabledLanguages.size >= 2) {
                    config.enabledLanguages.firstOrNull { it != config.activeLanguage }
                } else null,
                keyBiasX = touchBiasStore::getX,
                keyBiasY = touchBiasStore::getY,
            )
            if (suggestion != null && suggestion != word) {
                markSelfEdit()
                ic.beginBatchEdit()
                ic.deleteSurroundingText(word.length, 0)
                ic.commitText(suggestion + separator, 1)
                ic.endBatchEdit()
                editorCache.onDeleteSurrounding(word.length)
                editorCache.onCommitText(suggestion + separator)
                pushUndo(word, suggestion + separator)
                var finalCurr = suggestion
                if (separator == " ") {
                    val jointFixed = applyJointPhraseFixIfNeeded(
                        ic = ic,
                        prevOriginalCase = session.prevWordOriginalCase,
                        prevCandidates = session.prevWordCandidates,
                        currWord = suggestion,
                        currCandidates = currBeam,
                        earlierWord = p2,
                        lang = config.activeLanguage,
                        autocorrectMode = config.autocorrectMode,
                    )
                    if (jointFixed != null) {
                        finalCurr = jointFixed
                    } else {
                        applyRetroactiveFixIfNeeded(ic, prevWord = p1, currentWord = suggestion, earlierWord = p2, lang = config.activeLanguage)
                    }
                }
                session.finishWord(finalCurr, separator, beamCandidates = currBeam)
                clearCandidates()
                session.lastCorrection = LastCorrection(word, finalCurr, separator)
                return
            }
        }

        if (!isNoSugg && !isIncognitoProvider() && word.isNotEmpty()) {
            dictionary.learnWord(word, config.activeLanguage, prevWord1 = p1, prevWord2 = p2)
        }
        var finalUnchanged = word
        session.lastCorrection = null
        clearCandidates()
        markSelfEdit()
        ic.commitText(separator, 1)
        editorCache.onCommitText(separator)
        pushUndo("", separator)
        if (!isNoSugg && word.isNotEmpty() && separator == " ") {
            val jointFixed = applyJointPhraseFixIfNeeded(
                ic = ic,
                prevOriginalCase = session.prevWordOriginalCase,
                prevCandidates = session.prevWordCandidates,
                currWord = word,
                currCandidates = currBeam,
                earlierWord = p2,
                lang = config.activeLanguage,
                autocorrectMode = config.autocorrectMode,
            )
            if (jointFixed != null) {
                finalUnchanged = jointFixed
            } else {
                applyRetroactiveFixIfNeeded(ic, prevWord = p1, currentWord = word, earlierWord = p2, lang = config.activeLanguage)
            }
        }
        session.finishWord(finalUnchanged.ifEmpty { null }, separator, beamCandidates = currBeam)
    }

    private fun extractTrailingWord(before: String): String {
        if (before.isEmpty()) return ""
        var idx = before.length
        while (idx > 0) {
            val c = before[idx - 1]
            if (c.isLetter() || ((c == '\'' || c == '’') && idx >= 2 && before[idx - 2].isLetter())) {
                idx--
            } else {
                break
            }
        }
        if (idx > 0) {
            val prev = before[idx - 1]
            if (prev.isLetterOrDigit() || prev == '@' || prev == '#' || prev == '/' || prev == '_') {
                return ""
            }
        }
        return before.substring(idx)
    }

    private fun isContextWordChar(c: Char): Boolean {
        if (c.isLetter() || c == '\'' || c == '’') return true
        val t = Character.getType(c)
        return t == Character.NON_SPACING_MARK.toInt() || t == Character.COMBINING_SPACING_MARK.toInt()
    }
}
