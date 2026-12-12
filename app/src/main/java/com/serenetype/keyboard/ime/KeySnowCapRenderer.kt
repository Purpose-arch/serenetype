package com.serenetype.keyboard.ime

import android.util.LruCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal object KeySnowCapRenderer {

    private class SnowCapEntry(
        val capPath: Path,
        val highlightPath: Path,
        val bodyBrushDark: Brush,
        val bodyBrushLight: Brush,
        val highlightBrush: Brush,
        val shadowDy1: Float,
        val shadowDy2: Float,
    )

    private const val MAX_CACHE_ENTRIES = 192
    private val cache = LruCache<Long, SnowCapEntry>(MAX_CACHE_ENTRIES)

    private val darkShadow1 = Color(0x36000816)
    private val darkShadow2 = Color(0x18000816)
    private val lightShadow1 = Color(0x261B3860)
    private val lightShadow2 = Color(0x121B3860)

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
        val seedBits = (seed xor (seed ushr 18)) and 0x3FFFF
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
            // Soft 2-step ambient contact shadow under the snow pillow
            translate(left = 0f, top = entry.shadowDy2) {
                drawPath(
                    path = entry.capPath,
                    color = if (isDarkKey) darkShadow2 else lightShadow2,
                    alpha = a,
                )
            }
            translate(left = 0f, top = entry.shadowDy1) {
                drawPath(
                    path = entry.capPath,
                    color = if (isDarkKey) darkShadow1 else lightShadow1,
                    alpha = a,
                )
            }
            // Smooth multi-tone snow body
            drawPath(
                path = entry.capPath,
                brush = if (isDarkKey) entry.bodyBrushDark else entry.bodyBrushLight,
                alpha = a,
            )
            // Soft upper pillow highlight
            drawPath(
                path = entry.highlightPath,
                brush = entry.highlightBrush,
                alpha = a,
            )
        }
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

        var rng = (seed xor 0x9E3779B9.toInt())
        fun nextFloat(): Float {
            rng += 0x6D2B79F5
            var t = rng
            t = (t xor (t ushr 15)) * (t or 1)
            t = t xor (t + (t xor (t ushr 7)) * (t or 61))
            val out = (t xor (t ushr 14)) ushr 0
            return (out.toDouble() / 4294967296.0).toFloat()
        }

        // Gentle, natural snow depth proportional to key height (never covering key labels)
        val baseDepth = (height * 0.145f).coerceIn(3.2f * density, 7.2f * density)
        val isWide = width > height * 2.2f
        val nodeCount = if (isWide) 9 else 6

        // Wind tilt + smooth organic pillow heights at sparse control points
        val windTilt = (nextFloat() - 0.5f) * 0.22f
        val ctrlX = FloatArray(nodeCount)
        val ctrlY = FloatArray(nodeCount)
        val hiCtrlY = FloatArray(nodeCount)
        var maxY = 1f

        // Start & end slightly down the rounded shoulders so the cap hugs the curve cleanly
        val startX = (rL * 0.14f).coerceIn(0f, width * 0.12f)
        val endX = (width - rR * 0.14f).coerceAtLeast(startX + 2f)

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

            // Smooth cosine repose taper on rounded corners + gentle edge feathering
            val repose = when {
                rL > 0.5f && x < rL -> {
                    val d = ((rL - x) / rL).coerceIn(0f, 1f)
                    sqrt((1f - d * d).coerceAtLeast(0f)).pow(1.15f)
                }
                rR > 0.5f && x > width - rR -> {
                    val d = ((x - (width - rR)) / rR).coerceIn(0f, 1f)
                    sqrt((1f - d * d).coerceAtLeast(0f)).pow(1.15f)
                }
                else -> 1f
            }
            val endFade = kotlin.math.sin(u * Math.PI).toFloat().pow(0.55f).coerceIn(0f, 1f)

            // Gentle pillowy swell (no spiky high frequencies)
            val swell = if (i == 0 || i == nodeCount - 1) 0f else (0.82f + 0.36f * nextFloat() + windTilt * (u - 0.5f))
            val thickness = (baseDepth * swell * repose * endFade).coerceIn(0f, height * 0.24f)
            val y = (topArcY + thickness).coerceAtMost(height * 0.26f)
            ctrlY[i] = y
            hiCtrlY[i] = topArcY + thickness * 0.48f
            if (y > maxY) maxY = y
        }

        fun buildSmoothTopPath(bottomXs: FloatArray, bottomYs: FloatArray): Path = Path().apply {
            val startTopY = if (rL > 0.5f) {
                val dx = (rL - bottomXs[0]).coerceAtLeast(0f)
                rL - sqrt((rL * rL - dx * dx).coerceAtLeast(0f))
            } else 0f

            moveTo(bottomXs[0], startTopY)
            if (rL > 0.5f) {
                val startDeg = Math.toDegrees(
                    kotlin.math.atan2((startTopY - rL).toDouble(), (bottomXs[0] - rL).toDouble())
                ).toFloat()
                val sweep = (270f - startDeg).coerceIn(0f, 90f)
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
            val endTopY = if (rR > 0.5f) {
                val dx = (bottomXs[endIdx] - (width - rR)).coerceAtLeast(0f)
                rR - sqrt((rR * rR - dx * dx).coerceAtLeast(0f))
            } else 0f

            if (rR > 0.5f) {
                val endDeg = Math.toDegrees(
                    kotlin.math.atan2((endTopY - rR).toDouble(), (bottomXs[endIdx] - (width - rR)).toDouble())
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

            // Catmull-Rom -> Cubic Bezier right-to-left (C1-smooth, zero spikes)
            lineTo(bottomXs[endIdx], bottomYs[endIdx])
            val tension = 0.45f / 6f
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

        val capPath = buildSmoothTopPath(ctrlX, ctrlY)
        val highlightPath = buildSmoothTopPath(ctrlX, hiCtrlY)

        val bodyBrushDark = Brush.verticalGradient(
            0.0f to Color(0xFFFFFFFF),
            0.55f to Color(0xFFF3F8FF),
            1.0f to Color(0xFFD5E6FA),
            startY = 0f,
            endY = maxY,
        )
        val bodyBrushLight = Brush.verticalGradient(
            0.0f to Color(0xFFFFFFFF),
            0.50f to Color(0xFFEDF4FF),
            1.0f to Color(0xFFC3D9F6),
            startY = 0f,
            endY = maxY,
        )
        val highlightBrush = Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = 0.72f),
            1.0f to Color.White.copy(alpha = 0.0f),
            startY = 0f,
            endY = (maxY * 0.55f).coerceAtLeast(1f),
        )

        return SnowCapEntry(
            capPath = capPath,
            highlightPath = highlightPath,
            bodyBrushDark = bodyBrushDark,
            bodyBrushLight = bodyBrushLight,
            highlightBrush = highlightBrush,
            shadowDy1 = 0.75f * density,
            shadowDy2 = 1.45f * density,
        )
    }
}
