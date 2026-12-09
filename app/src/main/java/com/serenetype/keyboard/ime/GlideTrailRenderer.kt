package com.serenetype.keyboard.ime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.GlideParticleBehavior
import com.serenetype.keyboard.data.GlideTrailStyle
import com.serenetype.keyboard.data.GlideTrailSymbol
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.theme.KeyboardPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

private const val MAX_PARTICLE_POOL = 64

internal class GlideParticle {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var rotation: Float = 0f
    var vRot: Float = 0f
    var ageSec: Float = 0f
    var lifeSec: Float = 0.7f
    var scale: Float = 1f
    var symbolIdx: Int = 0
}

internal class GlideParticleSystem(
    private val maxActive: Int,
) {
    val pool = Array(MAX_PARTICLE_POOL) { GlideParticle() }
    private var writeIdx = 0
    var activeCount by mutableIntStateOf(0)
        private set
    var frameTick by mutableIntStateOf(0)
        private set

    private var lastSpawnX = Float.NaN
    private var lastSpawnY = Float.NaN
    private var spawnAccumDist = 0f
    private val rng = Random(System.nanoTime())

    fun resetSpawnAnchor() {
        lastSpawnX = Float.NaN
        lastSpawnY = Float.NaN
        spawnAccumDist = 0f
    }

    fun clear() {
        for (p in pool) p.active = false
        activeCount = 0
        resetSpawnAnchor()
    }

    fun emitAlongMove(
        x: Float,
        y: Float,
        symbolCount: Int,
        targetCount: Int,
        behavior: GlideParticleBehavior,
        density: Float,
    ) {
        if (symbolCount <= 0) return
        if (lastSpawnX.isNaN()) {
            lastSpawnX = x
            lastSpawnY = y
            spawnOne(x, y, 0f, 0f, symbolCount, targetCount, behavior, density)
            return
        }
        val dx = x - lastSpawnX
        val dy = y - lastSpawnY
        val dist = hypot(dx, dy)
        lastSpawnX = x
        lastSpawnY = y
        spawnAccumDist += dist

        val stepPx = ((44f - targetCount.coerceIn(6, 48) * 0.72f).coerceIn(8f, 38f)) * density
        if (spawnAccumDist < stepPx) return

        val burst = (spawnAccumDist / stepPx).toInt().coerceIn(1, 3)
        spawnAccumDist -= burst * stepPx
        val invLen = if (dist > 0.001f) 1f / dist else 0f
        val dirX = dx * invLen
        val dirY = dy * invLen

        for (i in 0 until burst) {
            val jitter = (rng.nextFloat() - 0.5f) * 8f * density
            spawnOne(
                x = x - dirX * (i * stepPx * 0.45f) + jitter,
                y = y - dirY * (i * stepPx * 0.45f) + jitter,
                dirX = dirX,
                dirY = dirY,
                symbolCount = symbolCount,
                targetCount = targetCount,
                behavior = behavior,
                density = density,
            )
        }
    }

    private fun spawnOne(
        x: Float,
        y: Float,
        dirX: Float,
        dirY: Float,
        symbolCount: Int,
        targetCount: Int,
        behavior: GlideParticleBehavior,
        density: Float,
    ) {
        val cap = targetCount.coerceIn(6, MAX_PARTICLE_POOL)
        val p = pool[writeIdx]
        writeIdx = (writeIdx + 1) % cap

        p.active = true
        p.x = x
        p.y = y
        p.ageSec = 0f
        p.symbolIdx = rng.nextInt(symbolCount)
        p.rotation = (rng.nextFloat() - 0.5f) * 36f
        p.vRot = (rng.nextFloat() - 0.5f) * 140f
        p.scale = 0.85f + rng.nextFloat() * 0.35f

        when (behavior) {
            GlideParticleBehavior.FALL -> {
                p.vx = (rng.nextFloat() - 0.5f) * 75f * density + dirX * 25f * density
                p.vy = (-30f - rng.nextFloat() * 55f) * density
                p.lifeSec = 0.65f + rng.nextFloat() * 0.35f
            }
            GlideParticleBehavior.SCATTER -> {
                val angle = rng.nextFloat() * (2.0 * PI).toFloat()
                val speed = (55f + rng.nextFloat() * 115f) * density
                p.vx = cos(angle) * speed
                p.vy = sin(angle) * speed
                p.lifeSec = 0.55f + rng.nextFloat() * 0.30f
            }
            GlideParticleBehavior.FLOAT -> {
                p.vx = (rng.nextFloat() - 0.5f) * 55f * density
                p.vy = (-45f - rng.nextFloat() * 65f) * density
                p.lifeSec = 0.72f + rng.nextFloat() * 0.35f
            }
            GlideParticleBehavior.BURST -> {
                val spread = (rng.nextFloat() - 0.5f) * 1.4f
                val baseAngle = kotlin.math.atan2(-dirY, -dirX) + spread
                val speed = (85f + rng.nextFloat() * 135f) * density
                p.vx = cos(baseAngle) * speed
                p.vy = sin(baseAngle) * speed
                p.lifeSec = 0.45f + rng.nextFloat() * 0.25f
            }
        }
        recountActive()
    }

    fun step(dtSec: Float, behavior: GlideParticleBehavior, density: Float) {
        val dt = dtSec.coerceIn(0.001f, 0.05f)
        var count = 0
        for (p in pool) {
            if (!p.active) continue
            p.ageSec += dt
            if (p.ageSec >= p.lifeSec) {
                p.active = false
                continue
            }
            when (behavior) {
                GlideParticleBehavior.FALL -> {
                    p.vy += 380f * density * dt
                    p.vx *= (1f - 1.2f * dt).coerceAtLeast(0.5f)
                }
                GlideParticleBehavior.SCATTER -> {
                    val drag = (1f - 2.6f * dt).coerceAtLeast(0.4f)
                    p.vx *= drag
                    p.vy *= drag
                }
                GlideParticleBehavior.FLOAT -> {
                    p.vy -= 42f * density * dt
                    p.vx += sin(p.ageSec * 8f + p.symbolIdx) * 16f * density * dt
                }
                GlideParticleBehavior.BURST -> {
                    val drag = (1f - 3.2f * dt).coerceAtLeast(0.35f)
                    p.vx *= drag
                    p.vy *= drag
                }
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.rotation += p.vRot * dt
            count++
        }
        activeCount = count
        frameTick++
    }

    private fun recountActive() {
        var count = 0
        for (p in pool) {
            if (p.active) count++
        }
        activeCount = count
    }
}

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
    val particleLayouts = remember(effectiveSymbols, emojiFontFamily, palette.keyText, palette.accent) {
        effectiveSymbols.map { sym ->
            val useAccent = sym.symbol.length == 1 && !Character.isLetterOrDigit(sym.symbol[0]) && sym.symbol[0].code < 0x2000
            textMeasurer.measure(
                text = sym.symbol,
                style = TextStyle(
                    color = if (useAccent) palette.accent else palette.keyText,
                    fontSize = sym.sizeSp.coerceIn(10f, 36f).sp,
                    fontFamily = emojiFontFamily,
                ),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
    val particleSystem = remember { GlideParticleSystem(MAX_PARTICLE_POOL) }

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
    val glowStroke = remember(lineWidthPx) {
        Stroke(width = lineWidthPx * 2.15f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    }
    val midStroke = remember(lineWidthPx) {
        Stroke(width = lineWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
    }
    val coreStroke = remember(lineWidthPx) {
        Stroke(width = (lineWidthPx * 0.40f).coerceAtLeast(1.5f), cap = StrokeCap.Round, join = StrokeJoin.Round)
    }

    return remember(
        particleSystem,
        particleLayouts,
        glowStroke,
        midStroke,
        coreStroke,
        lineWidthPx,
        config.glideTrailEnabled,
        config.glideTrailStyle,
        config.glideParticleCount,
        config.glideParticleBehavior,
    ) {
        GlideTrailController(
            enabled = config.glideTrailEnabled,
            style = config.glideTrailStyle,
            particleCount = config.glideParticleCount,
            particleBehavior = config.glideParticleBehavior,
            particleSystem = particleSystem,
            particleLayouts = particleLayouts,
            glowStroke = glowStroke,
            midStroke = midStroke,
            coreStroke = coreStroke,
            lineWidthPx = lineWidthPx,
            density = density,
        )
    }
}

internal class GlideTrailController(
    val enabled: Boolean,
    val style: GlideTrailStyle,
    val particleCount: Int,
    val particleBehavior: GlideParticleBehavior,
    val particleSystem: GlideParticleSystem,
    val particleLayouts: List<TextLayoutResult>,
    private val glowStroke: Stroke,
    private val midStroke: Stroke,
    private val coreStroke: Stroke,
    private val lineWidthPx: Float,
    private val density: Float,
) {
    fun onMove(localX: Float, localY: Float) {
        if (!enabled || style != GlideTrailStyle.PARTICLES) return
        particleSystem.emitAlongMove(
            x = localX,
            y = localY,
            symbolCount = particleLayouts.size,
            targetCount = particleCount,
            behavior = particleBehavior,
            density = density,
        )
    }

    fun onEnd() {
        particleSystem.resetSpawnAnchor()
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
            // Read frameTick so Compose invalidates draw on each particle animation frame
            val tick = particleSystem.frameTick
            if (tick >= 0 && particleSystem.activeCount > 0 && particleLayouts.isNotEmpty()) {
                val pool = particleSystem.pool
                for (p in pool) {
                    if (!p.active) continue
                    val t = (p.ageSec / p.lifeSec).coerceIn(0f, 1f)
                    val alpha = (1f - t * t).coerceIn(0f, 1f)
                    if (alpha <= 0.01f) continue
                    val layout = particleLayouts[p.symbolIdx % particleLayouts.size]
                    val halfW = layout.size.width * 0.5f
                    val halfH = layout.size.height * 0.5f
                    val scale = p.scale * (1f - 0.25f * t)
                    withTransform({
                        translate(left = p.x - originX - halfW, top = p.y - originY - halfH)
                        scale(scaleX = scale, scaleY = scale, pivot = Offset(halfW, halfH))
                        rotate(degrees = p.rotation, pivot = Offset(halfW, halfH))
                    }) {
                        drawText(layout, topLeft = Offset.Zero, alpha = alpha)
                    }
                }
            }
            return
        }

        if (!isGliding || glidePoints.size < 2) return
        val startIdx = (glidePoints.size - 28).coerceAtLeast(0)
        glideTrailPath.rewind()
        val p0 = glidePoints[startIdx]
        glideTrailPath.moveTo(p0.x - originX, p0.y - originY)
        for (i in (startIdx + 1) until glidePoints.size) {
            val prev = glidePoints[i - 1]
            val cur = glidePoints[i]
            val mx = (prev.x + cur.x) * 0.5f - originX
            val my = (prev.y + cur.y) * 0.5f - originY
            glideTrailPath.quadraticTo(prev.x - originX, prev.y - originY, mx, my)
        }
        val last = glidePoints.last()
        val tipX = last.x - originX
        val tipY = last.y - originY
        glideTrailPath.lineTo(tipX, tipY)

        val specularTint = lerp(palette.accent, Color.White, 0.45f)
        drawPath(path = glideTrailPath, color = palette.accent.copy(alpha = 0.16f), style = glowStroke)
        drawPath(path = glideTrailPath, color = palette.accent.copy(alpha = 0.48f), style = midStroke)
        drawPath(path = glideTrailPath, color = specularTint.copy(alpha = 0.92f), style = coreStroke)
        drawCircle(color = palette.accent.copy(alpha = 0.28f), radius = lineWidthPx * 1.25f, center = Offset(tipX, tipY))
        drawCircle(color = specularTint.copy(alpha = 0.95f), radius = (lineWidthPx * 0.5f).coerceAtLeast(2.2f), center = Offset(tipX, tipY))
    }
}
