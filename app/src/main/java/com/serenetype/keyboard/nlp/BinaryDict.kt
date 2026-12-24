package com.serenetype.keyboard.nlp

import java.util.Locale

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
    internal val buf: ByteBuffer,
    internal val nodeCount: Int,
    internal val bigramOffset: Int
) {
    companion object {
        internal const val MAGIC = 0x53444943 // "SDIC"
        internal const val VERSION = 2
        internal const val HEADER_SIZE = 16
        internal const val ROOT_OFFSET = HEADER_SIZE

        internal val LOG_SCORE_420: IntArray by lazy(LazyThreadSafetyMode.PUBLICATION) {
            IntArray(65536) { f -> (ln((f + 1).toDouble()) * 420.0).toInt() }
        }
        internal val LOG_SCORE_520: IntArray by lazy(LazyThreadSafetyMode.PUBLICATION) {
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
                    val w = raw.trim().lowercase(Locale.ROOT)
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

    internal val bigramOffsets: Map<Char, Int> by lazy { indexBigramOffsets() }

    fun warmUp() {
        bigramOffsets.size
    }

    internal fun indexBigramOffsets(): Map<Char, Int> {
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

    internal fun readBigramsFor(prevCh: Char): Map<Char, Float> {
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

    internal fun readBigramProb(prevCh: Char, nextCh: Char): Float {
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

    internal fun findChildOffset(nodeOffset: Int, ch: Char): Int {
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

    /**
     * Computes exact-tap spatial confidence bonus for a word that is already in the dictionary,
     * used by real-word noisy-channel disambiguation (Gboard-style).
     */
    fun computeExactTapScore(
        lowerWord: String,
        touchPoints: List<Pair<Float, Float>?>,
        keyCenters: Map<Char, Pair<Float, Float>>,
        avgKeyWidthPx: Float,
        keyBiasX: ((Char) -> Float)? = null,
        keyBiasY: ((Char) -> Float)? = null,
    ): Int {
        val freq = getWordFrequency(lowerWord)
        if (freq <= 0) return Int.MIN_VALUE
        var score = LOG_SCORE_420[freq] + lowerWord.length * 900
        if (avgKeyWidthPx > 1f && keyCenters.isNotEmpty() && touchPoints.isNotEmpty()) {
            val invW2 = 1f / (avgKeyWidthPx * avgKeyWidthPx)
            val n = minOf(lowerWord.length, touchPoints.size)
            for (i in 0 until n) {
                val tp = touchPoints[i] ?: continue
                val ch = lowerWord[i]
                val kc = keyCenters[ch] ?: continue
                val bx = keyBiasX?.invoke(ch) ?: 0f
                val by = keyBiasY?.invoke(ch) ?: 0f
                val dx = tp.first - (kc.first + bx)
                val dy = tp.second - (kc.second + by)
                val norm = (dx * dx + dy * dy) * invW2
                if (norm <= 0.16f) score += 260
                else if (norm >= 0.45f) score -= (norm * 420f).toInt().coerceAtMost(900)
            }
        }
        return score
    }

}
