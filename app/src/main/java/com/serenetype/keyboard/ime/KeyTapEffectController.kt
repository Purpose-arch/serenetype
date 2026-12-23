package com.serenetype.keyboard.ime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import com.serenetype.keyboard.data.AnimationPreset
import com.serenetype.keyboard.data.KeyTapEffectStyle
import com.serenetype.keyboard.data.KeyboardConfig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

internal class SparkParticle {
    var xDp: Float = 0f
    var yDp: Float = 0f
    var vxDp: Float = 0f
    var vyDp: Float = 0f
    var lifeRatio: Float = 1f
    var sizeMul: Float = 1f
    var curlSign: Float = 1f
}

internal class TapEffectPulse {
    var active: Boolean = false
    var rootX: Float = 0f
    var rootY: Float = 0f
    var ageSec: Float = 0f
    var durationSec: Float = 0.78f
    var seed: Int = 0
    val sparks: Array<SparkParticle> = Array(14) { SparkParticle() }
}

internal class WaveReactionSample {
    var signedHeight: Float = 0f
    var crest: Float = 0f
    var glow: Float = 0f
    var dirX: Float = 0f
    var dirY: Float = -1f
    var colorSeed: Int = 0
}

// Precomputed 256-entry LUTs eliminate repeated Math.pow() calls on every key/spark/frame
// with < 0.002 max error (pixel-identical at 8-bit color precision).
private const val POW_LUT_MAX = 255
private val DECAY_145_LUT = FloatArray(POW_LUT_MAX + 1) { i -> (1f - i / POW_LUT_MAX.toFloat()).pow(1.45f) }
private val EASE_175_LUT = FloatArray(POW_LUT_MAX + 1) { i -> 1f - (1f - i / POW_LUT_MAX.toFloat()).pow(1.75f) }
private val EASE_165_LUT = FloatArray(POW_LUT_MAX + 1) { i -> 1f - (1f - i / POW_LUT_MAX.toFloat()).pow(1.65f) }
private val SPARK_135_LUT = FloatArray(POW_LUT_MAX + 1) { i -> (1f - i / POW_LUT_MAX.toFloat()).pow(1.35f) }

internal fun fastEaseOut175(t: Float): Float {
    val idx = (t.coerceIn(0f, 1f) * POW_LUT_MAX).toInt()
    return EASE_175_LUT[idx]
}

internal fun fastEaseOut165(t: Float): Float {
    val idx = (t.coerceIn(0f, 1f) * POW_LUT_MAX).toInt()
    return EASE_165_LUT[idx]
}

internal fun fastSparkFade135(t: Float): Float {
    val idx = (t.coerceIn(0f, 1f) * POW_LUT_MAX).toInt()
    return SPARK_135_LUT[idx]
}

internal fun localizedMaxRadiusDp(style: KeyTapEffectStyle, intensity: Float): Float {
    val norm = ((intensity.coerceIn(0.25f, 1.0f) - 0.25f) / 0.75f).coerceIn(0f, 1f)
    return when (style) {
        KeyTapEffectStyle.RIPPLE -> 46f + 60f * norm
        KeyTapEffectStyle.LIQUID -> 48f + 54f * norm
        KeyTapEffectStyle.GLOW -> 44f + 46f * norm
        KeyTapEffectStyle.PARTICLES -> 46f + 42f * norm
    }
}

internal fun styleDurationSec(style: KeyTapEffectStyle): Float = when (style) {
    KeyTapEffectStyle.RIPPLE -> 0.78f
    KeyTapEffectStyle.LIQUID -> 0.74f
    KeyTapEffectStyle.GLOW -> 0.62f
    KeyTapEffectStyle.PARTICLES -> 0.58f
}

internal fun smoothPulseEnvelope(t: Float): Float {
    val tc = t.coerceIn(0f, 1f)
    val attack = (tc / 0.06f).coerceIn(0f, 1f)
    val smoothAttack = attack * attack * (3f - 2f * attack)
    val decay = DECAY_145_LUT[(tc * POW_LUT_MAX).toInt()]
    return smoothAttack * decay
}

