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
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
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

    private val darkShadow = Color(0x3D000816)
    private val lightShadow = Color(0x2B1A3B68)
    private val darkRimFeather = Color(0x40CBE0FA)
    private val lightRimFeather = Color(0x55AEC9EE)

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
        val seedBits = mix32(seed) and 0x3FFFF
        val key = (wQ.toLong() shl 44) or
            (hQ.toLong() shl 34) or
            (rlQ.toLong() shl 26) or
            (rrQ.toLong() shl 18) or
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
            // Soft ambient contact shadow under the snow drift
            translate(left = 0f, top = entry.shadowDy) {
                drawPath(
                    path = entry.capPath,
                    color = if (isDarkKey) darkShadow else lightShadow,
                    alpha = a,
                )
            }
            // Fluffy multi-tone snow drift body
            drawPath(
                path = entry.capPath,
                brush = if (isDarkKey) entry.bodyBrushDark else entry.bodyBrushLight,
                alpha = a,
            )
            // Soft icy feather along the bottom snow contour
            drawPath(
                path = entry.bottomEdgePath,
                color = if (isDarkKey) darkRimFeather else lightRimFeather,
                alpha = a,
                style = entry.featherStroke,
            )
            // Luminous upper snow pillow highlight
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

    private fun buildSnowCapEntry(
        width: Float,
        height: Float,
        topLeftRadiusPx: Float,
        topRightRadiusPx: Float,
        seed: Int,
        density: Float,
    ): SnowCapEntry {
        val rL = topLeftRadiusPx.coerceIn(0f, minOf(width * 0.46f, height * 0.46f))
        val rR = topRightRadiusPx.coerceIn(0f, minOf(width * 0.46f, height * 0.46f))

        var rng = mix32(seed)
        fun nextFloat(): Float {
            rng += 0x6D2B79F5
            var t = rng
            t = (t xor (t ushr 15)) * (t or 1)
            t = t xor (t + (t xor (t ushr 7)) * (t or 61))
            val out = (t xor (t ushr 14)) ushr 0
            return (out.toDouble() / 4294967296.0).toFloat()
        }

        // Richer, thicker snow pillow that stays safely above central key labels
        val baseDepth = (height * 0.215f).coerceIn(5.0f * density, 10.8f * density)
        val isWide = width > height * 2.2f
        val nodeCount = if (isWide) 13 else 8

        // Distinct per-key drift silhouette: asymmetric wind bias + 2..3 smooth Gaussian mounds
        val windTilt = (nextFloat() - 0.5f) * 0.65f
        val moundCount = if (isWide) 3 else (if (nextFloat() > 0.45f) 2 else 1)
        val moundCenters = FloatArray(moundCount)
        val moundSigmas = FloatArray(moundCount)
        val moundAmps = FloatArray(moundCount)
        for (k in 0 until moundCount) {
            val baseC = (k + 0.5f) / moundCount.toFloat()
            moundCenters[k] = (baseC + (nextFloat() - 0.5f) * 0.42f).coerceIn(0.10f, 0.90f)
            moundSigmas[k] = (if (isWide) 0.14f else 0.19f) + nextFloat() * 0.18f
            moundAmps[k] = 0.25f + nextFloat() * 0.55f
        }
        val wavePhase = nextFloat() * 6.28318f
        val waveFreq = 1.4f + nextFloat() * 1.5f
        val waveAmp = 0.08f + nextFloat() * 0.12f

        val ctrlX = FloatArray(nodeCount)
        val ctrlY = FloatArray(nodeCount)
        val hiCtrlY = FloatArray(nodeCount)
        var maxY = 1f

        // Hug further down the rounded shoulders so the top border/corners of the key are covered
        val startX = (rL * 0.06f).coerceIn(0f, width * 0.06f)
        val endX = (width - rR * 0.06f).coerceAtLeast(startX + 2f)

        // Slight upward bleed hides any top key border or AA seam
        val topBleed = 0.75f * density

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

            // Gentle shoulder wrap instead of pinching to zero across the whole key
            val repose = when {
                rL > 0.5f && x < rL -> {
                    val d = ((rL - x) / rL).coerceIn(0f, 1f)
                    sqrt((1f - d * d * 0.72f).coerceAtLeast(0.15f))
                }
                rR > 0.5f && x > width - rR -> {
                    val d = ((x - (width - rR)) / rR).coerceIn(0f, 1f)
                    sqrt((1f - d * d * 0.72f).coerceAtLeast(0.15f))
                }
                else -> 1f
            }

            // Soft tip taper only at the very ends (first/last 8%)
            val tipFade = when {
                u < 0.08f -> (u / 0.08f).pow(0.75f)
                u > 0.92f -> ((1f - u) / 0.08f).pow(0.75f)
                else -> 1f
            }

            var moundSum = 0f
            for (k in 0 until moundCount) {
                val dist = u - moundCenters[k]
                val s = moundSigmas[k]
                moundSum += moundAmps[k] * exp(-(dist * dist) / (2f * s * s))
            }
            val wave = sin(u * Math.PI * waveFreq + wavePhase).toFloat() * waveAmp
            val profile = (0.58f + moundSum * 0.65f + windTilt * (u - 0.5f) + wave).coerceIn(0.32f, 1.55f)

            val thickness = if (i == 0 || i == nodeCount - 1) {
                baseDepth * 0.14f
            } else {
                (baseDepth * profile * repose * tipFade).coerceIn(1.5f * density, height * 0.30f)
            }
            val y = (topArcY + thickness).coerceAtMost(height * 0.32f)
            ctrlY[i] = y
            hiCtrlY[i] = (topArcY - topBleed * 0.45f) + thickness * 0.50f
            if (y > maxY) maxY = y
        }

        fun buildSmoothTopPath(bottomXs: FloatArray, bottomYs: FloatArray): Path = Path().apply {
            val bleedTop = -topBleed
            val startTopY = if (rL > 0.5f) {
                val dx = (rL - bottomXs[0]).coerceAtLeast(0f)
                rL - sqrt((rL * rL - dx * dx).coerceAtLeast(0f)) - topBleed * 0.45f
            } else bleedTop

            moveTo(bottomXs[0], startTopY)
            if (rL > 0.5f) {
                val startDeg = Math.toDegrees(
                    atan2((startTopY - rL).toDouble(), (bottomXs[0] - rL).toDouble())
                ).toFloat()
                val sweep = (270f - startDeg).coerceIn(0f, 90f)
                if (sweep > 0.5f) {
                    arcTo(
                        rect = Rect(-topBleed * 0.35f, bleedTop, rL * 2f, rL * 2f),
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
                rR - sqrt((rR * rR - dx * dx).coerceAtLeast(0f)) - topBleed * 0.45f
            } else bleedTop

            if (rR > 0.5f) {
                val endDeg = Math.toDegrees(
                    atan2((endTopY - rR).toDouble(), (bottomXs[endIdx] - (width - rR)).toDouble())
                ).toFloat()
                val sweep = (endDeg - (-90f)).coerceIn(0f, 90f)
                if (sweep > 0.5f) {
                    arcTo(
                        rect = Rect(width - rR * 2f, bleedTop, width + topBleed * 0.35f, rR * 2f),
                        startAngleDegrees = 270f,
                        sweepAngleDegrees = sweep,
                        forceMoveTo = false,
                    )
                }
            } else {
                lineTo(width, bleedTop)
            }

            // Catmull-Rom -> Cubic Bezier right-to-left (C1-smooth, zero spikes)
            lineTo(bottomXs[endIdx], bottomYs[endIdx])
            val tension = 0.48f / 6f
            for (i in endIdx downTo 1) {
                val p0x = bottomXs[(i + 1).coerceAtMost(endIdx)]
                val p0y = bottomYs[(i + 1).coerceAtMost(endIdx)]
                val p1x = bottomXs[i]
                val p1y = bottomYs[i]
                val p2x = bottomXs[i - 1]
                val p2y = bottomYs[i - 1]
                val p3x = bottomXs[(i - 2).coerceAtLeast(0)]
                val p3y = bottomYs[(i - 2).coerceAtLeast(0)]

                val c1x = p1x + (p2x - p0x) * tension * 3f
                val c1y = p1y + (p2y - p0y) * tension * 3f
                val c2x = p2x - (p3x - p1x) * tension * 3f
                val c2y = p2y - (p3y - p1y) * tension * 3f

                cubicTo(c1x, c1y, c2x, c2y, p2x, p2y)
            }
            close()
        }

        fun buildBottomEdgePath(bottomXs: FloatArray, bottomYs: FloatArray): Path = Path().apply {
            val endIdx = bottomXs.lastIndex
            moveTo(bottomXs[endIdx], bottomYs[endIdx])
            val tension = 0.48f / 6f
            for (i in endIdx downTo 1) {
                val p0x = bottomXs[(i + 1).coerceAtMost(endIdx)]
                val p0y = bottomYs[(i + 1).coerceAtMost(endIdx)]
                val p1x = bottomXs[i]
                val p1y = bottomYs[i]
                val p2x = bottomXs[i - 1]
                val p2y = bottomYs[i - 1]
                val p3x = bottomXs[(i - 2).coerceAtLeast(0)]
                val p3y = bottomYs[(i - 2).coerceAtLeast(0)]

                val c1x = p1x + (p2x - p0x) * tension * 3f
                val c1y = p1y + (p2y - p0y) * tension * 3f
                val c2x = p2x - (p3x - p1x) * tension * 3f
                val c2y = p2y - (p3y - p1y) * tension * 3f

                cubicTo(c1x, c1y, c2x, c2y, p2x, p2y)
            }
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
            1.0f to Color(0xFFBED7F7),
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
            shadowDy = 1.15f * density,
        )
    }
}
