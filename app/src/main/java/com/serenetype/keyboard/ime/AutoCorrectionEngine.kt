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


internal fun TextInputProcessor.shouldAutoCap(): Boolean {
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

internal fun TextInputProcessor.applyJointPhraseFixIfNeeded(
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

internal fun TextInputProcessor.applyRetroactiveFixIfNeeded(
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

internal fun TextInputProcessor.checkInstantTextExpansion(config: KeyboardConfig, prefetchedBefore: String? = null): Boolean {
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

internal fun TextInputProcessor.commitWithAutocorrect(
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

internal fun TextInputProcessor.extractTrailingWord(before: String): String {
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

internal fun TextInputProcessor.isContextWordChar(c: Char): Boolean {
    if (c.isLetter() || c == '\'' || c == '’') return true
    val t = Character.getType(c)
    return t == Character.NON_SPACING_MARK.toInt() || t == Character.COMBINING_SPACING_MARK.toInt()
}
