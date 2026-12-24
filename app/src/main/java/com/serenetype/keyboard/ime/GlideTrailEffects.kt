package com.serenetype.keyboard.ime

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import kotlin.math.sqrt

internal fun DrawScope.drawFingertipGlow(
    tip: Offset,
    tipColor: Color,
    lineWidthPx: Float,
    density: Float,
    globalAlpha: Float,
) {
    if (globalAlpha <= 0.01f) return
    val auraRadius = (lineWidthPx * 2.55f).coerceAtLeast(15f * density)
    val coreRadius = (lineWidthPx * 1.10f).coerceAtLeast(6.2f * density)
    val specColor = lerp(tipColor, Color.White, 0.55f)

    // 1. Wide soft atmospheric radial bloom (zero hard edge)
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to tipColor.copy(alpha = 0.44f * globalAlpha),
            0.38f to tipColor.copy(alpha = 0.18f * globalAlpha),
            0.72f to tipColor.copy(alpha = 0.05f * globalAlpha),
            1.0f to Color.Transparent,
            center = tip,
            radius = auraRadius,
        ),
        radius = auraRadius,
        center = tip,
    )

    // 2. Luminous inner core bloom
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to Color.White.copy(alpha = 0.96f * globalAlpha),
            0.32f to specColor.copy(alpha = 0.72f * globalAlpha),
            0.68f to tipColor.copy(alpha = 0.24f * globalAlpha),
            1.0f to Color.Transparent,
            center = tip,
            radius = coreRadius,
        ),
        radius = coreRadius,
        center = tip,
    )

    // 3. Subtle 4-point optical specular glint
    val glintArm = (lineWidthPx * 1.65f).coerceAtLeast(9.5f * density)
    val glintThickness = (lineWidthPx * 0.20f).coerceIn(1.1f * density, 2.2f * density)
    val glintBrush = Brush.radialGradient(
        0.0f to Color.White.copy(alpha = 0.72f * globalAlpha),
        0.45f to specColor.copy(alpha = 0.28f * globalAlpha),
        1.0f to Color.Transparent,
        center = tip,
        radius = glintArm,
    )
    drawLine(
        brush = glintBrush,
        start = Offset(tip.x - glintArm, tip.y),
        end = Offset(tip.x + glintArm, tip.y),
        strokeWidth = glintThickness,
        cap = StrokeCap.Round,
    )
    drawLine(
        brush = glintBrush,
        start = Offset(tip.x, tip.y - glintArm),
        end = Offset(tip.x, tip.y + glintArm),
        strokeWidth = glintThickness,
        cap = StrokeCap.Round,
    )
}

@PublishedApi
internal class CometScratchBuffers {
    var spineX = FloatArray(128)
    var spineY = FloatArray(128)
    var nx = FloatArray(128)
    var ny = FloatArray(128)

    fun ensureCapacity(cap: Int) {
        if (spineX.size >= cap) return
        val newCap = maxOf(cap, spineX.size * 2)
        spineX = FloatArray(newCap)
        spineY = FloatArray(newCap)
        nx = FloatArray(newCap)
        ny = FloatArray(newCap)
    }
}

private val cometScratchBuffersLocal = ThreadLocal.withInitial { CometScratchBuffers() }

@PublishedApi
internal val cometScratchBuffers: CometScratchBuffers
    get() = cometScratchBuffersLocal.get() ?: CometScratchBuffers()

private val cometScratchPathLocal = ThreadLocal.withInitial { Path() }

@PublishedApi
internal val cometScratchPath: Path
    get() = cometScratchPathLocal.get() ?: Path()

