package com.serenetype.keyboard.theme

import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.serenetype.keyboard.data.RenderQualityMode

internal enum class RenderQualityTier {
    HIGH,
    BALANCED,
    ECO,
}

@Immutable
internal data class RenderQualityPolicy(
    val tier: RenderQualityTier,
    val allowChromaticDispersion: Boolean,
    val allowBackdropBlur: Boolean,
    val allowTapWaveShader: Boolean,
    val allowDualVideoDecoder: Boolean,
    val maxSnowfallScale: Float,
    val backdropSampleIntervalMs: Long,
) {
    companion object {
        val HIGH = RenderQualityPolicy(
            tier = RenderQualityTier.HIGH,
            allowChromaticDispersion = true,
            allowBackdropBlur = true,
            allowTapWaveShader = true,
            allowDualVideoDecoder = true,
            maxSnowfallScale = 1.0f,
            backdropSampleIntervalMs = 240L,
        )

        val BALANCED = RenderQualityPolicy(
            tier = RenderQualityTier.BALANCED,
            allowChromaticDispersion = false,
            allowBackdropBlur = true,
            allowTapWaveShader = true,
            allowDualVideoDecoder = false,
            maxSnowfallScale = 0.65f,
            backdropSampleIntervalMs = 520L,
        )

        val ECO = RenderQualityPolicy(
            tier = RenderQualityTier.ECO,
            allowChromaticDispersion = false,
            allowBackdropBlur = false,
            allowTapWaveShader = false,
            allowDualVideoDecoder = false,
            maxSnowfallScale = 0.35f,
            backdropSampleIntervalMs = 1200L,
        )
    }
}

internal val LocalRenderQualityPolicy = compositionLocalOf { RenderQualityPolicy.HIGH }

internal fun resolveRenderQualityPolicy(
    mode: RenderQualityMode,
    isPowerSaveMode: Boolean,
    thermalStatus: Int,
): RenderQualityPolicy {
    val effectiveTier = when (mode) {
        RenderQualityMode.HIGH -> RenderQualityTier.HIGH
        RenderQualityMode.BALANCED -> RenderQualityTier.BALANCED
        RenderQualityMode.ECO -> RenderQualityTier.ECO
        RenderQualityMode.AUTO -> when {
            isPowerSaveMode -> RenderQualityTier.ECO
            thermalStatus >= PowerManager.THERMAL_STATUS_SEVERE -> RenderQualityTier.ECO
            thermalStatus >= PowerManager.THERMAL_STATUS_MODERATE -> RenderQualityTier.BALANCED
            else -> RenderQualityTier.HIGH
        }
    }
    return when (effectiveTier) {
        RenderQualityTier.HIGH -> RenderQualityPolicy.HIGH
        RenderQualityTier.BALANCED -> RenderQualityPolicy.BALANCED
        RenderQualityTier.ECO -> RenderQualityPolicy.ECO
    }
}

@Composable
internal fun rememberRenderQualityPolicy(
    mode: RenderQualityMode,
    sessionKey: Int = 0,
): RenderQualityPolicy {
    val context = LocalContext.current
    return remember(mode, sessionKey) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isPowerSave = pm?.isPowerSaveMode == true
        val thermalStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            pm?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE
        } else {
            0
        }
        resolveRenderQualityPolicy(
            mode = mode,
            isPowerSaveMode = isPowerSave,
            thermalStatus = thermalStatus,
        )
    }
}
