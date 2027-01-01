package com.serenetype.keyboard.data

import java.util.Locale
import com.serenetype.keyboard.nlp.*
import com.serenetype.keyboard.gesture.*

import com.serenetype.keyboard.gesture.GlidePoint
import com.serenetype.keyboard.gesture.KeyGeometry
import com.serenetype.keyboard.gesture.WordCorpusProvider
import com.serenetype.keyboard.nlp.NeuralContextEngine
import com.serenetype.keyboard.nlp.NeuralOnnxEngine
import com.serenetype.keyboard.nlp.PinyinEngine
import kotlin.math.ln


internal fun DictionaryEngine.trySplitMissedSpace(
    lower: String,
    lang: String,
    prevWord1: String? = null,
    prevWord2: String? = null,
    touchPoints: List<Pair<Float, Float>?> = emptyList(),
    keyCenters: Map<Char, Pair<Float, Float>> = emptyMap(),
    avgKeyWidthPx: Float = 0f,
    allowTypoSplits: Boolean = true,
    keyBiasX: ((Char) -> Float)? = null,
    keyBiasY: ((Char) -> Float)? = null,
    keySigmaX: ((Char) -> Float)? = null,
    keySigmaY: ((Char) -> Float)? = null,
    history: List<String> = emptyList(),
): Pair<String, Int>? {
    val len = lower.length
    if (len < 3) return null
    val dict = getOrLoadBinaryDict(lang) ?: return null
    val userMap = userWordsByLang[lang]
    val singleSet = DictionaryTables.ONE_LETTER_WORDS[lang]
    val p1 = prevWord1?.trim()?.lowercase(Locale.ROOT)?.ifEmpty { null }
    val p2 = prevWord2?.trim()?.lowercase(Locale.ROOT)?.ifEmpty { null }
    val effectiveHistory = if (history.isNotEmpty()) {
        history.takeLast(14)
    } else {
        if (p1 != null) (if (p2 != null) listOf(p2, p1) else listOf(p1)) else emptyList()
    }

    fun partFreq(part: String): Int {
        if (part.length == 1) {
            return if (singleSet != null && part in singleSet) {
                maxOf(dict.getWordFrequency(part), 3200)
            } else 0
        }
        return maxOf(dict.getWordFrequency(part), (userMap?.get(part) ?: 0) * 180)
    }

    fun formatPart(part: String): String =
        if (lang == "en" && part == "i") "I" else part

    var bestSplit: String? = null
    var bestScore = Int.MIN_VALUE

    // 1. 2-word direct split (supports 1-letter words at start OR end: "уменя", "iam", "ктоя")
    for (i in 1..(len - 1)) {
        val left = lower.substring(0, i)
        val right = lower.substring(i)
        if (left.length == 1 && right.length == 1) continue
        val lf = partFreq(left)
        val rf = partFreq(right)
        val pairCtx = contextBonus(right, lang, left, p1, effectiveHistory)
        val hasStrongPair = pairCtx >= 1200
        val minL = if (left.length == 1) (if (hasStrongPair) 500 else 1200) else (if (hasStrongPair) 200 else 420)
        val minR = if (right.length == 1) (if (hasStrongPair) 500 else 1200) else (if (hasStrongPair) 200 else 420)
        if (lf >= minL && rf >= minR) {
            val avgLog = (ln(lf + 1.0) + ln(rf + 1.0)) * 0.5
            val ctx = (contextBonus(left, lang, p1, p2, effectiveHistory) + (pairCtx / 2)).coerceAtMost(2800)
            val singlePenalty = if (left.length == 1 || right.length == 1) 700 else 0
            val splitPenalty = if (hasStrongPair) 250 else 950
            val score = (avgLog * 640.0).toInt() - splitPenalty + ctx - singlePenalty
            if (score > bestScore) {
                bestScore = score
                bestSplit = "${formatPart(left)} ${formatPart(right)}"
            }
        }
    }

    // 2. 3-word direct split ("кактытут" -> "как ты тут", "iloveyou" -> "I love you")
    if (len in 5..18) {
        for (i in 1..(len - 3)) {
            val w1 = lower.substring(0, i)
            val f1 = partFreq(w1)
            if (f1 < 220) continue
            for (j in (i + 1)..(len - 1)) {
                val w2 = lower.substring(i, j)
                val w3 = lower.substring(j)
                if (w1.length == 1 && w2.length == 1 && w3.length == 1) continue
                val f2 = partFreq(w2)
                if (f2 < 220) continue
                val f3 = partFreq(w3)
                if (f3 < 220) continue
                val avgLog = (ln(f1 + 1.0) + ln(f2 + 1.0) + ln(f3 + 1.0)) / 3.0
                val ctx = (
                    contextBonus(w1, lang, p1, p2, effectiveHistory) +
                        (contextBonus(w2, lang, w1, p1, effectiveHistory) / 2) +
                        (contextBonus(w3, lang, w2, w1, effectiveHistory) / 2)
                    ).coerceAtMost(3600)
                val score = (avgLog * 620.0).toInt() - 1600 + ctx
                if (score > bestScore) {
                    bestScore = score
                    bestSplit = "${formatPart(w1)} ${formatPart(w2)} ${formatPart(w3)}"
                }
            }
        }
    }

    // 3. Accidental bottom-row char instead of space: "goodbmorning" -> "good morning"
    if (len >= 5) {
        for (i in 2..(len - 2)) {
            if (lower[i] !in DictionaryTables.SPACE_ADJACENT_CHARS) continue
            val left = lower.substring(0, i)
            val right = lower.substring(i + 1)
            if (left.length < 2 || right.length < 2) continue
            val lf = partFreq(left)
            val rf = partFreq(right)
            if (lf >= 250 && rf >= 250) {
                val avgLog = (ln(lf + 1.0) + ln(rf + 1.0)) * 0.5
                val ctx = (contextBonus(left, lang, p1, p2, effectiveHistory) + (contextBonus(right, lang, left, p1, effectiveHistory) / 2)).coerceAtMost(3000)
                val score = (avgLog * 660.0).toInt() + 150 + ctx
                if (score > bestScore) {
                    bestScore = score
                    bestSplit = "${formatPart(left)} ${formatPart(right)}"
                }
            }
        }
    }

    // 4A. Typo inside one half of a 2-word split (supports 1-letter words & spatial touch points):
    // e.g. "hellowrold" -> "hello world", "нужночтоьы" -> "нужно чтобы", "ямодет" -> "я может"
    val hasFullTouches = touchPoints.size >= len
    if (allowTypoSplits && bestSplit == null && len in 4..18) {
        for (i in 1..(len - 1)) {
            val left = lower.substring(0, i)
            val right = lower.substring(i)
            if (left.length == 1 && right.length == 1) continue
            val lf = partFreq(left)
            val rf = partFreq(right)
            val minExact = 650
            if (lf >= minExact && right.length >= 3) {
                val rightTouches = if (hasFullTouches) touchPoints.subList(i, len) else emptyList()
                val fixedRight = dict.findTopCandidates(
                    lowerWord = right,
                    touchPoints = rightTouches,
                    keyCenters = keyCenters,
                    avgKeyWidthPx = avgKeyWidthPx,
                    maxResults = 1,
                    maxEditsOverride = if (right.length >= 5) 2 else 1,
                    maxVisitsOverride = 650,
                    keyBiasX = keyBiasX,
                    keyBiasY = keyBiasY,
                    keySigmaX = keySigmaX,
                    keySigmaY = keySigmaY,
                ).firstOrNull()?.first
                if (fixedRight != null) {
                    val cf = dict.getWordFrequency(fixedRight)
                    if (cf >= 650) {
                        val avgLog = (ln(lf + 1.0) + ln(cf + 1.0)) * 0.5
                        val ctx = (contextBonus(left, lang, p1, p2, effectiveHistory) + (contextBonus(fixedRight, lang, left, p1, effectiveHistory) / 2)).coerceAtMost(2400)
                        val singlePenalty = if (left.length == 1) 200 else 0
                        val score = (avgLog * 600.0).toInt() - 1800 - singlePenalty + ctx
                        if (score > bestScore) {
                            bestScore = score
                            bestSplit = "${formatPart(left)} ${formatPart(fixedRight)}"
                        }
                    }
                }
            }
            if (rf >= minExact && left.length >= 3) {
                val leftTouches = if (hasFullTouches) touchPoints.subList(0, i) else emptyList()
                val fixedLeft = dict.findTopCandidates(
                    lowerWord = left,
                    touchPoints = leftTouches,
                    keyCenters = keyCenters,
                    avgKeyWidthPx = avgKeyWidthPx,
                    maxResults = 1,
                    maxEditsOverride = if (left.length >= 5) 2 else 1,
                    maxVisitsOverride = 650,
                    keyBiasX = keyBiasX,
                    keyBiasY = keyBiasY,
                    keySigmaX = keySigmaX,
                    keySigmaY = keySigmaY,
                ).firstOrNull()?.first
                if (fixedLeft != null) {
                    val cf = dict.getWordFrequency(fixedLeft)
                    if (cf >= 650) {
                        val avgLog = (ln(cf + 1.0) + ln(rf + 1.0)) * 0.5
                        val ctx = (contextBonus(fixedLeft, lang, p1, p2, effectiveHistory) + (contextBonus(right, lang, fixedLeft, p1, effectiveHistory) / 2)).coerceAtMost(2400)
                        val singlePenalty = if (right.length == 1) 200 else 0
                        val score = (avgLog * 600.0).toInt() - 1800 - singlePenalty + ctx
                        if (score > bestScore) {
                            bestScore = score
                            bestSplit = "${formatPart(fixedLeft)} ${formatPart(right)}"
                        }
                    }
                }
            }
        }
    }

    // 4B. 1-edit typo in BOTH halves of a concatenated pair: "модетчтоьы" -> "может чтобы"
    if (allowTypoSplits && bestSplit == null && len in 6..16) {
        for (i in 3..(len - 3)) {
            val left = lower.substring(0, i)
            val right = lower.substring(i)
            val leftTouches = if (hasFullTouches) touchPoints.subList(0, i) else emptyList()
            val rightTouches = if (hasFullTouches) touchPoints.subList(i, len) else emptyList()
            val fixedLeft = dict.findTopCandidates(
                lowerWord = left,
                touchPoints = leftTouches,
                keyCenters = keyCenters,
                avgKeyWidthPx = avgKeyWidthPx,
                maxResults = 1,
                maxEditsOverride = 1,
                maxVisitsOverride = 300,
                keyBiasX = keyBiasX,
                keyBiasY = keyBiasY,
                keySigmaX = keySigmaX,
                keySigmaY = keySigmaY,
            ).firstOrNull()?.first ?: continue
            val cfL = dict.getWordFrequency(fixedLeft)
            if (cfL < 500) continue
            val fixedRight = dict.findTopCandidates(
                lowerWord = right,
                touchPoints = rightTouches,
                keyCenters = keyCenters,
                avgKeyWidthPx = avgKeyWidthPx,
                maxResults = 1,
                maxEditsOverride = 1,
                maxVisitsOverride = 300,
                keyBiasX = keyBiasX,
                keyBiasY = keyBiasY,
                keySigmaX = keySigmaX,
                keySigmaY = keySigmaY,
            ).firstOrNull()?.first ?: continue
            val cfR = dict.getWordFrequency(fixedRight)
            if (cfR < 500) continue
            val avgLog = (ln(cfL + 1.0) + ln(cfR + 1.0)) * 0.5
            val ctx = (contextBonus(fixedLeft, lang, p1, p2, effectiveHistory) + (contextBonus(fixedRight, lang, fixedLeft, p1, effectiveHistory) / 2)).coerceAtMost(2200)
            val score = (avgLog * 580.0).toInt() - 2400 + ctx
            if (score > bestScore) {
                bestScore = score
                bestSplit = "${formatPart(fixedLeft)} ${formatPart(fixedRight)}"
            }
        }
    }

    val finalSplit = bestSplit ?: return null
    return finalSplit to bestScore
}



