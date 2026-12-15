package com.serenetype.keyboard.ime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.GlideParticleBehavior
import com.serenetype.keyboard.data.GlideTrailColorMode
import com.serenetype.keyboard.data.GlideTrailLineShape
import com.serenetype.keyboard.data.GlideTrailStyle
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.theme.KeyboardPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

private const val TRAIL_MAX_POINTS = 32
private const val TRAIL_FADE_DURATION_SEC = 0.22f

@Composable
internal fun rememberGlideTrailController(
    config: KeyboardConfig,
    palette: KeyboardPalette,
    emojiFontFamily: FontFamily,
    density: Float,
): GlideTrailController {
    val textMeasurer = rememberTextMeasurer(cacheSize = 32)
    val effectiveSymbols = remember(config.glideTrailSymbols) {
        config.glideTrailSymbols.ifEmpty { KeyboardConfig.DEFAULT_GLIDE_TRAIL_SYMBOLS }
    }
    val particleTintFlags = remember(effectiveSymbols) {
        effectiveSymbols.map { sym ->
            sym.symbol.length == 1 && !Character.isLetterOrDigit(sym.symbol[0]) && sym.symbol[0].code < 0x2000
        }
    }
    val particleLayouts = remember(effectiveSymbols, emojiFontFamily, palette.keyText) {
        effectiveSymbols.map { sym ->
            val useTint = sym.symbol.length == 1 && !Character.isLetterOrDigit(sym.symbol[0]) && sym.symbol[0].code < 0x2000
            textMeasurer.measure(
                text = sym.symbol,
                style = TextStyle(
                    color = if (useTint) Color.White else palette.keyText,
                    fontSize = sym.sizeSp.coerceIn(10f, 36f).sp,
                    fontFamily = emojiFontFamily,
                ),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
    val particleSystem = remember { GlideParticleSystem(MAX_GLIDE_PARTICLE_POOL) }

    val isParticleMode = config.glideTrailEnabled && config.glideTrailStyle == GlideTrailStyle.PARTICLES
    val hasActiveParticles = particleSystem.activeCount > 0

    LaunchedEffect(isParticleMode, hasActiveParticles, config.glideParticleBehavior) {
        if (!isParticleMode) {
            particleSystem.clear()
            return@LaunchedEffect
        }
        if (!hasActiveParticles) return@LaunchedEffect
        var prevNanos = 0L
        while (particleSystem.activeCount > 0) {
            withFrameNanos { now ->
                if (prevNanos != 0L) {
                    val dt = (now - prevNanos) / 1_000_000_000f
                    particleSystem.step(dt, config.glideParticleBehavior, density)
                }
                prevNanos = now
            }
        }
    }

    val lineWidthPx = remember(density, config.glideTrailWidthDp) {
        config.glideTrailWidthDp.coerceIn(2.5f, 14f) * density
    }
    val dashedEffect = remember(lineWidthPx) {
        PathEffect.dashPathEffect(floatArrayOf(lineWidthPx * 2.2f, lineWidthPx * 1.35f), 0f)
    }
    val glowStroke = remember(lineWidthPx, config.glideTrailLineShape, dashedEffect) {
        Stroke(
            width = lineWidthPx * 2.15f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
            pathEffect = if (config.glideTrailLineShape == GlideTrailLineShape.DASHED) dashedEffect else null,
        )
    }
    val midStroke = remember(lineWidthPx, config.glideTrailLineShape, dashedEffect) {
        Stroke(
            width = lineWidthPx,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
            pathEffect = if (config.glideTrailLineShape == GlideTrailLineShape.DASHED) dashedEffect else null,
        )
    }
    val coreStroke = remember(lineWidthPx, config.glideTrailLineShape, dashedEffect) {
        Stroke(
            width = (lineWidthPx * 0.40f).coerceAtLeast(1.5f),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
            pathEffect = if (config.glideTrailLineShape == GlideTrailLineShape.DASHED) dashedEffect else null,
        )
    }

    val controller = remember(
        particleSystem,
        particleLayouts,
        particleTintFlags,
        glowStroke,
        midStroke,
        coreStroke,
        lineWidthPx,
        config.glideTrailEnabled,
        config.glideTrailStyle,
        config.glideTrailColorMode,
        config.glideTrailCustomColorArgb,
        config.glideTrailGradientStartArgb,
        config.glideTrailGradientEndArgb,
        config.glideTrailLineShape,
        config.glideTrailFadeOut,
        config.glideTrailTipSpark,
        config.glideParticleCount,
        config.glideParticleBehavior,
    ) {
        GlideTrailController(
            enabled = config.glideTrailEnabled,
            style = config.glideTrailStyle,
            colorMode = config.glideTrailColorMode,
            customColor = Color(config.glideTrailCustomColorArgb),
            gradientStart = Color(config.glideTrailGradientStartArgb),
            gradientEnd = Color(config.glideTrailGradientEndArgb),
            lineShape = config.glideTrailLineShape,
            fadeOutEnabled = config.glideTrailFadeOut,
            tipSparkEnabled = config.glideTrailTipSpark,
            particleCount = config.glideParticleCount,
            particleBehavior = config.glideParticleBehavior,
            particleSystem = particleSystem,
            particleLayouts = particleLayouts,
            particleTintFlags = particleTintFlags,
            glowStroke = glowStroke,
            midStroke = midStroke,
            coreStroke = coreStroke,
            lineWidthPx = lineWidthPx,
            density = density,
        )
    }

    // Drive fade-out & iridescent phase animation while trail is visible or fading
    val isTrailAnimating = controller.isFading || (config.glideTrailEnabled && config.glideTrailColorMode == GlideTrailColorMode.IRIDESCENT && controller.hasActiveOrFadingTrail)
    LaunchedEffect(controller, isTrailAnimating, controller.fadeTrigger) {
        if (!isTrailAnimating) return@LaunchedEffect
        var prevNanos = 0L
        while (controller.isFading || (config.glideTrailEnabled && config.glideTrailColorMode == GlideTrailColorMode.IRIDESCENT && controller.hasActiveOrFadingTrail)) {
            withFrameNanos { now ->
                if (prevNanos != 0L) {
                    val dt = ((now - prevNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    controller.stepTrailAnimation(dt)
                }
                prevNanos = now
            }
        }
    }

    return controller
}

internal class GlideTrailController(
    val enabled: Boolean,
    val style: GlideTrailStyle,
    val colorMode: GlideTrailColorMode,
    val customColor: Color,
    val gradientStart: Color,
    val gradientEnd: Color,
    val lineShape: GlideTrailLineShape,
    val fadeOutEnabled: Boolean,
    val tipSparkEnabled: Boolean,
    val particleCount: Int,
    val particleBehavior: GlideParticleBehavior,
    val particleSystem: GlideParticleSystem,
    val particleLayouts: List<TextLayoutResult>,
    val particleTintFlags: List<Boolean>,
    private val glowStroke: Stroke,
    private val midStroke: Stroke,
    private val coreStroke: Stroke,
    private val lineWidthPx: Float,
    private val density: Float,
) {
    private val fadePoints = ArrayList<Offset>(TRAIL_MAX_POINTS)
    private var fadeAlpha by mutableFloatStateOf(0f)
    private var fadeElapsedSec = 0f
    val isFading: Boolean
        get() = !activeStrokeFlag && fadeAlpha > 0.01f
    var fadeTrigger by mutableIntStateOf(0)
        private set
    private var trailTick by mutableIntStateOf(0)
    private var iridescentHueOffset by mutableFloatStateOf(0f)
    private var activeStrokeFlag by mutableStateOf(false)

    val hasActiveOrFadingTrail: Boolean
        get() = activeStrokeFlag || fadeAlpha > 0.01f

    fun stepTrailAnimation(dtSec: Float) {
        iridescentHueOffset = (iridescentHueOffset + dtSec * 220f) % 360f
        if (fadeAlpha > 0f && !activeStrokeFlag) {
            fadeElapsedSec += dtSec
            val t = (fadeElapsedSec / TRAIL_FADE_DURATION_SEC).coerceIn(0f, 1f)
            fadeAlpha = (1f - t) * (1f - t)
            if (t >= 1f) {
                fadeAlpha = 0f
                fadePoints.clear()
            }
        }
        trailTick++
    }

    fun onMove(localX: Float, localY: Float) {
        activeStrokeFlag = true
        fadeAlpha = 0f
        fadePoints.clear()
        if (!enabled) return
        if (colorMode == GlideTrailColorMode.IRIDESCENT) {
            iridescentHueOffset = (iridescentHueOffset + 4.5f) % 360f
        }
        if (style == GlideTrailStyle.PARTICLES) {
            particleSystem.emitAlongMove(
                x = localX,
                y = localY,
                symbolCount = particleLayouts.size,
                targetCount = particleCount,
                behavior = particleBehavior,
                density = density,
            )
        }
    }

    fun onEnd(lastPoints: List<Offset> = emptyList()) {
        activeStrokeFlag = false
        particleSystem.resetSpawnAnchor()
        if (enabled && style == GlideTrailStyle.LINE && fadeOutEnabled && lastPoints.size >= 2) {
            fadePoints.clear()
            val start = (lastPoints.size - TRAIL_MAX_POINTS).coerceAtLeast(0)
            for (i in start until lastPoints.size) {
                fadePoints.add(lastPoints[i])
            }
            fadeElapsedSec = 0f
            fadeAlpha = 1f
            fadeTrigger++
        }
    }

    fun onEnd() {
        onEnd(emptyList())
    }

    private fun resolveTrailColor(fraction: Float, accent: Color): Color = when (colorMode) {
        GlideTrailColorMode.ACCENT -> accent
        GlideTrailColorMode.CUSTOM_COLOR -> customColor
        GlideTrailColorMode.CUSTOM_GRADIENT -> lerp(gradientStart, gradientEnd, fraction.coerceIn(0f, 1f))
        GlideTrailColorMode.IRIDESCENT -> Color.hsv((iridescentHueOffset + fraction * 290f) % 360f, 0.80f, 1.0f)
    }

    fun DrawScope.drawTrail(
        isGliding: Boolean,
        glidePoints: List<Offset>,
        glideTrailPath: Path,
        originX: Float,
        originY: Float,
        palette: KeyboardPalette,
    ) {
        if (!enabled) return
        if (style == GlideTrailStyle.PARTICLES) {
            val tick = particleSystem.frameTick
            if (tick >= 0 && particleSystem.activeCount > 0 && particleLayouts.isNotEmpty()) {
                val pool = particleSystem.pool
                for (p in pool) {
                    if (!p.active) continue
                    val t = (p.ageSec / p.lifeSec).coerceIn(0f, 1f)
                    val fadeIn = (t / 0.12f).coerceIn(0f, 1f)
                    val alpha = (fadeIn * (1f - t * t)).coerceIn(0f, 1f)
                    if (alpha <= 0.01f) continue
                    val idx = p.symbolIdx % particleLayouts.size
                    val layout = particleLayouts[idx]
                    val halfW = layout.size.width * 0.5f
                    val halfH = layout.size.height * 0.5f
                    val easeInScale = 0.55f + 0.45f * fadeIn
                    val scale = p.scale * easeInScale * (1f - 0.22f * t)
                    val tintedColor = if (particleTintFlags.getOrNull(idx) == true) {
                        resolveTrailColor((p.symbolIdx % 5) / 4f, palette.accent)
                    } else {
                        Color.Unspecified
                    }
                    withTransform({
                        translate(left = p.x - originX - halfW, top = p.y - originY - halfH)
                        scale(scaleX = scale, scaleY = scale, pivot = Offset(halfW, halfH))
                        rotate(degrees = p.rotation, pivot = Offset(halfW, halfH))
                    }) {
                        drawText(layout, color = tintedColor, topLeft = Offset.Zero, alpha = alpha)
                    }
                }
            }
            return
        }

        trailTick // subscribe to trail animation ticks
        val pointsToDraw: List<Offset>
        val globalAlpha: Float
        if (isGliding && glidePoints.size >= 2) {
            pointsToDraw = glidePoints
            globalAlpha = 1f
            if (fadeOutEnabled) {
                fadePoints.clear()
                val start = (glidePoints.size - TRAIL_MAX_POINTS).coerceAtLeast(0)
                for (i in start until glidePoints.size) {
                    fadePoints.add(glidePoints[i])
                }
            }
        } else if (fadeOutEnabled && fadeAlpha > 0.01f && fadePoints.size >= 2) {
            pointsToDraw = fadePoints
            globalAlpha = fadeAlpha
        } else {
            return
        }

        val baseStart = (pointsToDraw.size - TRAIL_MAX_POINTS).coerceAtLeast(0)
        val avail = (pointsToDraw.size - 2 - baseStart).coerceAtLeast(0)
        val catchUpOffset = if (isGliding) 0 else ((1f - globalAlpha) * 0.72f * avail).toInt()
        val startIdx = (baseStart + catchUpOffset).coerceAtMost(pointsToDraw.size - 2)
        val count = pointsToDraw.size - startIdx
        if (count < 2) return

        val firstPt = pointsToDraw[startIdx]
        val lastPt = pointsToDraw.last()
        val tipX = lastPt.x - originX
        val tipY = lastPt.y - originY

        if (lineShape == GlideTrailLineShape.COMET) {
            drawCometTrail(pointsToDraw, startIdx, originX, originY, palette.accent, globalAlpha)
        } else {
            glideTrailPath.rewind()
            glideTrailPath.moveTo(firstPt.x - originX, firstPt.y - originY)
            for (i in (startIdx + 1) until pointsToDraw.size) {
                val prev = pointsToDraw[i - 1]
                val cur = pointsToDraw[i]
                val mx = (prev.x + cur.x) * 0.5f - originX
                val my = (prev.y + cur.y) * 0.5f - originY
                glideTrailPath.quadraticTo(prev.x - originX, prev.y - originY, mx, my)
            }
            glideTrailPath.lineTo(tipX, tipY)

            val trailBrush = buildTrailBrush(
                start = Offset(firstPt.x - originX, firstPt.y - originY),
                end = Offset(tipX, tipY),
                accent = palette.accent,
            )
            if (trailBrush != null) {
                drawPath(path = glideTrailPath, brush = trailBrush, alpha = 0.20f * globalAlpha, style = glowStroke)
                drawPath(path = glideTrailPath, brush = trailBrush, alpha = 0.56f * globalAlpha, style = midStroke)
                drawPath(path = glideTrailPath, color = Color.White.copy(alpha = 0.62f * globalAlpha), style = coreStroke)
            } else {
                val baseColor = resolveTrailColor(0.5f, palette.accent)
                val specularTint = lerp(baseColor, Color.White, 0.45f)
                drawPath(path = glideTrailPath, color = baseColor.copy(alpha = 0.18f * globalAlpha), style = glowStroke)
                drawPath(path = glideTrailPath, color = baseColor.copy(alpha = 0.54f * globalAlpha), style = midStroke)
                drawPath(path = glideTrailPath, color = specularTint.copy(alpha = 0.92f * globalAlpha), style = coreStroke)
            }
        }

        if (tipSparkEnabled) {
            val tipColor = resolveTrailColor(1f, palette.accent)
            val tipSpec = lerp(tipColor, Color.White, 0.52f)
            drawCircle(color = tipColor.copy(alpha = 0.30f * globalAlpha), radius = lineWidthPx * 1.32f, center = Offset(tipX, tipY))
            drawCircle(color = tipSpec.copy(alpha = 0.95f * globalAlpha), radius = (lineWidthPx * 0.52f).coerceAtLeast(2.2f), center = Offset(tipX, tipY))
        }
    }

    private fun buildTrailBrush(start: Offset, end: Offset, accent: Color): Brush? {
        val safeEnd = if ((end - start).getDistance() < 2f) start + Offset(4f, 0f) else end
        return when (colorMode) {
            GlideTrailColorMode.CUSTOM_GRADIENT -> Brush.linearGradient(
                colors = listOf(gradientStart, gradientEnd),
                start = start,
                end = safeEnd,
            )
            GlideTrailColorMode.IRIDESCENT -> Brush.linearGradient(
                colors = listOf(
                    resolveTrailColor(0.0f, accent),
                    resolveTrailColor(0.33f, accent),
                    resolveTrailColor(0.66f, accent),
                    resolveTrailColor(1.0f, accent),
                ),
                start = start,
                end = safeEnd,
            )
            else -> null
        }
    }

    private fun DrawScope.drawCometTrail(
        points: List<Offset>,
        startIdx: Int,
        originX: Float,
        originY: Float,
        accent: Color,
        globalAlpha: Float,
    ) {
        val total = (points.size - 1 - startIdx).coerceAtLeast(1)
        for (i in startIdx until points.lastIndex) {
            val frac = (i - startIdx).toFloat() / total.toFloat()
            val p1 = Offset(points[i].x - originX, points[i].y - originY)
            val p2 = Offset(points[i + 1].x - originX, points[i + 1].y - originY)
            val segColor = resolveTrailColor(frac, accent)
            val widthMul = 0.16f + 0.96f * frac
            val segAlpha = (0.14f + 0.86f * frac) * globalAlpha
            drawLine(
                color = segColor.copy(alpha = 0.22f * segAlpha),
                start = p1,
                end = p2,
                strokeWidth = lineWidthPx * 2.05f * widthMul,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = segColor.copy(alpha = 0.68f * segAlpha),
                start = p1,
                end = p2,
                strokeWidth = lineWidthPx * widthMul,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = lerp(segColor, Color.White, 0.55f).copy(alpha = 0.90f * segAlpha),
                start = p1,
                end = p2,
                strokeWidth = (lineWidthPx * 0.36f * widthMul).coerceAtLeast(1f),
                cap = StrokeCap.Round,
            )
        }
    }
}
