package com.serenetype.keyboard.data

import java.util.Locale
import com.serenetype.keyboard.nlp.*
import com.serenetype.keyboard.gesture.*

import com.serenetype.keyboard.nlp.GrammarContextScorer
import com.serenetype.keyboard.nlp.MorphologyEngine
import com.serenetype.keyboard.nlp.NeuralContextEngine
import com.serenetype.keyboard.nlp.NeuralOnnxEngine
import com.serenetype.keyboard.nlp.PhraseBeamDecoder
import kotlin.math.abs
import kotlin.math.ln


fun DictionaryEngine.suggestStarterWords(lang: String, maxResults: Int = 3): List<String> {
    val out = LinkedHashSet<String>(maxResults * 2)
    val userTop = userWordsByLang[lang]
        ?.entries
        ?.asSequence()
        ?.filter { (w, _) -> w.length >= 2 && !isBlocked(w) }
        ?.sortedByDescending { it.value }
        ?.take(maxResults)
        ?.map { it.key }
        ?.toList()
        .orEmpty()
    out.addAll(userTop)
    val defaults = when (lang) {
        "ru" -> listOf("Привет", "Как", "Да")
        "uk" -> listOf("Привіт", "Як", "Так")
        "es" -> listOf("Hola", "Sí", "Gracias")
        "fr" -> listOf("Bonjour", "Oui", "Merci")
        "de" -> listOf("Hallo", "Ja", "Danke")
        "pt" -> listOf("Olá", "Tudo", "Obrigado")
        "it" -> listOf("Ciao", "Sì", "Grazie")
        "ar" -> listOf("مرحبا", "كيف", "شكرا")
        "hi" -> listOf("नमस्ते", "मैं", "हाँ")
        "zh" -> listOf("你好", "我", "谢谢")
        else -> listOf("I", "The", "Hi")
    }
    for (d in defaults) {
        if (out.size >= maxResults) break
        out.add(d)
    }
    return out.take(maxResults).toList()
}

private fun matchesLanguageScript(word: String, lang: String): Boolean {
    if (word.isEmpty()) return false
    return when (lang) {
        "ru" -> word.all { it in '\u0400'..'\u04FF' || it == '-' } &&
            word.none { it == 'і' || it == 'ї' || it == 'є' || it == 'ґ' }
        "uk" -> word.all { it in '\u0400'..'\u04FF' || it == '\'' || it == '-' } &&
            word.none { it == 'ы' || it == 'э' || it == 'ъ' || it == 'ё' }
        "en" -> word.all { it in 'a'..'z' || it in 'A'..'Z' || it == '\'' || it == '-' }
        else -> true
    }
}

