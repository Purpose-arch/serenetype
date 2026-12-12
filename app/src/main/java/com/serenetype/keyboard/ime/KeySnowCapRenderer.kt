package com.serenetype.keyboard.ime

import android.util.LruCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

internal object KeySnowCapRenderer {

    private class SnowCapEntry(
        val capPath: Path,
        val bottomEdgePath: Path,
        val topCrestPath: Path,
        val bodyBrushDark: Brush,
        val bodyBrushLight: Brush,
        val rimStroke: Stroke,
        val crestStroke: Stroke,
        val shadowDy: Float,
        val glints: FloatArray,
        val glintCount: Int,
    )

    private const val MAX_CACHE_ENTRIES = 192
    private val cache = LruCache<Long, SnowCapEntry>(MAX_CACHE_ENTRIES)

    private val darkShadowColor = Color(0x52000816)
    private val lightShadowColor = Color(0x301B3558)
    private val darkRimColor = Color(0x709CC2EB)
    private val lightRimColor = Color(0x8A83B0E4)
    private val topCrestColor = Color(0xD8FFFFFF)
    private val glintColor = Color(0xEEFFFFFF)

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
            // 1. Soft contact shadow underneath the snow cap
            translate(left = 0f, top = entry.shadowDy) {
                drawPath(
                    path = entry.capPath,
                    color = if (isDarkKey) darkShadowColor else lightShadowColor,
                    alpha = a,
                )
            }
            // 2. Multi-tone sculpted snow body
            drawPath(
                path = entry.capPath,
                brush = if (isDarkKey) entry.bodyBrushDark else entry.bodyBrushLight,
                alpha = a,
            )
            // 3. Cool glacial underside rim defining clumps and valleys
            drawPath(
                path = entry.bottomEdgePath,
                color = if (isDarkKey) darkRimColor else lightRimColor,
                alpha = a,
                style = entry.rimStroke,
            )
            // 4. Crisp specular crest near top edge
            drawPath(
                path = entry.topCrestPath,
                color = topCrestColor,
                alpha = a,
                style = entry.crestStroke,
            )
            // 5. Subtle crystalline glints
            for (i in 0 until entry.glintCount) {
                val base = i * 3
                drawCircle(
                    color = glintColor,
                    radius = entry.glints[base + 2],
                    center = Offset(entry.glints[base], entry.glints[base + 1]),
                    alpha = a * 0.85f,
                )
            }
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
        val rL = topLeftRadiusPx.coerceIn(0f, minOf(width * 0.48f, height * 0.48f))
        val rR = topRightRadiusPx.coerceIn(0f, minOf(width * 0.48f, height * 0.48f))

        var rng = (seed xor 0x9E3779B9.toInt())
        fun nextFloat(): Float {
            rng += 0x6D2B79F5
            var t = rng
            t = (t xor (t ushr 15)) * (t or 1)
            t = t xor (t + (t xor (t ushr 7)) * (t or 61))
            val out = (t xor (t ushr 14)) ushr 0
            return (out.toDouble() / 4294967296.0).toFloat()
        }

        val windBias = (nextFloat() - 0.5f) * 0.32f
        val macroFreq = 1.6f + nextFloat() * 0.9f
        val macroPhase = nextFloat() * (2f * PI.toFloat())
        val medFreq = 3.6f + nextFloat() * 1.4f
        val medPhase = nextFloat() * (2f * PI.toFloat())

        val isWide = width > height * 2.1f
        val clumpCount = if (isWide) 4 else 2
        val clumpCenters = FloatArray(clumpCount)
        val clumpWidths = FloatArray(clumpCount)
        val clumpAmps = FloatArray(clumpCount)
        for (k in 0 until clumpCount) {
            val slotStart = 0.15f + (0.70f / clumpCount) * k
            val slotWidth = 0.70f / clumpCount
            clumpCenters[k] = slotStart + nextFloat() * slotWidth
            clumpWidths[k] = if (isWide) 0.045f + nextFloat() * 0.045f else 0.07f + nextFloat() * 0.06f
            clumpAmps[k] = 0.18f + nextFloat() * 0.22f
        }

        val baseDepth = (height * 0.168f).coerceIn(4.2f * density, 11.0f * density)
        val sampleCount = (width / (3.5f * density).coerceAtLeast(2.5f)).roundToInt().coerceIn(18, 56)
        val xs = FloatArray(sampleCount + 1)
        val ys = FloatArray(sampleCount + 1)
        var maxY = 1f

