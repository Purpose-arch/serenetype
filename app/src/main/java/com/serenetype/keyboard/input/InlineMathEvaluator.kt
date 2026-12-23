package com.serenetype.keyboard.input

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.round

/**
 * Pure-Kotlin inline math evaluator for the candidate bar.
 * Recognizes expressions before the cursor like "24*7=" or "(15+5)/4="
 * and returns (rawExpressionToReplace, formattedResult).
 */
object InlineMathEvaluator {

    private const val MAX_RECURSION_DEPTH = 32

    private val ALLOWED_CHARS = setOf(
        '0', '1', '2', '3', '4', '5', '6', '7', '8', '9',
        '.', ',', '+', '-', '*', '/', '%', '^', '(', ')',
        '×', '÷', '−', '=', ' '
    )

    fun evaluateBeforeCursor(beforeCursor: String): Pair<String, String>? {
        if (beforeCursor.isEmpty()) return null
        var idx = beforeCursor.length
        while (idx > 0 && beforeCursor[idx - 1] in ALLOWED_CHARS) {
            idx--
        }
        val raw = beforeCursor.substring(idx).trimStart()
        if (raw.length < 3) return null

        val hasTrailingEquals = raw.endsWith("=")
        val expr = (if (hasTrailingEquals) raw.dropLast(1) else raw).trim()
        if (expr.isEmpty()) return null

        // Require at least one binary/arithmetic operator so plain numbers don't trigger
        val hasOperator = expr.anyIndexed { i, c ->
            when (c) {
                '+', '*', '/', '%', '^', '×', '÷', '−' -> true
                '-' -> i > 0
                else -> false
            }
        }
        if (!hasOperator) return null

        val normalized = expr
            .replace('×', '*')
            .replace('÷', '/')
            .replace('−', '-')
            .replace(',', '.')
            .replace(" ", "")

        val value = Parser(normalized).parseOrNull() ?: return null
        if (!value.isFinite()) return null

        val formatted = formatNumber(value) ?: return null
        return raw to formatted
    }

    fun formatCandidateChip(result: String): String = "= $result"

    fun parseCandidateResult(chip: String): String? =
        if (chip.startsWith("= ")) chip.removePrefix("= ").trim() else null

    private fun formatNumber(v: Double): String? {
        if (abs(v) > 1e12) return null
        val rounded = round(v * 1_000_000.0) / 1_000_000.0
        return if (abs(rounded - floor(rounded)) < 1e-9) {
            rounded.toLong().toString()
        } else {
            rounded.toBigDecimal().stripTrailingZeros().toPlainString()
        }
    }

    private inline fun String.anyIndexed(pred: (Int, Char) -> Boolean): Boolean {
        for (i in indices) {
            if (pred(i, this[i])) return true
        }
        return false
    }

    private class Parser(private val s: String) {
        private var pos = 0
        private var depth = 0

        fun parseOrNull(): Double? {
            return try {
                val res = parseExpr()
                if (pos == s.length) res else null
            } catch (_: IllegalStateException) {
                null
            } catch (_: NumberFormatException) {
                null
            }
        }

        private fun parseExpr(): Double {
            var x = parseTerm()
            while (pos < s.length) {
                when (s[pos]) {
                    '+' -> { pos++; x += parseTerm() }
                    '-' -> { pos++; x -= parseTerm() }
                    else -> break
                }
            }
            return x
        }

        private fun parseTerm(): Double {
            var x = parsePower()
            while (pos < s.length) {
                when (s[pos]) {
                    '*' -> { pos++; x *= parsePower() }
                    '/' -> {
                        pos++
                        val d = parsePower()
                        if (abs(d) < 1e-12) return Double.NaN
                        x /= d
                    }
                    '%' -> {
                        pos++
                        val d = parsePower()
                        if (abs(d) < 1e-12) return Double.NaN
                        x %= d
                    }
                    else -> break
                }
            }
            return x
        }

        private fun parsePower(): Double {
            val base = parseFactor()
            if (pos < s.length && s[pos] == '^') {
                pos++
                val exp = parsePower()
                return base.pow(exp)
            }
            return base
        }

        private fun parseFactor(): Double {
            if (++depth > MAX_RECURSION_DEPTH) throw IllegalStateException("Expression too deeply nested")
            try {
                if (pos >= s.length) throw IllegalStateException("Unexpected end")
                return when (s[pos]) {
                    '+' -> { pos++; parseFactor() }
                    '-' -> { pos++; -parseFactor() }
                    '(' -> {
                        pos++
                        val v = parseExpr()
                        if (pos >= s.length || s[pos] != ')') throw IllegalStateException("Missing )")
                        pos++
                        v
                    }
                    else -> parseNumber()
                }
            } finally {
                depth--
            }
        }

        private fun parseNumber(): Double {
            val start = pos
            var dotCount = 0
            while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) {
                if (s[pos] == '.') dotCount++
                pos++
            }
            if (pos == start || dotCount > 1) throw IllegalStateException("Invalid number")
            return s.substring(start, pos).toDouble()
        }
    }
}
