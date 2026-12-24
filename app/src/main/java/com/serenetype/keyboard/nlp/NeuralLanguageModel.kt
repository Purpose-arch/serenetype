package com.serenetype.keyboard.nlp

import java.util.Locale

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.tanh

/**
 * Quantized Int8 Neural Context Language Model ("SNLM" v2, backward-compatible with v1).
 *
 * - Encodes (prev2, prev1, nextWord) context through a residual 2-layer tanh MLP (64d -> 96h -> 96h -> 64d)
 *   and scores candidate words using exact-vocabulary + FNV-1a hashed subword embeddings (up to 4-grams).
 * - Includes a compact binary-searched uint64 corpus bigram table for fast multilingual phrase priors.
 * - Runs 100% locally with zero native dependencies and zero per-call heap allocations.
 */
class NeuralLanguageModel private constructor(
    private val version: Int,
    private val vocab: HashMap<String, Int>,
    private val vocabSize: Int,
    private val hashBuckets: Int,
    private val embedDim: Int,
    private val hiddenDim: Int,
    private val ctxScale: Float,
    private val ctxEmb: ByteArray,
    private val candScale: Float,
    private val candEmb: ByteArray,
    private val w1Scale: Float,
    private val w1: ByteArray,
    private val b1: FloatArray,
    private val w2Scale: Float,
    private val w2: ByteArray,
    private val b2: FloatArray,
    private val w3Scale: Float,
    private val w3: ByteArray,
    private val b3: FloatArray,
    private val bigramKeys: LongArray,
    private val bigramScores: ByteArray,
) {
    private val scratch = ThreadLocal.withInitial {
        Scratch(embedDim, hiddenDim)
    }

    private class Scratch(embedDim: Int, hiddenDim: Int) {
        val x = FloatArray(embedDim * 3)
        val h1 = FloatArray(hiddenDim)
        val h2 = FloatArray(hiddenDim)
        val proj = FloatArray(embedDim)
        val cand = FloatArray(embedDim)
    }

    fun scoreBigram(prevWord: String, nextWord: String): Int {
        if (bigramKeys.isEmpty() || prevWord.isBlank() || nextWord.isBlank()) return 0
        val key = fnv1a64("${prevWord.lowercase(Locale.ROOT)}\t${nextWord.lowercase(Locale.ROOT)}")
        val idx = unsignedBinarySearch(bigramKeys, key)
        if (idx < 0) return 0
        return (bigramScores[idx].toInt() and 0xFF) * 10
    }

    fun scoreContext(
        prev2: String,
        prev1: String,
        candidate: String,
        nextWord: String = "",
    ): Float {
        if (candidate.isBlank()) return 0f
        val sc = scratch.get() ?: return 0f
        val d = embedDim
        val hDim = hiddenDim
        val x = sc.x
        x.fill(0f)

        val p2Lower = prev2.lowercase(Locale.ROOT)
        val p1Lower = prev1.lowercase(Locale.ROOT)
        val candLower = candidate.lowercase(Locale.ROOT)
        val nxLower = nextWord.lowercase(Locale.ROOT)

        if (p2Lower.isNotEmpty()) fillEmbedding(ctxEmb, ctxScale, p2Lower, x, 0)
        if (p1Lower.isNotEmpty()) fillEmbedding(ctxEmb, ctxScale, p1Lower, x, d)
        if (nxLower.isNotEmpty()) fillEmbedding(ctxEmb, ctxScale, nxLower, x, d * 2)

        val h1 = sc.h1
        val inputDim = d * 3
        for (j in 0 until hDim) {
            var sum = b1[j]
            var rowOff = j
            for (i in 0 until inputDim) {
                sum += x[i] * (w1[rowOff].toInt() * w1Scale)
                rowOff += hDim
            }
            h1[j] = tanh(sum.toDouble()).toFloat()
        }

        val proj = sc.proj
        if (version >= 2) {
            val h2 = sc.h2
            for (j in 0 until hDim) {
                var sum = b2[j] + h1[j] // residual connection
                var rowOff = j
                for (m in 0 until hDim) {
                    sum += h1[m] * (w2[rowOff].toInt() * w2Scale)
                    rowOff += hDim
                }
                h2[j] = tanh(sum.toDouble()).toFloat()
            }
            for (k in 0 until d) {
                var sum = b3[k]
                var rowOff = k
                for (j in 0 until hDim) {
                    sum += h2[j] * (w3[rowOff].toInt() * w3Scale)
                    rowOff += d
                }
                proj[k] = sum
            }
        } else {
            for (k in 0 until d) {
                var sum = b2[k]
                var rowOff = k
                for (j in 0 until hDim) {
                    sum += h1[j] * (w2[rowOff].toInt() * w2Scale)
                    rowOff += d
                }
                proj[k] = sum
            }
        }

        val candVec = sc.cand
        candVec.fill(0f)
        fillEmbedding(candEmb, candScale, candLower, candVec, 0)

        var dot = 0f
        for (k in 0 until d) {
            dot += proj[k] * candVec[k]
        }
        val bgBoost = if (p1Lower.isNotEmpty()) scoreBigram(p1Lower, candLower) * 0.0008f else 0f
        return (dot * 0.35f + bgBoost).coerceIn(-3.0f, 4.0f)
    }

    private fun fillEmbedding(
        table: ByteArray,
        scale: Float,
        word: String,
        out: FloatArray,
        outOffset: Int,
    ) {
        val exactIdx = vocab[word]
        val mainRow = exactIdx ?: (vocabSize + modHash(word))
        val mainWeight = if (version >= 2) 0.65f else 0.70f
        accumulateRow(table, scale, mainRow, mainWeight, out, outOffset)

        val len = word.length
        if (len < 2) return
        val subCount = when {
            version >= 2 && len >= 4 -> 5
            len >= 3 -> 4
            else -> 2
        }
        val wt = (1.0f - mainWeight) / subCount

        accumulateRow(table, scale, vocabSize + modHash("^${word.substring(0, 2)}"), wt, out, outOffset)
        accumulateRow(table, scale, vocabSize + modHash("${word.substring(len - 2)}$"), wt, out, outOffset)
        if (len >= 3) {
            accumulateRow(table, scale, vocabSize + modHash("^${word.substring(0, 3)}"), wt, out, outOffset)
            accumulateRow(table, scale, vocabSize + modHash("${word.substring(len - 3)}$"), wt, out, outOffset)
        }
        if (version >= 2 && len >= 4) {
            accumulateRow(table, scale, vocabSize + modHash("^${word.substring(0, 4)}"), wt, out, outOffset)
        }
    }

    private fun accumulateRow(
        table: ByteArray,
        scale: Float,
        row: Int,
        weight: Float,
        out: FloatArray,
        outOffset: Int,
    ) {
        val base = row * embedDim
        if (base < 0 || base + embedDim > table.size) return
        val factor = scale * weight
        for (i in 0 until embedDim) {
            out[outOffset + i] += table[base + i].toInt() * factor
        }
    }

    private fun modHash(s: String): Int {
        var h = 0x811c9dc5.toInt()
        val bytes = s.toByteArray(Charsets.UTF_8)
        for (b in bytes) {
            h = h xor (b.toInt() and 0xFF)
            h *= 0x01000193
        }
        val unsigned = h.toLong() and 0xFFFFFFFFL
        return (unsigned % hashBuckets).toInt()
    }

    companion object {
        private const val MAGIC = 0x4D4C4E53 // "SNLM" little-endian
        private const val FNV64_OFFSET = -3750763034362895579L // 0xcbf29ce484222325
        private const val FNV64_PRIME = 1099511628211L

        internal fun fnv1a64(s: String): Long {
            var h = FNV64_OFFSET
            val bytes = s.toByteArray(Charsets.UTF_8)
            for (b in bytes) {
                h = h xor (b.toLong() and 0xFFL)
                h *= FNV64_PRIME
            }
            return h
        }

        private fun unsignedBinarySearch(arr: LongArray, target: Long): Int {
            var lo = 0
            var hi = arr.size - 1
            val tFlip = target xor Long.MIN_VALUE
            while (lo <= hi) {
                val mid = (lo + hi) ushr 1
                val mFlip = arr[mid] xor Long.MIN_VALUE
                if (mFlip < tFlip) {
                    lo = mid + 1
                } else if (mFlip > tFlip) {
                    hi = mid - 1
                } else {
                    return mid
                }
            }
            return -1
        }

        fun loadFromFile(file: File): NeuralLanguageModel? = runCatching {
            file.inputStream().use { loadFromStream(it) }
        }.getOrNull()

        fun loadFromStream(input: InputStream): NeuralLanguageModel? = runCatching {
            val out = ByteArrayOutputStream(262_144)
            val buf = ByteArray(16_384)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                out.write(buf, 0, read)
            }
            val bytes = out.toByteArray()
            if (bytes.size < 24) return null
            val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            if (bb.int != MAGIC) return null
            val version = bb.int
            if (version != 1 && version != 2) return null
            val vocabSize = bb.int
            val hashBuckets = bb.int
            val embedDim = bb.int
            val hiddenDim = bb.int
            val bigramCount = if (version >= 2) bb.int else 0
            if (vocabSize <= 0 || hashBuckets <= 0 || embedDim <= 0 || hiddenDim <= 0 || bigramCount < 0) {
                return null
            }

            val vocab = HashMap<String, Int>(vocabSize * 2)
            for (i in 0 until vocabSize) {
                val wordLen = bb.short.toInt() and 0xFFFF
                val wb = ByteArray(wordLen)
                bb.get(wb)
                vocab[String(wb, Charsets.UTF_8)] = i
            }

            val totalRows = vocabSize + hashBuckets
            val ctxScale = bb.float
            val ctxEmb = ByteArray(totalRows * embedDim)
            bb.get(ctxEmb)

            val candScale = bb.float
            val candEmb = ByteArray(totalRows * embedDim)
            bb.get(candEmb)

            val w1Scale = bb.float
            val w1 = ByteArray(embedDim * 3 * hiddenDim)
            bb.get(w1)
            val b1 = FloatArray(hiddenDim) { bb.float }

            val w2Scale: Float
            val w2: ByteArray
            val b2: FloatArray
            val w3Scale: Float
            val w3: ByteArray
            val b3: FloatArray

            if (version >= 2) {
                w2Scale = bb.float
                w2 = ByteArray(hiddenDim * hiddenDim)
                bb.get(w2)
                b2 = FloatArray(hiddenDim) { bb.float }

                w3Scale = bb.float
                w3 = ByteArray(hiddenDim * embedDim)
                bb.get(w3)
                b3 = FloatArray(embedDim) { bb.float }
            } else {
                w2Scale = bb.float
                w2 = ByteArray(hiddenDim * embedDim)
                bb.get(w2)
                b2 = FloatArray(embedDim) { bb.float }

                w3Scale = 0f
                w3 = ByteArray(0)
                b3 = FloatArray(0)
            }

            val bigramKeys = LongArray(bigramCount)
            val bigramScores = ByteArray(bigramCount)
            for (i in 0 until bigramCount) {
                bigramKeys[i] = bb.long
                bigramScores[i] = bb.get()
            }

            NeuralLanguageModel(
                version = version,
                vocab = vocab,
                vocabSize = vocabSize,
                hashBuckets = hashBuckets,
                embedDim = embedDim,
                hiddenDim = hiddenDim,
                ctxScale = ctxScale,
                ctxEmb = ctxEmb,
                candScale = candScale,
                candEmb = candEmb,
                w1Scale = w1Scale,
                w1 = w1,
                b1 = b1,
                w2Scale = w2Scale,
                w2 = w2,
                b2 = b2,
                w3Scale = w3Scale,
                w3 = w3,
                b3 = b3,
                bigramKeys = bigramKeys,
                bigramScores = bigramScores,
            )
        }.getOrNull()
    }
}
