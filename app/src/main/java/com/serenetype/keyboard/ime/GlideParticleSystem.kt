package com.serenetype.keyboard.ime

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.serenetype.keyboard.data.GlideParticleBehavior
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

internal const val MAX_GLIDE_PARTICLE_POOL = 64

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
    val pool = Array(MAX_GLIDE_PARTICLE_POOL) { GlideParticle() }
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
        val cap = targetCount.coerceIn(6, MAX_GLIDE_PARTICLE_POOL)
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
                    p.vy -= 36f * density * dt
                    p.vx += sin(p.ageSec * 6.5f + p.symbolIdx) * 20f * density * dt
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
