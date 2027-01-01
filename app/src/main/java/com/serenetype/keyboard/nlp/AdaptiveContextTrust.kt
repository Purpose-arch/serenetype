package com.serenetype.keyboard.nlp

import java.util.concurrent.ConcurrentHashMap

enum class SlipKind {
    SUBSTITUTION,
    OMISSION,
    EXTRA,
    TRANSPOSITION,
}

data class SlipEvent(
    val kind: SlipKind,
    val expected: Char,
    val actual: Char,
)

/**
 * Online multiplicative-weights tracker balancing three prediction sources
 * (base model prior, personal unigram frequency, personal bigram frequency)
 * across four previous-word frequency buckets.
 */
class AdaptiveContextTrust {

    companion object {
        const val AUTO_KEEP_AFTER_UNDOS = 2
        const val AUTO_PROMOTE_AFTER_SWAPS = 2
        private const val DECAY_THRESHOLD = 4000f
        private const val SLIP_DECAY_THRESHOLD = 4000
        private const val MAX_SWAPS = 3000
    }

    // Rows: prev word seen 0, 1..3, 4..15, 16+ times.
    // Cols: [baseModel, userUnigram, userBigram].
    private val weights = arrayOf(
        floatArrayOf(59.5f, 0.5f, 0.0f),
        floatArrayOf(58.5f, 0.5f, 1.0f),
        floatArrayOf(56.0f, 0.5f, 3.5f),
        floatArrayOf(54.0f, 0.5f, 5.5f),
    )

    private val lock = Any()
    private val undoCounts = ConcurrentHashMap<String, Int>()
    private val manualSwaps = ConcurrentHashMap<String, Pair<String, Int>>()
    private val slipProfile = ConcurrentHashMap<SlipEvent, Int>()

    fun clearAll() {
        synchronized(lock) {
            weights[0] = floatArrayOf(59.5f, 0.5f, 0.0f)
            weights[1] = floatArrayOf(58.5f, 0.5f, 1.0f)
            weights[2] = floatArrayOf(56.0f, 0.5f, 3.5f)
            weights[3] = floatArrayOf(54.0f, 0.5f, 5.5f)
            undoCounts.clear()
            manualSwaps.clear()
            slipProfile.clear()
        }
    }

    fun exportJson(): String {
        val sb = StringBuilder(256)
        sb.append("{\"weights\":[")
        synchronized(lock) {
            for (i in weights.indices) {
                if (i > 0) sb.append(',')
                sb.append('[')
                val row = weights[i]
                for (j in row.indices) {
                    if (j > 0) sb.append(',')
                    sb.append(row[j])
                }
                sb.append(']')
            }
        }
        sb.append("],\"undoCounts\":{")
        var first = true
        for ((k, v) in undoCounts) {
            if (!first) sb.append(',')
            first = false
            sb.append('"').append(escapeJson(k)).append("\":").append(v)
        }
        sb.append("},\"manualSwaps\":{")
        first = true
        for ((k, v) in manualSwaps) {
            if (!first) sb.append(',')
            first = false
            sb.append('"').append(escapeJson(k)).append("\":{\"to\":\"")
                .append(escapeJson(v.first)).append("\",\"count\":").append(v.second).append('}')
        }
        sb.append("},\"slips\":[")
        first = true
        for ((ev, cnt) in slipProfile) {
            if (!first) sb.append(',')
            first = false
            sb.append("{\"k\":\"").append(ev.kind.name)
                .append("\",\"e\":\"").append(escapeJson(ev.expected.toString()))
                .append("\",\"a\":\"").append(escapeJson(ev.actual.toString()))
                .append("\",\"c\":").append(cnt).append('}')
        }
        sb.append("]}")
        return sb.toString()
    }

