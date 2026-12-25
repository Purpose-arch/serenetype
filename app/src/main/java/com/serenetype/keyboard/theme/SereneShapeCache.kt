package com.serenetype.keyboard.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Zero-allocation cached shapes for expressive grouped lists and grids,
 * adapted from PixelPlay's SegmentedItemShape.kt to match SereneType's
 * concentric geometry (24.dp outer, 16.dp inner card, 6.dp inner seam).
 */
object SereneShapeCache {
    val DefaultOuterRadius: Dp = 24.dp
    val CardOuterRadius: Dp = 16.dp
    val DefaultInnerRadius: Dp = 6.dp

    private val outerSingle = RoundedCornerShape(DefaultOuterRadius)
    private val outerTop = RoundedCornerShape(
        topStart = DefaultOuterRadius,
        topEnd = DefaultOuterRadius,
        bottomStart = DefaultInnerRadius,
        bottomEnd = DefaultInnerRadius,
    )
    private val outerBottom = RoundedCornerShape(
        topStart = DefaultInnerRadius,
        topEnd = DefaultInnerRadius,
        bottomStart = DefaultOuterRadius,
        bottomEnd = DefaultOuterRadius,
    )

    private val cardSingle = RoundedCornerShape(CardOuterRadius)
    private val cardTop = RoundedCornerShape(
        topStart = CardOuterRadius,
        topEnd = CardOuterRadius,
        bottomStart = DefaultInnerRadius,
        bottomEnd = DefaultInnerRadius,
    )
    private val cardBottom = RoundedCornerShape(
        topStart = DefaultInnerRadius,
        topEnd = DefaultInnerRadius,
        bottomStart = CardOuterRadius,
        bottomEnd = CardOuterRadius,
    )

    private val middleDefault = RoundedCornerShape(DefaultInnerRadius)

    private val outerGridShapes: Array<RoundedCornerShape> = Array(16) { mask ->
        RoundedCornerShape(
            topStart = if (mask and 1 != 0) DefaultOuterRadius else DefaultInnerRadius,
            topEnd = if (mask and 2 != 0) DefaultOuterRadius else DefaultInnerRadius,
            bottomStart = if (mask and 4 != 0) DefaultOuterRadius else DefaultInnerRadius,
            bottomEnd = if (mask and 8 != 0) DefaultOuterRadius else DefaultInnerRadius,
        )
    }

    private val cardGridShapes: Array<RoundedCornerShape> = Array(16) { mask ->
        RoundedCornerShape(
            topStart = if (mask and 1 != 0) CardOuterRadius else DefaultInnerRadius,
            topEnd = if (mask and 2 != 0) CardOuterRadius else DefaultInnerRadius,
            bottomStart = if (mask and 4 != 0) CardOuterRadius else DefaultInnerRadius,
            bottomEnd = if (mask and 8 != 0) CardOuterRadius else DefaultInnerRadius,
        )
    }

    fun listShape(
        index: Int,
        count: Int,
        outerRadius: Dp = DefaultOuterRadius,
        innerRadius: Dp = DefaultInnerRadius,
    ): Shape {
        val usesDefaultInner = innerRadius == DefaultInnerRadius
        if (count <= 1) {
            return when (outerRadius) {
                DefaultOuterRadius -> outerSingle
                CardOuterRadius -> cardSingle
                else -> RoundedCornerShape(outerRadius)
            }
        }
        return when {
            index == 0 -> when {
                usesDefaultInner && outerRadius == DefaultOuterRadius -> outerTop
                usesDefaultInner && outerRadius == CardOuterRadius -> cardTop
                else -> RoundedCornerShape(
                    topStart = outerRadius,
                    topEnd = outerRadius,
                    bottomStart = innerRadius,
                    bottomEnd = innerRadius,
                )
            }
            index == count - 1 -> when {
                usesDefaultInner && outerRadius == DefaultOuterRadius -> outerBottom
                usesDefaultInner && outerRadius == CardOuterRadius -> cardBottom
                else -> RoundedCornerShape(
                    topStart = innerRadius,
                    topEnd = innerRadius,
                    bottomStart = outerRadius,
                    bottomEnd = outerRadius,
                )
            }
            usesDefaultInner -> middleDefault
            else -> RoundedCornerShape(innerRadius)
        }
    }

    /**
     * Bitmask-cached shape for a [columns]-wide grid so only the rectangle's
     * outer corners use [outerRadius] and interior seams use [innerRadius].
     */
    fun gridShape(
        index: Int,
        count: Int,
        columns: Int,
        outerRadius: Dp = CardOuterRadius,
        innerRadius: Dp = DefaultInnerRadius,
    ): RoundedCornerShape {
        if (count <= 1 || columns <= 0) {
            return when (outerRadius) {
                CardOuterRadius -> cardSingle
                DefaultOuterRadius -> outerSingle
                else -> RoundedCornerShape(outerRadius)
            }
        }
        val column = index % columns
        val isTop = index < columns
        val isBottom = index + columns >= count
        val isLeft = column == 0
        val isRight = column == columns - 1

        if (innerRadius == DefaultInnerRadius) {
            val mask = (if (isTop && isLeft) 1 else 0) or
                (if (isTop && isRight) 2 else 0) or
                (if (isBottom && isLeft) 4 else 0) or
                (if (isBottom && isRight) 8 else 0)
            if (outerRadius == CardOuterRadius) return cardGridShapes[mask]
            if (outerRadius == DefaultOuterRadius) return outerGridShapes[mask]
        }
        return RoundedCornerShape(
            topStart = if (isTop && isLeft) outerRadius else innerRadius,
            topEnd = if (isTop && isRight) outerRadius else innerRadius,
            bottomStart = if (isBottom && isLeft) outerRadius else innerRadius,
            bottomEnd = if (isBottom && isRight) outerRadius else innerRadius,
        )
    }
}

/**
 * Clips non-uniform rounded corners on API < 33 where RenderNode outline clipping
 * drops uneven corners. On API 33+, leaves the native outline clip untouched so
 * trailing corners are never squared by a second clip pass.
 */
fun Modifier.clipCardCornersFallback(shape: Shape): Modifier =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        this
    } else {
        drawWithCache {
            val path = Path().apply {
                addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache))
            }
            onDrawWithContent {
                clipPath(path) { this@onDrawWithContent.drawContent() }
            }
        }
    }