fun DictionaryEngine.suggestNextWords(
    lang: String,
    prevWord1: String?,
    prevWord2: String? = null,
    maxResults: Int = 3,
    history: List<String> = emptyList(),
): List<String> {
    if (!loaded) return emptyList()
    val p1 = prevWord1?.trim()?.lowercase(Locale.ROOT)?.ifEmpty { null } ?: return emptyList()
    val p2 = prevWord2?.trim()?.lowercase(Locale.ROOT)?.ifEmpty { null }
    val scored = LinkedHashMap<String, Int>(16)

    if (!p2.isNullOrEmpty()) {
        val triKey = "$p2 $p1"
        precalcTrigrams[lang]?.get(triKey)?.forEachIndexed { idx, nx ->
            if (!isBlocked(nx)) {
                scored[nx] = (scored[nx] ?: 0) + (2400 - idx * 60)
            }
        }
        DictionaryTables.SEEDED_TRIGRAMS[lang]?.get(triKey)?.forEachIndexed { idx, nx ->
            if (!isBlocked(nx)) {
                val base = 2400 - idx * 60
                val prev = scored[nx] ?: 0
                if (base > prev) scored[nx] = base
            }
        }
        wordTrigramsByLang[lang]?.get(triKey)?.forEach { (nx, cnt) ->
            if (!isBlocked(nx)) {
                scored[nx] = (scored[nx] ?: 0) + cnt * 2200
            }
        }
    }
    wordBigramsByLang[lang]?.get(p1)?.forEach { (nx, cnt) ->
        if (!isBlocked(nx)) {
            scored[nx] = (scored[nx] ?: 0) + cnt * 1100
        }
    }
    precalcBigrams[lang]?.get(p1)?.forEachIndexed { idx, nx ->
        if (!isBlocked(nx)) {
            val base = 950 - idx * 35
            val prev = scored[nx] ?: 0
            if (base > prev) scored[nx] = base
        }
    }
    DictionaryTables.SEEDED_BIGRAMS[lang]?.get(p1)?.forEachIndexed { idx, nx ->
        if (!isBlocked(nx)) {
            val base = 900 - idx * 40
            val prev = scored[nx] ?: 0
            if (base > prev) scored[nx] = base
        }
    }
    val hist = if (history.isNotEmpty()) {
        history.takeLast(14)
    } else {
        if (!p2.isNullOrEmpty()) listOf(p2, p1) else listOf(p1)
    }
    if (NeuralOnnxEngine.isT9ProLoaded) {
        val neuralPreds = NeuralOnnxEngine.predictNextWords(hist, maxResults = (maxResults * 3).coerceAtLeast(8))
        neuralPreds.forEachIndexed { idx, (nx, logProb) ->
            if (!isBlocked(nx) && matchesLanguageScript(nx, lang)) {
                val neuralBase = (1900 + (logProb + 4.0f) * 260f - idx * 70f).toInt().coerceIn(500, 2600)
                val prev = scored[nx]
                scored[nx] = if (prev == null) neuralBase else (prev + 450).coerceAtLeast(neuralBase)
            }
        }
    }
    if (scored.isEmpty()) return emptyList()
    return scored.entries
        .map { (cand, baseScore) ->
            val gram = GrammarContextScorer.score(cand, lang, p1, p2)
            val neural = (NeuralContextEngine.scoreLongContext(cand, hist, lang) * 450f).toInt()
            cand to (baseScore + gram + neural)
        }
        .sortedByDescending { it.second }
        .take(maxResults)
        .map { it.first }
}

