package com.serenetype.keyboard.gesture

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import com.serenetype.keyboard.nlp.NeuralOnnxEngine
import kotlin.math.min

/**
 * Hybrid multi-channel Glide Typing decoder combining 5 complementary signals:
 * 1. Corridor-pruned dictionary retrieval & shape bounding-box / length-ratio filtering
 * 2. Minimum-jerk weighted spatial DTW alignment
 * 3. Unvisited-letter coverage & max-deviation rejection (prevents hallucinating untouched letters)
 * 4. SHARK2 location-invariant tangent-vector shape similarity
 * 5. Monotonic key-sequence alignment, anchor-order disambiguation, dwell/loop & frequency priors
 */

internal fun GlideDecoder.buildIdealPoints(
    word: String,
    keys: Map<Char, KeyGeometry>,
    avgKeyWidthPx: Float
): List<Pair<Float, Float>>? {
    val pts = ArrayList<Pair<Float, Float>>(word.length * 4)
    val segStep = (avgKeyWidthPx * 0.55f).coerceAtLeast(24f)
    for (i in word.indices) {
        val ch = word[i]
        if (isIgnoredGlideChar(ch)) continue
        val geom = keys[ch] ?: keys[fallbackBaseChar(ch)] ?: return null
        if (pts.isNotEmpty()) {
            val prev = pts.last()
            val dx = geom.cx - prev.first
            val dy = geom.cy - prev.second
            val dist = hypot(dx, dy)
            if (dist > 1f) {
                val steps = kotlin.math.ceil((dist / segStep).toDouble()).toInt().coerceIn(2, 8)
                for (s in 1 until steps) {
                    val t = s.toFloat() / steps.toFloat()
                    pts.add((prev.first + dx * t) to (prev.second + dy * t))
                }
            }
        }
        pts.add(geom.cx to geom.cy)
    }
    return if (pts.isEmpty()) null else pts
}

internal fun GlideDecoder.anisoDist(dx: Float, dy: Float, normX: Float, normY: Float): Float =
    hypot(dx / normX, dy / normY)

internal fun GlideDecoder.computeNormalizedDtw(
    path: List<GlidePoint>,
    ideal: List<Pair<Float, Float>>,
    normX: Float,
    normY: Float,
    weights: FloatArray
): Float {
    val n = path.size
    val m = ideal.size
    var prev = FloatArray(m) { Float.POSITIVE_INFINITY }
    var curr = FloatArray(m) { Float.POSITIVE_INFINITY }

    var totalWeight = weights[0]
    for (j in 0 until m) {
        val d = anisoDist(path[0].x - ideal[j].first, path[0].y - ideal[j].second, normX, normY) * weights[0]
        prev[j] = if (j == 0) d else prev[j - 1] + d
    }

    for (i in 1 until n) {
        val px = path[i].x
        val py = path[i].y
        val w = weights[i]
        totalWeight += w
        for (j in 0 until m) {
            val cost = anisoDist(px - ideal[j].first, py - ideal[j].second, normX, normY) * w
            val bestPrev = min(
                prev[j],
                if (j > 0) min(prev[j - 1], curr[j - 1]) else prev[j]
            )
            curr[j] = cost + bestPrev
        }
        val tmp = prev
        prev = curr
        curr = tmp
    }
    return prev[m - 1] / totalWeight.coerceAtLeast(1f)
}

internal fun GlideDecoder.computeDoubleLetterBonus(word: String, dwellChars: Set<Char>): Float {
    if (dwellChars.isEmpty()) return 0f
    var bonus = 0f
    for (i in 1 until word.length) {
        if (word[i] == word[i - 1] && word[i] in dwellChars) {
            bonus += 0.45f
        }
    }
    return bonus
}

internal fun GlideDecoder.computePathLength(path: List<GlidePoint>): Float {
    var total = 0f
    for (i in 1 until path.size) {
        total += hypot(path[i].x - path[i - 1].x, path[i].y - path[i - 1].y)
    }
    return total
}

internal fun GlideDecoder.computeIdealLength(pts: List<Pair<Float, Float>>): Float {
    var total = 0f
    for (i in 1 until pts.size) {
        total += hypot(pts[i].first - pts[i - 1].first, pts[i].second - pts[i - 1].second)
    }
    return total
}

