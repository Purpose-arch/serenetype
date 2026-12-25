package com.serenetype.keyboard.theme

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * Tactile haptic helpers adapted from Tomato's Haptics.kt with API-safe fallbacks
 * for older Android versions so interactions stay crisp without silent crashes.
 */
fun HapticFeedback.performToggle(checked: Boolean) {
    val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        if (checked) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff
    } else {
        HapticFeedbackType.TextHandleMove
    }
    performHapticFeedback(type)
}

fun HapticFeedback.performConfirm() {
    val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        HapticFeedbackType.Confirm
    } else {
        HapticFeedbackType.LongPress
    }
    performHapticFeedback(type)
}

fun HapticFeedback.performReject() {
    val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        HapticFeedbackType.Reject
    } else {
        HapticFeedbackType.LongPress
    }
    performHapticFeedback(type)
}

fun HapticFeedback.performSegmentTick() {
    val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        HapticFeedbackType.SegmentTick
    } else {
        HapticFeedbackType.TextHandleMove
    }
    performHapticFeedback(type)
}

fun HapticFeedback.performSegmentFrequentTick() {
    val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        HapticFeedbackType.SegmentFrequentTick
    } else {
        HapticFeedbackType.TextHandleMove
    }
    performHapticFeedback(type)
}

/**
 * Returns a callback that fires a segment tick only when [step] crosses into a new bucket
 * during continuous slider drags.
 */
@Composable
fun <T> rememberSliderTickHaptics(
    frequent: Boolean = true,
    step: (Float) -> T,
): (Float) -> Unit {
    val haptic = LocalHapticFeedback.current
    val currentStep by rememberUpdatedState(step)

    return remember(haptic, frequent) {
        var last: T? = null

        { value ->
            val quantized = currentStep(value)
            if (quantized != last) {
                if (last != null) {
                    if (frequent) {
                        haptic.performSegmentFrequentTick()
                    } else {
                        haptic.performSegmentTick()
                    }
                }
                last = quantized
            }
        }
    }
}