fun DictionaryEngine.suggestCandidates(
    word: String,
    lang: String,
    prevWord1: String? = null,
    prevWord2: String? = null,
    touchPoints: List<Pair<Float, Float>?> = emptyList(),
    keyCenters: Map<Char, Pair<Float, Float>> = emptyMap(),
    avgKeyWidthPx: Float = 0f,
    maxResults: Int = 3,
    secondaryLang: String? = null,
    keyBiasX: ((Char) -> Float)? = null,
    keyBiasY: ((Char) -> Float)? = null,
    keySigmaX: ((Char) -> Float)? = null,
    keySigmaY: ((Char) -> Float)? = null,
    history: List<String> = emptyList(),
): List<String> {
    if (!loaded || word.isEmpty() || word.length > 18) return emptyList()
    if (!DictionaryTables.isValidWordToken(word)) return emptyList()
    val lower = word.lowercase(Locale.ROOT)
    val p1 = prevWord1?.trim()?.lowercase(Locale.ROOT)?.ifEmpty { null }
    val p2 = prevWord2?.trim()?.lowercase(Locale.ROOT)?.ifEmpty { null }

    if (lower.length == 1) {
        val scored1 = LinkedHashMap<String, Int>(12)
        if (lang == "en" && lower == "i") {
            scored1["I"] = 35000
        }
        userWordsByFirstChar[lang]?.get(lower[0])?.forEach { (cand, count) ->
            if (!isBlocked(cand) && cand.startsWith(lower)) {
                scored1[cand] = 10000 + (ln((count + 1).toDouble()) * 800.0).toInt() + contextBonus(cand, lang, p1, p2)
            }
        }
        getOrLoadBinaryDict(lang)?.findPrefixCompletions(lower, maxResults = maxResults * 2)?.forEach { (cand, baseScore) ->
            if (!isBlocked(cand)) {
                val sc = baseScore + contextBonus(cand, lang, p1, p2)
                val prev = scored1[cand]
                if (prev == null || sc > prev) scored1[cand] = sc
            }
        }
        return scored1.entries
            .sortedByDescending { it.value }
            .take(maxResults)
            .map { preserveCase(word, it.key) }
    }

    val scored = LinkedHashMap<String, Int>()
    if (lang == "ru") {
        DictionaryTables.RUSSIAN_HYPHENATED[lower]?.let { scored[it] = 25000 }
    }
    DictionaryTables.LANGUAGE_DIACRITIC_FIXES[lang]?.get(lower)?.let { fixed ->
        scored[fixed] = 25500
    }
    if (lang == "en") {
        val directContraction = DictionaryTables.ENGLISH_CONTRACTIONS[lower]
        if (directContraction != null) {
            scored[directContraction.lowercase(Locale.ROOT)] = 26000
        } else {
            DictionaryTables.ENGLISH_AMBIGUOUS_CONTRACTIONS[lower]?.let { amb ->
                scored[amb.lowercase(Locale.ROOT)] = 18500
            }
        }
    }
    val exactKnown = isKnown(lower, lang)
    if (exactKnown) {
        scored[lower] = 22000 + contextBonus(lower, lang, p1, p2)
    }
    val firstCharBucket = userWordsByFirstChar[lang]?.get(lower[0])
    if (firstCharBucket != null && firstCharBucket.isNotEmpty()) {
        val wLen = lower.length
        for ((cand, count) in firstCharBucket) {
            if (!isBlocked(cand) && cand.length >= wLen && cand.startsWith(lower)) {
                val sc = 9500 + (ln((count + 1).toDouble()) * 800.0).toInt() + contextBonus(cand, lang, p1, p2)
                val prev = scored[cand]
                if (prev == null || sc > prev) scored[cand] = sc
            }
        }
    }
    val langUserWords = userWordsByLang[lang]
    if (langUserWords != null && langUserWords.isNotEmpty() && lower.length >= 3) {
        val wLen = lower.length
        val lowerTail = lower.substring(1)
        for ((cand, count) in langUserWords) {
            if (isBlocked(cand)) continue
            val cLen = cand.length
            if (abs(cLen - wLen) > 1) continue
            if (cand.startsWith(lower)) continue
            if ((cand[0] == lower[0] || (cLen > 1 && cand[1] == lower[0]) || cand[0] == lower[1] || cand.endsWith(lowerTail)) &&
                isEditDistanceOne(lower, cand)
            ) {
                val sc = 5500 + (ln((count + 1).toDouble()) * 800.0).toInt() + contextBonus(cand, lang, p1, p2)
                val prev = scored[cand]
                if (prev == null || sc > prev) scored[cand] = sc
            }
        }
    }
    val rejectedForLower = rejectedCorrectionPairs[lower]
    val effectiveHistory = if (history.isNotEmpty()) {
        history.takeLast(14)
    } else {
        if (!p1.isNullOrEmpty()) (if (!p2.isNullOrEmpty()) listOf(p2, p1) else listOf(p1)) else emptyList()
    }
    val topCands = getOrLoadBinaryDict(lang)?.findTopCandidates(
        lowerWord = lower,
        touchPoints = touchPoints,
        keyCenters = keyCenters,
        avgKeyWidthPx = avgKeyWidthPx,
        maxResults = 12,
        maxEditsOverride = if (lower.length >= 5) null else 1,
        maxVisitsOverride = 1400,
        keyBiasX = keyBiasX,
        keyBiasY = keyBiasY,
        keySigmaX = keySigmaX,
        keySigmaY = keySigmaY,
    ).orEmpty()
    if (effectiveHistory.isNotEmpty() && NeuralOnnxEngine.isT9ProLoaded && topCands.isNotEmpty()) {
        NeuralOnnxEngine.scoreT9ContextBatch(effectiveHistory, topCands.map { it.first })
    }
    for ((cand, baseScore) in topCands) {
        if (isBlocked(cand)) continue
        if (rejectedForLower != null && cand in rejectedForLower) continue
        val sc = baseScore + contextBonus(cand, lang, p1, p2, effectiveHistory)
        val prev = scored[cand]
        if (prev == null || sc > prev) scored[cand] = sc
    }
    val prefixCands = getOrLoadBinaryDict(lang)?.findPrefixCompletions(lower, maxResults = 12).orEmpty()
    for ((cand, baseScore) in prefixCands) {
        if (isBlocked(cand)) continue
        val sc = baseScore + contextBonus(cand, lang, p1, p2, effectiveHistory)
        val prev = scored[cand]
        if (prev == null || sc > prev) scored[cand] = sc
    }
    if (!exactKnown) {
        getOrLoadBinaryDict(lang)?.let { dict ->
            val infList = MorphologyEngine.suggestInflectedCorrections(lower, lang, dict, ::isBlocked, maxResults = 6)
            for ((inf, infBaseScore) in infList) {
                if (rejectedForLower != null && inf in rejectedForLower) continue
                val sc = infBaseScore + contextBonus(inf, lang, p1, p2, effectiveHistory)
                val prev = scored[inf]
                if (prev == null || sc > prev) scored[inf] = sc
            }
        }
    }
    if (lower.length >= 3 && !exactKnown) {
        val allowTypo = scored.values.none { it >= 5200 }
        trySplitMissedSpace(lower, lang, p1, p2, touchPoints, keyCenters, avgKeyWidthPx, allowTypoSplits = allowTypo, keyBiasX = keyBiasX, keyBiasY = keyBiasY)?.let { (split, splitScore) ->
            val boosted = splitScore + 1200
            val prev = scored[split]
            if (prev == null || boosted > prev) scored[split] = boosted
        }
    }
    if (lower.length >= 3 && !exactKnown && secondaryLang != null) {
        DictionaryTables.translitWrongLayout(lower, lang)?.let { (mapped, targetLang) ->
            if (targetLang == secondaryLang && !isBlocked(mapped) && isKnown(mapped, targetLang)) {
                scored[mapped] = 23500
            }
        }
    }
    val primary = scored.entries
        .sortedByDescending { it.value }
        .take(maxResults)
        .map { preserveCase(word, it.key) }
    if (secondaryLang != null && secondaryLang != lang && secondaryLang in DictionaryTables.SUPPORTED_LANGS) {
        val sec = suggestCandidates(
            word = word,
            lang = secondaryLang,
            prevWord1 = prevWord1,
            prevWord2 = prevWord2,
            touchPoints = touchPoints,
            keyCenters = keyCenters,
            avgKeyWidthPx = avgKeyWidthPx,
            maxResults = 1,
            secondaryLang = null,
            keyBiasX = keyBiasX,
            keyBiasY = keyBiasY,
            keySigmaX = keySigmaX,
            keySigmaY = keySigmaY,
            history = effectiveHistory,
        )
        if (sec.isNotEmpty() && sec.first() !in primary) {
            return (primary.take(maxResults - 1) + sec.first()).distinct().take(maxResults)
        }
    }
    return primary
}