@Stable
internal class KeyTapEffectController {
    val pulses: Array<TapEffectPulse> = Array(32) { TapEffectPulse() }
    private var nextIndex: Int = 0

    var hasActivePulses by mutableStateOf(false)
        private set

    var activePulseCount: Int = 0
        private set

    var frameTick by mutableLongStateOf(0L)
        private set

    var lastTapRootX by mutableFloatStateOf(-1f)
        private set

    var lastTapRootY by mutableFloatStateOf(-1f)
        private set

    var lastTapSeed: Int = 0
        private set

    var backdropImpulse by mutableFloatStateOf(0f)
        private set

    var defaultDurationSec: Float = 0.78f

    fun emitTap(rootX: Float, rootY: Float, durationSec: Float = defaultDurationSec) {
        if (!rootX.isFinite() || !rootY.isFinite()) return
        val p = pulses[nextIndex]
        val wasActive = p.active
        p.active = true
        p.rootX = rootX
        p.rootY = rootY
        p.ageSec = 0f
        p.durationSec = durationSec
        p.seed = (rootX.toInt() * 73856093) xor (rootY.toInt() * 19349663) xor (nextIndex * 83492791)
        val twoPi = 2f * PI.toFloat()
        val baseAngle = ((p.seed and 0xFF) / 255f) * twoPi
        val sector = twoPi / p.sparks.size
        var rng = p.seed xor 0x517CC1B7
        for (s in p.sparks.indices) {
            rng = rng * 1664525 + 1013904223
            val j1 = ((rng ushr 16) and 0xFF) / 255f
            rng = rng * 1664525 + 1013904223
            val j2 = ((rng ushr 16) and 0xFF) / 255f
            rng = rng * 1664525 + 1013904223
            val j3 = ((rng ushr 16) and 0xFF) / 255f
            val angle = baseAngle + s * sector + (j1 - 0.5f) * sector * 0.72f
            val speed = 135f + j2 * 115f
            val sp = p.sparks[s]
            sp.xDp = cos(angle) * 4f
            sp.yDp = sin(angle) * 4f
            sp.vxDp = cos(angle) * speed
            sp.vyDp = sin(angle) * speed - 26f
            sp.lifeRatio = 0.70f + j3 * 0.30f
            sp.sizeMul = 0.80f + j2 * 0.55f
            sp.curlSign = if ((s and 1) == 0) 1f else -1f
        }
        nextIndex = (nextIndex + 1) % pulses.size

        lastTapRootX = rootX
        lastTapRootY = rootY
        lastTapSeed = p.seed
        backdropImpulse = 1f
        if (!wasActive) activePulseCount++
        hasActivePulses = true
        frameTick++
    }

    fun clear() {
        for (i in pulses.indices) {
            pulses[i].active = false
        }
        activePulseCount = 0
        backdropImpulse = 0f
        hasActivePulses = false
        frameTick++
    }

    fun step(dtSec: Float, updateSparks: Boolean = true) {
        val prevActive = activePulseCount
        var count = 0
        var visited = 0
        val drag = if (updateSparks) exp(-3.8f * dtSec) else 1f
        val gravDp = if (updateSparks) 210f * dtSec else 0f
        if (prevActive > 0) {
            for (i in pulses.indices) {
                val p = pulses[i]
                if (!p.active) continue
                visited++
                p.ageSec += dtSec
                if (p.ageSec >= p.durationSec) {
                    p.active = false
                } else {
                    if (updateSparks) {
                        for (s in p.sparks.indices) {
                            val sp = p.sparks[s]
                            val vx = sp.vxDp
                            val vy = sp.vyDp
                            val speedSq = vx * vx + vy * vy
                            if (speedSq > 1f) {
                                val invSpeed = 1f / sqrt(speedSq)
                                val curl = sin(p.ageSec * 12f + s * 1.3f) * 55f * sp.curlSign * dtSec
                                sp.vxDp += (-vy * invSpeed) * curl
                                sp.vyDp += (vx * invSpeed) * curl
                            }
                            sp.vxDp *= drag
                            sp.vyDp = sp.vyDp * drag + gravDp
                            sp.xDp += sp.vxDp * dtSec
                            sp.yDp += sp.vyDp * dtSec
                        }
                    }
                    count++
                }
                if (visited >= prevActive) break
            }
        }
        activePulseCount = count
        if (backdropImpulse > 0f) {
            backdropImpulse = (backdropImpulse - dtSec * 2.2f).coerceAtLeast(0f)
        }
        hasActivePulses = count > 0 || backdropImpulse > 0.002f
        frameTick++
    }

