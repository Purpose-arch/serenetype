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
class BinaryDict private constructor(
    private val buf: ByteBuffer,
    private val nodeCount: Int,
    private val bigramOffset: Int
) {
    companion object {
        private const val MAGIC = 0x53444943 // "SDIC"
        private const val VERSION = 2
        private const val HEADER_SIZE = 16
        private const val ROOT_OFFSET = HEADER_SIZE

        private val LOG_SCORE_420: IntArray by lazy(LazyThreadSafetyMode.PUBLICATION) {
            IntArray(65536) { f -> (ln((f + 1).toDouble()) * 420.0).toInt() }
        }
        private val LOG_SCORE_520: IntArray by lazy(LazyThreadSafetyMode.PUBLICATION) {
            IntArray(65536) { f -> (ln((f + 1).toDouble()) * 520.0).toInt() }
        }

        fun open(file: File): BinaryDict? {
            if (!file.exists() || file.length() < HEADER_SIZE) return null
            return runCatching {
                RandomAccessFile(file, "r").use { raf ->
                    val channel = raf.channel
                    val mapped = channel.map(FileChannel.MapMode.READ_ONLY, 0L, channel.size())
                    mapped.order(ByteOrder.BIG_ENDIAN)
                    val magic = mapped.getInt(0)
                    val ver = mapped.getShort(4).toInt()
                    if (magic != MAGIC || ver != VERSION) return null
                    val nodeCount = mapped.getInt(6)
                    val bigramOff = mapped.getInt(10)
                    if (nodeCount <= 0 || bigramOff < HEADER_SIZE || bigramOff > mapped.capacity()) return null
                    BinaryDict(mapped, nodeCount, bigramOff)
                }
            }.getOrNull()
        }

        fun buildFromWordFreqs(
            words: Map<String, Int>,
            outFile: File
        ): Boolean {
            return runCatching {
                val root = BuildNode()
                val charBigrams = HashMap<Int, Long>()

                words.forEach { (raw, freq) ->
                    val w = raw.trim().lowercase()
                    if (w.length < 2 || w.length > 28) return@forEach
                    val f = freq.coerceIn(1, 65000)
                    var cur = root
                    for (i in w.indices) {
                        cur.subtreeSum += f.toLong()
                        val ch = w[i]
                        if (i > 0) {
                            val pairKey = (w[i - 1].code shl 16) or ch.code
                            charBigrams[pairKey] = (charBigrams[pairKey] ?: 0L) + f.toLong()
                        }
                        cur = cur.getOrCreateChild(ch)
                    }
                    cur.subtreeSum += f.toLong()
                    if (f > cur.wordFreq) cur.wordFreq = f
                }

                // Assign byte offsets (DFS pre-order)
                val ordered = ArrayList<BuildNode>(words.size.coerceAtLeast(64))
                fun assign(n: BuildNode, currentOff: Int): Int {
                    n.offset = currentOff
                    ordered.add(n)
                    var nextOff = currentOff + 8 + n.children.size * 6
                    for (c in n.children) {
                        nextOff = assign(c.node, nextOff)
                    }
                    return nextOff
                }
                val bigramOff = assign(root, HEADER_SIZE)

                val tmpFile = File(outFile.parentFile, "${outFile.name}.tmp")
                DataOutputStream(BufferedOutputStream(tmpFile.outputStream(), 65536)).use { out ->
                    out.writeInt(MAGIC)
                    out.writeShort(VERSION)
                    out.writeInt(ordered.size)
                    out.writeInt(bigramOff)
                    out.writeShort(0) // reserved

                    for (n in ordered) {
                        out.writeShort(n.wordFreq.coerceIn(0, 65535))
                        out.writeInt(n.subtreeSum.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
                        out.writeShort(n.children.size)
                        for (c in n.children) {
                            out.writeChar(c.ch.code)
                            out.writeInt(c.node.offset)
                        }
                    }

                    val byPrev = HashMap<Char, MutableList<Pair<Char, Long>>>()
                    charBigrams.forEach { (k, v) ->
                        val p = (k ushr 16).toChar()
                        val nx = (k and 0xFFFF).toChar()
                        byPrev.getOrPut(p) { ArrayList() }.add(nx to v)
                    }
                    out.writeShort(byPrev.size)
                    byPrev.forEach { (prevCh, list) ->
                        val total = list.sumOf { it.second }.coerceAtLeast(1L)
                        val sorted = list.sortedByDescending { it.second }.take(24)
                        out.writeChar(prevCh.code)
                        out.writeByte(sorted.size)
                        for ((nx, cnt) in sorted) {
                            out.writeChar(nx.code)
                            val probByte = ((cnt * 255L) / total).toInt().coerceIn(1, 255)
                            out.writeByte(probByte)
                        }
                    }
                }
                if (outFile.exists()) outFile.delete()
                val renamed = tmpFile.renameTo(outFile)
                if (!renamed) tmpFile.delete()
                renamed
            }.getOrDefault(false)
        }
    }

    private class BuildChild(val ch: Char, val node: BuildNode)
    private class BuildNode {
        var wordFreq: Int = 0
        var subtreeSum: Long = 0L
        var offset: Int = 0
        val children = ArrayList<BuildChild>(2)

        fun getOrCreateChild(ch: Char): BuildNode {
            var lo = 0
            var hi = children.size - 1
            while (lo <= hi) {
                val mid = (lo + hi) ushr 1
                val mc = children[mid].ch
                if (mc == ch) return children[mid].node
                if (mc < ch) lo = mid + 1 else hi = mid - 1
            }
            val n = BuildNode()
            children.add(lo, BuildChild(ch, n))
            return n
        }
    }

    private val bigramOffsets: Map<Char, Int> by lazy { indexBigramOffsets() }

    fun warmUp() {
        bigramOffsets.size
    }

    private fun indexBigramOffsets(): Map<Char, Int> {
        if (bigramOffset <= 0 || bigramOffset + 2 > buf.capacity()) return emptyMap()
        var pos = bigramOffset
        val prevCount = buf.getShort(pos).toInt() and 0xFFFF
        pos += 2
        val res = HashMap<Char, Int>(prevCount * 2)
        for (i in 0 until prevCount) {
            if (pos + 3 > buf.capacity()) break
            val prevCh = buf.getChar(pos)
            val entryPos = pos + 2
            val n = buf.get(entryPos).toInt() and 0xFF
            res[prevCh] = entryPos
            pos = entryPos + 1 + n * 3
        }
        return res
    }

    private fun readBigramsFor(prevCh: Char): Map<Char, Float> {
        val entryPos = bigramOffsets[prevCh] ?: return emptyMap()
        if (entryPos >= buf.capacity()) return emptyMap()
        val n = buf.get(entryPos).toInt() and 0xFF
        val out = HashMap<Char, Float>(n * 2)
        var pos = entryPos + 1
        for (j in 0 until n) {
            if (pos + 3 > buf.capacity()) break
            val nx = buf.getChar(pos)
            val pByte = buf.get(pos + 2).toInt() and 0xFF
            out[nx] = pByte / 255f
            pos += 3
        }
        return out
    }

    private fun readBigramProb(prevCh: Char, nextCh: Char): Float {
        val entryPos = bigramOffsets[prevCh] ?: return 0f
        if (entryPos >= buf.capacity()) return 0f
        val n = buf.get(entryPos).toInt() and 0xFF
        var pos = entryPos + 1
        for (j in 0 until n) {
            if (pos + 3 > buf.capacity()) break
            if (buf.getChar(pos) == nextCh) {
                return (buf.get(pos + 2).toInt() and 0xFF) / 255f
            }
            pos += 3
        }
        return 0f
    }

    private fun findChildOffset(nodeOffset: Int, ch: Char): Int {
        val childCount = buf.getShort(nodeOffset + 6).toInt() and 0xFFFF
        if (childCount == 0) return -1
        var lo = 0
        var hi = childCount - 1
        val base = nodeOffset + 8
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val entryOff = base + mid * 6
            val mc = buf.getChar(entryOff)
            if (mc == ch) return buf.getInt(entryOff + 2)
            if (mc < ch) lo = mid + 1 else hi = mid - 1
        }
        return -1
    }

    fun isKnown(lowerWord: String): Boolean {
        if (lowerWord.length < 2) return false
        var off = ROOT_OFFSET
        for (i in lowerWord.indices) {
            off = findChildOffset(off, lowerWord[i])
            if (off < 0) return false
        }
        val freq = buf.getShort(off).toInt() and 0xFFFF
        return freq > 0
    }

    fun getWordFrequency(lowerWord: String): Int {
        if (lowerWord.length < 2) return 0
        var off = ROOT_OFFSET
        for (i in lowerWord.indices) {
            off = findChildOffset(off, lowerWord[i])
            if (off < 0) return 0
        }
        return buf.getShort(off).toInt() and 0xFFFF
    }

    fun getNextCharPriors(lowerPrefix: String): Map<Char, Float> {
        if (lowerPrefix.isEmpty()) return emptyMap()
        var off = ROOT_OFFSET
        for (i in lowerPrefix.indices) {
            off = findChildOffset(off, lowerPrefix[i])
            if (off < 0) {
                val last = lowerPrefix.last()
                return readBigramsFor(last)
            }
        }
        val childCount = buf.getShort(off + 6).toInt() and 0xFFFF
        if (childCount == 0) return emptyMap()
        var sum = 0L
        val base = off + 8
        for (i in 0 until childCount) {
            val childOff = buf.getInt(base + i * 6 + 2)
            sum += (buf.getInt(childOff + 2).toLong() and 0xFFFFFFFFL)
        }
        if (sum <= 0L) return emptyMap()
        val denom = sum.toFloat()
        val out = HashMap<Char, Float>(childCount * 2)
        val prevCh = lowerPrefix.last()
        for (i in 0 until childCount) {
            val entryOff = base + i * 6
            val ch = buf.getChar(entryOff)
            val childOff = buf.getInt(entryOff + 2)
            val cSum = (buf.getInt(childOff + 2).toLong() and 0xFFFFFFFFL).toFloat()
            val trieProb = cSum / denom
            val bgProb = readBigramProb(prevCh, ch)
            out[ch] = trieProb * 0.78f + bgProb * 0.22f
        }
        return out
    }

    /**
     * Bayesian-inspired spatial + Damerau-Levenshtein search:
     * - Supports up to 2 edits for words >= 5 chars (1 edit for shorter words).
     * - Continuous Gaussian/quadratic spatial score using actual (x, y) touch trajectory.
     * - Log-frequency language prior so high-frequency inflections & case forms rank accurately.
     */
    fun findTopCandidates(
        lowerWord: String,
        touchPoints: List<Pair<Float, Float>?>,
        keyCenters: Map<Char, Pair<Float, Float>>,
        avgKeyWidthPx: Float,
        maxResults: Int = 6,
        maxEditsOverride: Int? = null,
        maxVisitsOverride: Int? = null
    ): List<Pair<String, Int>> {
        val len = lowerWord.length
        if (len < 2 || len > 18) return emptyList()

        val maxEdits = maxEditsOverride ?: if (len >= 5) 2 else 1
        val candidates = HashMap<String, Int>(16)
        val hasGeom = avgKeyWidthPx > 1f && keyCenters.isNotEmpty()
        val pathBuf = CharArray(len + 3)
        var dfsVisits = 0
        val maxDfsVisits = maxVisitsOverride ?: 3500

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
                val c = ch.code
                if (c in 'a'.code..'z'.code) {
                    val idx = c - 'a'.code
                    asciiValid[idx] = true
                    asciiX[idx] = pos.first
                    asciiY[idx] = pos.second
                } else if (c in 'а'.code..'я'.code) {
                    val idx = c - 'а'.code
                    cyrValid[idx] = true
                    cyrX[idx] = pos.first
                    cyrY[idx] = pos.second
                } else {
                    (extras ?: ArrayList<Triple<Char, Float, Float>>(6).also { extras = it })
                        .add(Triple(ch, pos.first, pos.second))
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
            else -> extraX!![slot - 200]
        }

        fun centerY(slot: Int): Float = when {
            slot < 100 -> asciiY[slot]
            slot < 200 -> cyrY[slot - 100]
            else -> extraY!![slot - 200]
        }

        val invWidthSq = if (hasGeom) 1f / (avgKeyWidthPx * avgKeyWidthPx) else 0f
        val maxSubDistSq = if (hasGeom) 1.85f * 1.85f * avgKeyWidthPx * avgKeyWidthPx else 0f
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

        fun continuousSpatialScore(idx: Int, candCh: Char): Int {
            val origCh = lowerWord[idx]
            if ((origCh == 'е' && candCh == 'ё') || (origCh == 'ё' && candCh == 'е')) return 3100
            if ((origCh == 'ь' && candCh == 'ъ') || (origCh == 'ъ' && candCh == 'ь')) return 2850
            if (!hasGeom) return 0
            val slot = centerIndex(candCh)
            if (slot < 0) return -350
            if (!touchValid[idx]) return -1500
            val dx = touchX[idx] - centerX(slot)
            val dy = touchY[idx] - centerY(slot)
            val distSq = dx * dx + dy * dy
            if (distSq > maxSubDistSq) return Int.MIN_VALUE // hard spatial prune (zero sqrt)
            return (3200f - distSq * invWidthSq * 1650f).toInt()
        }

        fun neighborProximityBonus(chA: Char, chB: Char, hitBonus: Int): Int {
            if (!hasGeom) return 0
            val sA = centerIndex(chA)
            if (sA < 0) return 0
            val sB = centerIndex(chB)
            if (sB < 0) return 0
            val dx = centerX(sA) - centerX(sB)
            val dy = centerY(sA) - centerY(sB)
            return if (dx * dx + dy * dy <= maxNeighborDistSq) hitBonus else -600
        }

        fun phoneticPairScore(a: Char, b: Char): Int = when {
            (a == 'о' && b == 'а') || (a == 'а' && b == 'о') -> 1150
            (a == 'е' && b == 'и') || (a == 'и' && b == 'е') -> 1100
            (a == 'и' && b == 'я') || (a == 'я' && b == 'и') -> 950
            (a == 'т' && b == 'д') || (a == 'д' && b == 'т') -> 1050
            (a == 'п' && b == 'б') || (a == 'б' && b == 'п') -> 1050
            (a == 'с' && b == 'з') || (a == 'з' && b == 'с') -> 1050
            (a == 'ф' && b == 'в') || (a == 'в' && b == 'ф') -> 1000
            (a == 'г' && b == 'к') || (a == 'к' && b == 'г') -> 1000
            (a == 'е' && b == 'ё') || (a == 'ё' && b == 'е') -> 1400
            (a == 'a' && b == 'e') || (a == 'e' && b == 'a') -> 1100
            (a == 'e' && b == 'i') || (a == 'i' && b == 'e') -> 1050
            (a == 'c' && b == 'k') || (a == 'k' && b == 'c') -> 1050
            (a == 'c' && b == 's') || (a == 's' && b == 'c') -> 1050
            else -> Int.MIN_VALUE
        }

        var currentVisitBudget = maxDfsVisits
        var minEditsToRecord = 0

        fun dfs(nodeOff: Int, wordIdx: Int, depth: Int, editsLeft: Int, editsUsed: Int, scoreAcc: Int) {
            if (depth >= pathBuf.size || dfsVisits >= currentVisitBudget) return
            dfsVisits++

            if (wordIdx == len) {
                val freq = buf.getShort(nodeOff).toInt() and 0xFFFF
                if (freq > 0) {
                    val langScore = LOG_SCORE_420[freq]
                    val editPenalty = editsUsed * 1950
                    val total = langScore + scoreAcc - editPenalty
                    val candStr = String(pathBuf, 0, depth)
                    if (editsUsed >= minEditsToRecord) {
                        val prev = candidates[candStr]
                        if (prev == null || total > prev) {
                            candidates[candStr] = total
                        }
                    }
                }
                if (editsLeft > 0 && (editsUsed == 0 || len >= 6)) {
                    val childCount = buf.getShort(nodeOff + 6).toInt() and 0xFFFF
                    val base = nodeOff + 8
                    val lastOrig = lowerWord[len - 1]
                    for (i in 0 until childCount) {
                        val entryOff = base + i * 6
                        val ch = buf.getChar(entryOff)
                        val childOff = buf.getInt(entryOff + 2)
                        val tailBonus = if (neighborProximityBonus(ch, lastOrig, 700) > 0) 650 else 150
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
                wordIdx > 0 -> neighborProximityBonus(targetCh, lowerWord[wordIdx - 1], 1800)
                else -> 0
            }
            dfs(nodeOff, wordIdx + 1, depth, editsLeft - 1, editsUsed + 1, scoreAcc + delBonus)

            // 4. Substitution & Insertion across children
            for (i in 0 until childCount) {
                val entryOff = base + i * 6
                val ch = buf.getChar(entryOff)
                val childOff = buf.getInt(entryOff + 2)

                if (ch != targetCh) {
                    // Substitution with continuous spatial score + phonetic fallback
                    val spatialSub = continuousSpatialScore(wordIdx, ch)
                    val subScore = if (spatialSub != Int.MIN_VALUE) spatialSub else phoneticPairScore(targetCh, ch)
                    if (subScore != Int.MIN_VALUE) {
                        pathBuf[depth] = ch
                        dfs(childOff, wordIdx + 1, depth + 1, editsLeft - 1, editsUsed + 1, scoreAcc + subScore)
                    }
                }

                // Insertion (missed letter before targetCh; allow double-letters & any omitted key)
                if (editsUsed == 0 || len >= 6) {
                    val isDouble = ch == targetCh || (wordIdx > 0 && ch == lowerWord[wordIdx - 1])
                    val insBonus = if (isDouble) {
                        1550
                    } else {
                        val prox = neighborProximityBonus(ch, targetCh, 1350)
                        if (prox >= 0) prox else 250
                    }
                    pathBuf[depth] = ch
                    dfs(childOff, wordIdx, depth + 1, editsLeft - 1, editsUsed + 1, scoreAcc + insBonus)
                }
            }
        }

        // Fast full-trie 1-edit pass so 2-edit branches never starve common 1-edit fixes
        currentVisitBudget = if (maxEdits > 1) (maxDfsVisits / 3).coerceAtLeast(900) else maxDfsVisits
        dfs(ROOT_OFFSET, 0, 0, 1, 0, 0)
        val pass1Complete = dfsVisits < currentVisitBudget
        if (maxEdits >= 2) {
            val hasStrongOneEdit = candidates.values.any { it >= 5200 }
            if (!hasStrongOneEdit || candidates.size < minOf(maxResults, 4)) {
                dfsVisits = 0
                currentVisitBudget = maxDfsVisits
                if (pass1Complete) minEditsToRecord = 2
                dfs(ROOT_OFFSET, 0, 0, maxEdits, 0, 0)
            }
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
    fun findPrefixCompletions(lowerPrefix: String, maxResults: Int = 3): List<Pair<String, Int>> {
        if (lowerPrefix.isEmpty() || lowerPrefix.length > 16) return emptyList()
        var off = ROOT_OFFSET
        for (i in lowerPrefix.indices) {
            off = findChildOffset(off, lowerPrefix[i])
            if (off < 0) return emptyList()
        }
        val results = ArrayList<Pair<String, Int>>(maxResults * 2)
        val sb = StringBuilder(lowerPrefix)
        var visits = 0

        fun walk(nodeOff: Int, extraDepth: Int) {
            if (visits >= 72 || extraDepth > 8) return
            visits++
            if (extraDepth > 0) {
                val freq = buf.getShort(nodeOff).toInt() and 0xFFFF
                if (freq > 0) {
                    val score = 11000 + LOG_SCORE_520[freq] - extraDepth * 260
                    results.add(sb.toString() to score)
                }
            }
            val childCount = buf.getShort(nodeOff + 6).toInt() and 0xFFFF
            if (childCount == 0) return
            val base = nodeOff + 8
            // Pick top-3 children by subtreeSum without allocating full list when small
            var c0 = -1; var s0 = -1L
            var c1 = -1; var s1 = -1L
            var c2 = -1; var s2 = -1L
            for (i in 0 until childCount) {
                val entryOff = base + i * 6
                val childOff = buf.getInt(entryOff + 2)
                val sub = buf.getInt(childOff + 2).toLong() and 0xFFFFFFFFL
                if (sub > s0) {
                    c2 = c1; s2 = s1
                    c1 = c0; s1 = s0
                    c0 = i; s0 = sub
                } else if (sub > s1) {
                    c2 = c1; s2 = s1
                    c1 = i; s1 = sub
                } else if (sub > s2) {
                    c2 = i; s2 = sub
                }
            }
            if (c0 >= 0 && visits < 72) {
                val entryOff = base + c0 * 6
                sb.append(buf.getChar(entryOff))
                walk(buf.getInt(entryOff + 2), extraDepth + 1)
                sb.setLength(sb.length - 1)
            }
            if (c1 >= 0 && visits < 72) {
                val entryOff = base + c1 * 6
                sb.append(buf.getChar(entryOff))
                walk(buf.getInt(entryOff + 2), extraDepth + 1)
                sb.setLength(sb.length - 1)
            }
            if (c2 >= 0 && visits < 72) {
                val entryOff = base + c2 * 6
                sb.append(buf.getChar(entryOff))
                walk(buf.getInt(entryOff + 2), extraDepth + 1)
                sb.setLength(sb.length - 1)
            }
        }

        walk(off, 0)
        if (results.isEmpty()) return emptyList()
        return results.sortedByDescending { it.second }.take(maxResults)
    }
}
