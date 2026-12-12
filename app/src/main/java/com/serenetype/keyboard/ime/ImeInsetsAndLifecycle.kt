package com.serenetype.keyboard.ime

import android.content.ComponentCallbacks2
import android.graphics.Rect
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.view.Window
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import com.serenetype.keyboard.data.BottomBackdropType
import com.serenetype.keyboard.data.KeyboardConfig

internal object ImeInsetsAndLifecycle {

    fun applyBackgroundBlurIfSupported(
        win: Window?,
        config: KeyboardConfig,
        density: Float
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || win == null) return
        runCatching {
            val hasWallpaper = config.cardBackdropType != BottomBackdropType.NONE
            val blurPx = if ((config.themeMode == com.serenetype.keyboard.data.ThemeMode.IOS_26_GLASS || config.borderGlassStretchEnabled) &&
                !config.floatingModeEnabled &&
                !hasWallpaper
            ) {
                (28 * density).toInt().coerceIn(0, 64)
            } else 0
            win.setBackgroundBlurRadius(blurPx)
        }
    }

    fun advanceLifecycleOnStartInputView(lifecycleRegistry: LifecycleRegistry) {
        if (lifecycleRegistry.currentState == Lifecycle.State.DESTROYED) return
        if (lifecycleRegistry.currentState == Lifecycle.State.CREATED) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        }
        if (lifecycleRegistry.currentState != Lifecycle.State.RESUMED) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
    }

    fun computeFloatingInsets(
        outInsets: InputMethodService.Insets,
        decorHeight: Int,
        floatingCardBounds: Rect?,
        isFloatingDragging: Boolean
    ) {
        if (decorHeight > 0) {
            outInsets.contentTopInsets = decorHeight
            outInsets.visibleTopInsets = decorHeight
        }
        if (!isFloatingDragging && floatingCardBounds != null && !floatingCardBounds.isEmpty) {
            outInsets.touchableInsets = InputMethodService.Insets.TOUCHABLE_INSETS_REGION
            outInsets.touchableRegion.set(floatingCardBounds)
        } else {
            outInsets.touchableInsets = InputMethodService.Insets.TOUCHABLE_INSETS_FRAME
        }
    }

    fun shouldTrimImeCaches(level: Int, isInputViewShown: Boolean): Boolean {
        @Suppress("DEPRECATION")
        return level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW && !isInputViewShown
    }
}
