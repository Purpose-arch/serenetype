package com.serenetype.keyboard.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Global runtime toggle synced from animation/glass settings for Liquid Glass effects. */
object SereneGlassState {
    var enabled: Boolean by mutableStateOf(true)
}

/**
 * Unified Liquid Glass optical tokens (Serene Design Code v2).
 * Restrained dark-theme specular alphas (8-16% White) and crisp light-theme alphas (60-72% White).
 */
object SereneGlassTokens {
    const val SPECULAR_TOP_DEFAULT: Float = 0.08f
    const val SPECULAR_TOP_BUTTON: Float = 0.12f
    const val SPECULAR_TOP_CONTROL: Float = 0.14f

    const val RIM_TOP_ALPHA_DARK: Float = 0.16f
    const val RIM_BOTTOM_ALPHA_DARK: Float = 0.06f
    const val RIM_TOP_ALPHA_LIGHT: Float = 0.72f
    const val RIM_BOTTOM_ALPHA_LIGHT: Float = 0.36f

    val RimWidthDefault: Dp = 0.75.dp
    val BorderWidthRow: Dp = 0.65.dp

    fun rimTop(isDark: Boolean): Color =
        Color.White.copy(alpha = if (isDark) RIM_TOP_ALPHA_DARK else RIM_TOP_ALPHA_LIGHT)

    fun rimBottom(isDark: Boolean): Color =
        Color.White.copy(alpha = if (isDark) RIM_BOTTOM_ALPHA_DARK else RIM_BOTTOM_ALPHA_LIGHT)
}

/**
 * Clean Liquid Glass surface drawn with `drawWithCache` and a curved gradient contour rim
 * (zero straight top hairline artifacts). Falls back to matte when [SereneGlassState.enabled] is false.
 */
fun Modifier.sereneGlass(
    shape: Shape,
    fillColor: Color,
    rimTop: Color,
    rimBottom: Color,
    rimWidth: Dp = SereneGlassTokens.RimWidthDefault,
    specularTopAlpha: Float = SereneGlassTokens.SPECULAR_TOP_DEFAULT,
    enabled: Boolean = SereneGlassState.enabled,
): Modifier = this
    .clip(shape)
    .background(color = fillColor, shape = shape)
    .drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val strokePx = rimWidth.toPx()
        val rimBrush = if (enabled && (rimTop.alpha > 0f || rimBottom.alpha > 0f)) {
            Brush.verticalGradient(colors = listOf(rimTop, rimBottom))
        } else {
            null
        }
        val sheenBrush = if (enabled && specularTopAlpha > 0f) {
            Brush.verticalGradient(
                0f to Color.White.copy(alpha = specularTopAlpha),
                1f to Color.Transparent,
                startY = 0f,
                endY = size.height,
            )
        } else {
            null
        }
        onDrawWithContent {
            drawContent()
            if (sheenBrush != null) {
                drawOutline(outline = outline, brush = sheenBrush)
            }
            if (rimBrush != null) {
                drawOutline(
                    outline = outline,
                    brush = rimBrush,
                    style = Stroke(width = strokePx),
                )
            }
        }
    }

/**
 * Glare-free matte card/row surface without hard `.clip(shape)` so child tactile capsules
 * can grow and rubber-band stretch past the row boundary without clipping.
 */
fun Modifier.sereneRowSurface(
    shape: Shape,
    fillColor: Color,
    borderColor: Color = Color.Transparent,
    borderWidth: Dp = SereneGlassTokens.BorderWidthRow,
): Modifier = this
    .background(color = fillColor, shape = shape)
    .then(
        if (borderColor != Color.Transparent) {
            Modifier.border(borderWidth, borderColor, shape)
        } else {
            Modifier
        },
    )