internal fun GlideDecoder.computeOrderedCoverageCost(
    word: String,
    keys: Map<Char, KeyGeometry>,
    path: List<GlidePoint>,
    avgKeyWidthPx: Float,
    avgKeyHeightPx: Float
): Float {
    val gPts = ArrayList<KeyGeometry>(word.length)
    var prevCh = '\u0000'
    for (i in word.indices) {
        val ch = word[i]
        if (isIgnoredGlideChar(ch) || ch == prevCh) continue
        prevCh = ch
        val geom = keys[ch] ?: keys[fallbackBaseChar(ch)] ?: return 9f
        gPts.add(geom)
    }
    val m = gPts.size
    val n = path.size
    if (m == 0 || n == 0) return 0f
    var prev = FloatArray(n)
    var curr = FloatArray(n)
    val g0 = gPts[0]
    var best0 = Float.POSITIVE_INFINITY
    for (i in 0 until n) {
        val d = anisoDist(path[i].x - g0.cx, path[i].y - g0.cy, avgKeyWidthPx, avgKeyHeightPx)
        if (d < best0) best0 = d
        prev[i] = best0
    }
    for (j in 1 until m) {
        val gj = gPts[j]
        var runMin = Float.POSITIVE_INFINITY
        for (i in 0 until n) {
            val d = anisoDist(path[i].x - gj.cx, path[i].y - gj.cy, avgKeyWidthPx, avgKeyHeightPx)
            val cand = prev[i] + d
            if (cand < runMin) runMin = cand
            curr[i] = runMin
        }
        val tmp = prev
        prev = curr
        curr = tmp
    }
    return prev[n - 1] / m.toFloat()
}

internal fun GlideDecoder.computeUnexplainedTurnPenalty(
    word: String,
    path: List<GlidePoint>,
    pathWeights: FloatArray,
    keys: Map<Char, KeyGeometry>,
    avgKeyWidthPx: Float,
    avgKeyHeightPx: Float
): Float {
    if (path.size < 3) return 0f
    val wPts = ArrayList<KeyGeometry>(word.length)
    for (i in word.indices) {
        val ch = word[i]
        if (isIgnoredGlideChar(ch)) continue
        val g = keys[ch] ?: keys[fallbackBaseChar(ch)] ?: continue
        wPts.add(g)
    }
    if (wPts.isEmpty()) return 0f
    var pen = 0f
    for (i in 1 until path.size - 1) {
        if (pathWeights[i] < 0.85f) continue
        val px = path[i].x
        val py = path[i].y
        var md = Float.POSITIVE_INFINITY
        for (g in wPts) {
            val d = anisoDist(px - g.cx, py - g.cy, avgKeyWidthPx, avgKeyHeightPx)
            if (d < md) md = d
        }
        if (md > 0.85f) {
            pen += (md - 0.85f) * 1.45f
        }
    }
    return pen
}

internal fun GlideDecoder.computePathTurnEnergy(path: List<GlidePoint>, minSeg: Float): Float {
    if (path.size < 3) return 0f
    val simp = ArrayList<Pair<Float, Float>>(path.size)
    simp.add(path.first().x to path.first().y)
    for (i in 1 until path.size - 1) {
        val last = simp.last()
        if (hypot(path[i].x - last.first, path[i].y - last.second) >= minSeg) {
            simp.add(path[i].x to path[i].y)
        }
    }
    simp.add(path.last().x to path.last().y)
    if (simp.size < 3) return 0f
    var energy = 0f
    for (i in 1 until simp.size - 1) {
        val v1x = simp[i].first - simp[i - 1].first
        val v1y = simp[i].second - simp[i - 1].second
        val v2x = simp[i + 1].first - simp[i].first
        val v2y = simp[i + 1].second - simp[i].second
        val l1 = hypot(v1x, v1y)
        val l2 = hypot(v2x, v2y)
        if (l1 > 1f && l2 > 1f) {
            val cosT = ((v1x * v2x + v1y * v2y) / (l1 * l2)).coerceIn(-1f, 1f)
            energy += (1f - cosT).coerceAtLeast(0f)
        }
    }
    return energy
}

internal fun GlideDecoder.computeWordTurnEnergy(word: String, keys: Map<Char, KeyGeometry>, minSeg: Float): Float {
    val pts = ArrayList<Pair<Float, Float>>(word.length)
    for (i in word.indices) {
        val ch = word[i]
        if (isIgnoredGlideChar(ch)) continue
        val g = keys[ch] ?: keys[fallbackBaseChar(ch)] ?: continue
        pts.add(g.cx to g.cy)
    }
    if (pts.size < 3) return 0f
    val simp = ArrayList<Pair<Float, Float>>(pts.size)
    simp.add(pts.first())
    for (i in 1 until pts.size - 1) {
        val last = simp.last()
        if (hypot(pts[i].first - last.first, pts[i].second - last.second) >= minSeg) {
            simp.add(pts[i])
        }
    }
    simp.add(pts.last())
    if (simp.size < 3) return 0f
    var energy = 0f
    for (i in 1 until simp.size - 1) {
        val v1x = simp[i].first - simp[i - 1].first
        val v1y = simp[i].second - simp[i - 1].second
        val v2x = simp[i + 1].first - simp[i].first
        val v2y = simp[i + 1].second - simp[i].second
        val l1 = hypot(v1x, v1y)
        val l2 = hypot(v2x, v2y)
        if (l1 > 1f && l2 > 1f) {
            val cosT = ((v1x * v2x + v1y * v2y) / (l1 * l2)).coerceIn(-1f, 1f)
            energy += (1f - cosT).coerceAtLeast(0f)
        }
    }
    return energy
}

internal const val SHAPE_SAMPLES = 12
internal const val MAX_LETTER_MISS_KW = 2.45f
