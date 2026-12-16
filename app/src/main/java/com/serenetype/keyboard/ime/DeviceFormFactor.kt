package com.serenetype.keyboard.ime

import androidx.compose.runtime.Immutable
import com.serenetype.keyboard.data.KeyboardConfig

enum class DevicePosture {
    PHONE_PORTRAIT,
    PHONE_LANDSCAPE_COMPACT,
    TABLET_OR_FOLDABLE,
}

@Immutable
data class DeviceFormFactor(
    val posture: DevicePosture,
    val isLandscapeCompact: Boolean,
    val isTabletOrFoldable: Boolean,
    val splitGapFraction: Float,
    val keyHeightScale: Float,
    val verticalGapScale: Float,
    val keyTextSizeScale: Float,
)

fun resolveDeviceFormFactor(screenWidthDp: Int, screenHeightDp: Int): DeviceFormFactor {
    val isLandscape = screenWidthDp > screenHeightDp
    val isTabletOrFoldable = screenWidthDp >= 600
    val isLandscapeCompact = isLandscape && screenHeightDp < 480

    return when {
        isLandscapeCompact -> {
            val scale = (screenHeightDp / 520f).coerceIn(0.68f, 0.86f)
            DeviceFormFactor(
                posture = DevicePosture.PHONE_LANDSCAPE_COMPACT,
                isLandscapeCompact = true,
                isTabletOrFoldable = isTabletOrFoldable,
                splitGapFraction = if (isTabletOrFoldable) 0.14f else 0f,
                keyHeightScale = scale,
                verticalGapScale = 0.72f,
                keyTextSizeScale = 0.88f,
            )
        }
        isTabletOrFoldable -> {
            DeviceFormFactor(
                posture = DevicePosture.TABLET_OR_FOLDABLE,
                isLandscapeCompact = false,
                isTabletOrFoldable = true,
                splitGapFraction = if (screenWidthDp >= 840) 0.16f else 0.12f,
                keyHeightScale = 1.0f,
                verticalGapScale = 1.0f,
                keyTextSizeScale = 1.0f,
            )
        }
        else -> {
            DeviceFormFactor(
                posture = DevicePosture.PHONE_PORTRAIT,
                isLandscapeCompact = false,
                isTabletOrFoldable = false,
                splitGapFraction = 0f,
                keyHeightScale = 1.0f,
                verticalGapScale = 1.0f,
                keyTextSizeScale = 1.0f,
            )
        }
    }
}

fun KeyboardConfig.adaptForDeviceFormFactor(formFactor: DeviceFormFactor): KeyboardConfig {
    if (!formFactor.isLandscapeCompact) return this
    return copy(
        keyHeightDp = (keyHeightDp * formFactor.keyHeightScale).coerceIn(30f, 44f),
        verticalGapDp = (verticalGapDp * formFactor.verticalGapScale).coerceIn(2f, 6f),
        keyTextSizeSp = (keyTextSizeSp * formFactor.keyTextSizeScale).coerceAtLeast(14f),
        topPaddingDp = topPaddingDp.coerceAtMost(2f),
        bottomPaddingDp = bottomPaddingDp.coerceAtMost(8f),
    )
}
