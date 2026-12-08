package com.serenetype.keyboard.gesture

import kotlin.math.abs
import kotlin.math.hypot

data class PathBounds(
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float
)

object GlidePathProcessor {

    /**
     * Resamples a raw touch path into evenly spaced points separated by [stepPx].
     */
    fun resample(points: List<GlidePoint>, stepPx: Float): List<GlidePoint> {
        if (points.size <= 1 || stepPx <= 1f) return points
        val out = ArrayList<GlidePoint>(points.size * 2)
        out.add(points.first())

        var prev = points.first()
        var accumulated = 0f

        for (i in 1 until points.size) {
            val curr = points[i]
            var dx = curr.x - prev.x
            var dy = curr.y - prev.y
            var segLen = hypot(dx, dy)
            while (accumulated + segLen >= stepPx && segLen > 0.0001f) {
                val ratio = (stepPx - accumulated) / segLen
                val nx = prev.x + ratio * dx
                val ny = prev.y + ratio * dy
                val nt = prev.tMs + ((curr.tMs - prev.tMs) * ratio).toLong()
                val inserted = GlidePoint(nx, ny, nt)
                out.add(inserted)
                prev = inserted
                dx = curr.x - prev.x
                dy = curr.y - prev.y
                segLen = hypot(dx, dy)
                accumulated = 0f
            }
            accumulated += segLen
            prev = curr
        }

        val last = points.last()
        if (hypot(last.x - out.last().x, last.y - out.last().y) > stepPx * 0.25f) {
            out.add(last)
        }
        return out
    }

    /**
     * Computes axis-aligned bounding box of a trajectory for fast shape-based pruning.
     */
    fun computeBounds(points: List<GlidePoint>): PathBounds {
        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (p in points) {
            if (p.x < minX) minX = p.x
            if (p.x > maxX) maxX = p.x
            if (p.y < minY) minY = p.y
            if (p.y > maxY) maxY = p.y
        }
        return PathBounds(minX, maxX, minY, maxY)
    }

    /**
     * Computes per-point minimum-jerk attention weights:
     * endpoints, corners, and slowdowns get weight 1.0f; fast straight-line transit gets 0.42f.
     */
    fun computePointWeights(resampledPath: List<GlidePoint>): FloatArray {
        val n = resampledPath.size
        val weights = FloatArray(n) { 1.0f }
        if (n < 3) return weights
        for (i in 1 until n - 1) {
            val p0 = resampledPath[i - 1]
            val p1 = resampledPath[i]
            val p2 = resampledPath[i + 1]
            val v1x = p1.x - p0.x
            val v1y = p1.y - p0.y
            val v2x = p2.x - p1.x
            val v2y = p2.y - p1.y
            val l1 = hypot(v1x, v1y)
            val l2 = hypot(v2x, v2y)
            if (l1 < 0.5f || l2 < 0.5f) {
                weights[i] = 1.0f
                continue
            }
            val cosTheta = (v1x * v2x + v1y * v2y) / (l1 * l2)
            val dt = (p2.tMs - p0.tMs).coerceAtLeast(1L)
            val speedPxPerMs = (l1 + l2) / dt.toFloat()
            weights[i] = when {
                cosTheta < 0.72f -> 1.0f          // corner / inflection
                speedPxPerMs < 0.35f -> 0.90f     // deliberate slowdown
                else -> 0.42f                     // fast straight-line transit
            }
        }
        return weights
    }

    /**
     * Collects all keys within [maxRadiusPx] of any point along [resampledPath].
     * Used to prune dictionary DFS branches that the finger never approached.
     */
    fun extractCorridorChars(
        resampledPath: List<GlidePoint>,
        keys: Map<Char, KeyGeometry>,
        maxRadiusPx: Float
    ): Set<Char> {
        if (resampledPath.isEmpty() || keys.isEmpty()) return emptySet()
        val corridor = HashSet<Char>(keys.size)
        val rSq = maxRadiusPx * maxRadiusPx
        for ((ch, g) in keys) {
            for (p in resampledPath) {
                val dx = p.x - g.cx
                val dy = p.y - g.cy
                if (dx * dx + dy * dy <= rSq) {
                    corridor.add(ch)
                    break
                }
            }
        }
        return corridor
    }

