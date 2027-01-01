package com.serenetype.keyboard.ime

import java.util.Locale
import com.serenetype.keyboard.data.*

import android.text.InputType
import android.view.inputmethod.InputConnection
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.input.LastCorrection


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
    val before = editorCache.getBefore(32, ic)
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
    val before = editorCache.getBefore(80, ic).ifEmpty { return null }
    val expectedSuffix = "$prevOriginalCase $currWord"
    val idx = before.lastIndexOf(expectedSuffix, ignoreCase = true)
    if (idx < 0) return null
    val tailAfter = before.substring(idx + expectedSuffix.length)
    if (tailAfter.length > 2) return null
    val deleteCount = before.length - idx
    val replacement = "${joint.prevWord} ${joint.currWord}$tailAfter"
    markSelfEdit()
    ic.withBatchEdit {
    ic.deleteSurroundingText(deleteCount, 0)
    ic.commitText(replacement, 1)
    }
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
    val before = editorCache.getBefore(80, ic).ifEmpty { return }
    val expectedSuffix = "$prevWord $currentWord"
    val idx = before.lastIndexOf(expectedSuffix, ignoreCase = true)
    if (idx < 0) return
    val tailAfter = before.substring(idx + expectedSuffix.length)
    if (tailAfter.length > 2) return
    val deleteCount = before.length - idx
    val replacement = "$fixedPrev $currentWord$tailAfter"
    markSelfEdit()
    ic.withBatchEdit {
    ic.deleteSurroundingText(deleteCount, 0)
    ic.commitText(replacement, 1)
    }
    editorCache.invalidate()
}

internal fun TextInputProcessor.applySpaceRepairIfNeeded(
    ic: InputConnection,
    prev2: String?,
    prev1: String?,
    currentWord: String,
    lang: String,
): String? {
    if (prev1.isNullOrBlank() || currentWord.isBlank()) return null
    if (isPasswordProvider() || isNoSuggestionsProvider()) return null
    val repair = dictionary.suggestSpaceRepair(
        prev2 = prev2,
        prev1 = prev1,
        current = currentWord,
        lang = lang,
    ) ?: return null
    val before = editorCache.getBefore(96, ic).ifEmpty { return null }
    val expectedSuffix = if (repair.tokensToReplace >= 3 && !prev2.isNullOrBlank()) {
        "$prev2 $prev1 $currentWord"
    } else {
        "$prev1 $currentWord"
    }
    val idx = before.lastIndexOf(expectedSuffix, ignoreCase = true)
    if (idx < 0) return null
    val tailAfter = before.substring(idx + expectedSuffix.length)
    if (tailAfter.length > 2) return null
    val deleteCount = before.length - idx
    val replacement = repair.replacement + tailAfter
    markSelfEdit()
    ic.withBatchEdit {
        ic.deleteSurroundingText(deleteCount, 0)
        ic.commitText(replacement, 1)
    }
    editorCache.invalidate()
    pushUndo(before.substring(idx), replacement)
    return repair.replacement.substringAfterLast(' ').ifBlank { currentWord }
}

internal fun TextInputProcessor.applySecondLookIfNeeded(
    ic: InputConnection,
    prevTyped: String?,
    prevShown: String?,
    currentWord: String,
    earlierWord: String?,
    lang: String,
): Boolean {
    if (prevTyped.isNullOrBlank() || prevShown.isNullOrBlank() || currentWord.isBlank()) return false
    if (isPasswordProvider() || isNoSuggestionsProvider()) return false
    val result = com.serenetype.keyboard.nlp.SecondLookScorer.evaluate(
        prevTypedRaw = prevTyped,
        prevShownRaw = prevShown,
        nextWordRaw = currentWord,
        lang = lang,
        isKnownWord = { w -> dictionary.isKnown(w, lang) },
        wordFrequency = { w -> dictionary.getWordFreq(w, lang) },
        candidatesFor = { typed ->
            val raw = dictionary.getScoredBeamCandidates(
                word = typed,
                lang = lang,
                maxResults = 6,
            )
            val topScore = raw.maxOfOrNull { it.second } ?: 0
            raw.map { (cand, score) -> cand to (topScore - score).coerceIn(0, 4000) }
        },
        leftScore = { cand -> dictionary.contextBonus(cand, lang, earlierWord, null) },
        rightScore = { cand, next -> dictionary.contextBonus(next, lang, cand, earlierWord) },
        trust = dictionary.adaptiveTrust,
    ) ?: return false
    if (result.replacement.equals(prevShown, ignoreCase = true)) return false
    val before = editorCache.getBefore(96, ic).ifEmpty { return false }
    val expectedSuffix = "$prevShown $currentWord"
    val idx = before.lastIndexOf(expectedSuffix, ignoreCase = true)
    if (idx < 0) return false
    val tailAfter = before.substring(idx + expectedSuffix.length)
    if (tailAfter.length > 2) return false
    val deleteCount = before.length - idx
    val replacement = "${result.replacement} $currentWord$tailAfter"
    markSelfEdit()
    ic.withBatchEdit {
        ic.deleteSurroundingText(deleteCount, 0)
        ic.commitText(replacement, 1)
    }
    editorCache.invalidate()
    pushUndo(before.substring(idx), replacement)
    return true
}

