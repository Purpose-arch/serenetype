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
        val baseDepth = (height * 0.23f).coerceIn(5.4f * density, 11.4f * density)
        val isWide = width > height * 2.2f
        val nodeCount = if (isWide) 33 else 25

        // 1..2 broad, gentle Gaussian mounds (3 on wide keys) + slight wind bias — zero high-frequency jitter
        val windTilt = (nextFloat() - 0.5f) * 0.38f
        val moundCount = if (isWide) 3 else (if (nextFloat() > 0.38f) 2 else 1)
        val moundCenters = FloatArray(moundCount)
        val moundSigmas = FloatArray(moundCount)
        val moundAmps = FloatArray(moundCount)
        for (k in 0 until moundCount) {
            val baseC = (k + 0.5f) / moundCount.toFloat()
            moundCenters[k] = (baseC + (nextFloat() - 0.5f) * 0.30f).coerceIn(0.22f, 0.78f)
            moundSigmas[k] = (if (isWide) 0.16f else 0.22f) + nextFloat() * 0.14f
            moundAmps[k] = 0.26f + nextFloat() * 0.44f
        }

        val ctrlX = FloatArray(nodeCount)
        val ctrlY = FloatArray(nodeCount)
        val hiCtrlY = FloatArray(nodeCount)
        var maxY = 1f

        // Start & end smoothly along the rounded top shoulders
        val startX = (rL * 0.06f).coerceIn(0f, width * 0.05f)
        val endX = (width - rR * 0.06f).coerceAtLeast(startX + 4f)

        fun topArcYAt(x: Float): Float = when {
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

        for (i in 0 until nodeCount) {
            val u = i.toFloat() / (nodeCount - 1).toFloat()
            val x = startX + (endX - startX) * u
            ctrlX[i] = x

            val topArcY = topArcYAt(x)

            // Smooth zero-slope taper at both shoulders so there are ZERO sharp corner spikes or cutoffs
            val tipFade = smoothstep(0f, 0.26f, u) * smoothstep(1f, 0.74f, u)

            var moundSum = 0f
            for (k in 0 until moundCount) {
                val dist = u - moundCenters[k]
                val s = moundSigmas[k]
                moundSum += moundAmps[k] * exp(-(dist * dist) / (2f * s * s))
            }
            val profile = (0.66f + moundSum * 0.56f + windTilt * (u - 0.5f)).coerceIn(0.45f, 1.46f)

            val thickness = if (i == 0 || i == nodeCount - 1) {
                0f
            } else {
                (baseDepth * profile * tipFade).coerceIn(0f, height * 0.31f)
            }
            val y = (topArcY + thickness).coerceAtMost(height * 0.33f)
            ctrlY[i] = y
            hiCtrlY[i] = if (i == 0 || i == nodeCount - 1) topArcY else topArcY + thickness * 0.54f
            if (y > maxY) maxY = y
        }

        fun traceSmoothBottomQuadratic(path: Path, xs: FloatArray, ys: FloatArray) {
            val endIdx = xs.lastIndex
            val firstMidX = (xs[endIdx] + xs[endIdx - 1]) * 0.5f
            val firstMidY = (ys[endIdx] + ys[endIdx - 1]) * 0.5f
            path.quadraticTo(xs[endIdx], ys[endIdx], firstMidX, firstMidY)
            for (i in (endIdx - 1) downTo 1) {
                val curX = xs[i]
                val curY = ys[i]
                val nextX = xs[i - 1]
                val nextY = ys[i - 1]
                val midX = (curX + nextX) * 0.5f
                val midY = (curY + nextY) * 0.5f
                path.quadraticTo(curX, curY, midX, midY)
            }
            path.lineTo(xs[0], ys[0])
        }

        fun buildSmoothTopPath(bottomXs: FloatArray, bottomYs: FloatArray): Path = Path().apply {
            val startTopY = topArcYAt(bottomXs[0])

            moveTo(bottomXs[0], startTopY)
            if (rL > 0.5f) {
                val startDeg = Math.toDegrees(
                    atan2((startTopY - rL).toDouble(), (bottomXs[0] - rL).toDouble())
                ).toFloat()
                val sweep = (-90f - startDeg).coerceIn(0f, 90f)
                if (sweep > 0.5f) {
                    arcTo(
                        rect = Rect(0f, 0f, rL * 2f, rL * 2f),
                        startAngleDegrees = startDeg,
                        sweepAngleDegrees = sweep,
                        forceMoveTo = false,
                    )
                }
            } else {
                lineTo(0f, 0f)
            }

            lineTo((width - rR).coerceAtLeast(rL), 0f)

            val endIdx = bottomXs.lastIndex
            val endTopY = topArcYAt(bottomXs[endIdx])

            if (rR > 0.5f) {
                val endDeg = Math.toDegrees(
                    atan2((endTopY - rR).toDouble(), (bottomXs[endIdx] - (width - rR)).toDouble())
                ).toFloat()
                val sweep = (endDeg - (-90f)).coerceIn(0f, 90f)
                if (sweep > 0.5f) {
                    arcTo(
                        rect = Rect(width - rR * 2f, 0f, width, rR * 2f),
                        startAngleDegrees = 270f,
                        sweepAngleDegrees = sweep,
                        forceMoveTo = false,
                    )
                }
            } else {
                lineTo(width, 0f)
            }

            traceSmoothBottomQuadratic(this, bottomXs, bottomYs)
            close()
        }

        fun buildBottomEdgePath(bottomXs: FloatArray, bottomYs: FloatArray): Path = Path().apply {
            val endIdx = bottomXs.lastIndex
            moveTo(bottomXs[endIdx], bottomYs[endIdx])
            val firstMidX = (bottomXs[endIdx] + bottomXs[endIdx - 1]) * 0.5f
            val firstMidY = (bottomYs[endIdx] + bottomYs[endIdx - 1]) * 0.5f
            lineTo(firstMidX, firstMidY)
            for (i in (endIdx - 1) downTo 1) {
                val curX = bottomXs[i]
                val curY = bottomYs[i]
                val nextX = bottomXs[i - 1]
                val nextY = bottomYs[i - 1]
                val midX = (curX + nextX) * 0.5f
                val midY = (curY + nextY) * 0.5f
                quadraticTo(curX, curY, midX, midY)
            }
            lineTo(bottomXs[0], bottomYs[0])
        }

        val capPath = buildSmoothTopPath(ctrlX, ctrlY)
        val highlightPath = buildSmoothTopPath(ctrlX, hiCtrlY)
        val bottomEdgePath = buildBottomEdgePath(ctrlX, ctrlY)

        val bodyBrushDark = Brush.verticalGradient(
            0.0f to Color(0xFFFFFFFF),
            0.40f to Color(0xFFF2F7FF),
            0.78f to Color(0xFFD4E6FC),
            1.0f to Color(0xFFB5D2F6),
            startY = 0f,
            endY = maxY,
        )
        val bodyBrushLight = Brush.verticalGradient(
            0.0f to Color(0xFFFFFFFF),
            0.38f to Color(0xFFEEF5FF),
            0.76f to Color(0xFFC7DFFA),
            1.0f to Color(0xFF9BC2F0),
            startY = 0f,
            endY = maxY,
        )
        val highlightBrush = Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = 0.88f),
            0.65f to Color.White.copy(alpha = 0.28f),
            1.0f to Color.White.copy(alpha = 0.0f),
            startY = 0f,
            endY = (maxY * 0.60f).coerceAtLeast(1f),
        )

        return SnowCapEntry(
            capPath = capPath,
            highlightPath = highlightPath,
            bottomEdgePath = bottomEdgePath,
            bodyBrushDark = bodyBrushDark,
            bodyBrushLight = bodyBrushLight,
            highlightBrush = highlightBrush,
            featherStroke = Stroke(
                width = 0.85f * density,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
            shadowDy = 1.35f * density,
        )
    }
}
