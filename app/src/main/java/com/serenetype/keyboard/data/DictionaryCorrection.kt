package com.serenetype.keyboard.data
import com.serenetype.keyboard.nlp.*
import com.serenetype.keyboard.gesture.*

import android.content.Context
import com.serenetype.keyboard.BuildConfig
import android.net.Uri
import android.os.UserManager
import com.serenetype.keyboard.gesture.GlideDecoder
import com.serenetype.keyboard.gesture.GlidePoint
import com.serenetype.keyboard.gesture.KeyGeometry
import com.serenetype.keyboard.gesture.WordCorpusProvider
import com.serenetype.keyboard.nlp.BinaryDict
import com.serenetype.keyboard.nlp.GrammarContextScorer
import com.serenetype.keyboard.nlp.MorphologyEngine
import com.serenetype.keyboard.nlp.NeuralContextEngine
import com.serenetype.keyboard.nlp.NeuralOnnxEngine
import com.serenetype.keyboard.nlp.PhraseBeamDecoder
import com.serenetype.keyboard.nlp.PinyinEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow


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
): String? {
    if (!loaded) return null
    if (lang == "en" && word == "i") return "I"
    val len = word.length
    if (len < 2 || len > 18) return null
    if (!DictionaryTables.isValidWordToken(word)) return null
    if (word.all { it.isUpperCase() } && len > 1 && (len <= 3 || isKnown(word.lowercase(), lang))) return null

    val midUpper = hasAccidentalMidUpper(word)
    val lower = word.lowercase()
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
    val p1 = prevWord1?.trim()?.lowercase()?.ifEmpty { null }
    val p2 = prevWord2?.trim()?.lowercase()?.ifEmpty { null }

    if (isKnown(lower, lang)) {
        if (midUpper) return preserveCase(word, lower)
        val realWordFix = NeuralContextEngine.checkForwardRealWordCorrection(
            word = word,
            prevWord1 = p1,
            prevWord2 = p2,
            lang = lang,
        ) { cand -> contextBonus(cand, lang, p1, p2) }
        if (realWordFix != null && rejectedForLower?.contains(realWordFix.lowercase()) != true) {
            return realWordFix
        }
        // General Gboard-style noisy-channel check for 1-edit real-word typos
        val userConfirmedHits = userWordsByLang[lang]?.get(lower) ?: 0
        val dict = getOrLoadBinaryDict(lang)
        if (dict != null && len >= 3 && userConfirmedHits < 3) {
            val origFreq = dict.getWordFrequency(lower)
            val origTapScore = dict.computeExactTapScore(lower, touchPoints, keyCenters, avgKeyWidthPx, keyBiasX = keyBiasX, keyBiasY = keyBiasY)
            if (origTapScore != Int.MIN_VALUE) {
                val origCtx = contextBonus(lower, lang, p1, p2)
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
                )
                if (p1 != null && NeuralOnnxEngine.isT9ProLoaded && neighbors.isNotEmpty()) {
                    val histPre = if (p2 != null) listOf(p2, p1) else listOf(p1)
                    NeuralOnnxEngine.scoreT9ContextBatch(histPre, listOf(lower) + neighbors.map { it.first })
                }
                var bestReal: String? = null
                var bestRealGain = 0
                for ((cand, baseScore) in neighbors) {
                    if (cand == lower || isBlocked(cand)) continue
                    if (rejectedForLower != null && cand in rejectedForLower) continue
                    val candCtx = contextBonus(cand, lang, p1, p2)
                    val candFreq = dict.getWordFrequency(cand)
                    val ctxDelta = candCtx - origCtx
                    val strongCtxAdvantage = ctxDelta >= 850
                    val strongFreqAdvantage = candFreq >= maxOf(1400, origFreq * 5)
                    if (!strongCtxAdvantage && !strongFreqAdvantage) continue
                    // When grammar/neural context strongly flags a mismatch (e.g. "решил купит" -> "купить"),
                    // waive exact-tap bonus handicap so omitted-letter / 1-edit inflections win cleanly.
                    val effectiveOrigTotal = if (ctxDelta >= 1600) {
                        (ln((origFreq + 1).toDouble()) * 420.0).toInt() + len * 900 + origCtx
                    } else {
                        origTotal
                    }
                    val effectiveMargin = if (ctxDelta >= 1600) (realMargin - 1100).coerceAtLeast(300) else realMargin
                    val phoneticRestore = if (ctxDelta >= 1400 && isPhoneticOrHomophone1Edit(lower, cand)) 2200 else 0
                    val candTotal = baseScore + phoneticRestore + candCtx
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

    // 1. Check verified user dictionary (without overpowering base dictionary)
    val langUserWords = userWordsByLang[lang]
    if (langUserWords != null) {
        val lowerTail = lower.substring(1)
        for ((cand, count) in langUserWords) {
            if (cand.isEmpty() || isBlocked(cand)) continue
            if (abs(cand.length - len) > 1) continue
            if (!(cand[0] == lower[0] || (cand.length > 1 && cand[1] == lower[0]) || cand[0] == lower[1] || cand.endsWith(lowerTail))) continue
            if (isEditDistanceOne(lower, cand)) {
                val score = 4500 + (ln((count + 1).toDouble()) * 900.0).toInt() + contextBonus(cand, lang, p1, p2)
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
    ).orEmpty()

    if (p1 != null && NeuralOnnxEngine.isT9ProLoaded && topCandidates.isNotEmpty()) {
        val histPre = if (p2 != null) listOf(p2, p1) else listOf(p1)
        NeuralOnnxEngine.scoreT9ContextBatch(histPre, topCandidates.map { it.first })
    }
    for ((cand, baseScore) in topCandidates) {
        if (isBlocked(cand)) continue
        if (rejectedForLower != null && cand in rejectedForLower) continue
        val total = baseScore + contextBonus(cand, lang, p1, p2)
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
            val infScore = infBaseScore + contextBonus(inf, lang, p1, p2)
            if (infScore > bestScore) {
                bestScore = infScore
                bestWord = inf
            }
        }
    }

    // 4. Missed-space split competes only when it clearly beats any single-word candidate
    if (len >= 3) {
        val allowTypo = bestScore < 4200
        trySplitMissedSpace(lower, lang, p1, p2, touchPoints, keyCenters, avgKeyWidthPx, allowTypoSplits = allowTypo, keyBiasX = keyBiasX, keyBiasY = keyBiasY)?.let { (split, splitScore) ->
            val requiredScore = if (bestWord != null) bestScore + 350 else Int.MIN_VALUE
            if (splitScore > requiredScore) {
                bestScore = splitScore
                bestWord = split
            }
        }
    }

    if (wrongLayoutTargetLang != null && len >= 3 && (bestWord == null || bestScore < 5000)) {
        DictionaryTables.translitWrongLayout(lower, lang)?.let { (mapped, targetLang) ->
            if (targetLang == wrongLayoutTargetLang && !isBlocked(mapped) && isKnown(mapped, targetLang)) {
                return preserveCase(word, mapped)
            }
        }
    }

    val minScore = if (len <= 2) autocorrectMode.minUnknownScore + 800 else autocorrectMode.minUnknownScore
    if (bestScore < minScore) return null
    val userOrigHits = userWordsByLang[lang]?.get(lower) ?: 0
    if (userOrigHits > 0) {
        val origScore = 4500 + (ln((userOrigHits + 1).toDouble()) * 900.0).toInt() + contextBonus(lower, lang, p1, p2)
        if (bestScore - origScore < autocorrectMode.marginDelta) return null
    }
    val result = bestWord ?: return null
    return preserveCase(word, result)
}

internal fun DictionaryEngine.preserveCase(original: String, corrected: String): String {
    if (corrected.startsWith("i'") || corrected.startsWith("I'")) {
        return "I" + corrected.substring(1)
    }
    if (original.length > 1 && original.all { !it.isLetter() || it.isUpperCase() } && original.any { it.isLetter() }) {
        return corrected.uppercase()
    }
    val base = if (original.firstOrNull()?.isUpperCase() == true) {
        corrected.lowercase().replaceFirstChar { it.uppercase() }
    } else {
        corrected.lowercase()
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

