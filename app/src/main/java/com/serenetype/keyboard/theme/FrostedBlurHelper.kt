package com.serenetype.keyboard.theme

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.PowerManager
import com.serenetype.keyboard.data.KeyboardConfig

object FrostedBlurHelper {

    /**
     * Packages that either resize/cover the IME region with an opaque surface or use secure/terminal
     * rendering where cross-window blur behind the IME has no visual content to sample.
     */
    private val KNOWN_OPAQUE_IME_PACKAGES = setOf(
        "com.android.settings",
        "com.google.android.dialer",
        "com.android.dialer",
        "com.google.android.calculator",
        "com.android.calculator2",
        "com.termux",
        "com.android.vending",
        "com.android.systemui",
    )

    fun isSupportedOnDevice(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    fun shouldUseBlur(
        context: Context,
        config: KeyboardConfig,
        systemCrossWindowBlurEnabled: Boolean,
        editorPackageName: String?,
        isFullscreenMode: Boolean,
        isPasswordField: Boolean,
    ): Boolean {
        if (!config.frostedBlurEnabled) return false
        if (!isSupportedOnDevice()) return false
        if (!systemCrossWindowBlurEnabled) return false
        if (config.frostedBlurAutoFallback) {
            if (isFullscreenMode || isPasswordField) return false
            if (editorPackageName == context.packageName) return false
            if (editorPackageName != null && editorPackageName in KNOWN_OPAQUE_IME_PACKAGES) return false
            val powerManager = context.getSystemService(PowerManager::class.java)
            if (powerManager?.isPowerSaveMode == true) return false
        }
        return true
    }

    /**
     * Transparent window background Drawable whose [getOutline] clips SurfaceFlinger's
     * behind-window blur to the keyboard card's rounded top corners (or full floating card).
     * Drawing is a no-op so Compose content and TextureView video layers render untouched.
     */
    fun createBlurOutlineDrawable(
        cornerRadiusPx: Float,
        roundBottom: Boolean,
        cardBounds: Rect? = null,
    ): Drawable = object : Drawable() {
        override fun draw(canvas: Canvas) = Unit

        override fun setAlpha(alpha: Int) = Unit

        override fun setColorFilter(colorFilter: ColorFilter?) = Unit

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

        override fun getOutline(outline: Outline) {
            val w = bounds.width()
            val h = bounds.height()
            if (w <= 0 || h <= 0) {
                outline.setEmpty()
                return
            }
            val left = cardBounds?.left?.coerceIn(0, w) ?: 0
            val top = cardBounds?.top?.coerceIn(0, h) ?: 0
            val right = cardBounds?.right?.coerceIn(left, w) ?: w
            val bottom = cardBounds?.bottom?.coerceIn(top, h) ?: h
            if (right <= left || bottom <= top) {
                outline.setEmpty()
                return
            }
            val r = cornerRadiusPx.coerceAtLeast(0f)
            if (r <= 0.5f) {
                outline.setRect(left, top, right, bottom)
            } else if (roundBottom) {
                outline.setRoundRect(left, top, right, bottom, r)
            } else {
                // Extend bottom by cornerRadius so bottom corners stay square while top corners are rounded.
                outline.setRoundRect(left, top, right, bottom + r.toInt(), r)
            }
            outline.alpha = 1f
        }
    }
}
