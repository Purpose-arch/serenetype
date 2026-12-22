package com.serenetype.keyboard.ime

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import kotlin.math.hypot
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

    // Build a smoothed spine via quadratic midpoint subdivision
    val spine = ArrayList<Offset>(rawCount * 2)
    val first = Offset(points[startIdx].x - originX, points[startIdx].y - originY)
    spine.add(first)
    for (i in (startIdx + 1) until points.lastIndex) {
        val prev = Offset(points[i - 1].x - originX, points[i - 1].y - originY)
        val cur = Offset(points[i].x - originX, points[i].y - originY)
        val next = Offset(points[i + 1].x - originX, points[i + 1].y - originY)
        val m1 = Offset((prev.x + cur.x) * 0.5f, (prev.y + cur.y) * 0.5f)
        val m2 = Offset((cur.x + next.x) * 0.5f, (cur.y + next.y) * 0.5f)
        val mid = Offset(
            0.25f * m1.x + 0.5f * cur.x + 0.25f * m2.x,
            0.25f * m1.y + 0.5f * cur.y + 0.25f * m2.y,
        )
        if (spine.isEmpty() || (mid - spine.last()).getDistance() >= 1.5f) {
            spine.add(mid)
        }
    }
    val tip = Offset(points.last().x - originX, points.last().y - originY)
    if ((tip - spine.last()).getDistance() >= 0.5f) {
        spine.add(tip)
    }
    if (spine.size < 2) return

    val n = spine.size
    val nx = FloatArray(n)
    val ny = FloatArray(n)
    for (i in 0 until n) {
        val pPrev = spine[(i - 1).coerceAtLeast(0)]
        val pNext = spine[(i + 1).coerceAtMost(n - 1)]
        val dx = pNext.x - pPrev.x
        val dy = pNext.y - pPrev.y
        val len = hypot(dx, dy).coerceAtLeast(0.001f)
        nx[i] = -dy / len
        ny[i] = dx / len
    }

    val tailPt = spine.first()
    val headPt = spine.last()
    val safeHead = if ((headPt - tailPt).getDistance() < 2f) tailPt + Offset(4f, 0f) else headPt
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
    drawPath(path = buildCometTaperedRibbon(spine, nx, ny, headPt, headHalfW * 1.85f, 0f, 1.5f), brush = auraBrush)

    // 2. Main plasma comet body
    val bodyBrush = Brush.linearGradient(
        0.0f to tailColor.copy(alpha = 0f),
        0.25f to tailColor.copy(alpha = 0.22f * globalAlpha),
        0.65f to midColor.copy(alpha = 0.68f * globalAlpha),
        1.0f to headColor.copy(alpha = 0.94f * globalAlpha),
        start = tailPt,
        end = safeHead,
    )
    drawPath(path = buildCometTaperedRibbon(spine, nx, ny, headPt, headHalfW, 0f, 1.5f), brush = bodyBrush)

    // 3. Incandescent inner core (front 70%)
    val coreStart = spine[((n - 1) * 0.30f).toInt().coerceIn(0, n - 2)]
    val coreColor = lerp(headColor, Color.White, 0.78f)
    val coreBrush = Brush.linearGradient(
        0.0f to coreColor.copy(alpha = 0f),
        0.50f to coreColor.copy(alpha = 0.55f * globalAlpha),
        1.0f to Color.White.copy(alpha = 0.95f * globalAlpha),
        start = coreStart,
        end = safeHead,
    )
    drawPath(path = buildCometTaperedRibbon(spine, nx, ny, headPt, headHalfW * 0.44f, 0.30f, 1f), brush = coreBrush)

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
internal val cometScratchPath = Path()

@PublishedApi
internal fun buildCometTaperedRibbon(
    spine: List<Offset>,
    nx: FloatArray,
    ny: FloatArray,
    headPt: Offset,
    maxHalfWidth: Float,
    startFrac: Float,
    power: Float,
    outPath: Path = cometScratchPath,
): Path {
    val n = spine.size
    val path = outPath
    path.rewind()
    val startIndex = ((n - 1) * startFrac).toInt().coerceIn(0, n - 2)
    val span = (n - 1 - startIndex).coerceAtLeast(1)
    path.moveTo(spine[startIndex].x, spine[startIndex].y)
    for (i in (startIndex + 1) until n) {
        val f = (i - startIndex).toFloat() / span.toFloat()
        val w = maxHalfWidth * (if (power == 1.5f) f * sqrt(f) else f)
        path.lineTo(spine[i].x + nx[i] * w, spine[i].y + ny[i] * w)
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
        path.lineTo(spine[i].x - nx[i] * w, spine[i].y - ny[i] * w)
    }
    path.close()
    return path
}
