package com.serenetype.keyboard.ime

import java.util.Locale
import com.serenetype.keyboard.data.*

import android.icu.text.BreakIterator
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
    internal val scope: CoroutineScope,
    internal val dictionary: DictionaryEngine,
    internal val touchBiasStore: TouchBiasStore,
    internal val hapticHelper: HapticHelper,
    internal val clipboardHistoryManager: ClipboardHistoryManager,
    internal val icProvider: () -> InputConnection?,
    internal val editorInfoProvider: () -> EditorInfo?,
    internal val configProvider: () -> KeyboardConfig,
    internal val isPasswordProvider: () -> Boolean,
    internal val isNoSuggestionsProvider: () -> Boolean,
    internal val isIncognitoProvider: () -> Boolean = { false },
    internal val hasSelectionProvider: () -> Boolean,
    internal val onClearSelection: () -> Unit,
    internal val shiftStateProvider: () -> Int,
    internal val onShiftStateChange: (Int) -> Unit,
    internal val onCandidatesChanged: (List<String>) -> Unit,
    internal val instantEndCharsProvider: () -> Set<Char>
) {
    internal data class UndoOp(val deletedBefore: String, val committed: String)

    internal val session = ComposingSession()
    internal val editorCache = EditorWindowCache()
    internal val undoStack = ArrayDeque<UndoOp>()
    internal val redoStack = ArrayDeque<UndoOp>()
    internal val swipeDeletedWords = ArrayDeque<String>()
    internal val graphemeIteratorLock = Any()
    internal var graphemeIteratorLocale: java.util.Locale? = null
    internal var graphemeIterator: BreakIterator? = null
    internal var pendingSmartSpace = false
    internal var autoInsertedSpaceAfterPunct = false
    internal var lastGlideWord: String? = null
    internal var lastGlideFullCommitted: String? = null

    internal val selfEditCounter = java.util.concurrent.atomic.AtomicInteger(0)
    internal var lastSelfEditUptimeMs: Long = 0L
    internal var lastSpaceTime = 0L
    internal var candidateJob: Job? = null
    internal var candidateGen: Long = 0L
    internal var hasCandidates: Boolean = false

    internal var cachedPriorsWord: String = ""
    internal var cachedPriorsLang: String = ""
    internal var cachedPriorsMap: Map<Char, Float> = emptyMap()
    internal var keyCentersMap: Map<Char, Pair<Float, Float>> = emptyMap()
    internal var avgKeyWidthPx: Float = 0f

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
            val contextWindow = if (p1.isEmpty()) 120 else 64
            val beforeCursor = if (ic != null) editorCache.getBefore(contextWindow, ic) else ""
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
            val beforeForNext = ic?.let { editorCache.getBefore(256, it) }.orEmpty()
            candidateJob = scope.launch {
                val res = withContext(Dispatchers.Default) {
                    val hist = extractSentenceHistory(beforeForNext, dropLastTrailingWord = false, maxWords = 14)
                    val next = if (p1.isNotEmpty()) {
                        dictionary.suggestNextWords(lang = lang, prevWord1 = p1, prevWord2 = p2, maxResults = 3, history = hist)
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
        val beforeForCands = icProvider()?.let { editorCache.getBefore(256, it) }.orEmpty()
        candidateJob = scope.launch {
            val res = withContext(Dispatchers.Default) {
                val secLang = if (cfg.bilingualSuggestionsEnabled && cfg.enabledLanguages.size >= 2) {
                    cfg.enabledLanguages.firstOrNull { it != lang }
                } else null
                val hist = extractSentenceHistory(beforeForCands, dropLastTrailingWord = true, maxWords = 14)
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
                    keySigmaX = touchBiasStore::getSigmaX,
                    keySigmaY = touchBiasStore::getSigmaY,
                    history = hist,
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
        ic.withBatchEdit {
        ic.commitText(cycled, 1)
        if (selStart >= 0) {
            ic.setSelection(selStart, selStart + cycled.length)
        }
        }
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
            val before = editorCache.getBefore(40, ic)
            val eval = InlineMathEvaluator.evaluateBeforeCursor(before)
            if (eval != null) {
                markSelfEdit()
                ic.withBatchEdit {
                ic.deleteSurroundingText(eval.first.length, 0)
                ic.commitText(eval.second, 1)
                }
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
        var deletedCur = ""
        val isZh = cfg.activeLanguage == "zh"
        val commitStr = if (isZh) cand else "$cand "
        ic.withBatchEdit {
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
            ic.commitText(commitStr, 1)
        }
        if (deletedCur.isNotEmpty()) editorCache.onDeleteSurrounding(deletedCur.length)
        editorCache.onCommitText(commitStr)
        pushUndo(deletedCur, commitStr)
        if (!isPasswordProvider() && !isIncognitoProvider()) {
            val replacedSource = if (deletedCur.isNotEmpty()) deletedCur else cur
            if (replacedSource.isNotEmpty() && !replacedSource.equals(cand, ignoreCase = true)) {
                dictionary.recordAcceptedReplacement(replacedSource, cand, cfg.activeLanguage)
            }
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
        TranslateStateBus.dismissDone()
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
                val before = if (ic != null) editorCache.getBefore(256, ic) else ""
                prefetched = before
                val combined = before + ch
                val matched = config.textSnippets.firstOrNull { s ->
                    !s.requireSpace && s.trigger.isNotEmpty() &&
                        (combined.endsWith(s.trigger) || (s.trigger == s.trigger.lowercase(Locale.ROOT) && combined.endsWith(s.trigger, ignoreCase = true))) &&
                        (combined.length == s.trigger.length || !combined[combined.length - s.trigger.length - 1].isLetterOrDigit())
                }
                if (matched != null && ic != null) {
                    val deleteBefore = (matched.trigger.length - ch.length).coerceAtLeast(0)
                    val deletedText = if (deleteBefore > 0) before.takeLast(deleteBefore) else ""
                    markSelfEdit()
                    ic.withBatchEdit {
                    if (deleteBefore > 0) ic.deleteSurroundingText(deleteBefore, 0)
                    ic.commitText(matched.expansion, 1)
                    }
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
                val beforePunct = prefetched ?: (if (ic != null) editorCache.getBefore(4, ic) else null)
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
        val out = if (shift > 0) ch.uppercase(Locale.ROOT) else ch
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
                prefetchedBefore = editorCache.getBefore(fetchLen, ic)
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

        val beforeForGlide = icProvider()?.let { editorCache.getBefore(256, it) }.orEmpty()
        scope.launch {
            val (rawCands, glideBeam, hist) = withContext(Dispatchers.Default) {
                val sentenceHist = extractSentenceHistory(beforeForGlide, dropLastTrailingWord = false, maxWords = 14)
                val (cands, beam) = dictionary.decodeGlideBeam(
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
                    history = sentenceHist,
                )
                Triple(cands, beam, sentenceHist)
            }
            if (rawCands.isEmpty()) return@launch
            val ic = icProvider() ?: return@launch
            val autoCapNow = !isPasswordProvider() && cfg.autoCap && shouldAutoCap()
            val casedCands = rawCands.map { w ->
                when {
                    shift == 2 -> w.uppercase(Locale.ROOT)
                    shift == 1 || autoCapNow -> w.lowercase(Locale.ROOT).replaceFirstChar { it.uppercase(Locale.ROOT) }
                    else -> w
                }
            }
            val topWord = casedCands.first()
            val before = editorCache.getBefore(2, ic)
            val needsLeadingSpace = before.isNotEmpty() &&
                !before.last().isWhitespace() &&
                before.last() !in charArrayOf('(', '\"', '«', '\n', '\'')
            val committed = if (needsLeadingSpace) " $topWord" else topWord

            markSelfEdit()
            ic.withBatchEdit {
            ic.finishComposingText()
            ic.commitText(committed, 1)
            }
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
                history = hist,
            )
            if (jointFixed != null) {
                finalTopWord = jointFixed
            } else {
                applyRetroactiveFixIfNeeded(ic, prevWord = p1, currentWord = topWord, earlierWord = p2, lang = lang, history = hist)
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

}
