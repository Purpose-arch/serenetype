package com.serenetype.keyboard.ime

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate

/**
 * Draws a crisp 3D keycap shadow lip at [offsetPx] below the key.
 * When [isTranslucent] is true (e.g. Frosted Blur or alpha < 1f), clips out the key body
 * using [scratchPath] so the shadow never bleeds through or muddies translucent keycaps.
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