        for (i in 0..sampleCount) {
            val u = i.toFloat() / sampleCount.toFloat()
            val x = u * width
            xs[i] = x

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

            // Angle-of-repose physics: snow thins naturally on steep rounded corners
            val repose = when {
                rL > 0.5f && x < rL -> {
                    val d = ((rL - x) / rL).coerceIn(0f, 1f)
                    val cosAlpha = sqrt((1f - d * d).coerceAtLeast(0f))
                    cosAlpha.pow(1.28f)
                }
                rR > 0.5f && x > width - rR -> {
                    val d = ((x - (width - rR)) / rR).coerceIn(0f, 1f)
                    val cosAlpha = sqrt((1f - d * d).coerceAtLeast(0f))
                    cosAlpha.pow(1.28f)
                }
                else -> 1f
            }
            val edgeTaper = (u / 0.055f).coerceAtMost(1f) * ((1f - u) / 0.055f).coerceAtMost(1f)

            val macro = 0.19f * sin(u * PI.toFloat() * macroFreq + macroPhase)
            val med = 0.13f * sin(u * PI.toFloat() * medFreq + medPhase)
            var clumps = 0f
            for (k in 0 until clumpCount) {
                val dist = (u - clumpCenters[k]) / clumpWidths[k]
                clumps += clumpAmps[k] * exp(-dist * dist)
            }

            val profile = (0.68f + windBias * (u - 0.5f) + macro + med + clumps).coerceIn(0.30f, 1.55f)
            val thickness = baseDepth * profile * repose * edgeTaper
            val y = (topArcY + thickness).coerceAtMost(height * 0.30f)
            ys[i] = y
            if (y > maxY) maxY = y
        }

        // Exact rounded-top perimeter + smooth quadratic-Bezier bottom snow skirt
        val capPath = Path().apply {
            if (rL > 0.5f) {
                moveTo(0f, rL)
                arcTo(
                    rect = Rect(0f, 0f, rL * 2f, rL * 2f),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false,
                )
            } else {
                moveTo(0f, 0f)
            }

            lineTo((width - rR).coerceAtLeast(rL), 0f)

            if (rR > 0.5f) {
                arcTo(
                    rect = Rect(width - rR * 2f, 0f, width, rR * 2f),
                    startAngleDegrees = 270f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false,
                )
            } else {
                lineTo(width, 0f)
            }

            // Connect smoothly right-to-left along the sculpted snow skirt
            lineTo(xs[sampleCount], ys[sampleCount])
            for (i in sampleCount downTo 2) {
                val midX = (xs[i] + xs[i - 1]) * 0.5f
                val midY = (ys[i] + ys[i - 1]) * 0.5f
                quadraticTo(xs[i], ys[i], midX, midY)
            }
            quadraticTo(xs[1], ys[1], xs[0], ys[0])
            close()
        }

        val bottomEdgePath = Path().apply {
            moveTo(xs[sampleCount], ys[sampleCount])
            for (i in sampleCount downTo 2) {
                val midX = (xs[i] + xs[i - 1]) * 0.5f
                val midY = (ys[i] + ys[i - 1]) * 0.5f
                quadraticTo(xs[i], ys[i], midX, midY)
            }
            quadraticTo(xs[1], ys[1], xs[0], ys[0])
        }

        val crestInsetX = maxOf(rL * 0.45f, 3.5f * density)
        val crestEndX = (width - maxOf(rR * 0.45f, 3.5f * density)).coerceAtLeast(crestInsetX + 2f)
        val crestY = (1.15f * density).coerceAtMost(maxY * 0.35f)
        val topCrestPath = Path().apply {
            moveTo(crestInsetX, crestY)
            lineTo(crestEndX, crestY)
        }

        val bodyBrushDark = Brush.verticalGradient(
            0.0f to Color(0xFFFFFFFF),
            0.52f to Color(0xFFF1F7FF),
            1.0f to Color(0xFFD5E6FA),
            startY = 0f,
            endY = maxY,
        )
        val bodyBrushLight = Brush.verticalGradient(
            0.0f to Color(0xFFFFFFFF),
            0.48f to Color(0xFFEDF5FF),
            1.0f to Color(0xFFC1D8F6),
            startY = 0f,
            endY = maxY,
        )

        val glintCount = if (isWide) 3 else 2
        val glints = FloatArray(glintCount * 3)
        for (g in 0 until glintCount) {
            val idx = ((0.22f + 0.56f * ((g + nextFloat() * 0.6f) / glintCount)) * sampleCount)
                .roundToInt()
                .coerceIn(2, sampleCount - 2)
            val gx = xs[idx]
            val gy = (ys[idx] * (0.34f + nextFloat() * 0.22f)).coerceAtLeast(1.4f * density)
            val gr = (0.75f + nextFloat() * 0.45f) * density
            glints[g * 3] = gx
            glints[g * 3 + 1] = gy
            glints[g * 3 + 2] = gr
        }

        return SnowCapEntry(
            capPath = capPath,
            bottomEdgePath = bottomEdgePath,
            topCrestPath = topCrestPath,
            bodyBrushDark = bodyBrushDark,
            bodyBrushLight = bodyBrushLight,
            rimStroke = Stroke(width = (0.85f * density).coerceAtLeast(1f), cap = StrokeCap.Round, join = StrokeJoin.Round),
            crestStroke = Stroke(width = (1.0f * density).coerceAtLeast(1f), cap = StrokeCap.Round),
            shadowDy = 1.1f * density,
            glints = glints,
            glintCount = glintCount,
        )
    }
}