fun DictionaryEngine.checkRetroactiveCorrection(
    prevWord: String,
    currentWord: String,
    earlierWord: String?,
    lang: String,
    history: List<String> = emptyList(),
): String? {
    if (!loaded) return null
    val dict = getOrLoadBinaryDict(lang)
    return NeuralContextEngine.checkRetroactiveCorrection(
        prevWord = prevWord,
        currentWord = currentWord,
        earlierWord = earlierWord,
        lang = lang,
        history = history,
    ) { w1, w2 ->
        val userBi = wordBigramsByLang[lang]?.get(w1)?.get(w2) ?: 0
        val hasSeeded = DictionaryTables.SEEDED_BIGRAMS[lang]?.get(w1)?.contains(w2) == true ||
            precalcBigrams[lang]?.get(w1)?.contains(w2) == true
        val neuralBi = NeuralModelManager.loadedModel?.scoreBigram(w1, w2) ?: 0
        userBi * 120 + (if (hasSeeded) 250 else 0) + (neuralBi / 5)
    }
}

fun DictionaryEngine.buildGlideCorpus(lang: String): WordCorpusProvider {
    val dict = getOrLoadBinaryDict(lang)
    val userMap = userWordsByLang[lang]
    return object : WordCorpusProvider {
        override fun wordsForStartEnd(startChars: Set<Char>, endChars: Set<Char>): Sequence<Pair<String, Int>> =
            wordsForStartEnd(startChars, endChars, allowedChars = null)

        override fun wordsForStartEnd(
            startChars: Set<Char>,
            endChars: Set<Char>,
            allowedChars: Set<Char>?
        ): Sequence<Pair<String, Int>> {
            val out = LinkedHashMap<String, Int>(256)
            dict?.collectWordsByStartEnd(
                startChars = startChars,
                endChars = endChars,
                maxResults = 1800,
                allowedChars = allowedChars
            )?.forEach { (w, f) ->
                if (!isBlocked(w)) out[w] = f
            }
            if (lang == "en") {
                DictionaryTables.ENGLISH_CONTRACTIONS.forEach { (plain, contracted) ->
                    if (plain.length >= 2 && plain.first() in startChars && plain.last() in endChars && !isBlocked(contracted)) {
                        val prev = out[contracted] ?: 0
                        if (14_000 > prev) out[contracted] = 14_000
                    }
                }
            } else if (lang == "ru") {
                DictionaryTables.RUSSIAN_HYPHENATED.forEach { (plain, hyphenated) ->
                    if (plain.length >= 2 && plain.first() in startChars && plain.last() in endChars && !isBlocked(hyphenated)) {
                        val prev = out[hyphenated] ?: 0
                        if (12_000 > prev) out[hyphenated] = 12_000
                    }
                }
            }
            userMap?.forEach { (w, cnt) ->
                if (w.length >= 2 && w.first() in startChars && w.last() in endChars && !isBlocked(w)) {
                    val boosted = (cnt * 600).coerceIn(200, 65000)
                    val prev = out[w] ?: 0
                    if (boosted > prev) out[w] = boosted
                }
            }
            return out.asSequence().map { it.key to it.value }
        }
    }
}

