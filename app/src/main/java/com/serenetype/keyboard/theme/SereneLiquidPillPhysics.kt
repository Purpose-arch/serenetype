package com.serenetype.keyboard.theme

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sign

/**
 * Pure-Kotlin dual-axis lift + travel + acceleration squash physics for segmented
 * capsule controls, adapted from Lumen's LiquidPill.kt (semi-implicit Euler in 1/240s substeps).
 *
 * Designed with zero RenderEffect dependency: at rest [isFlat] is true so callers can
 * skip lifted shadow/glass drawing completely and save GPU work on low-end devices.
 */
class SereneLiquidPillPhysics(initialIndex: Int = 0) {
    var position: Float = initialIndex.toFloat()
        private set

    var liftX: Float = 0f
        private set

    var liftY: Float = 0f
        private set

    var material: Float = 0f
        private set

    /** Stretch/squash factor in [-MaxDeformation, +MaxDeformation] along travel axis. */
    var deviation: Float = 0f
        private set

    var glassPresence: Float = 0f
        private set

    var isFlat: Boolean = true
        private set

    var target: Int = initialIndex
        private set

    var stepPx: Float = 0f

    private var travelPos = initialIndex.toDouble()
    private var travelVel = 0.0
    private var travelTarget = travelPos
    private var travelFrom = travelPos
    private var travelActive = false

    private var lifted = false
    private var liftXPos = 0.0
    private var liftXVel = 0.0
    private var liftYPos = 0.0
    private var liftYVel = 0.0
    private var materialPos = 0.0
    private var materialVel = 0.0

    private var travelSign = 0.0
    private var travelSignEased = 0.0
    private var handover = 1.0
    private var squash = 0.0
    private val squashModel = SquashTracker()

    fun moveTo(index: Int, instant: Boolean = false) {
        if (instant) {
            snapTo(index)
            return
        }
        if (index == target && !isFlat) return
        target = index
        travelActive = true
        lifted = true
        travelFrom = travelPos
        travelTarget = index.toDouble()
        travelSign = if (abs(travelTarget - travelFrom) < 1e-6) 0.0 else sign(travelTarget - travelFrom)
        isFlat = false
    }

    fun snapTo(index: Int) {
        target = index
        travelActive = false
        lifted = false
        travelPos = index.toDouble()
        travelFrom = travelPos
        travelTarget = travelPos
        travelVel = 0.0
        liftXPos = 0.0
        liftXVel = 0.0
        liftYPos = 0.0
        liftYVel = 0.0
        materialPos = 0.0
        materialVel = 0.0
        handover = 1.0
        squash = 0.0
        squashModel.reset()
        travelSign = 0.0
        travelSignEased = 0.0
        position = index.toFloat()
        liftX = 0f
        liftY = 0f
        material = 0f
        deviation = 0f
        glassPresence = 0f
        isFlat = true
    }

    /**
     * Advances simulation by [dtSeconds] and returns true while still animating.
     */
    fun step(dtSeconds: Double, nowSeconds: Double): Boolean {
        val dt = dtSeconds.coerceIn(0.0, 0.05)

        var travelSettled = true
        if (travelActive) {
            val (x, v) = springStep(travelPos, travelVel, travelTarget, dt, TravelStiffness, TravelDamping)
            travelPos = x
            travelVel = v
            travelSettled = abs(travelPos - travelTarget) < 0.003 && abs(travelVel) < 0.05
            if (travelSettled) {
                travelPos = travelTarget
                travelVel = 0.0
            }
        }

        if (travelSettled || travelProgress() >= HandoverStart) {
            lifted = false
        }
        val liftTarget = if (lifted) 1.0 else 0.0
        stepLift(liftXPos, liftXVel, liftTarget, dt, LiftStiffness, LiftDampingX).let {
            liftXPos = it.first
            liftXVel = it.second
        }
        stepLift(liftYPos, liftYVel, liftTarget, dt, LiftStiffness, LiftDampingY).let {
            liftYPos = it.first
            liftYVel = it.second
        }
        stepLift(materialPos, materialVel, liftTarget, dt, MaterialStiffness, MaterialDamping).let {
            materialPos = it.first
            materialVel = it.second
        }
        val liftSettled = !lifted && liftXPos == 0.0 && liftYPos == 0.0 && materialPos == 0.0

        if (travelActive && travelSettled && liftSettled) {
            travelActive = false
        }

        if (stepPx > 0f) {
            squash = squashModel.track(travelPos * stepPx, nowSeconds, dt)
            if (travelSignEased == 0.0) {
                travelSignEased = travelSign
            } else if (travelSignEased != travelSign) {
                travelSignEased += (travelSign - travelSignEased) * (1 - exp(-dt / SignTau))
                if (abs(travelSign - travelSignEased) < 0.01) travelSignEased = travelSign
            }
            val key = travelSignEased
            if (key != 0.0) squash = squash * (1 - abs(key)) - key * abs(squash)
        }

        val handoverTarget = if (lifted) 0.0 else 1.0
        val tau = if (handoverTarget > handover) HandoverTau else GlassReturnTau
        handover += (handoverTarget - handover) * (1 - exp(-dt / tau))
        if (abs(handoverTarget - handover) < 0.002) handover = handoverTarget

        val settled = !travelActive && liftSettled && abs(squash) < 0.0005 && handover >= 1.0
        if (settled) {
            squashModel.reset()
            squash = 0.0
            travelSign = 0.0
            travelSignEased = 0.0
        }

        position = travelPos.toFloat()
        liftX = liftXPos.toFloat()
        liftY = liftYPos.toFloat()
        material = materialPos.coerceIn(0.0, 1.0).toFloat()
        deviation = squash.toFloat()
        glassPresence = (1.0 - handover).coerceIn(0.0, 1.0).toFloat()
        isFlat = settled
        return !settled
    }

