package com.serenetype.keyboard.nlp

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.serenetype.keyboard.gesture.GlidePoint
import com.serenetype.keyboard.gesture.KeyGeometry
import java.io.File
import java.nio.FloatBuffer
import java.nio.LongBuffer
import java.util.Collections
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Hardware-accelerated ONNX Runtime Mobile inference engine for SereneType Pro neural models:
 * 1. `serene_t9_pro.onnx`: 4-head Self-Attention Transformer context rescorer (24,576 FNV-1a buckets, 128d).
 * 2. `serene_glide_pro.onnx`: Layout-agnostic Cross-Attention trajectory-to-key swipe aligner (96d).
 *
 * Optimized for midrange devices via batched inference, thread-safe LRU caching, and mmap loading.
 * Gracefully degrades to null/no-op if native `.so` is unavailable (e.g., headless JVM unit tests).
 */
object NeuralOnnxEngine {

    private const val T9_NUM_BUCKETS = 24576
    private const val T9_CTX_LEN = 6
    private const val T9_SUB_LEN = 6

    private const val GLIDE_PATH_STEPS = 32
    private const val GLIDE_MAX_WORD_LEN = 16

    private val ortEnv: OrtEnvironment? by lazy {
        runCatching { OrtEnvironment.getEnvironment() }.getOrNull()
    }

    @Volatile
    private var t9Session: OrtSession? = null

    @Volatile
    private var glideSession: OrtSession? = null