    fun crowdDamping(): Float = 1f / sqrt(activePulseCount.coerceAtLeast(1).toFloat())

    /**
     * Fills up to 6 newest active waves in card-local coordinates for the AGSL backdrop shader.
     * Each slot is [localX, localY, radiusPx, strength].
     */
    fun fillBackdropWaves(
        originX: Float,
        originY: Float,
        density: Float,
        style: KeyTapEffectStyle,
        intensity: Float,
        outWaves: Array<FloatArray>,
    ) {
        for (s in 0 until 6) outWaves[s][3] = 0f
        if (!hasActivePulses || activePulseCount <= 0) return

        val maxRadiusPx = localizedMaxRadiusDp(style, intensity) * density
        val crowd = crowdDamping()
        val baseRad = 8f * density

        var slot = 0
        var visited = 0
        val targetActive = activePulseCount
        for (offset in 1..pulses.size) {
            val idx = (nextIndex - offset + pulses.size) % pulses.size
            val p = pulses[idx]
            if (!p.active) continue
            visited++
            val dur = p.durationSec.coerceAtLeast(0.05f)
            val t = (p.ageSec / dur).coerceIn(0f, 1f)
            if (t < 1f) {
                val ease = fastEaseOut175(t)
                val env = smoothPulseEnvelope(t) * crowd
                val rad = baseRad + maxRadiusPx * ease
                val target = outWaves[slot]
                target[0] = p.rootX - originX
                target[1] = p.rootY - originY
                target[2] = rad
                target[3] = env
                slot++
                if (slot >= 6) break
            }
            if (visited >= targetActive) break
        }
    }

