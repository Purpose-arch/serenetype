package com.serenetype.keyboard.nlp

import java.io.BufferedReader
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import kotlin.math.min

/**
 * Pure-Kotlin SentencePiece Unigram tokenizer compatible with `serene_sp.vocab`.
 *
 * Uses Viterbi dynamic programming over log-scores from the `.vocab` TSV file
 * (`piece\tscore`) with `▁` (`\u2581`) dummy prefix on word boundaries.
 */
class SentencePieceUnigramTokenizer private constructor(
    private val pieces: Array<String>,
    private val scores: FloatArray,
    private val pieceToId: HashMap<String, Int>,
    private val maxPieceLen: Int,
    private val wordStartFlags: BooleanArray,
    private val wholeWordFlags: BooleanArray,
) {
    val vocabSize: Int
        get() = pieces.size

    fun pieceForId(id: Int): String =
        if (id in pieces.indices) pieces[id] else ""

    fun isWordStart(id: Int): Boolean =
        id in wordStartFlags.indices && wordStartFlags[id]

    /**
     * Fast O(1) check that [id] starts a word and every character after `▁`
     * is a letter, apostrophe, or hyphen (avoids substring allocations in vocab scans).
     */
    fun isWholeWordToken(id: Int): Boolean =
        id in wholeWordFlags.indices && wholeWordFlags[id]

    fun wordText(id: Int): String {
        if (id < FIRST_REGULAR_ID || id >= pieces.size) return ""
        val p = pieces[id]
        return if (p.startsWith(SPACE_CHAR)) p.substring(1) else p
    }

    /**
     * Encodes normalized text (with `▁` dummy prefix and space-to-`▁` replacement)
     * into SentencePiece token IDs using Viterbi DP.
     */
    fun encode(text: String): IntArray {
        val trimmed = text.trim().lowercase()
        if (trimmed.isEmpty()) return IntArray(0)

        val norm = buildString(trimmed.length + 4) {
            append(SPACE_CHAR)
            var prevSpace = true
            for (ch in trimmed) {
                if (ch.isWhitespace()) {
                    if (!prevSpace) {
                        append(SPACE_CHAR)
                        prevSpace = true
                    }
                } else {
                    append(ch)
                    prevSpace = false
                }
            }
        }
        val n = norm.length
        if (n == 0) return IntArray(0)

        val dp = DoubleArray(n + 1) { NEG_INF }
        val backId = IntArray(n + 1) { UNK_ID }
        val backLen = IntArray(n + 1) { 1 }
        dp[0] = 0.0

        for (i in 0 until n) {
            val base = dp[i]
            if (base <= NEG_INF_THRESHOLD) continue
            val maxEnd = min(n, i + maxPieceLen)
            var matchedAny = false
            for (j in (i + 1)..maxEnd) {
                val sub = norm.substring(i, j)
                val id = pieceToId[sub]
                if (id != null) {
                    matchedAny = true
                    val cand = base + scores[id].toDouble()
                    if (cand > dp[j]) {
                        dp[j] = cand
                        backId[j] = id
                        backLen[j] = j - i
                    }
                }
            }
            if (!matchedAny) {
                val cand = base + UNK_PENALTY
                if (cand > dp[i + 1]) {
                    dp[i + 1] = cand
                    backId[i + 1] = UNK_ID
                    backLen[i + 1] = 1
                }
            }
        }

        val rev = ArrayList<Int>(n / 2 + 2)
        var pos = n
        while (pos > 0) {
            val id = backId[pos]
            val len = backLen[pos].coerceAtLeast(1)
            rev.add(id)
            pos -= len
        }
        val out = IntArray(rev.size)
        for (k in rev.indices) {
            out[k] = rev[rev.size - 1 - k]
        }
        return out
    }

    /**
     * Encodes a single candidate word with its leading `▁` boundary marker.
     */
    fun encodeCandidate(word: String): IntArray = encode(word)

    /**
     * Encodes conversation/input history into raw token IDs (truncated to the last [maxCtxTokens]).
     */
    fun encodeHistoryTokens(history: List<String>, maxCtxTokens: Int = DEFAULT_SEQ_LEN - 1): IntArray {
        val joined = history.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ")
        if (joined.isEmpty()) return IntArray(0)
        val tokens = encode(joined)
        if (tokens.size <= maxCtxTokens) return tokens
        return tokens.copyOfRange(tokens.size - maxCtxTokens, tokens.size)
    }

    /**
     * Converts raw context token IDs into a fixed-length `[maxSeqLen]` tensor row:
     * `[pad, ..., pad, bos, tok_1, ..., tok_k]`.
     */
    fun encodeTokenIdsToInput(ctxTokens: IntArray, maxSeqLen: Int = DEFAULT_SEQ_LEN): LongArray {
        val out = LongArray(maxSeqLen) // zero-initialized to PAD_ID = 0
        val maxCtxTokens = (maxSeqLen - 1).coerceAtLeast(0)
        val takeCount = min(ctxTokens.size, maxCtxTokens)
        val totalLen = 1 + takeCount
        val startOut = maxSeqLen - totalLen
        out[startOut] = BOS_ID.toLong()

        val srcStart = ctxTokens.size - takeCount
        for (i in 0 until takeCount) {
            out[startOut + 1 + i] = ctxTokens[srcStart + i].toLong()
        }
        return out
    }

    /**
     * Encodes conversation/input history into a fixed-length `[maxSeqLen]` tensor row:
     * `[pad, ..., pad, bos, tok_1, ..., tok_k]`.
     */
    fun encodeHistory(history: List<String>, maxSeqLen: Int = DEFAULT_SEQ_LEN): LongArray {
        val tokens = encodeHistoryTokens(history, (maxSeqLen - 1).coerceAtLeast(0))
        return encodeTokenIdsToInput(tokens, maxSeqLen)
    }

    companion object {
        const val PAD_ID = 0
        const val UNK_ID = 1
        const val BOS_ID = 2
        const val EOS_ID = 3
        private const val FIRST_REGULAR_ID = 4
        private const val SPACE_CHAR = '\u2581'
        private const val DEFAULT_SEQ_LEN = 32
        private const val NEG_INF = -1e18
        private const val NEG_INF_THRESHOLD = -1e17
        private const val UNK_PENALTY = -100.0

        private val SINGLE_CHAR_WORDS = setOf(
            "я", "в", "и", "с", "к", "у", "о", "а", "з", "й", "і", "i", "a"
        )

        fun loadFromFile(file: File): SentencePieceUnigramTokenizer? {
            if (!file.exists() || file.length() < 1024L) return null
            return runCatching {
                file.inputStream().use { loadFromStream(it) }
            }.getOrNull()
        }

        fun loadFromStream(stream: InputStream): SentencePieceUnigramTokenizer? = runCatching {
            val pieceList = ArrayList<String>(32000)
            val scoreList = ArrayList<Float>(32000)
            val map = HashMap<String, Int>(48000)
            var maxLen = 1

            BufferedReader(InputStreamReader(stream, Charsets.UTF_8), 32 * 1024).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val raw = line ?: continue
                    if (raw.isEmpty()) continue
                    val tabIdx = raw.lastIndexOf('\t')
                    val piece = if (tabIdx > 0) raw.substring(0, tabIdx) else raw
                    val score = if (tabIdx > 0) {
                        raw.substring(tabIdx + 1).toFloatOrNull() ?: 0f
                    } else {
                        0f
                    }
                    val id = pieceList.size
                    pieceList.add(piece)
                    scoreList.add(score)
                    map[piece] = id
                    if (id >= FIRST_REGULAR_ID && piece.length > maxLen) {
                        maxLen = piece.length
                    }
                }
            }

            if (pieceList.size < 100) return@runCatching null
            val pieceArray = pieceList.toTypedArray()
            val wordStartFlags = BooleanArray(pieceArray.size)
            val wholeWordFlags = BooleanArray(pieceArray.size)
            for (id in FIRST_REGULAR_ID until pieceArray.size) {
                val p = pieceArray[id]
                if (p.length >= 2 && p[0] == SPACE_CHAR && p[1].isLetter()) {
                    wordStartFlags[id] = true
                    val wordLen = p.length - 1
                    var valid = wordLen >= 2 || (wordLen == 1 && p.substring(1) in SINGLE_CHAR_WORDS)
                    if (valid) {
                        for (cIdx in 1 until p.length) {
                            val ch = p[cIdx]
                            if (!ch.isLetter() && ch != '\'' && ch != '-') {
                                valid = false
                                break
                            }
                        }
                    }
                    wholeWordFlags[id] = valid
                }
            }
            SentencePieceUnigramTokenizer(
                pieces = pieceArray,
                scores = scoreList.toFloatArray(),
                pieceToId = map,
                maxPieceLen = maxLen,
                wordStartFlags = wordStartFlags,
                wholeWordFlags = wholeWordFlags,
            )
        }.getOrNull()
    }
}