    private val t9ScoreCache: MutableMap<String, Float> = Collections.synchronizedMap(
        object : LinkedHashMap<String, Float>(512, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Float>?): Boolean =
                size > 512
        }
    )

    val isT9ProLoaded: Boolean
        get() = t9Session != null

    val isGlideProLoaded: Boolean
        get() = glideSession != null

    fun loadT9Pro(modelFile: File): Boolean {
        val env = ortEnv ?: return false
        if (!modelFile.exists() || modelFile.length() < 10_000L) return false
        return runCatching {
            val opts = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(2)
                setInterOpNumThreads(1)
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            }
            val session = env.createSession(modelFile.absolutePath, opts)
            t9Session?.close()
            t9Session = session
            t9ScoreCache.clear()
            true
        }.getOrDefault(false)
    }

    fun loadGlidePro(modelFile: File): Boolean {
        val env = ortEnv ?: return false
        if (!modelFile.exists() || modelFile.length() < 10_000L) return false
        return runCatching {
            val opts = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(2)
                setInterOpNumThreads(1)
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            }
            val session = env.createSession(modelFile.absolutePath, opts)
            glideSession?.close()
            glideSession = session
            true
        }.getOrDefault(false)
    }

    fun unloadAll() {
        runCatching { t9Session?.close() }
        runCatching { glideSession?.close() }
        t9Session = null
        glideSession = null
        t9ScoreCache.clear()
    }

    private fun buildCacheKey(history: List<String>, candidate: String, nextWord: String): String {
        val sb = StringBuilder(48)
        val start = (history.size - 5).coerceAtLeast(0)
        for (i in start until history.size) {
            sb.append(history[i].lowercase()).append('\t')
        }
        sb.append('|').append(candidate.lowercase()).append('|').append(nextWord.lowercase())
        return sb.toString()
    }

    fun scoreT9Context(
        history: List<String>,
        candidate: String,
        nextWord: String = "",
    ): Float {
        if (candidate.isBlank()) return 0f
        if (t9Session == null || ortEnv == null) return 0f
        val key = buildCacheKey(history, candidate, nextWord)
        t9ScoreCache[key]?.let { return it }
        val res = scoreT9ContextBatch(history, listOf(candidate), nextWord)
        val sc = res.firstOrNull() ?: 0f
        t9ScoreCache[key] = sc
        return sc
    }

    fun scoreT9ContextBatch(
        history: List<String>,
        candidates: List<String>,
        nextWord: String = "",
    ): FloatArray {
        val n = candidates.size
        if (n == 0) return FloatArray(0)
        val session = t9Session ?: return FloatArray(n)
        val env = ortEnv ?: return FloatArray(n)

        val outScores = FloatArray(n)
        val missIndices = ArrayList<Int>(n)
        val missKeys = ArrayList<String>(n)

        for (i in 0 until n) {
            val c = candidates[i]
            if (c.isBlank()) continue
            val key = buildCacheKey(history, c, nextWord)
            val cached = t9ScoreCache[key]
            if (cached != null) {
                outScores[i] = cached
            } else {
                missIndices.add(i)
                missKeys.add(key)
            }
        }
        val m = missIndices.size
        if (m == 0) return outScores

        return runCatching {
            val singleCtx = LongArray(T9_CTX_LEN * T9_SUB_LEN)
            fillContextSlots(history, nextWord, singleCtx, 0)

            val ctxBatch = LongArray(m * T9_CTX_LEN * T9_SUB_LEN)
            val candBatch = LongArray(m * T9_SUB_LEN)

            for (b in 0 until m) {
                System.arraycopy(singleCtx, 0, ctxBatch, b * T9_CTX_LEN * T9_SUB_LEN, T9_CTX_LEN * T9_SUB_LEN)
                wordToBuckets(candidates[missIndices[b]], candBatch, b * T9_SUB_LEN)
            }

            val ctxTensor = OnnxTensor.createTensor(
                env,
                LongBuffer.wrap(ctxBatch),
                longArrayOf(m.toLong(), T9_CTX_LEN.toLong(), T9_SUB_LEN.toLong()),
            )
            val candTensor = OnnxTensor.createTensor(
                env,
                LongBuffer.wrap(candBatch),
                longArrayOf(m.toLong(), T9_SUB_LEN.toLong()),
            )
            ctxTensor.use { ct ->
                candTensor.use { dt ->
                    val inputs = mapOf("ctx_ids" to ct, "cand_ids" to dt)
                    session.run(inputs).use { results ->
                        val raw = results[0].value as? Array<*> ?: return@runCatching outScores
                        for (b in 0 until m) {
                            val row = raw.getOrNull(b) as? FloatArray
                            val sc = kotlin.math.tanh(((row?.firstOrNull() ?: 0f) * 0.45f).toDouble()).toFloat() * 1.45f
                            outScores[missIndices[b]] = sc
                            t9ScoreCache[missKeys[b]] = sc
                        }
                        outScores
                    }
                }
            }
        }.getOrDefault(outScores)
    }

    fun scoreGlideCandidates(
        rawPoints: List<GlidePoint>,
        candidates: List<String>,
        keys: Map<Char, KeyGeometry>,
    ): FloatArray {
        val n = candidates.size
        if (n == 0) return FloatArray(0)
        val session = glideSession ?: return FloatArray(n)
        val env = ortEnv ?: return FloatArray(n)
        if (rawPoints.size < 2 || keys.isEmpty()) return FloatArray(n)

        return runCatching {
            var minX = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY
            var maxY = Float.NEGATIVE_INFINITY
            for (g in keys.values) {
                if (g.cx < minX) minX = g.cx
                if (g.cx > maxX) maxX = g.cx
                if (g.cy < minY) minY = g.cy
                if (g.cy > maxY) maxY = g.cy
            }
            val spanX = (maxX - minX).coerceAtLeast(1f)
            val spanY = (maxY - minY).coerceAtLeast(1f)

            val singlePath = FloatArray(GLIDE_PATH_STEPS * 6)
            buildNormalizedPathFeatures(rawPoints, minX, minY, spanX, spanY, singlePath)

            val pathBatch = FloatArray(n * GLIDE_PATH_STEPS * 6)
            val keysBatch = FloatArray(n * GLIDE_MAX_WORD_LEN * 4)
            val maskBatch = FloatArray(n * GLIDE_MAX_WORD_LEN)

            for (b in 0 until n) {
                System.arraycopy(singlePath, 0, pathBatch, b * GLIDE_PATH_STEPS * 6, GLIDE_PATH_STEPS * 6)
                fillWordKeyFeatures(
                    word = candidates[b].lowercase(),
                    keys = keys,
                    minX = minX,
                    minY = minY,
                    spanX = spanX,
                    spanY = spanY,
                    outKeys = keysBatch,
                    keysOffset = b * GLIDE_MAX_WORD_LEN * 4,
                    outMask = maskBatch,
                    maskOffset = b * GLIDE_MAX_WORD_LEN,
                )
            }

            val pfTensor = OnnxTensor.createTensor(
                env,
                FloatBuffer.wrap(pathBatch),
                longArrayOf(n.toLong(), GLIDE_PATH_STEPS.toLong(), 6L),
            )
            val wkTensor = OnnxTensor.createTensor(
                env,
                FloatBuffer.wrap(keysBatch),
                longArrayOf(n.toLong(), GLIDE_MAX_WORD_LEN.toLong(), 4L),
            )
            val wmTensor = OnnxTensor.createTensor(
                env,
                FloatBuffer.wrap(maskBatch),
                longArrayOf(n.toLong(), GLIDE_MAX_WORD_LEN.toLong()),
            )
            pfTensor.use { pf ->
                wkTensor.use { wk ->
                    wmTensor.use { wm ->
                        val inputs = mapOf(
                            "path_feats" to pf,
                            "word_keys" to wk,
                            "word_mask" to wm,
                        )
                        session.run(inputs).use { results ->
                            val raw = results[0].value as? Array<*> ?: return@runCatching FloatArray(n)
                            FloatArray(n) { i ->
                                val row = raw.getOrNull(i) as? FloatArray
                                kotlin.math.tanh(((row?.firstOrNull() ?: 0f) * 0.14f).toDouble()).toFloat() * 2.20f
                            }
                        }
                    }
                }
            }
        }.getOrElse { FloatArray(n) }
    }

    private fun fillContextSlots(
        history: List<String>,
        nextWord: String,
        out: LongArray,
        offset: Int,
    ) {
        val leftCount = min(5, history.size)
        val startHist = history.size - leftCount
        val padSlots = 5 - leftCount
        for (slot in 0 until 5) {
            val w = if (slot < padSlots) "" else history[startHist + (slot - padSlots)]
            wordToBuckets(w, out, offset + slot * T9_SUB_LEN)
        }
        wordToBuckets(nextWord, out, offset + 5 * T9_SUB_LEN)
    }

    internal fun wordToBuckets(word: String, out: LongArray, offset: Int) {
        val w = word.trim().lowercase()
        if (w.isEmpty()) {
            for (i in 0 until T9_SUB_LEN) out[offset + i] = 0L
            return
        }
        out[offset] = 1L + (fnv1a32Unsigned(w) % (T9_NUM_BUCKETS - 1))
        val subs = ArrayList<String>(5)
        val len = w.length
        if (len >= 2) {
            subs.add("^${w.substring(0, 2)}")
            subs.add("${w.substring(len - 2)}$")
        }
        if (len >= 3) {
            subs.add("^${w.substring(0, 3)}")
            subs.add("${w.substring(len - 3)}$")
        }
        if (len >= 4) {
            subs.add("^${w.substring(0, 4)}")
        }
        while (subs.size < 5) {
            subs.add(if (subs.isNotEmpty()) subs[0] else w)
        }
        for (i in 0 until 5) {
            out[offset + 1 + i] = 1L + (fnv1a32Unsigned(subs[i]) % (T9_NUM_BUCKETS - 1))
        }
    }

    private fun fnv1a32Unsigned(s: String): Long {
        var h = 0x811c9dc5.toInt()
        val bytes = s.toByteArray(Charsets.UTF_8)
        for (b in bytes) {
            h = h xor (b.toInt() and 0xFF)
            h *= 0x01000193
        }
        return h.toLong() and 0xFFFFFFFFL
    }

    private fun buildNormalizedPathFeatures(
        rawPoints: List<GlidePoint>,
        minX: Float,
        minY: Float,
        spanX: Float,
        spanY: Float,
        out: FloatArray,
    ) {
        val count = rawPoints.size
        val step = (count - 1).toFloat() / (GLIDE_PATH_STEPS - 1).toFloat()
        val xs = FloatArray(GLIDE_PATH_STEPS)
        val ys = FloatArray(GLIDE_PATH_STEPS)
        for (i in 0 until GLIDE_PATH_STEPS) {
            val pos = i * step
            val lo = floor(pos).toInt().coerceIn(0, count - 1)
            val hi = (lo + 1).coerceAtMost(count - 1)
            val alpha = pos - lo
            val px = rawPoints[lo].x * (1f - alpha) + rawPoints[hi].x * alpha
            val py = rawPoints[lo].y * (1f - alpha) + rawPoints[hi].y * alpha
            xs[i] = (px - minX) / spanX
            ys[i] = (py - minY) / spanY
        }
        for (i in 0 until GLIDE_PATH_STEPS) {
            val base = i * 6
            out[base] = xs[i]
            out[base + 1] = ys[i]
            val dx = if (i > 0) xs[i] - xs[i - 1] else 0f
            val dy = if (i > 0) ys[i] - ys[i - 1] else 0f
            out[base + 2] = dx
            out[base + 3] = dy
            out[base + 4] = sqrt(dx * dx + dy * dy + 1e-6f)
            out[base + 5] = if (i in 1 until (GLIDE_PATH_STEPS - 1)) {
                hypot(xs[i + 1] - 2f * xs[i] + xs[i - 1], ys[i + 1] - 2f * ys[i] + ys[i - 1])
            } else 0f
        }
    }

    private fun fillWordKeyFeatures(
        word: String,
        keys: Map<Char, KeyGeometry>,
        minX: Float,
        minY: Float,
        spanX: Float,
        spanY: Float,
        outKeys: FloatArray,
        keysOffset: Int,
        outMask: FloatArray,
        maskOffset: Int,
    ) {
        var idx = 0
        var prevX = 0f
        var prevY = 0f
        for (ch in word) {
            if (idx >= GLIDE_MAX_WORD_LEN) break
            val g = keys[ch] ?: keys[fallbackBaseChar(ch)] ?: continue
            val nx = (g.cx - minX) / spanX
            val ny = (g.cy - minY) / spanY
            val base = keysOffset + idx * 4
            outKeys[base] = nx
            outKeys[base + 1] = ny
            if (idx > 0) {
                outKeys[base + 2] = nx - prevX
                outKeys[base + 3] = ny - prevY
            }
            outMask[maskOffset + idx] = 1f
            prevX = nx
            prevY = ny
            idx++
        }
    }

    private fun fallbackBaseChar(ch: Char): Char = when (ch) {
        'ё' -> 'е'
        'ї' -> 'і'
        'є' -> 'е'
        'ґ' -> 'г'
        'á', 'à', 'â', 'ä', 'ã', 'å', 'ą', 'ă', 'æ' -> 'a'
        'é', 'è', 'ê', 'ë', 'ę', 'ě' -> 'e'
        'í', 'ì', 'î', 'ï', 'ı' -> 'i'
        'ó', 'ò', 'ô', 'ö', 'õ', 'ø', 'ő' -> 'o'
        'ú', 'ù', 'û', 'ü', 'ů', 'ű' -> 'u'
        'ý', 'ÿ' -> 'y'
        'ñ', 'ń', 'ň' -> 'n'
        'ç', 'ć', 'č' -> 'c'
        'ş', 'ś', 'š', 'ș', 'ß' -> 's'
        'ğ' -> 'g'
        'ł', 'ľ', 'ĺ' -> 'l'
        'ř', 'ŕ' -> 'r'
        'ź', 'ż', 'ž' -> 'z'
        'ď', 'đ' -> 'd'
        'ť', 'ț', 'ţ' -> 't'
        else -> ch
    }
}