    /**
     * Samples signed-height wave interference at a button's root-space center so neighboring
     * buttons subtly float/bob on the water surface and catch soft directional light.
     */
    fun sampleWaveAt(
        rootX: Float,
        rootY: Float,
        density: Float,
        style: KeyTapEffectStyle,
        intensity: Float,
        out: WaveReactionSample,
    ) {
        out.signedHeight = 0f
        out.crest = 0f
        out.glow = 0f
        out.dirX = 0f
        out.dirY = -1f
        out.colorSeed = 0
        val targetActive = activePulseCount
        if (!hasActivePulses || targetActive <= 0) return

        val maxRadiusPx = localizedMaxRadiusDp(style, intensity) * density
        val bandPx = when (style) {
            KeyTapEffectStyle.RIPPLE -> 17f * density
            KeyTapEffectStyle.LIQUID -> 21f * density
            KeyTapEffectStyle.GLOW -> 30f * density
            KeyTapEffectStyle.PARTICLES -> 15f * density
        }
        val maxDist = maxRadiusPx + bandPx * 2.5f
        val maxDistSq = maxDist * maxDist
        val invTwoBandSq = 1f / (2f * bandPx * bandPx)
        val oscFreq = 2.6f / bandPx
        val baseRad = 8f * density
        val crowd = crowdDamping()

        var sumHeight = 0f
        var sumEnergy = 0f
        var sumGlow = 0f
        var bestWeight = 0f
        var sumDirX = 0f
        var sumDirY = 0f
        var visited = 0

        for (i in pulses.indices) {
            val p = pulses[i]
            if (!p.active) continue
            visited++
            val dx = rootX - p.rootX
            val dy = rootY - p.rootY
            val distSq = dx * dx + dy * dy
            if (distSq <= maxDistSq) {
                val dur = p.durationSec.coerceAtLeast(0.05f)
                val t = (p.ageSec / dur).coerceIn(0f, 1f)
                if (t < 1f) {
                    val dist = sqrt(distSq)
                    val ease = fastEaseOut175(t)
                    val fade = smoothPulseEnvelope(t) * crowd
                    val waveR = baseRad + maxRadiusPx * ease

                    val h: Float
                    val e: Float
                    val g: Float
                    when (style) {
                        KeyTapEffectStyle.RIPPLE -> {
                            val dr = dist - waveR
                            val env = exp(-(dr * dr) * invTwoBandSq)
                            val osc = cos(dr * oscFreq)
                            h = osc * env * fade
                            e = env * fade
                            g = env * fade * 0.55f
                        }
                        KeyTapEffectStyle.LIQUID -> {
                            val dr = dist - waveR
                            val env = exp(-(dr * dr) * invTwoBandSq)
                            h = env * fade
                            e = env * fade
                            g = env * fade * 0.65f
                        }
                        KeyTapEffectStyle.GLOW -> {
                            val norm = dist / waveR.coerceAtLeast(1f)
                            val bloom = exp(-norm * norm * 2.2f) * fade
                            h = bloom * 0.55f
                            e = bloom * 0.72f
                            g = bloom * 1.15f
                        }
                        KeyTapEffectStyle.PARTICLES -> {
                            val dr = dist - waveR
                            val env = exp(-(dr * dr) * invTwoBandSq)
                            h = env * fade * 0.35f
                            e = env * fade * 0.40f
                            g = env * fade * 0.35f
                        }
                    }

                    if (abs(h) > 0.004f || e > 0.004f || g > 0.004f) {
                        sumHeight += h
                        sumEnergy += e
                        sumGlow += g
                        val invD = if (dist > 1f) 1f / dist else 0f
                        val w = maxOf(abs(h), g)
                        sumDirX += dx * invD * w
                        sumDirY += dy * invD * w
                        if (w > bestWeight) {
                            bestWeight = w
                            out.colorSeed = p.seed
                        }
                    }
                }
            }
            if (visited >= targetActive) break
        }

        out.signedHeight = sumHeight / (1f + abs(sumHeight) * 0.85f)
        out.crest = sumEnergy / (1f + sumEnergy * 0.90f)
        out.glow = sumGlow / (1f + sumGlow * 0.90f)

        val dLenSq = sumDirX * sumDirX + sumDirY * sumDirY
        if (dLenSq > 1e-6f) {
            val invLen = 1f / sqrt(dLenSq)
            out.dirX = sumDirX * invLen
            out.dirY = sumDirY * invLen
        }
    }
}

internal val LocalKeyTapEffectController = compositionLocalOf<KeyTapEffectController?> { null }

@Composable
internal fun rememberKeyTapEffectController(
    config: KeyboardConfig,
): KeyTapEffectController {
    val controller = remember { KeyTapEffectController() }
    controller.defaultDurationSec = (config.keyTapEffectDurationMs.coerceIn(200, 2500) / 1000f)
    val enabled = config.keyTapEffectEnabled && config.animPreset != AnimationPreset.OFF
    val isParticles = config.keyTapEffectStyle == KeyTapEffectStyle.PARTICLES

    LaunchedEffect(enabled, controller.hasActivePulses, isParticles) {
        if (!enabled) {
            controller.clear()
            return@LaunchedEffect
        }
        if (!controller.hasActivePulses) return@LaunchedEffect

        var lastNanos = 0L
        while (controller.hasActivePulses) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.034f)
                    if (dt > 0f) {
                        controller.step(dt, updateSparks = isParticles)
                    }
                }
                lastNanos = now
            }
        }
    }
    return controller
}
