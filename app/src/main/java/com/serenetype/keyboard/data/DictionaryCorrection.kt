package com.serenetype.keyboard.data

import java.util.Locale
import com.serenetype.keyboard.nlp.*
import com.serenetype.keyboard.gesture.*

import com.serenetype.keyboard.nlp.MorphologyEngine
import com.serenetype.keyboard.nlp.NeuralContextEngine
import com.serenetype.keyboard.nlp.NeuralOnnxEngine
import kotlin.math.abs
import kotlin.math.ln


fun DictionaryEngine.suggestCorrection(
    word: String,
    lang: String,
    prevWord1: String? = null,
    prevWord2: String? = null,
    touchPoints: List<Pair<Float, Float>?> = emptyList(),
    keyCenters: Map<Char, Pair<Float, Float>> = emptyMap(),
    avgKeyWidthPx: Float = 0f,
    autocorrectMode: AutocorrectMode = AutocorrectMode.BALANCED,
    wrongLayoutTargetLang: String? = null,
    keyBiasX: ((Char) -> Float)? = null,
    keyBiasY: ((Char) -> Float)? = null,
    keySigmaX: ((Char) -> Float)? = null,
    keySigmaY: ((Char) -> Float)? = null,
    history: List<String> = emptyList(),
): String? {
    if (!loaded) return null
    if (lang == "en" && word == "i") return "I"
    val len = word.length
    if (len < 2 || len > 18) return null
    if (!DictionaryTables.isValidWordToken(word)) return null
    if (word.all { it.isUpperCase() } && len > 1 && (len <= 3 || isKnown(word.lowercase(Locale.ROOT), lang))) return null

    val midUpper = hasAccidentalMidUpper(word)
    val lower = word.lowercase(Locale.ROOT)
    if (lower in noAutocorrectWords || isBlocked(lower)) return null
    val rejectedForLower = rejectedCorrectionPairs[lower]
    if (lang == "en") {
        DictionaryTables.ENGLISH_CONTRACTIONS[lower]?.let { contraction ->
            return preserveCase(word, contraction)
        }
    } else if (lang == "ru") {
        DictionaryTables.RUSSIAN_HYPHENATED[lower]?.let { hyphenated ->
            return preserveCase(word, hyphenated)
        }
    } else {
        DictionaryTables.LANGUAGE_DIACRITIC_FIXES[lang]?.get(lower)?.let { fixed ->
            if (!rejectedForLower.orEmpty().contains(fixed)) {
                return preserveCase(word, fixed)
            }
        }
    }
    val p1 = prevWord1?.trim()?.lowercase(Locale.ROOT)?.ifEmpty { null }
    val p2 = prevWord2?.trim()?.lowercase(Locale.ROOT)?.ifEmpty { null }
    val effectiveHistory = if (history.isNotEmpty()) {
        history.takeLast(14)
    } else {
        if (p1 != null) (if (p2 != null) listOf(p2, p1) else listOf(p1)) else emptyList()
    }

    // Apply personal swaps learned after repeated manual corrections.
    adaptiveTrust.promotedSwapFor(lower)?.let { promoted ->
        if (!isBlocked(promoted) && rejectedForLower?.contains(promoted) != true) {
            return preserveCase(word, promoted)
        }
    }

    if (isKnown(lower, lang)) {
        if (midUpper) return preserveCase(word, lower)
        val realWordFix = NeuralContextEngine.checkForwardRealWordCorrection(
            word = word,
            prevWord1 = p1,
            prevWord2 = p2,
            lang = lang,
            history = effectiveHistory,
        ) { cand -> contextBonus(cand, lang, p1, p2, effectiveHistory) }
        if (realWordFix != null && rejectedForLower?.contains(realWordFix.lowercase(Locale.ROOT)) != true) {
            return realWordFix
        }
        // General Gboard-style noisy-channel check for 1-edit real-word typos
        val userConfirmedHits = userWordsByLang[lang]?.get(lower) ?: 0
        val dict = getOrLoadBinaryDict(lang)
        if (dict != null && len >= 3 && userConfirmedHits < 3) {
            val origFreq = dict.getWordFrequency(lower)
            val origTapScore = dict.computeExactTapScore(lower, touchPoints, keyCenters, avgKeyWidthPx, keyBiasX = keyBiasX, keyBiasY = keyBiasY)
            if (origTapScore != Int.MIN_VALUE) {
                val origCtx = contextBonus(lower, lang, p1, p2, effectiveHistory)
                val origTotal = origTapScore + origCtx
                val realMargin = when (autocorrectMode) {
                    AutocorrectMode.LIGHT -> 2800
                    AutocorrectMode.BALANCED -> 2000
                    AutocorrectMode.AGGRESSIVE -> 1400
                }
                val neighbors = dict.findTopCandidates(
                    lowerWord = lower,
                    touchPoints = touchPoints,
                    keyCenters = keyCenters,
                    avgKeyWidthPx = avgKeyWidthPx,
                    maxResults = 6,
                    maxEditsOverride = 1,
                    maxVisitsOverride = 1200,
                    keyBiasX = keyBiasX,
                    keyBiasY = keyBiasY,
                    keySigmaX = keySigmaX,
                    keySigmaY = keySigmaY,
                )
                if (effectiveHistory.isNotEmpty() && NeuralOnnxEngine.isT9ProLoaded && neighbors.isNotEmpty()) {
                    NeuralOnnxEngine.scoreT9ContextBatch(effectiveHistory, listOf(lower) + neighbors.map { it.first })
                }
                var bestReal: String? = null
                var bestRealGain = 0
                for ((cand, baseScore) in neighbors) {
                    if (cand == lower || isBlocked(cand)) continue
                    if (rejectedForLower != null && cand in rejectedForLower) continue
                    if (adaptiveTrust.isProtectedSemanticChange(lower, cand, lang)) continue
                    val candCtx = contextBonus(cand, lang, p1, p2, effectiveHistory)
                    val candFreq = dict.getWordFrequency(cand)
                    val ctxDelta = candCtx - origCtx
                    val slipBoost = personalSlipBonus(cand, lower)
                    val strongCtxAdvantage = ctxDelta >= 850
                    val strongFreqAdvantage = candFreq >= maxOf(1400, origFreq * 5)
                    val strongSlipAdvantage = slipBoost >= 240 && candFreq >= origFreq
                    if (!strongCtxAdvantage && !strongFreqAdvantage && !strongSlipAdvantage) continue
                    // When grammar/neural context strongly flags a mismatch (e.g. "решил купит" -> "купить"),
                    // waive exact-tap bonus handicap so omitted-letter / 1-edit inflections win cleanly.
                    val effectiveOrigTotal = if (ctxDelta >= 1600) {
                        (ln((origFreq + 1).toDouble()) * 420.0).toInt() + len * 900 + origCtx
                    } else {
                        origTotal
                    }
                    val effectiveMargin = if (ctxDelta >= 1600) (realMargin - 1100).coerceAtLeast(300) else realMargin
                    val phoneticRestore = if (ctxDelta >= 1400 && isPhoneticOrHomophone1Edit(lower, cand)) 2200 else 0
                    val candTotal = baseScore + phoneticRestore + slipBoost + candCtx
                    val gain = candTotal - (effectiveOrigTotal + effectiveMargin)
                    if (gain > bestRealGain) {
                        bestRealGain = gain
                        bestReal = cand
                    }
                }
                if (bestReal != null) {
                    return preserveCase(word, bestReal)
                }
            }
        }
        return null
    }

    var bestWord: String? = null
    var bestScore = Int.MIN_VALUE

    // 1. Check verified user dictionary with 64-bit char mask sieve (without overpowering base dictionary)
    val lowerMask = BitParallelDistance.charMask64(lower)
    val langUserWords = userWordsByLang[lang]
    if (langUserWords != null) {
        val lowerTail = lower.substring(1)
        for ((cand, count) in langUserWords) {
            if (cand.isEmpty() || isBlocked(cand)) continue
            if (abs(cand.length - len) > 1) continue
            val candMask = BitParallelDistance.charMask64(cand)
            if (!BitParallelDistance.mightBeWithinRadius(lowerMask, len, candMask, cand.length, 1)) continue
            if (!(cand[0] == lower[0] || (cand.length > 1 && cand[1] == lower[0]) || cand[0] == lower[1] || cand.endsWith(lowerTail))) continue
            if (BitParallelDistance.osaDistance(lower, cand) == 1) {
                val slipBoost = personalSlipBonus(cand, lower)
                val score = 4500 + (ln((count + 1).toDouble()) * 900.0).toInt() + slipBoost + contextBonus(cand, lang, p1, p2, effectiveHistory)
                if (score > bestScore) {
                    bestScore = score
                    bestWord = cand
                }
            }
        }
    }

    // 2. Rescore top-K spatial candidates from binary Trie using phrase & sentence context
    val topCandidates = getOrLoadBinaryDict(lang)?.findTopCandidates(
        lowerWord = lower,
        touchPoints = touchPoints,
        keyCenters = keyCenters,
        avgKeyWidthPx = avgKeyWidthPx,
        maxResults = 12,
        keyBiasX = keyBiasX,
        keyBiasY = keyBiasY,
        keySigmaX = keySigmaX,
        keySigmaY = keySigmaY,
    ).orEmpty()

    if (effectiveHistory.isNotEmpty() && NeuralOnnxEngine.isT9ProLoaded && topCandidates.isNotEmpty()) {
        NeuralOnnxEngine.scoreT9ContextBatch(effectiveHistory, topCandidates.map { it.first })
    }
    val lowerPhoneticRu = if (lang == "ru" && len >= 6) BitParallelDistance.phoneticKeyRu(lower) else null
    for ((cand, baseScore) in topCandidates) {
        if (isBlocked(cand)) continue
        if (rejectedForLower != null && cand in rejectedForLower) continue
        if (adaptiveTrust.isProtectedSemanticChange(lower, cand, lang)) continue
        val phoneticBoost = if (lowerPhoneticRu != null && BitParallelDistance.phoneticKeyRu(cand) == lowerPhoneticRu) 450 else 0
        val slipBoost = personalSlipBonus(cand, lower)
        val total = baseScore + phoneticBoost + slipBoost + contextBonus(cand, lang, p1, p2, effectiveHistory)
        if (total > bestScore) {
            bestScore = total
            bestWord = cand
        }
    }

    // 3. POS-consistent inflected ending correction (declensions & conjugations) competes by score
    getOrLoadBinaryDict(lang)?.let { dict ->
        val infList = MorphologyEngine.suggestInflectedCorrections(lower, lang, dict, ::isBlocked, maxResults = 6)
        for ((inf, infBaseScore) in infList) {
            if (rejectedForLower != null && inf in rejectedForLower) continue
            val infScore = infBaseScore + contextBonus(inf, lang, p1, p2, effectiveHistory)
            if (infScore > bestScore) {
                bestScore = infScore
                bestWord = inf
            }
        }
    }

    // 4. Missed-space split competes only when it clearly beats any single-word candidate
    if (len >= 3) {
        val allowTypo = bestScore < 4200
        trySplitMissedSpace(lower, lang, p1, p2, touchPoints, keyCenters, avgKeyWidthPx, allowTypoSplits = allowTypo, keyBiasX = keyBiasX, keyBiasY = keyBiasY, keySigmaX = keySigmaX, keySigmaY = keySigmaY, history = effectiveHistory)?.let { (split, splitScore) ->
            val requiredScore = if (bestWord != null) bestScore + 350 else Int.MIN_VALUE
            if (splitScore > requiredScore) {
                bestScore = splitScore
                bestWord = split
            }
        }
    }

    if (wrongLayoutTargetLang != null && len >= 3 && (bestWord == null || bestScore < 5000)) {
        val layoutFix = LayoutCorrectionHelper.detectWrongLayout(
            rawToken = word,
            sourceLang = lang,
            targetLang = wrongLayoutTargetLang,
            isKnownWord = { w, target -> !isBlocked(w) && isKnown(w, target) },
        )
        if (layoutFix != null) {
            return layoutFix
        }
    }

    val minScore = if (len <= 2) autocorrectMode.minUnknownScore + 800 else autocorrectMode.minUnknownScore
    if (bestScore < minScore) return null
    val userOrigHits = userWordsByLang[lang]?.get(lower) ?: 0
    if (userOrigHits > 0) {
        val origScore = 4500 + (ln((userOrigHits + 1).toDouble()) * 900.0).toInt() + contextBonus(lower, lang, p1, p2, effectiveHistory)
        if (bestScore - origScore < autocorrectMode.marginDelta) return null
    }
    val result = bestWord ?: return null
    return preserveCase(word, result)
}

