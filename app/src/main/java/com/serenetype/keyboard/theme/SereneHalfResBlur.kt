package com.serenetype.keyboard.theme

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader as AndroidShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

/**
 * Caches the native Android RenderEffect blur instance across animation frames
 * with integer-pixel quantization so continuous blur transitions avoid per-frame allocations.
 * Adapted from PixelPlay's BlurEffectCache.kt.
 */
class SereneBlurEffectCache {
    private var lastRadiusInt: Int = -1
    private var cached: RenderEffect? = null

    @RequiresApi(Build.VERSION_CODES.S)
    fun get(radiusPx: Float): RenderEffect? {
        val quantized = radiusPx.roundToInt()
        if (quantized <= 0) {
            lastRadiusInt = 0
            cached = null
            return null
        }
        if (quantized != lastRadiusInt) {
            lastRadiusInt = quantized
            val r = quantized.toFloat()
            cached = AndroidRenderEffect
                .createBlurEffect(r, r, AndroidShader.TileMode.CLAMP)
                .asComposeRenderEffect()
        }
        return cached
    }
}

/**
 * Applies blur in a half-resolution offscreen layer (4x smaller GPU buffer).
 * When [radiusPx] is <= 0f, no offscreen blur is active and content draws sharp at full res.
 * Adapted from PixelPlay's HalfResolutionBlur.kt.
 */
@RequiresApi(Build.VERSION_CODES.S)
fun Modifier.halfResolutionBlur(radiusPx: State<Float>): Modifier {
    val effectCache = SereneBlurEffectCache()
    val isBlurred = derivedStateOf { radiusPx.value > 0f }

    return this
        .drawWithContent {
            if (isBlurred.value) {
                scale(
                    scaleX = 1f / halfSizeScale(size.width),
                    scaleY = 1f / halfSizeScale(size.height),
                    pivot = Offset.Zero,
                ) {
                    this@drawWithContent.drawContent()
                }
            } else {
                drawContent()
            }
        }
        .layout { measurable, constraints ->
            val halfSize = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
            layout(constraints.maxWidth, constraints.maxHeight) { halfSize.place(0, 0) }
        }
        .graphicsLayer { renderEffect = effectCache.get(radiusPx.value / 2f) }
        .layout { measurable, constraints ->
            val fullSize = measurable.measure(
                Constraints.fixed(constraints.maxWidth, constraints.maxHeight),
            )
            layout(halfPx(constraints.maxWidth), halfPx(constraints.maxHeight)) {
                fullSize.place(0, 0)
            }
        }
        .drawWithContent {
            if (isBlurred.value) {
                scale(
                    scaleX = halfSizeScale(size.width),
                    scaleY = halfSizeScale(size.height),
                    pivot = Offset.Zero,
                ) {
                    this@drawWithContent.drawContent()
                }
            } else {
                drawContent()
            }
        }
        .graphicsLayer { }
}

private fun halfPx(fullPx: Int): Int = (fullPx + 1) / 2

private fun halfSizeScale(fullPx: Float): Float =
    if (fullPx <= 0f) 1f else halfPx(fullPx.toInt()) / fullPx