    /**
     * Extracts the chronological sequence of nearest keys along the trajectory,
     * collapsing consecutive duplicates to represent the ordered key corridor.
     */
    fun extractVisitedKeySequence(
        resampledPath: List<GlidePoint>,
        keys: Map<Char, KeyGeometry>,
        maxDistPx: Float
    ): List<Char> {
        if (resampledPath.isEmpty() || keys.isEmpty()) return emptyList()
        val seq = ArrayList<Char>(16)
        for (p in resampledPath) {
            val ch = nearestKey(p.x, p.y, keys) ?: continue
            val g = keys[ch] ?: continue
            if (hypot(p.x - g.cx, p.y - g.cy) <= maxDistPx) {
                if (seq.lastOrNull() != ch) {
                    seq.add(ch)
                }
            }
        }
        return seq
    }

    /**
     * Computes a location-invariant, scale-invariant unit tangent-vector signature
     * of [sampleCount] equidistant points for SHARK2-style shape matching.
     */
    fun computeShapeSignature(
        points: List<Pair<Float, Float>>,
        sampleCount: Int = 12
    ): FloatArray {
        val segs = sampleCount - 1
        val sig = FloatArray(segs * 2)
        if (points.size < 2 || segs <= 0) return sig

        var totalLen = 0f
        for (i in 1 until points.size) {
            totalLen += hypot(points[i].first - points[i - 1].first, points[i].second - points[i - 1].second)
        }
        if (totalLen < 1e-3f) return sig

        val step = totalLen / segs.toFloat()
        val sampled = ArrayList<Pair<Float, Float>>(sampleCount)
        sampled.add(points.first())
        var prev = points.first()
        var acc = 0f
        for (i in 1 until points.size) {
            val curr = points[i]
            var dx = curr.first - prev.first
            var dy = curr.second - prev.second
            var segLen = hypot(dx, dy)
            while (acc + segLen >= step && segLen > 1e-4f && sampled.size < sampleCount) {
                val ratio = (step - acc) / segLen
                val nx = prev.first + ratio * dx
                val ny = prev.second + ratio * dy
                val pt = nx to ny
                sampled.add(pt)
                prev = pt
                dx = curr.first - prev.first
                dy = curr.second - prev.second
                segLen = hypot(dx, dy)
                acc = 0f
            }
            acc += segLen
            prev = curr
        }
        while (sampled.size < sampleCount) {
            sampled.add(points.last())
        }

        for (i in 0 until segs) {
            val dx = sampled[i + 1].first - sampled[i].first
            val dy = sampled[i + 1].second - sampled[i].second
            val len = hypot(dx, dy)
            if (len > 1e-4f) {
                sig[i * 2] = dx / len
                sig[i * 2 + 1] = dy / len
            }
        }
        return sig
    }

    fun computePathShapeSignature(
        path: List<GlidePoint>,
        sampleCount: Int = 12
    ): FloatArray {
        if (path.size < 2) return FloatArray((sampleCount - 1).coerceAtLeast(0) * 2)
        val pairs = ArrayList<Pair<Float, Float>>(path.size)
        for (p in path) pairs.add(p.x to p.y)
        return computeShapeSignature(pairs, sampleCount)
    }

    /**
     * Extracts the chronological sequence of anchor keys (sharp corners and deliberate slowdowns)
     * to disambiguate letter-order inversions (e.g. "form" vs "from", "there" vs "three").
     */
    fun detectAnchorSequence(
        resampledPath: List<GlidePoint>,
        keys: Map<Char, KeyGeometry>,
        avgKeyWidthPx: Float
    ): List<Char> {
        if (resampledPath.size < 4 || keys.isEmpty() || avgKeyWidthPx <= 1f) return emptyList()
        val anchors = ArrayList<Char>(8)
        val maxDist = avgKeyWidthPx * 0.85f
        for (i in 1 until resampledPath.size - 1) {
            val p0 = resampledPath[i - 1]
            val p1 = resampledPath[i]
            val p2 = resampledPath[i + 1]
            val v1x = p1.x - p0.x
            val v1y = p1.y - p0.y
            val v2x = p2.x - p1.x
            val v2y = p2.y - p1.y
            val len1 = hypot(v1x, v1y)
            val len2 = hypot(v2x, v2y)
            if (len1 < 1f || len2 < 1f) continue
            val cosTheta = (v1x * v2x + v1y * v2y) / (len1 * len2)
            val dt = (p2.tMs - p0.tMs).coerceAtLeast(1L)
            val speed = (len1 + len2) / dt.toFloat()
            if (cosTheta < 0.70f || speed < 0.32f) {
                val ch = nearestKey(p1.x, p1.y, keys) ?: continue
                val g = keys[ch] ?: continue
                if (hypot(p1.x - g.cx, p1.y - g.cy) <= maxDist) {
                    if (anchors.lastOrNull() != ch) {
                        anchors.add(ch)
                    }
                }
            }
        }
        return anchors
    }

