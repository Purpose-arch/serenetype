package com.serenetype.keyboard.ime

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.Modifier
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.LocalLiquidGlassBackdrop
import com.serenetype.keyboard.theme.liquidGlassLens

/**
 * Builds the specular / prismatic rim brush for Liquid Glass keycaps.
 * When [KeyboardPalette.glassIridescentTint] is active, produces a diagonal
 * iridescent gradient (crisp top-left specular -> ice-cyan shimmer -> subtle mid-tone -> bottom-right caustic).
 */
internal fun buildLiquidGlassRimBrush(palette: KeyboardPalette): Brush {
    val top = if (palette.glassRimTop != Color.Transparent) palette.glassRimTop else palette.keyBorder
    val bot = if (palette.glassRimBottom != Color.Transparent) palette.glassRimBottom else palette.keyBorder
    return if (palette.glassIridescentTint != Color.Transparent && palette.glassBottomCaustic != Color.Transparent) {
        Brush.linearGradient(
            0.0f to top,
            0.34f to palette.glassIridescentTint,
            0.68f to bot,
            1.0f to palette.glassBottomCaustic,
        )
    } else {
        Brush.verticalGradient(listOf(top, bot))
    }
}

/**
 * Builds a multi-stop meniscus dome + bottom caustic sheen brush for Liquid Glass keycaps.
 */
internal fun buildLiquidGlassSheenBrush(palette: KeyboardPalette): Brush? {
    val inner = palette.keyInnerHighlight
    if (inner == Color.Transparent) return null
    return Brush.verticalGradient(
        0.0f to inner.copy(alpha = (inner.alpha * 0.65f).coerceAtMost(0.18f)),
        0.22f to Color.Transparent,
        1.0f to Color.Transparent,
    )
}

/**
 * Draws a crisp 3D keycap shadow lip at [offsetPx] below the key.
 * When [keyBgAlpha] < 0.99f, clips out the key body using [scratchPath]
 * so the shadow never bleeds through or muddies translucent keycaps.
 */
internal fun DrawScope.drawKeyShadowRoundRect(
    shadowColor: Color,
    keyBgAlpha: Float,
    topLeft: Offset,
    size: Size,
    cornerRadius: CornerRadius,
    offsetPx: Float,
    scratchPath: Path,
) {
    if (shadowColor.alpha <= 0.005f) return
    val shadowTopLeft = Offset(topLeft.x, topLeft.y + offsetPx)
    if (keyBgAlpha >= 0.99f) {
        drawRoundRect(
            color = shadowColor,
            topLeft = shadowTopLeft,
            size = size,
            cornerRadius = cornerRadius,
        )
    } else {
        scratchPath.rewind()
        scratchPath.addRoundRect(
            RoundRect(
                left = topLeft.x,
                top = topLeft.y,
                right = topLeft.x + size.width,
                bottom = topLeft.y + size.height,
                cornerRadius = cornerRadius,
            ),
        )
        clipPath(scratchPath, ClipOp.Difference) {
            drawRoundRect(
                color = shadowColor,
                topLeft = shadowTopLeft,
                size = size,
                cornerRadius = cornerRadius,
            )
        }
    }
}

internal fun DrawScope.drawKeyShadowOutline(
    shadowColor: Color,
    keyBgAlpha: Float,
    outline: Outline,
    offsetPx: Float,
    scratchPath: Path,
) {
    if (shadowColor.alpha <= 0.005f) return
    if (keyBgAlpha >= 0.99f) {
        translate(top = offsetPx) {
            drawOutline(outline = outline, color = shadowColor)
        }
    } else {
        scratchPath.rewind()
        scratchPath.addOutline(outline)
        clipPath(scratchPath, ClipOp.Difference) {
            translate(top = offsetPx) {
                drawOutline(outline = outline, color = shadowColor)
            }
        }
    }
}

/**
 * Draws iOS 26 Liquid Glass internal specular sheen + touch-reactive optical bloom
 * for rounded-rect keycaps without allocating per-frame objects.
 */
internal fun DrawScope.drawLiquidGlassKeySheenRoundRect(
    sheenBrush: Brush?,
    innerHighlightColor: Color,
    topLeft: Offset,
    size: Size,
    cornerRadius: CornerRadius,
    isPressed: Boolean = false,
) {
    if (sheenBrush != null) {
        drawRoundRect(
            brush = sheenBrush,
            topLeft = topLeft,
            size = size,
            cornerRadius = cornerRadius,
        )
    }
    if (isPressed && innerHighlightColor != Color.Transparent) {
        drawRoundRect(
            color = innerHighlightColor.copy(alpha = (innerHighlightColor.alpha * 1.45f).coerceAtMost(0.50f)),
            topLeft = topLeft,
            size = size,
            cornerRadius = cornerRadius,
        )
    }
}

/**
 * Draws iOS 26 Liquid Glass internal specular sheen + optional press bloom for arbitrary [Outline].
 */
internal fun DrawScope.drawLiquidGlassKeySheenOutline(
    sheenBrush: Brush?,
    innerHighlightColor: Color,
    outline: Outline,
    isPressed: Boolean = false,
) {
    if (sheenBrush != null) {
        drawOutline(outline = outline, brush = sheenBrush)
    }
    if (isPressed && innerHighlightColor != Color.Transparent) {
        drawOutline(
            outline = outline,
            color = innerHighlightColor.copy(alpha = (innerHighlightColor.alpha * 1.45f).coerceAtMost(0.50f)),
        )
    }
}


/**
 * Unified Liquid Glass surface modifier for panels, cards, pills, and utility buttons
 * so every surface shares the exact same sheen, specular rim, and corner geometry.
 */
@Composable
internal fun Modifier.sereneGlassSurface(
    shape: Shape,
    backgroundColor: Color,
    palette: KeyboardPalette,
    showBorder: Boolean,
    isPressed: Boolean = false,
    cornerRadiusDp: Dp = 14.dp,
): Modifier {
    val rimBrush = buildLiquidGlassRimBrush(palette)
    val sheenBrush = buildLiquidGlassSheenBrush(palette)
    val backdropState = LocalLiquidGlassBackdrop.current
    val isDark = palette.keyBackground.luminance() < 0.48f
    return this
        .clip(shape)
        .then(
            if (backdropState != null) {
                Modifier.liquidGlassLens(
                    backdropState = backdropState,
                    enabled = true,
                    cornerRadiusDp = cornerRadiusDp,
                    isDark = isDark,
                    tintColor = backgroundColor,
                    refractionHeightDp = 12.dp,
                    refractionAmountDp = if (isPressed) 18.dp else 13.dp,
                    domeZoom = if (isPressed) 0.085f else 0.045f,
                    dispersion = 0.015f,
                )
            } else {
                Modifier.drawBehind {
                    val outline = shape.createOutline(size, layoutDirection, this)
                    drawOutline(outline = outline, color = backgroundColor)
                }
            }
        )
        .drawBehind {
            val outline = shape.createOutline(size, layoutDirection, this)
            drawLiquidGlassKeySheenOutline(
                sheenBrush = sheenBrush,
                innerHighlightColor = palette.keyInnerHighlight,
                outline = outline,
                isPressed = isPressed,
            )
        }
        .then(
            if (showBorder && (palette.glassRimTop != Color.Transparent || palette.glassRimBottom != Color.Transparent || palette.keyBorder != Color.Transparent)) {
                Modifier.border(0.75.dp, rimBrush, shape)
            } else Modifier
        )
}
