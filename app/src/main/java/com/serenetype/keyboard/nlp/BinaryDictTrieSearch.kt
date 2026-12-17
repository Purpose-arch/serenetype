package com.serenetype.keyboard.nlp

import java.io.BufferedOutputStream
import java.io.DataOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import kotlin.math.ln

/**
 * Compact memory-mapped binary Trie dictionary (.sdict v2):
 * - Zero JVM object allocations per word on load (backed by MappedByteBuffer).
 * - O(word.length * log K) exact lookup.
 * - O(prefix.length * log K) next-character probability priors + embedded char bigrams.
 * - Bayesian-inspired DFS Damerau-Levenshtein automaton (up to 2 edits for len >= 5)
 *   with continuous quadratic/Gaussian spatial touch scoring + log-frequency language model.
 */

fun BinaryDict.findTopCandidates(
    lowerWord: String,
    touchPoints: List<Pair<Float, Float>?>,
    keyCenters: Map<Char, Pair<Float, Float>>,
    avgKeyWidthPx: Float,
    maxResults: Int = 6,
    maxEditsOverride: Int? = null,
    maxVisitsOverride: Int? = null,
    keyBiasX: ((Char) -> Float)? = null,
    keyBiasY: ((Char) -> Float)? = null,
): List<Pair<String, Int>> {
    val len = lowerWord.length
    if (len < 2 || len > 18) return emptyList()

    val maxEdits = maxEditsOverride ?: if (len >= 4) 2 else 1
    val candidates = HashMap<String, Int>(16)
    val hasGeom = avgKeyWidthPx > 1f && keyCenters.isNotEmpty()
    val pathBuf = CharArray(len + 3)
    var dfsVisits = 0
    val maxDfsVisits = maxVisitsOverride ?: 9000

    // Flatten keyCenters into primitive arrays to avoid Char boxing in DFS inner loop
    val asciiValid = BooleanArray(26)
    val asciiX = FloatArray(26)
    val asciiY = FloatArray(26)
    val cyrValid = BooleanArray(32)
    val cyrX = FloatArray(32)
    val cyrY = FloatArray(32)
    var extraChars: CharArray? = null
    var extraX: FloatArray? = null
    var extraY: FloatArray? = null
    var extraCount = 0

    if (hasGeom) {
        var extras: ArrayList<Triple<Char, Float, Float>>? = null
        for ((ch, pos) in keyCenters) {
            val bx = keyBiasX?.invoke(ch) ?: 0f
            val by = keyBiasY?.invoke(ch) ?: 0f
            val px = pos.first + bx
            val py = pos.second + by
            val c = ch.code
            if (c in 'a'.code..'z'.code) {
                val idx = c - 'a'.code
                asciiValid[idx] = true
                asciiX[idx] = px
                asciiY[idx] = py
            } else if (c in 'а'.code..'я'.code) {
                val idx = c - 'а'.code
                cyrValid[idx] = true
                cyrX[idx] = px
                cyrY[idx] = py
            } else {
                (extras ?: ArrayList<Triple<Char, Float, Float>>(6).also { extras = it })
                    .add(Triple(ch, px, py))
            }
        }
        val extList = extras
        if (extList != null && extList.isNotEmpty()) {
            extraCount = extList.size
            val ec = CharArray(extraCount)
            val ex = FloatArray(extraCount)
            val ey = FloatArray(extraCount)
            for (i in extList.indices) {
                ec[i] = extList[i].first
                ex[i] = extList[i].second
                ey[i] = extList[i].third
            }
            extraChars = ec
            extraX = ex
            extraY = ey
        }
    }

    fun centerIndex(ch: Char): Int {
        val c = ch.code
        if (c in 'a'.code..'z'.code) {
            val i = c - 'a'.code
            return if (asciiValid[i]) i else -1
        }
        if (c in 'а'.code..'я'.code) {
            val i = c - 'а'.code
            return if (cyrValid[i]) 100 + i else -1
        }
        val ec = extraChars ?: return -1
        for (i in 0 until extraCount) {
            if (ec[i] == ch) return 200 + i
        }
        return -1
    }

    fun centerX(slot: Int): Float = when {
        slot < 100 -> asciiX[slot]
        slot < 200 -> cyrX[slot - 100]
        else -> extraX?.get(slot - 200) ?: 0f
    }

    fun centerY(slot: Int): Float = when {
        slot < 100 -> asciiY[slot]
        slot < 200 -> cyrY[slot - 100]
        else -> extraY?.get(slot - 200) ?: 0f
    }

    val invWidthSq = if (hasGeom) 1f / (avgKeyWidthPx * avgKeyWidthPx) else 0f
    val maxSubDistSq = if (hasGeom) 2.15f * 2.15f * avgKeyWidthPx * avgKeyWidthPx else 0f
    val maxNeighborDistSq = if (hasGeom) 1.45f * 1.45f * avgKeyWidthPx * avgKeyWidthPx else 0f

    val touchValid = BooleanArray(len)
    val touchX = FloatArray(len)
    val touchY = FloatArray(len)
    if (hasGeom) {
        for (i in 0 until len) {
            val tp = touchPoints.getOrNull(i)
            if (tp != null) {
                touchValid[i] = true
                touchX[i] = tp.first
                touchY[i] = tp.second
            } else {
                val slot = centerIndex(lowerWord[i])
                if (slot >= 0) {
                    touchValid[i] = true
                    touchX[i] = centerX(slot)
                    touchY[i] = centerY(slot)
                }
            }
        }
    }

    fun foldBaseLatinOrCyr(ch: Char): Char = when (ch) {
        'á', 'à', 'â', 'ä', 'ã', 'å', 'ą', 'ă' -> 'a'
        'é', 'è', 'ê', 'ë', 'ę', 'ě' -> 'e'
        'í', 'ì', 'î', 'ï', 'ı' -> 'i'
        'ó', 'ò', 'ô', 'ö', 'õ', 'ø', 'ő' -> 'o'
        'ú', 'ù', 'û', 'ü', 'ű', 'ů' -> 'u'
        'ç', 'ć', 'č' -> 'c'
        'ñ', 'ń', 'ň' -> 'n'
        'ś', 'š', 'ş', 'ß' -> 's'
        'ź', 'ż', 'ž' -> 'z'
        'ł', 'ľ' -> 'l'
        'ř' -> 'r'
        'ď', 'đ' -> 'd'
        'ť', 'ț' -> 't'
        'ğ' -> 'g'
        'ý', 'ÿ' -> 'y'
        'ё' -> 'е'
        'ґ' -> 'г'
        'є' -> 'е'
        'і', 'ї' -> 'и'
        else -> ch
    }

    fun isStaticAdjacent(a: Char, b: Char): Boolean {
        val fa = foldBaseLatinOrCyr(a)
        val fb = foldBaseLatinOrCyr(b)
        return when (fa) {
            'й' -> fb in "цуф"
            'ц' -> fb in "йуфыв"
            'у' -> fb in "цквыа"
            'к' -> fb in "уеавп"
            'е' -> fb in "кнпапр"
            'н' -> fb in "егпро"
            'г' -> fb in "ншрол"
            'ш' -> fb in "гщлдо"
            'щ' -> fb in "шзджл"
            'з' -> fb in "щхжэд"
            'х' -> fb in "зъэж"
            'ъ' -> fb in "хэ"
            'ф' -> fb in "йцычя"
            'ы' -> fb in "цчсвф"
            'в' -> fb in "уысмика"
            'а' -> fb in "квмитп"
            'п' -> fb in "еаитьр"
            'р' -> fb in "нптьбо"
            'о' -> fb in "грбьл"
            'л' -> fb in "шоджбю"
            'д' -> fb in "щлжэюб"
            'ж' -> fb in "здхэю"
            'э' -> fb in "зхъж"
            'я' -> fb in "фыч"
            'ч' -> fb in "яывс"
            'с' -> fb in "чвам"
            'м' -> fb in "сапи"
            'и' -> fb in "мпрт"
            'т' -> fb in "ироь"
            'ь' -> fb in "толб"
            'б' -> fb in "ьоджю"
            'ю' -> fb in "блджэ"
            'ё' -> fb in "йц"
            'q' -> fb in "wa"
            'w' -> fb in "qesad"
            'e' -> fb in "wrsdf"
            'r' -> fb in "etdfg"
            't' -> fb in "ryfgh"
            'y' -> fb in "tughj"
            'u' -> fb in "yihjk"
            'i' -> fb in "uojkl"
            'o' -> fb in "ipkl"
            'p' -> fb in "ol"
            'a' -> fb in "qwsz"
            's' -> fb in "qwedxz"
            'd' -> fb in "wersfxc"
            'f' -> fb in "ertdgcv"
            'g' -> fb in "rtyfhvb"
            'h' -> fb in "tyugjbn"
            'j' -> fb in "yuihknm"
            'k' -> fb in "uiojlm"
            'l' -> fb in "iopk"
            'z' -> fb in "asx"
            'x' -> fb in "zsdc"
            'c' -> fb in "xdfv"
            'v' -> fb in "cfgb"
            'b' -> fb in "vghn"
            'n' -> fb in "bhjm"
            'm' -> fb in "njk"
            else -> false
        }
    }

    fun continuousSpatialScore(idx: Int, candCh: Char, allowFar: Boolean): Int {
        val origCh = lowerWord[idx]
        if ((origCh == 'е' && candCh == 'ё') || (origCh == 'ё' && candCh == 'е')) return 3100
        if ((origCh == 'ь' && candCh == 'ъ') || (origCh == 'ъ' && candCh == 'ь')) return 2850
        if (foldBaseLatinOrCyr(origCh) == foldBaseLatinOrCyr(candCh) && origCh != candCh) return 2950
        val staticAdjBonus = if (isStaticAdjacent(origCh, candCh)) 1450 else 0
        if (!hasGeom) return staticAdjBonus
        val slot = centerIndex(candCh)
        if (slot < 0) return if (staticAdjBonus > 0) staticAdjBonus else -350
        if (!touchValid[idx]) return if (staticAdjBonus > 0) staticAdjBonus else -450
        val dx = touchX[idx] - centerX(slot)
        val dy = touchY[idx] - centerY(slot)
        val distSq = dx * dx + dy * dy
        // Anisotropic 2D Gaussian log-likelihood (sigmaX=0.55W, sigmaY=0.62W)
        val normGauss = (dx * dx) * invWidthSq / (2f * 0.55f * 0.55f) +
            (dy * dy) * invWidthSq / (2f * 0.62f * 0.62f)
        val gaussScore = (3400f - normGauss * 950f).toInt()
        if (distSq > maxSubDistSq) {
            return if (allowFar) {
                gaussScore.coerceAtLeast(-2100)
            } else {
                Int.MIN_VALUE
            }
        }
        return gaussScore
    }

    fun neighborProximityBonus(chA: Char, chB: Char, hitBonus: Int): Int {
        if (!hasGeom) return if (isStaticAdjacent(chA, chB)) hitBonus else 0
        val sA = centerIndex(chA)
        if (sA < 0) return 0
        val sB = centerIndex(chB)
        if (sB < 0) return 0
        val dx = centerX(sA) - centerX(sB)
        val dy = centerY(sA) - centerY(sB)
        return if (dx * dx + dy * dy <= maxNeighborDistSq) hitBonus else -600
    }

    fun phoneticPairScore(a: Char, b: Char): Int {
        val fa = foldBaseLatinOrCyr(a)
        val fb = foldBaseLatinOrCyr(b)
        if (fa == fb && a != b) return 2750
        return when {
            (fa == 'о' && fb == 'а') || (fa == 'а' && fb == 'о') -> 1250
            (fa == 'е' && fb == 'и') || (fa == 'и' && fb == 'е') -> 1200
            (fa == 'и' && fb == 'я') || (fa == 'я' && fb == 'и') -> 1050
            (fa == 'т' && fb == 'д') || (fa == 'д' && fb == 'т') -> 1150
            (fa == 'п' && fb == 'б') || (fa == 'б' && fb == 'п') -> 1150
            (fa == 'с' && fb == 'з') || (fa == 'з' && fb == 'с') -> 1650
            (fa == 'ф' && fb == 'в') || (fa == 'в' && fb == 'ф') -> 1100
            (fa == 'г' && fb == 'к') || (fa == 'к' && fb == 'г') -> 1100
            (fa == 'a' && fb == 'e') || (fa == 'e' && fb == 'a') -> 1150
            (fa == 'e' && fb == 'i') || (fa == 'i' && fb == 'e') -> 1250
            (fa == 'o' && fb == 'a') || (fa == 'a' && fb == 'o') -> 1350
            (fa == 'i' && fb == 'a') || (fa == 'a' && fb == 'i') -> 1150
            (fa == 'c' && fb == 'k') || (fa == 'k' && fb == 'c') -> 1100
            (fa == 'c' && fb == 's') || (fa == 's' && fb == 'c') -> 1550
            (fa == 'b' && fb == 'v') || (fa == 'v' && fb == 'b') -> 1050
            (fa == 'g' && fb == 'j') || (fa == 'j' && fb == 'g') -> 1150
            (fa == 'f' && fb == 'g') || (fa == 'g' && fb == 'f') -> 1450
            (fa == 'u' && fb == 'o') || (fa == 'o' && fb == 'u') -> 1050
            else -> Int.MIN_VALUE
        }
    }

    var currentVisitBudget = maxDfsVisits
    var minEditsToRecord = 0
    var allowRootEdits = true
    var onlyNearEdits = false

    fun isNearEditChar(idx: Int, ch: Char, targetCh: Char): Boolean {
        if (isStaticAdjacent(targetCh, ch)) return true
        if (phoneticPairScore(targetCh, ch) != Int.MIN_VALUE) return true
        if (foldBaseLatinOrCyr(targetCh) == foldBaseLatinOrCyr(ch)) return true
        if (hasGeom) {
            val slot = centerIndex(ch)
            if (slot >= 0) {
                if (touchValid[idx]) {
                    val dx = touchX[idx] - centerX(slot)
                    val dy = touchY[idx] - centerY(slot)
                    if (dx * dx + dy * dy <= maxNeighborDistSq * 1.15f) return true
                } else {
                    val tSlot = centerIndex(targetCh)
                    if (tSlot >= 0) {
                        val dx = centerX(tSlot) - centerX(slot)
                        val dy = centerY(tSlot) - centerY(slot)
                        if (dx * dx + dy * dy <= maxNeighborDistSq * 1.25f) return true
                    }
                }
            }
        }
        return false
    }

    fun dfs(nodeOff: Int, wordIdx: Int, depth: Int, editsLeft: Int, editsUsed: Int, scoreAcc: Int) {
        if (depth >= pathBuf.size || dfsVisits >= currentVisitBudget) return
        dfsVisits++

        if (wordIdx == len) {
            val freq = buf.getShort(nodeOff).toInt() and 0xFFFF
            if (freq > 0 && !(len == 4 && editsUsed >= 2 && freq < 120)) {
                val langScore = BinaryDict.LOG_SCORE_420[freq]
                val editPenalty = editsUsed * 1850
                val total = langScore + scoreAcc - editPenalty
                val candStr = String(pathBuf, 0, depth)
                if (editsUsed >= minEditsToRecord) {
                    val prev = candidates[candStr]
                    if (prev == null || total > prev) {
                        candidates[candStr] = total
                    }
                }
            }
            if (editsLeft > 0 && (editsUsed == 0 || len >= 4)) {
                val childCount = buf.getShort(nodeOff + 6).toInt() and 0xFFFF
                val base = nodeOff + 8
                val lastOrig = lowerWord[len - 1]
                for (i in 0 until childCount) {
                    val entryOff = base + i * 6
                    val ch = buf.getChar(entryOff)
                    val childOff = buf.getInt(entryOff + 2)
                    val isVowelTail = ch in "aeiouyаеиоуыэюяіїє"
                    val tailBonus = when {
                        neighborProximityBonus(ch, lastOrig, 700) > 0 -> if (editsUsed == 0) 1450 else 650
                        isVowelTail || ch == lastOrig -> if (editsUsed == 0) 1250 else 450
                        else -> 250
                    }
                    pathBuf[depth] = ch
                    dfs(childOff, wordIdx, depth + 1, editsLeft - 1, editsUsed + 1, scoreAcc + tailBonus)
                }
            }
            return
        }

        val targetCh = lowerWord[wordIdx]
        val childCount = buf.getShort(nodeOff + 6).toInt() and 0xFFFF
        val base = nodeOff + 8

        // 1. Exact match branch (0 edits)
        val exactChildOff = findChildOffset(nodeOff, targetCh)
        if (exactChildOff >= 0) {
            pathBuf[depth] = targetCh
            dfs(exactChildOff, wordIdx + 1, depth + 1, editsLeft, editsUsed, scoreAcc + 900)
        }

        if (editsLeft <= 0) return
        if (wordIdx == 0 && !allowRootEdits) return

        // 2. Transposition (wordIdx and wordIdx + 1 swapped)
        if (wordIdx + 1 < len && lowerWord[wordIdx + 1] != targetCh) {
            val nextCh = lowerWord[wordIdx + 1]
            val c1 = findChildOffset(nodeOff, nextCh)
            if (c1 >= 0) {
                val c2 = findChildOffset(c1, targetCh)
                if (c2 >= 0) {
                    pathBuf[depth] = nextCh
                    pathBuf[depth + 1] = targetCh
                    dfs(c2, wordIdx + 2, depth + 2, editsLeft - 1, editsUsed + 1, scoreAcc + 2500)
                }
            }
        }

        // 3. Deletion (skip accidental double-tap or adjacent extra tap at wordIdx)
        val delBonus = when {
            wordIdx > 0 && targetCh == lowerWord[wordIdx - 1] -> 2050
            wordIdx > 0 -> neighborProximityBonus(targetCh, lowerWord[wordIdx - 1], 1600)
            else -> -500
        }
        dfs(nodeOff, wordIdx + 1, depth, editsLeft - 1, editsUsed + 1, scoreAcc + delBonus)

        // 4. Substitution & Insertion across children (Tier 1 near/adjacent/phonetic first so Pass 1 never starves)
        for (tier in 0..1) {
            if (tier == 1 && onlyNearEdits) break
            for (i in 0 until childCount) {
                if (dfsVisits >= currentVisitBudget) return
                val entryOff = base + i * 6
                val ch = buf.getChar(entryOff)
                val isNear = isNearEditChar(wordIdx, ch, targetCh) ||
                    (wordIdx > 0 && ch == lowerWord[wordIdx - 1]) ||
                    ch == targetCh
                if ((tier == 0) != isNear) continue
                val childOff = buf.getInt(entryOff + 2)

                if (ch != targetCh) {
                    // Substitution with continuous spatial score + phonetic fallback (never hard-prune 1st edit)
                    val spatialSub = continuousSpatialScore(wordIdx, ch, allowFar = (editsUsed == 0 && !onlyNearEdits))
                    val phonetic = phoneticPairScore(targetCh, ch)
                    val subScore = when {
                        phonetic != Int.MIN_VALUE -> maxOf(spatialSub, phonetic)
                        else -> spatialSub
                    }
                    if (subScore != Int.MIN_VALUE) {
                        pathBuf[depth] = ch
                        dfs(childOff, wordIdx + 1, depth + 1, editsLeft - 1, editsUsed + 1, scoreAcc + subScore)
                    }
                }

                // Insertion (missed letter before targetCh; allow double-letters & omitted keys)
                val allowIns = (editsUsed == 0 || len >= 5) &&
                    !(tier == 1 && wordIdx == 0 && len >= 5)
                if (allowIns) {
                    val isDouble = ch == targetCh || (wordIdx > 0 && ch == lowerWord[wordIdx - 1])
                    val isSilentH = ch == 'h' && wordIdx > 0 && lowerWord[wordIdx - 1] in "wcstgp"
                    val isVowel = ch in "aeiouyаеиоуыэюяіїє"
                    val insBonus = if (isDouble) {
                        1550
                    } else {
                        val prox = neighborProximityBonus(ch, targetCh, 1350)
                        when {
                            prox > 0 -> prox
                            isSilentH -> 1150
                            isVowel -> 850
                            else -> 250
                        }
                    }
                    if (!onlyNearEdits || isDouble || insBonus >= 850) {
                        pathBuf[depth] = ch
                        dfs(childOff, wordIdx, depth + 1, editsLeft - 1, editsUsed + 1, scoreAcc + insBonus)
                    }
                }
            }
        }
    }

    // Fast full-trie 1-edit pass (adjacent/phonetic children explored first) so 2-edit branches never starve 1-edit fixes
    currentVisitBudget = if (maxEdits > 1) ((maxDfsVisits * 45) / 100).coerceAtLeast(1800) else maxDfsVisits
    allowRootEdits = true
    onlyNearEdits = false
    dfs(BinaryDict.ROOT_OFFSET, 0, 0, 1, 0, 0)
    val pass1Complete = dfsVisits < currentVisitBudget
    if (maxEdits >= 2) {
        val hasStrongOneEdit = candidates.values.any { it >= 5200 }
        if (!hasStrongOneEdit || candidates.size < minOf(maxResults, 4)) {
            if (pass1Complete) minEditsToRecord = 2
            // Pass 2A: exact first letter first (protects mid/tail 2-edit words from root-level budget exhaustion)
            dfsVisits = 0
            allowRootEdits = false
            currentVisitBudget = (maxDfsVisits * 35) / 100
            dfs(BinaryDict.ROOT_OFFSET, 0, 0, maxEdits, 0, 0)
            // Pass 2B: allow near-key/phonetic first-letter edits with remaining budget
            dfsVisits = 0
            allowRootEdits = true
            onlyNearEdits = true
            currentVisitBudget = (maxDfsVisits * 25) / 100
            dfs(BinaryDict.ROOT_OFFSET, 0, 0, maxEdits, 0, 0)
            onlyNearEdits = false
        }
    }
    // Pass 3: 3-edit adjacent-key/phonetic recovery for medium/long words (e.g. "ацстынносу" -> "пустынному")
    if (maxEditsOverride == null && len >= 5 && candidates.values.none { it >= 5600 }) {
        dfsVisits = 0
        minEditsToRecord = 3
        allowRootEdits = true
        onlyNearEdits = true
        currentVisitBudget = 3200
        dfs(BinaryDict.ROOT_OFFSET, 0, 0, 3, 0, 0)
        onlyNearEdits = false
    }
    // Pass 4: 4-to-5-edit heavy-typo recovery for long words when Pass 1-3 found no strong match
    if (maxEditsOverride == null && len >= 8 && candidates.values.none { it >= 4200 }) {
        val heavyEdits = (len / 2).coerceIn(4, 5)
        dfsVisits = 0
        minEditsToRecord = 4
        allowRootEdits = true
        onlyNearEdits = true
        currentVisitBudget = 5500
        dfs(BinaryDict.ROOT_OFFSET, 0, 0, heavyEdits, 0, 0)
        onlyNearEdits = false
    }
    if (candidates.isEmpty()) return emptyList()
    return candidates.entries
        .sortedByDescending { it.value }
        .take(maxResults)
        .map { it.key to it.value }
}

/**
 * Fast bounded prefix completion from the exact prefix node in the Trie,
 * prioritizing branches with highest subtreeSum so T9 suggests full words early.
 */