    fun detectInflectionKeys(
        resampledPath: List<GlidePoint>,
        keys: Map<Char, KeyGeometry>,
        avgKeyWidthPx: Float
    ): Set<Char> {
        if (resampledPath.size < 4 || keys.isEmpty() || avgKeyWidthPx <= 1f) return emptySet()
        val corners = HashSet<Char>(8)
        val maxDist = avgKeyWidthPx * 0.9f
        for (i in 1 until resampledPath.size - 1) {
            val p0 = resampledPath[i - 1]
            val p1 = resampledPath[i]
            val p2 = resampledPath[i + 1]
            val v1x = p1.x - p0.x
            val v1y = p1.y - p0.y
            val v2x = p2.x - p1.x
            val v2y = p2.y - p1.y
            val len1 = hypot(v1x, v1y)
            val len2 = hypot(v2x, v2y)
            if (len1 < 1f || len2 < 1f) continue
            val cosTheta = (v1x * v2x + v1y * v2y) / (len1 * len2)
            if (cosTheta < 0.60f) {
                val ch = nearestKey(p1.x, p1.y, keys) ?: continue
                val g = keys[ch] ?: continue
                if (hypot(p1.x - g.cx, p1.y - g.cy) <= maxDist) {
                    corners.add(ch)
                }
            }
        }
        return corners
    }

    /**
     * Detects characters where the finger lingered or made a tight loop/reversal (signal for doubled letters).
     */
    fun detectDwellChars(
        rawPoints: List<GlidePoint>,
        keys: Map<Char, KeyGeometry>,
        dwellMinMs: Long = 120L
    ): Set<Char> {
        if (rawPoints.size < 3 || keys.isEmpty()) return emptySet()
        val result = HashSet<Char>()
        var anchor = rawPoints.first()
        var anchorChar = nearestKey(anchor.x, anchor.y, keys)

        for (i in 1 until rawPoints.size) {
            val p = rawPoints[i]
            val ch = nearestKey(p.x, p.y, keys)
            val geom = ch?.let { keys[it] }
            val radius = (geom?.width ?: 48f) * 0.48f
            if (ch == anchorChar && ch != null && hypot(p.x - anchor.x, p.y - anchor.y) <= radius) {
                if (p.tMs - anchor.tMs >= dwellMinMs) {
                    result.add(ch)
                }
            } else {
                anchor = p
                anchorChar = ch
            }
        }

        // Also detect sharp 140+ degree reversals inside a single key radius (loop / double-letter flick)
        for (i in 1 until rawPoints.size - 1) {
            val a = rawPoints[i - 1]
            val b = rawPoints[i]
            val c = rawPoints[i + 1]
            val v1x = b.x - a.x
            val v1y = b.y - a.y
            val v2x = c.x - b.x
            val v2y = c.y - b.y
            val l1 = hypot(v1x, v1y)
            val l2 = hypot(v2x, v2y)
            if (l1 > 2f && l2 > 2f) {
                val cosTheta = (v1x * v2x + v1y * v2y) / (l1 * l2)
                if (cosTheta <= -0.76f) {
                    val ch = nearestKey(b.x, b.y, keys)
                    val g = ch?.let { keys[it] }
                    if (ch != null && g != null && abs(b.x - g.cx) <= g.width * 0.65f && abs(b.y - g.cy) <= g.height * 0.65f) {
                        result.add(ch)
                    }
                }
            }
        }
        return result
    }

    fun nearestKeys(
        x: Float,
        y: Float,
        keys: Map<Char, KeyGeometry>,
        maxRadiusPx: Float
    ): Set<Char> {
        val out = HashSet<Char>(4)
        for ((ch, g) in keys) {
            if (hypot(x - g.cx, y - g.cy) <= maxRadiusPx) {
                out.add(ch)
            }
        }
        if (out.isEmpty()) {
            nearestKey(x, y, keys)?.let { out.add(it) }
        }
        return out
    }

    fun nearestKey(x: Float, y: Float, keys: Map<Char, KeyGeometry>): Char? {
        var bestChar: Char? = null
        var bestDist = Float.MAX_VALUE
        for ((ch, g) in keys) {
            val d = hypot(x - g.cx, y - g.cy)
            if (d < bestDist) {
                bestDist = d
                bestChar = ch
            }
        }
        return bestChar
    }
}