    fun importJson(raw: String) {
        if (raw.isBlank()) return
        val weightsMatch = Regex(""""weights"\s*:\s*\[(\s*\[[^\]]*\]\s*,?)*\s*\]""").find(raw)
        if (weightsMatch != null) {
            val rowMatches = Regex("""\[\s*([-\d.eE+]+)\s*,\s*([-\d.eE+]+)\s*,\s*([-\d.eE+]+)\s*\]""")
                .findAll(weightsMatch.value).toList()
            synchronized(lock) {
                for (i in 0 until minOf(weights.size, rowMatches.size)) {
                    val g = rowMatches[i].groupValues
                    for (j in 0..2) {
                        val v = g[j + 1].toFloatOrNull() ?: continue
                        if (v.isFinite() && v >= 0f) weights[i][j] = v
                    }
                }
            }
        }
        extractJsonObject(raw, "undoCounts")?.let { body ->
            Regex(""""((?:\\.|[^"\\])*)"\s*:\s*(\d+)""").findAll(body).forEach { m ->
                val k = unescapeJson(m.groupValues[1])
                val v = m.groupValues[2].toIntOrNull() ?: 0
                if (k.isNotEmpty() && v > 0) undoCounts[k] = v
            }
        }
        extractJsonObject(raw, "manualSwaps")?.let { body ->
            Regex(""""((?:\\.|[^"\\])*)"\s*:\s*\{\s*"to"\s*:\s*"((?:\\.|[^"\\])*)"\s*,\s*"count"\s*:\s*(\d+)\s*\}""")
                .findAll(body).forEach { m ->
                    val k = unescapeJson(m.groupValues[1])
                    val to = unescapeJson(m.groupValues[2])
                    val cnt = m.groupValues[3].toIntOrNull() ?: 0
                    if (k.isNotEmpty() && to.isNotEmpty() && cnt > 0) manualSwaps[k] = to to cnt
                }
        }
        extractJsonArray(raw, "slips")?.let { body ->
            Regex("""\{\s*"k"\s*:\s*"([A-Z]+)"\s*,\s*"e"\s*:\s*"((?:\\.|[^"\\])*)"\s*,\s*"a"\s*:\s*"((?:\\.|[^"\\])*)"\s*,\s*"c"\s*:\s*(\d+)\s*\}""")
                .findAll(body).forEach { m ->
                    val kind = runCatching { SlipKind.valueOf(m.groupValues[1]) }.getOrNull() ?: return@forEach
                    val eStr = unescapeJson(m.groupValues[2])
                    val aStr = unescapeJson(m.groupValues[3])
                    val cnt = m.groupValues[4].toIntOrNull() ?: 0
                    if (eStr.length == 1 && aStr.length == 1 && cnt > 0) {
                        slipProfile[SlipEvent(kind, eStr[0], aStr[0])] = cnt
                    }
                }
        }
    }

