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

fun BinaryDict.findPrefixCompletions(lowerPrefix: String, maxResults: Int = 3): List<Pair<String, Int>> {
    if (lowerPrefix.isEmpty() || lowerPrefix.length > 16) return emptyList()
    var off = BinaryDict.ROOT_OFFSET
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
                val score = 11000 + BinaryDict.LOG_SCORE_520[freq] - extraDepth * 260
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

/**
 * Collects words whose first char is in [startChars] and last char is in [endChars],
 * sorted by frequency descending (bounded by [maxResults]).
 */
fun BinaryDict.collectWordsByStartEnd(
    startChars: Set<Char>,
    endChars: Set<Char>,
    maxResults: Int = 2500,
    allowedChars: Set<Char>? = null
): List<Pair<String, Int>> {
    if (startChars.isEmpty() || endChars.isEmpty() || maxResults <= 0) return emptyList()
    val collected = ArrayList<Pair<String, Int>>(minOf(maxResults, 512))
    val sb = StringBuilder(24)
    val maxNodesPerStart = if (allowedChars != null) 28000 else 36000

    for (sc in startChars) {
        val startOff = findChildOffset(BinaryDict.ROOT_OFFSET, sc)
        if (startOff < 0) continue
        sb.setLength(0)
        sb.append(sc)
        var visited = 0

        fun dfs(nodeOff: Int, depth: Int) {
            if (visited >= maxNodesPerStart || depth > 20) return
            visited++
            val freq = buf.getShort(nodeOff).toInt() and 0xFFFF
            if (freq > 0 && depth >= 2) {
                val lastCh = sb[sb.length - 1]
                if (lastCh in endChars) {
                    collected.add(sb.toString() to freq)
                }
            }
            val childCount = buf.getShort(nodeOff + 6).toInt() and 0xFFFF
            val base = nodeOff + 8
            for (i in 0 until childCount) {
                val entryOff = base + i * 6
                val ch = buf.getChar(entryOff)
                if (allowedChars != null && ch !in allowedChars) continue
                sb.append(ch)
                dfs(buf.getInt(entryOff + 2), depth + 1)
                sb.setLength(sb.length - 1)
            }
        }

        dfs(startOff, 1)
    }

    if (collected.size <= 1) return collected
    collected.sortByDescending { it.second }
    return if (collected.size > maxResults) collected.subList(0, maxResults) else collected
}