internal fun DictionaryEngine.hasAccidentalMidUpper(word: String): Boolean {
    if (word.length < 2) return false
    if (word.all { !it.isLetter() || it.isUpperCase() }) return false
    for (i in 1 until word.length) {
        if (word[i].isUpperCase()) return true
    }
    return false
}

fun DictionaryEngine.getScoredBeamCandidates(
    word: String,
    lang: String,
    touchPoints: List<Pair<Float, Float>?> = emptyList(),
    keyCenters: Map<Char, Pair<Float, Float>> = emptyMap(),
    avgKeyWidthPx: Float = 0f,
    maxResults: Int = 4,
    keyBiasX: ((Char) -> Float)? = null,
    keyBiasY: ((Char) -> Float)? = null,
    keySigmaX: ((Char) -> Float)? = null,
    keySigmaY: ((Char) -> Float)? = null,
): List<Pair<String, Int>> {
    if (!loaded || word.length < 2 || word.length > 18) return emptyList()
    val lower = word.lowercase(Locale.ROOT)
    val dict = getOrLoadBinaryDict(lang) ?: return emptyList()
    val raw = dict.findTopCandidates(
        lowerWord = lower,
        touchPoints = touchPoints,
        keyCenters = keyCenters,
        avgKeyWidthPx = avgKeyWidthPx,
        maxResults = maxResults,
        maxEditsOverride = 1,
        maxVisitsOverride = 1200,
        keyBiasX = keyBiasX,
        keyBiasY = keyBiasY,
        keySigmaX = keySigmaX,
        keySigmaY = keySigmaY,
    )
    return raw.filter { !isBlocked(it.first) }
}

