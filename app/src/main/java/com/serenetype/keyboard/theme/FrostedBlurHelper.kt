package com.serenetype.keyboard.theme

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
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
        if (config.frostedBlurAutoFallback) {
            if (!systemCrossWindowBlurEnabled) return false
            if (isFullscreenMode || isPasswordField) return false
            if (editorPackageName == context.packageName) return false
            if (editorPackageName != null && editorPackageName in KNOWN_OPAQUE_IME_PACKAGES) return false
            val powerManager = context.getSystemService(PowerManager::class.java)
            if (powerManager?.isPowerSaveMode == true) return false
        }
        return true
    }

    /**
     * Creates a window background Drawable compatible with Android 12+ [android.view.Window.setBackgroundBlurRadius].
     * Uses a visually imperceptible 1/255 alpha tint so SurfaceFlinger/ViewRootImpl always recognizes
     * the drawable as active and clips the behind-window blur strictly within valid bounds.
     */
    fun createBlurOutlineDrawable(
        cornerRadiusPx: Float,
        cardBounds: Rect? = null,
    ): Drawable {
        val r = cornerRadiusPx.coerceAtLeast(0f)
        if (cardBounds == null) {
            return GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(0x01000000)
                if (r > 0.5f) {
                    cornerRadius = r
                }
            }
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x01000000
            style = Paint.Style.FILL
        }
        return object : Drawable() {
            override fun draw(canvas: Canvas) {
                val w = bounds.width()
                val h = bounds.height()
                if (w <= 0 || h <= 0) return
                val left = cardBounds.left.coerceIn(0, w).toFloat()
                val top = cardBounds.top.coerceIn(0, h).toFloat()
                val right = cardBounds.right.coerceIn(left.toInt(), w).toFloat()
                val bottom = cardBounds.bottom.coerceIn(top.toInt(), h).toFloat()
                if (right <= left || bottom <= top) return
                if (r > 0.5f) {
                    canvas.drawRoundRect(left, top, right, bottom, r, r, fillPaint)
                } else {
                    canvas.drawRect(left, top, right, bottom, fillPaint)
                }
            }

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
                val left = cardBounds.left.coerceIn(0, w)
                val top = cardBounds.top.coerceIn(0, h)
                val right = cardBounds.right.coerceIn(left, w)
                val bottom = cardBounds.bottom.coerceIn(top, h)
                if (right <= left || bottom <= top) {
                    outline.setEmpty()
                    return
                }
                if (r <= 0.5f) {
                    outline.setRect(left, top, right, bottom)
                } else {
                    outline.setRoundRect(left, top, right, bottom, r)
                }
                outline.alpha = 1f
            }
        }
    }
}