internal inline fun DrawScope.drawCometTrail(
    points: List<Offset>,
    startIdx: Int,
    originX: Float,
    originY: Float,
    lineWidthPx: Float,
    density: Float,
    globalAlpha: Float,
    resolveColor: (Float) -> Color,
) {
    val rawCount = points.size - startIdx
    if (rawCount < 2) return

    val buf = cometScratchBuffers
    buf.ensureCapacity(rawCount + 4)
    val sx = buf.spineX
    val sy = buf.spineY
    val nx = buf.nx
    val ny = buf.ny

    // Build a smoothed spine via quadratic midpoint subdivision with zero heap allocations
    sx[0] = points[startIdx].x - originX
    sy[0] = points[startIdx].y - originY
    var n = 1
    for (i in (startIdx + 1) until points.lastIndex) {
        val prev = points[i - 1]
        val cur = points[i]
        val next = points[i + 1]
        val m1x = (prev.x + cur.x) * 0.5f - originX
        val m1y = (prev.y + cur.y) * 0.5f - originY
        val m2x = (cur.x + next.x) * 0.5f - originX
        val m2y = (cur.y + next.y) * 0.5f - originY
        val midX = 0.25f * m1x + 0.5f * (cur.x - originX) + 0.25f * m2x
        val midY = 0.25f * m1y + 0.5f * (cur.y - originY) + 0.25f * m2y
        val dxLast = midX - sx[n - 1]
        val dyLast = midY - sy[n - 1]
        if (dxLast * dxLast + dyLast * dyLast >= 2.25f) {
            sx[n] = midX
            sy[n] = midY
            n++
        }
    }
    val tipX = points.last().x - originX
    val tipY = points.last().y - originY
    val tipDx = tipX - sx[n - 1]
    val tipDy = tipY - sy[n - 1]
    if (tipDx * tipDx + tipDy * tipDy >= 0.25f) {
        sx[n] = tipX
        sy[n] = tipY
        n++
    }
    if (n < 2) return

    for (i in 0 until n) {
        val pPrev = (i - 1).coerceAtLeast(0)
        val pNext = (i + 1).coerceAtMost(n - 1)
        val dx = sx[pNext] - sx[pPrev]
        val dy = sy[pNext] - sy[pPrev]
        val lenSq = dx * dx + dy * dy
        val invLen = if (lenSq > 1e-6f) 1f / sqrt(lenSq) else 1000f
        nx[i] = -dy * invLen
        ny[i] = dx * invLen
    }

    val tailPt = Offset(sx[0], sy[0])
    val headPt = Offset(sx[n - 1], sy[n - 1])
    val headDistSq = (headPt.x - tailPt.x) * (headPt.x - tailPt.x) + (headPt.y - tailPt.y) * (headPt.y - tailPt.y)
    val safeHead = if (headDistSq < 4f) Offset(tailPt.x + 4f, tailPt.y) else headPt
    val headColor = resolveColor(1f)
    val midColor = resolveColor(0.55f)
    val tailColor = resolveColor(0f)

    val headHalfW = (lineWidthPx * 0.56f).coerceAtLeast(2.2f)

    // 1. Outer atmospheric aura ribbon
    val auraBrush = Brush.linearGradient(
        0.0f to tailColor.copy(alpha = 0f),
        0.35f to midColor.copy(alpha = 0.12f * globalAlpha),
        1.0f to headColor.copy(alpha = 0.30f * globalAlpha),
        start = tailPt,
        end = safeHead,
    )
    drawPath(path = buildCometTaperedRibbon(sx, sy, n, nx, ny, headPt, headHalfW * 1.85f, 0f, 1.5f), brush = auraBrush)

    // 2. Main plasma comet body
    val bodyBrush = Brush.linearGradient(
        0.0f to tailColor.copy(alpha = 0f),
        0.25f to tailColor.copy(alpha = 0.22f * globalAlpha),
        0.65f to midColor.copy(alpha = 0.68f * globalAlpha),
        1.0f to headColor.copy(alpha = 0.94f * globalAlpha),
        start = tailPt,
        end = safeHead,
    )
    drawPath(path = buildCometTaperedRibbon(sx, sy, n, nx, ny, headPt, headHalfW, 0f, 1.5f), brush = bodyBrush)

    // 3. Incandescent inner core (front 70%)
    val coreIdx = ((n - 1) * 0.30f).toInt().coerceIn(0, n - 2)
    val coreStart = Offset(sx[coreIdx], sy[coreIdx])
    val coreColor = lerp(headColor, Color.White, 0.78f)
    val coreBrush = Brush.linearGradient(
        0.0f to coreColor.copy(alpha = 0f),
        0.50f to coreColor.copy(alpha = 0.55f * globalAlpha),
        1.0f to Color.White.copy(alpha = 0.95f * globalAlpha),
        start = coreStart,
        end = safeHead,
    )
    drawPath(path = buildCometTaperedRibbon(sx, sy, n, nx, ny, headPt, headHalfW * 0.44f, 0.30f, 1f), brush = coreBrush)

    // 4. Soft comet head coma
    val comaRadius = (headHalfW * 2.3f).coerceAtLeast(6f * density)
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to Color.White.copy(alpha = 0.65f * globalAlpha),
            0.42f to headColor.copy(alpha = 0.28f * globalAlpha),
            1.0f to Color.Transparent,
            center = headPt,
            radius = comaRadius,
        ),
        radius = comaRadius,
        center = headPt,
    )
}

@PublishedApi
internal fun buildCometTaperedRibbon(
    sx: FloatArray,
    sy: FloatArray,
    n: Int,
    nx: FloatArray,
    ny: FloatArray,
    headPt: Offset,
    maxHalfWidth: Float,
    startFrac: Float,
    power: Float,
    outPath: Path = cometScratchPath,
): Path {
    val path = outPath
    path.rewind()
    val startIndex = ((n - 1) * startFrac).toInt().coerceIn(0, n - 2)
    val span = (n - 1 - startIndex).coerceAtLeast(1)
    path.moveTo(sx[startIndex], sy[startIndex])
    for (i in (startIndex + 1) until n) {
        val f = (i - startIndex).toFloat() / span.toFloat()
        val w = maxHalfWidth * (if (power == 1.5f) f * sqrt(f) else f)
        path.lineTo(sx[i] + nx[i] * w, sy[i] + ny[i] * w)
    }
    val headTanX = ny[n - 1]
    val headTanY = -nx[n - 1]
    path.quadraticTo(
        headPt.x + headTanX * maxHalfWidth * 1.15f + nx[n - 1] * maxHalfWidth * 0.5f,
        headPt.y + headTanY * maxHalfWidth * 1.15f + ny[n - 1] * maxHalfWidth * 0.5f,
        headPt.x + headTanX * maxHalfWidth,
        headPt.y + headTanY * maxHalfWidth,
    )
    path.quadraticTo(
        headPt.x + headTanX * maxHalfWidth * 1.15f - nx[n - 1] * maxHalfWidth * 0.5f,
        headPt.y + headTanY * maxHalfWidth * 1.15f - ny[n - 1] * maxHalfWidth * 0.5f,
        headPt.x - nx[n - 1] * maxHalfWidth,
        headPt.y - ny[n - 1] * maxHalfWidth,
    )
    for (i in (n - 2) downTo (startIndex + 1)) {
        val f = (i - startIndex).toFloat() / span.toFloat()
        val w = maxHalfWidth * (if (power == 1.5f) f * sqrt(f) else f)
        path.lineTo(sx[i] - nx[i] * w, sy[i] - ny[i] * w)
    }
    path.close()
    return path
}
