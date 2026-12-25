package com.serenetype.keyboard.theme

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalView

/**
 * Tactile haptic helpers adapted from Tomato's Haptics.kt.
 *
 * Uses [android.view.HapticFeedbackConstants] on [View] for native Android 11+/14+
 * waveforms regardless of Compose BOM version, plus safe [HapticFeedback] overloads
 * compatible with all Compose versions.
 */
fun View.performSereneToggle(checked: Boolean) {
    val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        if (checked) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF
    } else {
        HapticFeedbackConstants.CLOCK_TICK
    }
    performHapticFeedback(constant)
}

fun View.performSereneConfirm() {
    val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        HapticFeedbackConstants.CONFIRM
    } else {
        HapticFeedbackConstants.LONG_PRESS
    }
    performHapticFeedback(constant)
}

fun View.performSereneReject() {
    val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        HapticFeedbackConstants.REJECT
    } else {
        HapticFeedbackConstants.LONG_PRESS
    }
    performHapticFeedback(constant)
}

fun View.performSereneSegmentTick() {
    val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        HapticFeedbackConstants.SEGMENT_TICK
    } else {
        HapticFeedbackConstants.CLOCK_TICK
    }
    performHapticFeedback(constant)
}

fun View.performSereneSegmentFrequentTick() {
    val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
    } else {
        HapticFeedbackConstants.CLOCK_TICK
    }
    performHapticFeedback(constant)
}

fun HapticFeedback.performToggle(checked: Boolean) {
    performHapticFeedback(
        if (checked) HapticFeedbackType.TextHandleMove else HapticFeedbackType.TextHandleMove,
    )
}

fun HapticFeedback.performConfirm() {
    performHapticFeedback(HapticFeedbackType.LongPress)
}

fun HapticFeedback.performReject() {
    performHapticFeedback(HapticFeedbackType.LongPress)
}

fun HapticFeedback.performSegmentTick() {
    performHapticFeedback(HapticFeedbackType.TextHandleMove)
}

fun HapticFeedback.performSegmentFrequentTick() {
    performHapticFeedback(HapticFeedbackType.TextHandleMove)
}

/**
 * Returns a callback that fires a native segment tick via [LocalView] only when [step]
 * crosses into a new bucket during continuous slider drags.
 */
@Composable
fun <T> rememberSliderTickHaptics(
    frequent: Boolean = true,
    step: (Float) -> T,
): (Float) -> Unit {
    val view = LocalView.current
    val currentStep by rememberUpdatedState(step)

    return remember(view, frequent) {
        var last: T? = null

        { value ->
            val quantized = currentStep(value)
            if (quantized != last) {
                if (last != null) {
                    if (frequent) {
                        view.performSereneSegmentFrequentTick()
                    } else {
                        view.performSereneSegmentTick()
                    }
                }
                last = quantized
            }
        }
    }
}