fun DictionaryEngine.decodeGlide(
    rawPoints: List<GlidePoint>,
    keyGeometries: Map<Char, KeyGeometry>,
    avgKeyWidthPx: Float,
    lang: String,
    prevWord1: String? = null,
    prevWord2: String? = null,
    secondaryLanguages: Collection<String> = emptyList(),
    limit: Int = 5,
    keyBiasX: ((Char) -> Float)? = null,
    keyBiasY: ((Char) -> Float)? = null,
    history: List<String> = emptyList(),
): List<String> {
    if (!loaded || rawPoints.size < 2 || keyGeometries.isEmpty() || avgKeyWidthPx <= 1f) return emptyList()
    val effectiveKeys = if (keyBiasX != null || keyBiasY != null) {
        HashMap<Char, KeyGeometry>(keyGeometries.size).apply {
            for ((ch, g) in keyGeometries) {
                val bx = (keyBiasX?.invoke(ch) ?: 0f) * 0.65f
                val by = (keyBiasY?.invoke(ch) ?: 0f) * 0.65f
                put(ch, if (bx != 0f || by != 0f) g.copy(cx = g.cx + bx, cy = g.cy + by) else g)
            }
        }
    } else keyGeometries
    val corpus = buildGlideCorpus(lang)
    var rawCands = glideDecoder.decode(
        rawPoints = rawPoints,
        keys = effectiveKeys,
        corpus = corpus,
        avgKeyWidthPx = avgKeyWidthPx,
        limit = (limit * 3).coerceAtLeast(16)
    )
    val primTopCost = rawCands.firstOrNull()?.spatialCost ?: Float.POSITIVE_INFINITY
    if (secondaryLanguages.isNotEmpty() && (rawCands.isEmpty() || primTopCost > 1.85f)) {
        for (secLang in secondaryLanguages) {
            val sl = secLang.lowercase(Locale.ROOT)
            if (sl == lang || sl == "zh") continue
            val secCands = glideDecoder.decode(
                rawPoints = rawPoints,
                keys = effectiveKeys,
                corpus = buildGlideCorpus(sl),
                avgKeyWidthPx = avgKeyWidthPx,
                limit = limit
            )
            val secTop = secCands.firstOrNull() ?: continue
            if (rawCands.isEmpty() || secTop.spatialCost + 0.35f < primTopCost) {
                rawCands = (secCands + rawCands).sortedByDescending { it.score }
                break
            }
        }
    }
    if (rawCands.isEmpty()) return emptyList()
    val p1 = prevWord1?.trim()?.lowercase(Locale.ROOT)?.ifEmpty { null }
    val p2 = prevWord2?.trim()?.lowercase(Locale.ROOT)?.ifEmpty { null }
    val mappedList = rawCands
        .map { cand ->
            val mappedWord = when (lang) {
                "en" -> DictionaryTables.ENGLISH_CONTRACTIONS[cand.word.lowercase(Locale.ROOT)] ?: cand.word
                "ru" -> DictionaryTables.RUSSIAN_HYPHENATED[cand.word.lowercase(Locale.ROOT)] ?: cand.word
                else -> cand.word
            }
            cand to mappedWord
        }
        .filter { (_, w) -> !isBlocked(w) }
    val effectiveHistory = if (history.isNotEmpty()) {
        history.takeLast(14)
    } else {
        if (p1 != null) (if (p2 != null) listOf(p2, p1) else listOf(p1)) else emptyList()
    }
    if (effectiveHistory.isNotEmpty() && NeuralOnnxEngine.isT9ProLoaded && mappedList.isNotEmpty()) {
        NeuralOnnxEngine.scoreT9ContextBatch(effectiveHistory, mappedList.map { it.second })
    }
    val neuralCtxCap = if (NeuralOnnxEngine.isT9ProLoaded) 0.85f else 0.45f
    val ranked = mappedList
        .sortedByDescending { (cand, w) ->
            val rawNeuralCtx = if (effectiveHistory.isNotEmpty()) {
                NeuralContextEngine.scoreLongContext(w, effectiveHistory, lang)
            } else 0f
            val neuralCtx = (kotlin.math.tanh((rawNeuralCtx * 0.45f).toDouble()).toFloat()) * neuralCtxCap
            cand.score + contextBonus(w, lang, p1, p2, effectiveHistory) * 0.00075f + neuralCtx
        }
        .map { (_, w) -> w }
        .distinct()
        .toMutableList()

    if (lang == "en" && ranked.isNotEmpty()) {
        val extra = DictionaryTables.ENGLISH_AMBIGUOUS_CONTRACTIONS[ranked.first().lowercase(Locale.ROOT)]
        if (extra != null && !isBlocked(extra) && extra !in ranked) {
            ranked.add(1.coerceAtMost(ranked.size), extra)
        }
    }
    return ranked.take(limit)
}