fun DictionaryEngine.decodeJointPhrase(
    prevWordCommitted: String,
    prevCandidates: List<Pair<String, Int>>,
    currWordTyped: String,
    currCandidates: List<Pair<String, Int>>,
    earlierWord: String?,
    lang: String,
    autocorrectMode: AutocorrectMode = AutocorrectMode.BALANCED,
    history: List<String> = emptyList(),
): PhraseBeamDecoder.JointDecodeResult? {
    if (!loaded) return null
    val minGain = when (autocorrectMode) {
        AutocorrectMode.LIGHT -> 1850
        AutocorrectMode.BALANCED -> 1150
        AutocorrectMode.AGGRESSIVE -> 750
    }
    val histForOnnx = if (history.isNotEmpty()) {
        history.takeLast(12)
    } else {
        earlierWord?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }?.let { listOf(it) } ?: emptyList()
    }
    return PhraseBeamDecoder.decodeJoint(
        prevWordCommitted = prevWordCommitted,
        prevCandidates = prevCandidates,
        currWordTyped = currWordTyped,
        currCandidates = currCandidates,
        earlierWord = earlierWord,
        lang = lang,
        bigramScore = { w1, w2 ->
            val userBi = (wordBigramsByLang[lang]?.get(w1)?.get(w2) ?: 0) * 900
            val seeded = if (DictionaryTables.SEEDED_BIGRAMS[lang]?.get(w1)?.contains(w2) == true ||
                precalcBigrams[lang]?.get(w1)?.contains(w2) == true
            ) 2200 else 0
            val neuralBi = NeuralModelManager.loadedModel?.scoreBigram(w1, w2) ?: 0
            userBi.coerceAtMost(3600) + seeded + neuralBi
        },
        trigramScore = { w0, w1, w2 ->
            val triKey = "$w0 $w1"
            val userTri = (wordTrigramsByLang[lang]?.get(triKey)?.get(w2) ?: 0) * 1650
            val seededTri = if (DictionaryTables.SEEDED_TRIGRAMS[lang]?.get(triKey)?.contains(w2) == true ||
                precalcTrigrams[lang]?.get(triKey)?.contains(w2) == true
            ) 3000 else 0
            userTri.coerceAtMost(5200) + seededTri
        },
        neuralBidirScore = if (NeuralOnnxEngine.isT9ProLoaded) {
            { pCand, cCand ->
                (NeuralOnnxEngine.scoreT9Context(history = histForOnnx, candidate = pCand, nextWord = cCand) * 650f).toInt()
            }
        } else null,
        minJointGain = minGain,
    )
}

internal fun DictionaryEngine.isPhoneticOrHomophone1Edit(a: String, b: String): Boolean {
    if (a.length != b.length) return false
    var diffIdx = -1
    for (i in a.indices) {
        if (a[i] != b[i]) {
            if (diffIdx >= 0) return false
            diffIdx = i
        }
    }
    if (diffIdx < 0) return false
    val c1 = a[diffIdx]
    val c2 = b[diffIdx]
    return (c1 == 'з' && c2 == 'с') || (c1 == 'с' && c2 == 'з') ||
        (c1 == 'у' && c2 == 'ю') || (c1 == 'ю' && c2 == 'у') ||
        (c1 == 'а' && c2 == 'я') || (c1 == 'я' && c2 == 'а') ||
        (c1 == 'о' && c2 == 'а') || (c1 == 'а' && c2 == 'о') ||
        (c1 == 'е' && c2 == 'и') || (c1 == 'и' && c2 == 'е') ||
        (c1 == 'е' && c2 == 'ё') || (c1 == 'ё' && c2 == 'е') ||
        (c1 == 'д' && c2 == 'т') || (c1 == 'т' && c2 == 'д') ||
        (c1 == 'б' && c2 == 'п') || (c1 == 'п' && c2 == 'б') ||
        (c1 == 'в' && c2 == 'ф') || (c1 == 'ф' && c2 == 'в') ||
        (c1 == 'г' && c2 == 'к') || (c1 == 'к' && c2 == 'г') ||
        (c1 == 'ж' && c2 == 'ш') || (c1 == 'ш' && c2 == 'ж') ||
        (c1 == 'o' && c2 == 'a') || (c1 == 'a' && c2 == 'o') ||
        (c1 == 'e' && c2 == 'i') || (c1 == 'i' && c2 == 'e') ||
        (c1 == 'c' && c2 == 's') || (c1 == 's' && c2 == 'c')
}
