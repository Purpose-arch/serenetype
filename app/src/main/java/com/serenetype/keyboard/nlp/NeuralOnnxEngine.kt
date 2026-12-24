package com.serenetype.keyboard.nlp

import java.util.Locale

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.serenetype.keyboard.gesture.GlidePoint
import com.serenetype.keyboard.gesture.KeyGeometry
import java.io.File
import java.nio.FloatBuffer
import java.nio.LongBuffer
import java.util.Collections
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Hardware-accelerated ONNX Runtime Mobile inference engine for SereneType Pro neural models:
 * 1. `serene_lm_next_int8.onnx` + `serene_sp.vocab`: Causal Transformer LM (32K SentencePiece Unigram, seq_len=32).
 * 2. `serene_glide_pro.onnx`: Layout-agnostic Cross-Attention trajectory-to-key swipe aligner (96d).
 *
 * Runs B=1 causal LM inference per unique context/prefix and caches the 32K log-probability distribution.
 * Supports length-normalized joint subword scoring (`sum(logP) / len^0.75`) and bidirectional
 * right-context (`nextWord`) evaluation when editing or disambiguating mid-sentence.
 * Gracefully degrades to null/no-op if native `.so` is unavailable (e.g., headless JVM unit tests).
 */
object NeuralOnnxEngine {

    private const val LM_SEQ_LEN = 32
    private const val T9_SUB_LEN = 6
    private const val LOG_PROB_NEUTRAL = -8.0f
    private const val LOG_PROB_SCALE = 0.40f
    private const val RIGHT_CTX_WEIGHT = 0.55f
    private const val SCORE_AMP = 1.45f
    private const val SUBWORD_LEN_ALPHA = 0.75
    private const val MAX_SUBWORDS_PER_CAND = 4

    private const val GLIDE_PATH_STEPS = 32
    private const val GLIDE_MAX_WORD_LEN = 16

    private val lmLock = Any()
    private val glideLock = Any()

    @Volatile
    private var cachedOrtEnv: OrtEnvironment? = null

    private val ortEnv: OrtEnvironment?
        get() {
            cachedOrtEnv?.let { return it }
            return runCatching { OrtEnvironment.getEnvironment() }.getOrNull()?.also {
                cachedOrtEnv = it
            }
        }

    @Volatile
    private var lmSession: OrtSession? = null

    @Volatile
    private var spTokenizer: SentencePieceUnigramTokenizer? = null

    @Volatile
    private var glideSession: OrtSession? = null