internal fun TextInputProcessor.checkInstantTextExpansion(config: KeyboardConfig, prefetchedBefore: String? = null): Boolean {
    if (isPasswordProvider() || !config.textExpanderEnabled || config.textSnippets.isEmpty()) return false
    val ic = icProvider() ?: return false
    val before = prefetchedBefore ?: editorCache.getBefore(64, ic).ifEmpty { return false }
    for (snippet in config.textSnippets) {
        val trig = snippet.trigger
        val matches = !snippet.requireSpace && trig.isNotEmpty() &&
            (before.endsWith(trig) || (trig == trig.lowercase(Locale.ROOT) && before.endsWith(trig, ignoreCase = true)))
        if (matches) {
            val boundaryOk = before.length == trig.length || !before[before.length - trig.length - 1].isLetterOrDigit()
            if (boundaryOk) {
                markSelfEdit()
                ic.withBatchEdit {
                ic.deleteSurroundingText(trig.length, 0)
                ic.commitText(snippet.expansion, 1)
                }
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
        editorCache.getBefore(64, ic)
    } else ""

    if (config.textExpanderEnabled && config.textSnippets.isNotEmpty()) {
        for (snippet in config.textSnippets) {
            val trig = snippet.trigger
            if (snippet.requireSpace && trig.isNotEmpty() &&
                (before.endsWith(trig) || (trig == trig.lowercase(Locale.ROOT) && before.endsWith(trig, ignoreCase = true)))
            ) {
                val boundaryOk = before.length == trig.length || !before[before.length - trig.length - 1].isLetterOrDigit()
                if (boundaryOk) {
                    val actualTrig = before.takeLast(trig.length)
                    markSelfEdit()
                    ic.withBatchEdit {
                    ic.deleteSurroundingText(trig.length, 0)
                    ic.commitText(snippet.expansion + separator, 1)
                    }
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
            ic.withBatchEdit {
            ic.deleteSurroundingText(word.length, 0)
            ic.commitText(suggestion + separator, 1)
            }
            editorCache.onDeleteSurrounding(word.length)
            editorCache.onCommitText(suggestion + separator)
            pushUndo(word, suggestion + separator)
            var finalCurr = suggestion
            if (separator == " ") {
                val spaceFixed = applySpaceRepairIfNeeded(ic, prev2 = p2, prev1 = p1, currentWord = suggestion, lang = config.activeLanguage)
                if (spaceFixed != null) {
                    finalCurr = spaceFixed
                } else {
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
                        applySecondLookIfNeeded(
                            ic = ic,
                            prevTyped = session.prevWordOriginalCase.ifBlank { p1 },
                            prevShown = p1,
                            currentWord = suggestion,
                            earlierWord = p2,
                            lang = config.activeLanguage,
                        )
                    }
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
        val spaceFixed = applySpaceRepairIfNeeded(ic, prev2 = p2, prev1 = p1, currentWord = word, lang = config.activeLanguage)
        if (spaceFixed != null) {
            finalUnchanged = spaceFixed
        } else {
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
                applySecondLookIfNeeded(
                    ic = ic,
                    prevTyped = session.prevWordOriginalCase.ifBlank { p1 },
                    prevShown = p1,
                    currentWord = word,
                    earlierWord = p2,
                    lang = config.activeLanguage,
                )
            }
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
