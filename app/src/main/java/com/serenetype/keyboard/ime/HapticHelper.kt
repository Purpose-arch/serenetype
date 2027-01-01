package com.serenetype.keyboard.ime

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.serenetype.keyboard.data.KeyboardConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

internal enum class HapticProfile {
    KEY,
    FUNC,
    TICK,
    CLICK
}

internal class HapticHelper(private val context: Context) {
    private val hapticDispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val hapticScope = CoroutineScope(SupervisorJob() + hapticDispatcher)

    private val cachedVibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
    private val hasVibrator: Boolean by lazy { cachedVibrator?.hasVibrator() == true }
    private val hasAmplitudeControl: Boolean by lazy { cachedVibrator?.hasAmplitudeControl() == true }
    private val supportsPrimitives: Boolean by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val v = cachedVibrator ?: return@lazy false
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    v.areAllPrimitivesSupported(
                        VibrationEffect.Composition.PRIMITIVE_TICK,
                        VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
                        VibrationEffect.Composition.PRIMITIVE_CLICK
                    )
                } else {
                    v.areAllPrimitivesSupported(
                        VibrationEffect.Composition.PRIMITIVE_TICK,
                        VibrationEffect.Composition.PRIMITIVE_CLICK
                    )
                }
            }.getOrDefault(false)
        } else {
            false
        }
    }

    @Volatile
    private var lastHapticTimeMs = 0L

    private fun makeEffect(durationMs: Long, amplitude: Int): VibrationEffect =
        VibrationEffect.createOneShot(durationMs, if (hasAmplitudeControl) amplitude else VibrationEffect.DEFAULT_AMPLITUDE)

    private fun makePrimitive(primitiveId: Int, scale: Float): VibrationEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || !supportsPrimitives) return null
        return VibrationEffect.startComposition()
            .addPrimitive(primitiveId, scale.coerceIn(0.1f, 1.0f))
            .compose()
    }

    private val lightEffect: VibrationEffect by lazy { makeEffect(6L, 95) }
    private val strength1Effect: VibrationEffect by lazy { makeEffect(8L, 110) }
    private val strength2Effect: VibrationEffect by lazy { makeEffect(14L, 175) }
    private val strength3Effect: VibrationEffect by lazy { makeEffect(22L, 235) }

    private val primTick1 by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) makePrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.35f)
        else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) makePrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.28f)
        else null
    }
    private val primTick2 by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) makePrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.48f)
        else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) makePrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.38f)
        else null
    }
    private val primTick3 by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) makePrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.65f)
        else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) makePrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.50f)
        else null
    }
    private val primKey1 by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) makePrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.42f) else null
    }
    private val primKey2 by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) makePrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.68f) else null
    }
    private val primKey3 by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) makePrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.88f) else null
    }
    private val primFunc1 by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) makePrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.48f) else null
    }
    private val primFunc2 by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) makePrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.72f) else null
    }
    private val primFunc3 by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) makePrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.94f) else null
    }

    fun perform(
        config: KeyboardConfig,
        isLightTick: Boolean = false,
        profile: HapticProfile = if (isLightTick) HapticProfile.TICK else HapticProfile.KEY
    ) {
        if (!config.hapticEnabled || !hasVibrator) return
        val now = SystemClock.uptimeMillis()
        val minCooldown = when (profile) {
            HapticProfile.TICK -> 42L
            HapticProfile.FUNC, HapticProfile.CLICK -> 20L
            HapticProfile.KEY -> 24L
        }
        if (now - lastHapticTimeMs < minCooldown) return
        lastHapticTimeMs = now

        val vibrator = cachedVibrator ?: return
        val effect = resolveEffect(config.hapticStrength, profile)
        hapticScope.launch {
            runCatching { vibrator.vibrate(effect) }
        }
    }

    private fun resolveEffect(strength: Int, profile: HapticProfile): VibrationEffect {
        if (supportsPrimitives) {
            val prim = when (profile) {
                HapticProfile.TICK -> when (strength) {
                    1 -> primTick1
                    3 -> primTick3
                    else -> primTick2
                }
                HapticProfile.FUNC, HapticProfile.CLICK -> when (strength) {
                    1 -> primFunc1
                    3 -> primFunc3
                    else -> primFunc2
                }
                HapticProfile.KEY -> when (strength) {
                    1 -> primKey1
                    3 -> primKey3
                    else -> primKey2
                }
            }
            if (prim != null) return prim
        }
        return when (profile) {
            HapticProfile.TICK -> lightEffect
            HapticProfile.FUNC, HapticProfile.CLICK, HapticProfile.KEY -> when (strength) {
                1 -> strength1Effect
                3 -> strength3Effect
                else -> strength2Effect
            }
        }
    }

    fun close() {
        hapticScope.cancel()
        hapticDispatcher.close()
    }
}