    private val contextLogProbsCache: MutableMap<String, FloatArray> = Collections.synchronizedMap(
        object : LinkedHashMap<String, FloatArray>(32, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, FloatArray>?): Boolean =
                size > 32
        }
    )

    private val t9ScoreCache: MutableMap<String, Float> = Collections.synchronizedMap(
        object : LinkedHashMap<String, Float>(512, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Float>?): Boolean =
                size > 512
        }
    )

    val isT9ProLoaded: Boolean
        get() = lmSession != null && spTokenizer != null

    val isGlideProLoaded: Boolean
        get() = glideSession != null

    fun loadT9Pro(modelFile: File, vocabFile: File? = null): Boolean {
        val env = ortEnv ?: return false
        if (!modelFile.exists() || modelFile.length() < 10_000L) return false
        val resolvedVocab = vocabFile ?: File(modelFile.parentFile, "serene_sp.vocab")
        val tokenizer = SentencePieceUnigramTokenizer.loadFromFile(resolvedVocab) ?: return false
        return runCatching {
            val session = OrtSession.SessionOptions().use { opts ->
                opts.setIntraOpNumThreads(2)
                opts.setInterOpNumThreads(1)
                opts.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                env.createSession(modelFile.absolutePath, opts)
            }
            synchronized(lmLock) {
                runCatching { lmSession?.close() }
                lmSession = session
                spTokenizer = tokenizer
                contextLogProbsCache.clear()
                t9ScoreCache.clear()
            }
            true
        }.getOrDefault(false)
    }

    fun loadGlidePro(modelFile: File): Boolean {
        val env = ortEnv ?: return false
        if (!modelFile.exists() || modelFile.length() < 10_000L) return false
        return runCatching {
            val session = OrtSession.SessionOptions().use { opts ->
                opts.setIntraOpNumThreads(2)
                opts.setInterOpNumThreads(1)
                opts.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                env.createSession(modelFile.absolutePath, opts)
            }
            synchronized(glideLock) {
                runCatching { glideSession?.close() }
                glideSession = session
            }
            true
        }.getOrDefault(false)
    }

    fun unloadAll() {
        synchronized(lmLock) {
            runCatching { lmSession?.close() }
            lmSession = null
            spTokenizer = null
            contextLogProbsCache.clear()
            t9ScoreCache.clear()
        }
        synchronized(glideLock) {
            runCatching { glideSession?.close() }
            glideSession = null
        }
    }

    private fun buildContextKey(history: List<String>): String {
        val start = (history.size - 16).coerceAtLeast(0)
        val sb = StringBuilder(64)
        for (i in start until history.size) {
            if (i > start) sb.append('\t')
            sb.append(history[i].trim().lowercase(Locale.ROOT))
        }
        return sb.toString()
    }

    private fun buildCandidateCacheKey(ctxKey: String, candidate: String, nextWord: String): String =
        "$ctxKey|${candidate.lowercase(Locale.ROOT)}|${nextWord.lowercase(Locale.ROOT)}"

    private fun buildTokenKey(ctxTokens: IntArray): String {
        val maxKeep = LM_SEQ_LEN - 1
        val start = (ctxTokens.size - maxKeep).coerceAtLeast(0)
        val sb = StringBuilder((ctxTokens.size - start) * 6 + 2)
        for (i in start until ctxTokens.size) {
            if (i > start) sb.append(',')
            sb.append(ctxTokens[i])
        }
        return sb.toString()
    }

    private fun getOrComputeLogProbsForTokens(ctxTokens: IntArray): FloatArray? {
        val env = ortEnv ?: return null
        val key = buildTokenKey(ctxTokens)
        contextLogProbsCache[key]?.let { return it }

        return synchronized(lmLock) {
            contextLogProbsCache[key]?.let { return@synchronized it }
            val session = lmSession ?: return@synchronized null
            val tokenizer = spTokenizer ?: return@synchronized null
            runCatching {
                val inputIds = tokenizer.encodeTokenIdsToInput(ctxTokens, LM_SEQ_LEN)
                val tensor = OnnxTensor.createTensor(
                    env,
                    LongBuffer.wrap(inputIds),
                    longArrayOf(1L, LM_SEQ_LEN.toLong()),
                )
                tensor.use { t ->
                    session.run(mapOf("input_ids" to t)).use { results ->
                        val raw = results[0].value as? Array<*> ?: return@runCatching null
                        val logits = raw.getOrNull(0) as? FloatArray ?: return@runCatching null
                        val logProbs = toLogProbs(logits)
                        contextLogProbsCache[key] = logProbs
                        logProbs
                    }
                }
            }.getOrNull()
        }
    }

    private fun toLogProbs(logits: FloatArray): FloatArray {
        val n = logits.size
        if (n == 0) return FloatArray(0)
        var maxVal = Float.NEGATIVE_INFINITY
        for (i in 0 until n) {
            val v = logits[i]
            if (v > maxVal) maxVal = v
        }
        if (!maxVal.isFinite()) return FloatArray(n)
        var sumExp = 0.0
        for (i in 0 until n) {
            val v = logits[i]
            if (v.isFinite()) {
                sumExp += exp((v - maxVal).toDouble())
            }
        }
        val logZ = maxVal + ln(sumExp.coerceAtLeast(1e-12)).toFloat()
        return FloatArray(n) { i ->
            val v = logits[i]
            if (v.isFinite()) v - logZ else -100f
        }
    }

    private fun normalizedSequenceLogProb(
        ctxTokens: IntArray,
        targetTokens: IntArray,
        firstStepLogProbs: FloatArray?,
    ): Float? {
        if (targetTokens.isEmpty()) return null
        val evalCount = min(targetTokens.size, MAX_SUBWORDS_PER_CAND)
        val firstProbs = firstStepLogProbs ?: getOrComputeLogProbsForTokens(ctxTokens) ?: return null
        val firstId = targetTokens[0]
        if (firstId !in firstProbs.indices) return null

        var sumLogProb = firstProbs[firstId].toDouble()
        if (evalCount > 1) {
            val ext = IntArray(ctxTokens.size + evalCount - 1)
            System.arraycopy(ctxTokens, 0, ext, 0, ctxTokens.size)
            for (k in 1 until evalCount) {
                ext[ctxTokens.size + k - 1] = targetTokens[k - 1]
                val prefixSlice = ext.copyOf(ctxTokens.size + k)
                val stepProbs = getOrComputeLogProbsForTokens(prefixSlice) ?: break
                val tid = targetTokens[k]
                if (tid in stepProbs.indices) {
                    sumLogProb += stepProbs[tid].toDouble()
                }
            }
        }
        return (sumLogProb / evalCount.toDouble().pow(SUBWORD_LEN_ALPHA)).toFloat()
    }

    private fun scoreCandidateTokens(
        ctxTokens: IntArray,
        candTokens: IntArray,
        baseLogProbs: FloatArray,
        nextWordTokens: IntArray,
    ): Float {
        val leftLogProb = normalizedSequenceLogProb(ctxTokens, candTokens, baseLogProbs) ?: return 0f
        var combined = leftLogProb
        if (nextWordTokens.isNotEmpty()) {
            val rightCtx = IntArray(ctxTokens.size + candTokens.size)
            System.arraycopy(ctxTokens, 0, rightCtx, 0, ctxTokens.size)
            System.arraycopy(candTokens, 0, rightCtx, ctxTokens.size, candTokens.size)
            val rightLogProb = normalizedSequenceLogProb(rightCtx, nextWordTokens, null)
            if (rightLogProb != null) {
                combined += RIGHT_CTX_WEIGHT * (rightLogProb - LOG_PROB_NEUTRAL)
            }
        }
        return tanh(((combined - LOG_PROB_NEUTRAL) * LOG_PROB_SCALE).toDouble()).toFloat() * SCORE_AMP
    }

    fun scoreT9Context(
        history: List<String>,
        candidate: String,
        nextWord: String = "",
    ): Float {
        if (candidate.isBlank()) return 0f
        val tokenizer = spTokenizer ?: return 0f
        if (lmSession == null || ortEnv == null) return 0f

        val ctxKey = buildContextKey(history)
        val candKey = buildCandidateCacheKey(ctxKey, candidate, nextWord)
        t9ScoreCache[candKey]?.let { return it }

        val ctxTokens = tokenizer.encodeHistoryTokens(history, LM_SEQ_LEN - 1)
        val baseLogProbs = getOrComputeLogProbsForTokens(ctxTokens) ?: return 0f
        val candTokens = tokenizer.encodeCandidate(candidate)
        val nextTokens = if (nextWord.isNotBlank()) tokenizer.encodeCandidate(nextWord) else IntArray(0)
        val sc = scoreCandidateTokens(ctxTokens, candTokens, baseLogProbs, nextTokens)
        t9ScoreCache[candKey] = sc
        return sc
    }

    fun scoreT9ContextBatch(
        history: List<String>,
        candidates: List<String>,
        nextWord: String = "",
    ): FloatArray {
        val n = candidates.size
        if (n == 0) return FloatArray(0)
        val tokenizer = spTokenizer ?: return FloatArray(n)
        if (lmSession == null || ortEnv == null) return FloatArray(n)

        val ctxKey = buildContextKey(history)
        val outScores = FloatArray(n)
        val missIndices = ArrayList<Int>(n)
        val missKeys = ArrayList<String>(n)

        for (i in 0 until n) {
            val c = candidates[i]
            if (c.isBlank()) continue
            val key = buildCandidateCacheKey(ctxKey, c, nextWord)
            val cached = t9ScoreCache[key]
            if (cached != null) {
                outScores[i] = cached
            } else {
                missIndices.add(i)
                missKeys.add(key)
            }
        }
        if (missIndices.isEmpty()) return outScores

        val ctxTokens = tokenizer.encodeHistoryTokens(history, LM_SEQ_LEN - 1)
        val baseLogProbs = getOrComputeLogProbsForTokens(ctxTokens) ?: return outScores
        val nextTokens = if (nextWord.isNotBlank()) tokenizer.encodeCandidate(nextWord) else IntArray(0)
        for (k in missIndices.indices) {
            val idx = missIndices[k]
            val candTokens = tokenizer.encodeCandidate(candidates[idx])
            val sc = scoreCandidateTokens(ctxTokens, candTokens, baseLogProbs, nextTokens)
            outScores[idx] = sc
            t9ScoreCache[missKeys[k]] = sc
        }
        return outScores
    }

    /**
     * Predicts the most likely next whole words given [history] using the causal LM distribution.
     * Returns `(word, logProb)` pairs sorted by descending probability.
     */
    fun predictNextWords(
        history: List<String>,
        maxResults: Int = 5,
    ): List<Pair<String, Float>> {
        if (maxResults <= 0) return emptyList()
        val tokenizer = spTokenizer ?: return emptyList()
        val ctxTokens = tokenizer.encodeHistoryTokens(history, LM_SEQ_LEN - 1)
        val logProbs = getOrComputeLogProbsForTokens(ctxTokens) ?: return emptyList()

        val topIds = IntArray(maxResults) { -1 }
        val topScores = FloatArray(maxResults) { Float.NEGATIVE_INFINITY }
        val limit = min(tokenizer.vocabSize, logProbs.size)

        for (id in 4 until limit) {
            val lp = logProbs[id]
            if (lp <= topScores[maxResults - 1]) continue
            if (!tokenizer.isWholeWordToken(id)) continue

            var pos = maxResults - 1
            while (pos > 0 && lp > topScores[pos - 1]) {
                topScores[pos] = topScores[pos - 1]
                topIds[pos] = topIds[pos - 1]
                pos--
            }
            topScores[pos] = lp
            topIds[pos] = id
        }

        val out = ArrayList<Pair<String, Float>>(maxResults)
        for (i in 0 until maxResults) {
            val id = topIds[i]
            if (id < 0) break
            out.add(tokenizer.wordText(id) to topScores[i])
        }
        return out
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
                    word = candidates[b].lowercase(Locale.ROOT),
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
                        synchronized(glideLock) {
                            val activeSession = glideSession ?: return@synchronized FloatArray(n)
                            activeSession.run(inputs).use { results ->
                                val raw = results[0].value as? Array<*> ?: return@synchronized FloatArray(n)
                                FloatArray(n) { i ->
                                    val row = raw.getOrNull(i) as? FloatArray
                                    val baseScore = tanh(((row?.firstOrNull() ?: 0f) * 0.14f).toDouble()).toFloat() * 2.20f
                                    val letterCount = candidates[i].count { it.isLetter() }
                                    if (letterCount > GLIDE_MAX_WORD_LEN) {
                                        baseScore * (GLIDE_MAX_WORD_LEN.toFloat() / letterCount.toFloat())
                                    } else {
                                        baseScore
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }.getOrElse { FloatArray(n) }
    }

    internal fun wordToBuckets(word: String, out: LongArray, offset: Int) {
        val tokenizer = spTokenizer
        if (tokenizer == null) {
            for (i in 0 until T9_SUB_LEN) out[offset + i] = 0L
            return
        }
        val tokens = tokenizer.encodeCandidate(word)
        for (i in 0 until T9_SUB_LEN) {
            out[offset + i] = if (i < tokens.size) tokens[i].toLong() else 0L
        }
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
        val xs = FloatArray(GLIDE_PATH_STEPS)
        val ys = FloatArray(GLIDE_PATH_STEPS)

        val cumLen = FloatArray(count)
        for (i in 1 until count) {
            cumLen[i] = cumLen[i - 1] + hypot(rawPoints[i].x - rawPoints[i - 1].x, rawPoints[i].y - rawPoints[i - 1].y)
        }
        val totalLen = cumLen[count - 1]

        if (totalLen > 1e-3f) {
            var seg = 0
            for (i in 0 until GLIDE_PATH_STEPS) {
                val targetDist = totalLen * i.toFloat() / (GLIDE_PATH_STEPS - 1).toFloat()
                while (seg < count - 2 && cumLen[seg + 1] < targetDist) {
                    seg++
                }
                val segLen = cumLen[seg + 1] - cumLen[seg]
                val alpha = if (segLen > 1e-5f) ((targetDist - cumLen[seg]) / segLen).coerceIn(0f, 1f) else 0f
                val px = rawPoints[seg].x * (1f - alpha) + rawPoints[seg + 1].x * alpha
                val py = rawPoints[seg].y * (1f - alpha) + rawPoints[seg + 1].y * alpha
                xs[i] = (px - minX) / spanX
                ys[i] = (py - minY) / spanY
            }
        } else {
            val step = (count - 1).toFloat() / (GLIDE_PATH_STEPS - 1).toFloat()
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