    private fun travelProgress(): Double {
        val span = abs(travelTarget - travelFrom)
        if (span < 1e-6) return 1.0
        return (1.0 - abs(travelTarget - travelPos) / span).coerceIn(0.0, 1.0)
    }

    private class SquashTracker {
        private val history = ArrayList<Pair<Double, Double>>()
        private var value = 0.0

        fun reset() {
            history.clear()
            value = 0.0
        }

        fun track(x: Double, now: Double, dt: Double): Double {
            history.add(x to now)
            history.removeAll { it.second < now - SampleWindow }
            val raw = (averageAcceleration() * Sensitivity).coerceIn(-MaxDeformation, MaxDeformation)
            value += (raw - value) * (dt / ResponseTime).coerceIn(0.0, 1.0)
            return value
        }

        private fun averageAcceleration(): Double {
            if (history.size < 3) return 0.0
            val velocities = ArrayList<Pair<Double, Double>>(history.size)
            for (i in 1 until history.size) {
                val dt = history[i].second - history[i - 1].second
                if (dt <= 0) continue
                velocities += (history[i].first - history[i - 1].first) / dt to
                    (history[i].second + history[i - 1].second) / 2.0
            }
            if (velocities.size < 2) return 0.0
            var total = 0.0
            var count = 0
            for (i in 1 until velocities.size) {
                val dt = velocities[i].second - velocities[i - 1].second
                if (dt <= 0) continue
                total += (velocities[i].first - velocities[i - 1].first) / dt
                count++
            }
            return if (count == 0) 0.0 else total / count
        }
    }

    companion object {
        const val TravelStiffness = 280.0
        const val TravelDamping = 31.4
        const val LiftStiffness = 250.0
        const val LiftDampingX = 19.0
        const val LiftDampingY = 22.1
        const val MaterialStiffness = 1000.0
        const val MaterialDamping = 63.3
        const val HandoverStart = 0.92
        const val HandoverTau = 0.09
        const val GlassReturnTau = 0.05
        const val SignTau = 0.25
        const val SampleWindow = 0.3
        const val Sensitivity = 0.00007
        const val MaxDeformation = 0.12
        const val ResponseTime = 0.18

        private fun springStep(
            x: Double,
            vel: Double,
            target: Double,
            dt: Double,
            stiffness: Double,
            damping: Double,
        ): Pair<Double, Double> {
            var remaining = dt
            var px = x
            var pv = vel
            while (remaining > 0) {
                val substep = if (remaining > 1.0 / 240.0) 1.0 / 240.0 else remaining
                pv += (-stiffness * (px - target) - damping * pv) * substep
                px += pv * substep
                remaining -= substep
            }
            return px to pv
        }

        private fun stepLift(
            x: Double,
            vel: Double,
            target: Double,
            dt: Double,
            stiffness: Double,
            damping: Double,
        ): Pair<Double, Double> {
            val result = springStep(x, vel, target, dt, stiffness, damping)
            return if (abs(result.first - target) < 0.0008 && abs(result.second) < 0.01) {
                target to 0.0
            } else {
                result
            }
        }
    }
}
