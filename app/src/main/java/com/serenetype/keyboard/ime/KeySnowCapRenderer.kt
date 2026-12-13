package com.serenetype.keyboard.ime

import android.util.LruCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal object KeySnowCapRenderer {

    private class SnowCapEntry(
        val capPath: Path,
        val highlightPath: Path,
        val bottomEdgePath: Path,
        val bodyBrushDark: Brush,
        val bodyBrushLight: Brush,
        val highlightBrush: Brush,
        val featherStroke: Stroke,
        val shadowDy: Float,
    )

    private const val MAX_CACHE_ENTRIES = 256
    private val cache = LruCache<Long, SnowCapEntry>(MAX_CACHE_ENTRIES)

    private val darkShadow = Color(0x3B000816)
    private val lightShadow = Color(0x36133460)
    private val darkRimFeather = Color(0x3ACBE0FA)
    private val lightRimFeather = Color(0x6692B6E6)

    fun drawSnowCap(
        drawScope: DrawScope,
        left: Float = 0f,
        top: Float = 0f,
        width: Float,
        height: Float,
        topLeftRadiusPx: Float,
        topRightRadiusPx: Float = topLeftRadiusPx,
        seed: Int,
        isDarkKey: Boolean,
        alpha: Float = 1f,
    ) {
        if (width < 8f || height < 8f || alpha <= 0.01f) return
        val wQ = (width * 2f).roundToInt().coerceIn(1, 4095)
        val hQ = (height * 2f).roundToInt().coerceIn(1, 1023)
        val rlQ = (topLeftRadiusPx * 2f).roundToInt().coerceIn(0, 255)
        val rrQ = (topRightRadiusPx * 2f).roundToInt().coerceIn(0, 255)
        val densQ = (drawScope.density * 10f).roundToInt().coerceIn(1, 63)
        val seedBits = mix32(seed) and 0xFFFFF
        val key = (wQ.toLong() shl 52) or
            (hQ.toLong() shl 42) or
            (rlQ.toLong() shl 34) or
            (rrQ.toLong() shl 26) or
            (densQ.toLong() shl 20) or
            seedBits.toLong()

        val entry = cache.get(key) ?: buildSnowCapEntry(
            width = width,
            height = height,
            topLeftRadiusPx = topLeftRadiusPx,
            topRightRadiusPx = topRightRadiusPx,
            seed = seed,
            density = drawScope.density,
        ).also {
            cache.put(key, it)
        }

        val a = alpha.coerceIn(0f, 1f)
        drawScope.translate(left = left, top = top) {
            translate(left = 0f, top = entry.shadowDy) {
                drawPath(
                    path = entry.capPath,
                    color = if (isDarkKey) darkShadow else lightShadow,
                    alpha = a,
                )
            }
            drawPath(
                path = entry.capPath,
                brush = if (isDarkKey) entry.bodyBrushDark else entry.bodyBrushLight,
                alpha = a,
            )
            drawPath(
                path = entry.bottomEdgePath,
                color = if (isDarkKey) darkRimFeather else lightRimFeather,
                alpha = a,
                style = entry.featherStroke,
            )
            drawPath(
                path = entry.highlightPath,
                brush = entry.highlightBrush,
                alpha = a,
            )
        }
    }

    private fun mix32(x: Int): Int {
        var z = x xor 0x9E3779B9.toInt()
        z = (z xor (z ushr 16)) * 0x45D9F3B
        z = (z xor (z ushr 16)) * 0x45D9F3B
        return z xor (z ushr 16)
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun buildSnowCapEntry(
        width: Float,
        height: Float,
        topLeftRadiusPx: Float,
        topRightRadiusPx: Float,
        seed: Int,
        density: Float,
    ): SnowCapEntry {
        val rL = topLeftRadiusPx.coerceIn(0f, minOf(width * 0.44f, height * 0.44f))
        val rR = topRightRadiusPx.coerceIn(0f, minOf(width * 0.44f, height * 0.44f))

        var rng = mix32(seed)
        fun nextFloat(): Float {
            rng += 0x6D2B79F5
            var t = rng
            t = (t xor (t ushr 15)) * (t or 1)
            t = t xor (t + (t xor (t ushr 7)) * (t or 61))
            val out = (t xor (t ushr 14)) ushr 0
            return (out.toDouble() / 4294967296.0).toFloat()
        }

        // Lush, rounded snow pillow that stays cleanly above central labels
        val baseDepth = (height * 0.21f).coerceIn(4.8f * density, 10.4f * density)
        val isWide = width > height * 2.2f
        val nodeCount = if (isWide) 13 else 9

        // 1..2 broad, gentle Gaussian mounds (3 on wide keys) + slight wind bias — zero high-frequency jitter
        val windTilt = (nextFloat() - 0.5f) * 0.42f
        val moundCount = if (isWide) 3 else (if (nextFloat() > 0.40f) 2 else 1)
        val moundCenters = FloatArray(moundCount)
        val moundSigmas = FloatArray(moundCount)
        val moundAmps = FloatArray(moundCount)
        for (k in 0 until moundCount) {
            val baseC = (k + 0.5f) / moundCount.toFloat()
            moundCenters[k] = (baseC + (nextFloat() - 0.5f) * 0.34f).coerceIn(0.18f, 0.82f)
            moundSigmas[k] = (if (isWide) 0.18f else 0.24f) + nextFloat() * 0.16f
            moundAmps[k] = 0.28f + nextFloat() * 0.48f
        }

        val ctrlX = FloatArray(nodeCount)
        val ctrlY = FloatArray(nodeCount)
        val hiCtrlY = FloatArray(nodeCount)
        var maxY = 1f

        // Start & end smoothly along the rounded top shoulders
        val startX = (rL * 0.10f).coerceIn(0f, width * 0.08f)
        val endX = (width - rR * 0.10f).coerceAtLeast(startX + 2f)
        val topBleed = 0.65f * density

        for (i in 0 until nodeCount) {
            val u = i.toFloat() / (nodeCount - 1).toFloat()
            val x = startX + (endX - startX) * u
            ctrlX[i] = x

            val topArcY = when {
                rL > 0.5f && x < rL -> {
                    val dx = rL - x
                    rL - sqrt((rL * rL - dx * dx).coerceAtLeast(0f))
                }
                rR > 0.5f && x > width - rR -> {
                    val dx = x - (width - rR)
                    rR - sqrt((rR * rR - dx * dx).coerceAtLeast(0f))
                }
                else -> 0f
            }

            // Smooth S-curve taper to 0 exactly at both endpoints so there are ZERO sharp corner spikes
            val tipFade = smoothstep(0f, 0.16f, u) * smoothstep(1f, 0.84f, u)

            var moundSum = 0f
            for (k in 0 until moundCount) {
                val dist = u - moundCenters[k]
                val s = moundSigmas[k]
                moundSum += moundAmps[k] * exp(-(dist * dist) / (2f * s * s))
            }
            val profile = (0.64f + moundSum * 0.58f + windTilt * (u - 0.5f)).coerceIn(0.42f, 1.48f)

            val thickness = if (i == 0 || i == nodeCount - 1) {
                0f
            } else {
                (baseDepth * profile * tipFade).coerceIn(0f, height * 0.30f)
            }
            val y = (topArcY + thickness).coerceAtMost(height * 0.32f)
            ctrlY[i] = y
            hiCtrlY[i] = if (i == 0 || i == nodeCount - 1) topArcY else (topArcY - topBleed * 0.35f) + thickness * 0.48f
            if (y > maxY) maxY = y
        }

        fun traceSmoothBottomQuadratic(path: Path, xs: FloatArray, ys: FloatArray) {
            val endIdx = xs.lastIndex
            // Traverse right-to-left using midpoint quadratic B-spline (guaranteed convex-hull smooth, zero overshoot)
            var prevX = xs[endIdx]
            var prevY = ys[endIdx]
            path.lineTo(prevX, prevY)
            for (i in (endIdx - 1) downTo 1) {
                val curX = xs[i]
                val curY = ys[i]
                val nextX = xs[i - 1]
                val nextY = ys[i - 1]
                val midX = (curX + nextX) * 0.5f
                val midY = (curY + nextY) * 0.5f
                path.quadraticTo(curX, curY, midX, midY)
                prevX = midX
                prevY = midY
            }
            path.quadraticTo(xs[1], ys[1], xs[0], ys[0])
        }

        fun buildSmoothTopPath(bottomXs: FloatArray, bottomYs: FloatArray): Path = Path().apply {
            val bleedTop = -topBleed
            val startTopY = if (rL > 0.5f) {
                val dx = (rL - bottomXs[0]).coerceAtLeast(0f)
                rL - sqrt((rL * rL - dx * dx).coerceAtLeast(0f))
            } else 0f

            moveTo(bottomXs[0], startTopY)
            if (rL > 0.5f) {
                val startDeg = Math.toDegrees(
                    atan2((startTopY - rL).toDouble(), (bottomXs[0] - rL).toDouble())
                ).toFloat()
                val sweep = (270f - startDeg).coerceIn(0f, 90f)
                if (sweep > 0.5f) {
                    arcTo(
                        rect = Rect(0f, bleedTop, rL * 2f, bleedTop + rL * 2f),
                        startAngleDegrees = startDeg,
                        sweepAngleDegrees = sweep,
                        forceMoveTo = false,
                    )
                }
            } else {
                lineTo(0f, bleedTop)
            }

            lineTo((width - rR).coerceAtLeast(rL), bleedTop)

            val endIdx = bottomXs.lastIndex
            val endTopY = if (rR > 0.5f) {
                val dx = (bottomXs[endIdx] - (width - rR)).coerceAtLeast(0f)
                rR - sqrt((rR * rR - dx * dx).coerceAtLeast(0f))
            } else 0f

            if (rR > 0.5f) {
                val endDeg = Math.toDegrees(
                    atan2((endTopY - rR).toDouble(), (bottomXs[endIdx] - (width - rR)).toDouble())
                ).toFloat()
                val sweep = (endDeg - (-90f)).coerceIn(0f, 90f)
                if (sweep > 0.5f) {
                    arcTo(
                        rect = Rect(width - rR * 2f, bleedTop, width, bleedTop + rR * 2f),
                        startAngleDegrees = 270f,
                        sweepAngleDegrees = sweep,
                        forceMoveTo = false,
                    )
                }
            } else {
                lineTo(width, bleedTop)
            }

            traceSmoothBottomQuadratic(this, bottomXs, bottomYs)
            close()
        }

        fun buildBottomEdgePath(bottomXs: FloatArray, bottomYs: FloatArray): Path = Path().apply {
            val endIdx = bottomXs.lastIndex
            moveTo(bottomXs[endIdx], bottomYs[endIdx])
            for (i in (endIdx - 1) downTo 1) {
                val curX = bottomXs[i]
                val curY = bottomYs[i]
                val nextX = bottomXs[i - 1]
                val nextY = bottomYs[i - 1]
                val midX = (curX + nextX) * 0.5f
                val midY = (curY + nextY) * 0.5f
                quadraticTo(curX, curY, midX, midY)
            }
            quadraticTo(bottomXs[1], bottomYs[1], bottomXs[0], bottomYs[0])
        }

        val capPath = buildSmoothTopPath(ctrlX, ctrlY)
        val highlightPath = buildSmoothTopPath(ctrlX, hiCtrlY)
        val bottomEdgePath = buildBottomEdgePath(ctrlX, ctrlY)

        val bodyBrushDark = Brush.verticalGradient(
            0.0f to Color(0xFFFFFFFF),
            0.52f to Color(0xFFF3F8FF),
            1.0f to Color(0xFFD2E4FA),
            startY = -topBleed,
            endY = maxY,
        )
        val bodyBrushLight = Brush.verticalGradient(
            0.0f to Color(0xFFFFFFFF),
            0.48f to Color(0xFFECF4FF),
            1.0f to Color(0xFFB2D0F7),
            startY = -topBleed,
            endY = maxY,
        )
        val highlightBrush = Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = 0.82f),
            1.0f to Color.White.copy(alpha = 0.0f),
            startY = -topBleed,
            endY = (maxY * 0.58f).coerceAtLeast(1f),
        )

        return SnowCapEntry(
            capPath = capPath,
            highlightPath = highlightPath,
            bottomEdgePath = bottomEdgePath,
            bodyBrushDark = bodyBrushDark,
            bodyBrushLight = bodyBrushLight,
            highlightBrush = highlightBrush,
            featherStroke = Stroke(
                width = 0.9f * density,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
            shadowDy = 1.1f * density,
        )
    }
}