    private fun escapeJson(s: String): String = buildString(s.length) {
        for (c in s) {
            when (c) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(c)
            }
        }
    }

    private fun unescapeJson(s: String): String = buildString(s.length) {
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                when (s[i + 1]) {
                    '\\' -> append('\\')
                    '"' -> append('"')
                    'n' -> append('\n')
                    'r' -> append('\r')
                    't' -> append('\t')
                    else -> append(s[i + 1])
                }
                i += 2
            } else {
                append(c)
                i++
            }
        }
    }

    private fun extractJsonObject(raw: String, key: String): String? =
        extractDelimited(raw, key, '{', '}')

    private fun extractJsonArray(raw: String, key: String): String? =
        extractDelimited(raw, key, '[', ']')

    private fun extractDelimited(raw: String, key: String, open: Char, close: Char): String? {
        val marker = "\"$key\":"
        val keyIdx = raw.indexOf(marker)
        if (keyIdx < 0) return null
        val start = raw.indexOf(open, keyIdx + marker.length)
        if (start < 0) return null
        var depth = 0
        var inStr = false
        var esc = false
        for (i in start until raw.length) {
            val c = raw[i]
            if (inStr) {
                if (esc) esc = false
                else if (c == '\\') esc = true
                else if (c == '"') inStr = false
            } else {
                when (c) {
                    '"' -> inStr = true
                    open -> depth++
                    close -> {
                        depth--
                        if (depth == 0) return raw.substring(start + 1, i)
                    }
                }
            }
        }
        return null
    }

    private fun bucketFor(prevSeenCount: Int): Int = when (prevSeenCount) {
        0 -> 0
        in 1..3 -> 1
        in 4..15 -> 2
        else -> 3
    }

    fun mix(prevSeenCount: Int, baseProb: Float, unigramProb: Float, bigramProb: Float): Float {
        synchronized(lock) {
            val row = weights[bucketFor(prevSeenCount)]
            val sumW = row[0] + row[1] + row[2]
            if (sumW <= 1e-6f) return baseProb
            return (row[0] * baseProb + row[1] * unigramProb + row[2] * bigramProb) / sumW
        }
    }

    /**
     * Updates source weights using the realized outcome before the word is added to user counts.
     */
    fun observe(prevSeenCount: Int, baseProb: Float, unigramProb: Float, bigramProb: Float) {
        val probs = floatArrayOf(
            baseProb.coerceAtLeast(0f),
            unigramProb.coerceAtLeast(0f),
            bigramProb.coerceAtLeast(0f),
        )
        synchronized(lock) {
            val row = weights[bucketFor(prevSeenCount)]
            val mixture = row[0] * probs[0] + row[1] * probs[1] + row[2] * probs[2]
            if (mixture <= 1e-30f) return
            for (i in 0..2) {
                row[i] += row[i] * probs[i] / mixture
            }
            val total = row[0] + row[1] + row[2]
            if (total > DECAY_THRESHOLD) {
                for (i in 0..2) {
                    row[i] *= 0.5f
                }
            }
        }
    }

    /**
     * Returns a normalized multiplier in [0.5f, 1.5f] reflecting how strongly personal n-grams
     * have earned trust in the current frequency bucket relative to their initial prior.
     */
    fun personalWeightMultiplier(prevSeenCount: Int, isBigram: Boolean): Float {
        val idx = if (isBigram) 2 else 1
        val initial = when (bucketFor(prevSeenCount)) {
            0 -> if (isBigram) 0.0f else 0.5f
            1 -> if (isBigram) 1.0f else 0.5f
            2 -> if (isBigram) 3.5f else 0.5f
            else -> if (isBigram) 5.5f else 0.5f
        }
        if (initial <= 0f) return 1.0f
        synchronized(lock) {
            val row = weights[bucketFor(prevSeenCount)]
            val sum = (row[0] + row[1] + row[2]).coerceAtLeast(1e-6f)
            val currentShare = row[idx] / sum
            val baseShare = initial / 60.0f
            return (currentShare / baseShare).coerceIn(0.5f, 1.5f)
        }
    }

    fun recordUndo(foldedWord: String): Int {
        if (foldedWord.isEmpty()) return 0
        return undoCounts.merge(foldedWord, 1, Int::plus) ?: 1
    }

    fun shouldAutoKeep(foldedWord: String): Boolean =
        (undoCounts[foldedWord] ?: 0) >= AUTO_KEEP_AFTER_UNDOS

    fun clearUndo(foldedWord: String) {
        undoCounts.remove(foldedWord)
    }

    fun recordManualSwap(typed: String, wanted: String): Int {
        if (typed.isEmpty() || wanted.isEmpty() || typed == wanted) return 0
        if (manualSwaps.size > MAX_SWAPS) {
            manualSwaps.entries.removeIf { it.value.second < AUTO_PROMOTE_AFTER_SWAPS }
        }
        var updatedCount = 1
        manualSwaps.compute(typed) { _, existing ->
            when {
                existing == null -> wanted to 1
                existing.first == wanted -> (wanted to (existing.second + 1)).also { updatedCount = it.second }
                existing.second > 1 -> (existing.first to (existing.second - 1)).also { updatedCount = it.second }
                else -> wanted to 1
            }
        }
        return updatedCount
    }

    fun promotedSwapFor(typed: String): String? {
        val entry = manualSwaps[typed] ?: return null
        return if (entry.second >= AUTO_PROMOTE_AFTER_SWAPS) entry.first else null
    }

    fun recordSlip(expected: String, actual: String) {
        val events = extractSlips(expected, actual)
        if (events.isEmpty()) return
        for (ev in events) {
            slipProfile.merge(ev, 1, Int::plus)
        }
        var sum = 0
        for (v in slipProfile.values) sum += v
        if (sum > SLIP_DECAY_THRESHOLD) {
            val iter = slipProfile.entries.iterator()
            while (iter.hasNext()) {
                val e = iter.next()
                val halved = e.value / 2
                if (halved <= 0) iter.remove() else e.setValue(halved)
            }
        }
    }

    fun slipCount(event: SlipEvent): Int = slipProfile[event] ?: 0

    fun extractSlips(expected: String, actual: String): List<SlipEvent> {
        val a = expected
        val b = actual
        val n = a.length
        val m = b.length
        if (n == 0 || m == 0 || n > 32 || m > 32) return emptyList()
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in 0..n) dp[i][0] = i
        for (j in 0..m) dp[0][j] = j
        for (i in 1..n) {
            for (j in 1..m) {
                var best = minOf(dp[i - 1][j] + 1, dp[i][j - 1] + 1)
                best = minOf(best, dp[i - 1][j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    best = minOf(best, dp[i - 2][j - 2] + 1)
                }
                dp[i][j] = best
            }
        }
        if (dp[n][m] > 2 || dp[n][m] == 0) return emptyList()
        val out = ArrayList<SlipEvent>(2)
        var i = n
        var j = m
        while (i > 0 || j > 0) {
            val cur = dp[i][j]
            when {
                i > 0 && j > 0 && a[i - 1] == b[j - 1] && dp[i - 1][j - 1] == cur -> {
                    i--
                    j--
                }
                i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1] && dp[i - 2][j - 2] + 1 == cur -> {
                    out.add(SlipEvent(SlipKind.TRANSPOSITION, a[i - 2], a[i - 1]))
                    i -= 2
                    j -= 2
                }
                i > 0 && j > 0 && dp[i - 1][j - 1] + 1 == cur -> {
                    out.add(SlipEvent(SlipKind.SUBSTITUTION, a[i - 1], b[j - 1]))
                    i--
                    j--
                }
                i > 0 && dp[i - 1][j] + 1 == cur -> {
                    out.add(SlipEvent(SlipKind.OMISSION, a[i - 1], ' '))
                    i--
                }
                else -> {
                    out.add(SlipEvent(SlipKind.EXTRA, ' ', b[j - 1]))
                    j--
                }
            }
        }
        return out
    }

    /**
     * Protects negation prefixes, derivative/diminutive suffixes, and same-lemma English inflections
     * from destructive automatic replacements.
     */
    fun isProtectedSemanticChange(typed: String, candidate: String, lang: String): Boolean {
        if (typed == candidate) return false
        val n = typed.length
        val m = candidate.length
        if (lang == "ru" || lang == "uk") {
            val negPrefix = "не"
            if (n >= 6 && typed.startsWith(negPrefix) && !candidate.startsWith(negPrefix)) {
                val stem = typed.substring(negPrefix.length)
                if (stem == candidate || commonSuffixLength(typed, candidate) >= 4) {
                    return true
                }
            }
        }
        // Avoid truncating a longer word (e.g. a diminutive or inflected form) into its shorter base.
        if (m >= 4 && m + 2 <= n && typed.startsWith(candidate)) {
            return true
        }
        if (lang == "en" && isSameEnglishLemmaPair(typed, candidate)) {
            return true
        }
        return false
    }

    fun isSameEnglishLemmaPair(a: String, b: String): Boolean {
        val short = if (a.length <= b.length) a else b
        val long = if (a.length <= b.length) b else a
        val suffix = if (long.startsWith(short)) long.substring(short.length) else null
        if (suffix == "s" || suffix == "es" || suffix == "d" || suffix == "ed") return true
        if (short.endsWith('y') && short.length >= 2) {
            val stem = short.dropLast(1)
            if (long == "${stem}ies" || long == "${stem}ied") return true
        }
        return false
    }

    private fun commonSuffixLength(a: String, b: String): Int {
        var i = a.length - 1
        var j = b.length - 1
        var count = 0
        while (i >= 0 && j >= 0 && a[i] == b[j]) {
            count++
            i--
            j--
        }
        return count
    }
}