fun DictionaryEngine.decodeGlideBeam(
    rawPoints: List<GlidePoint>,
    keyGeometries: Map<Char, KeyGeometry>,
    avgKeyWidthPx: Float,
    lang: String,
    prevWord1: String? = null,
    prevWord2: String? = null,
    secondaryLanguages: Collection<String> = emptyList(),
    limit: Int = 5,
    keyBiasX: ((Char) -> Float)? = null,
    keyBiasY: ((Char) -> Float)? = null,
    history: List<String> = emptyList(),
): Pair<List<String>, List<Pair<String, Int>>> {
    val ranked = decodeGlide(
        rawPoints = rawPoints,
        keyGeometries = keyGeometries,
        avgKeyWidthPx = avgKeyWidthPx,
        lang = lang,
        prevWord1 = prevWord1,
        prevWord2 = prevWord2,
        secondaryLanguages = secondaryLanguages,
        limit = limit,
        keyBiasX = keyBiasX,
        keyBiasY = keyBiasY,
        history = history,
    )
    val beam = ranked.mapIndexed { idx, w ->
        val clean = w.lowercase(Locale.ROOT)
        val freq = getOrLoadBinaryDict(lang)?.getWordFrequency(clean) ?: 100
        val base = (ln((freq + 1).toDouble()) * 420.0).toInt() + clean.length * 900 - idx * 950
        clean to base
    }
    return ranked to beam
}

fun DictionaryEngine.suggestPinyin(rawPinyin: String, maxResults: Int = 8): List<String> =
    PinyinEngine.suggest(context, rawPinyin, maxResults)