internal fun DictionaryEngine.personalSlipBonus(candidate: String, typed: String): Int {
    val events = adaptiveTrust.extractSlips(expected = candidate, actual = typed)
    if (events.isEmpty()) return 0
    var total = 0
    for (ev in events) {
        total += adaptiveTrust.slipCount(ev) * 120
    }
    return total.coerceAtMost(600)
}

fun DictionaryEngine.suggestSpaceRepair(
    prev2: String?,
    prev1: String?,
    current: String,
    lang: String,
): SpaceRepairSuggestion? {
    if (!loaded) return null
    return SpaceRepairHelper.suggestRepair(
        prev2 = prev2,
        prev1 = prev1,
        current = current,
        lang = lang,
        isKnownWord = { w -> isKnown(w, lang) },
        wordFrequency = { w -> getWordFreq(w, lang) },
    )
}

internal fun DictionaryEngine.preserveCase(original: String, corrected: String): String {
    if (corrected.startsWith("i'") || corrected.startsWith("I'")) {
        return "I" + corrected.substring(1)
    }
    if (original.length > 1 && original.all { !it.isLetter() || it.isUpperCase() } && original.any { it.isLetter() }) {
        return corrected.uppercase(Locale.ROOT)
    }
    val base = if (original.firstOrNull()?.isUpperCase() == true) {
        corrected.lowercase(Locale.ROOT).replaceFirstChar { it.uppercase(Locale.ROOT) }
    } else {
        corrected.lowercase(Locale.ROOT)
    }
    if (' ' in base && corrected.any { it == 'I' }) {
        return base.split(' ').joinToString(" ") { token ->
            if (token == "i") "I" else token
        }
    }
    return base
}

internal fun DictionaryEngine.isEditDistanceOne(a: String, b: String): Boolean {
    val la = a.length
    val lb = b.length
    if (abs(la - lb) > 1) return false

    if (la == lb) {
        var diffs = 0
        var firstDiff = -1
        for (i in 0 until la) {
            if (a[i] != b[i]) {
                diffs++
                if (diffs == 1) {
                    firstDiff = i
                } else if (diffs == 2) {
                    return i == firstDiff + 1 &&
                        a[firstDiff] == b[i] &&
                        a[i] == b[firstDiff] &&
                        a.regionMatches(i + 1, b, i + 1, la - i - 1)
                } else {
                    return false
                }
            }
        }
        return diffs == 1
    }

    val shorter = if (la < lb) a else b
    val longer = if (la < lb) b else a
    val sLen = shorter.length
    val lLen = longer.length
    var i = 0
    var j = 0
    var skipped = false
    while (i < sLen && j < lLen) {
        if (shorter[i] != longer[j]) {
            if (skipped) return false
            skipped = true
            j++
        } else {
            i++
            j++
        }
    }
    return true
}

