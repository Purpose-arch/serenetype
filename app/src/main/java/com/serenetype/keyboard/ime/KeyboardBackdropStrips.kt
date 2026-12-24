package com.serenetype.keyboard.ime

import android.content.Context
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.border
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.data.BottomBackdropType
import com.serenetype.keyboard.data.CardBorderMode
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.OneHandedMode
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.KeyboardThemeEngine
import com.serenetype.keyboard.theme.rememberLiquidGlassBackdropModifier

@Composable
internal fun rememberKeyboardCutoutShapes(cardRadiusPx: Float): Pair<Shape, Shape> {
    val bottomFullPath = remember { Path() }
    val bottomCutoutPath = remember { Path() }
    val topFullPath = remember { Path() }
    val topCutoutPath = remember { Path() }
    val backdropShape = remember(cardRadiusPx) {
        if (cardRadiusPx <= 0f) {
            RoundedCornerShape(0.dp)
        } else {
            GenericShape { size, _ ->
                bottomFullPath.rewind()
                bottomFullPath.addRect(Rect(0f, 0f, size.width, size.height))
                bottomCutoutPath.rewind()
                bottomCutoutPath.addRoundRect(
                    RoundRect(
                        left = 0f,
                        top = -cardRadiusPx,
                        right = size.width,
                        bottom = cardRadiusPx,
                        cornerRadius = CornerRadius(cardRadiusPx, cardRadiusPx)
                    )
                )
                op(bottomFullPath, bottomCutoutPath, PathOperation.Difference)
            }
        }
    }
    val topBackdropShape = remember(cardRadiusPx) {
        if (cardRadiusPx <= 0f) {
            RoundedCornerShape(0.dp)
        } else {
            GenericShape { size, _ ->
                topFullPath.rewind()
                topFullPath.addRoundRect(
                    RoundRect(
                        left = 0f,
                        top = 0f,
                        right = size.width,
                        bottom = size.height,
                        topLeftCornerRadius = CornerRadius(cardRadiusPx, cardRadiusPx),
                        topRightCornerRadius = CornerRadius(cardRadiusPx, cardRadiusPx),
                        bottomLeftCornerRadius = CornerRadius.Zero,
                        bottomRightCornerRadius = CornerRadius.Zero
                    )
                )
                topCutoutPath.rewind()
                topCutoutPath.addRoundRect(
                    RoundRect(
                        left = 0f,
                        top = size.height - cardRadiusPx,
                        right = size.width,
                        bottom = size.height + cardRadiusPx,
                        cornerRadius = CornerRadius(cardRadiusPx, cardRadiusPx)
                    )
                )
                op(topFullPath, topCutoutPath, PathOperation.Difference)
            }
        }
    }
    return backdropShape to topBackdropShape
}

@Composable
internal fun rememberKeyboardCardRimBrush(
    cardBorderMode: CardBorderMode,
    livePalette: KeyboardPalette,
    animated: Boolean = false,
): Brush? {
    val shimmerPhase = if (cardBorderMode == CardBorderMode.GLASS_RIM && animated) {
        val transition = rememberInfiniteTransition(label = "CardRimShimmer")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "CardRimHue",
        ).value
    } else 0f

    return remember(
        cardBorderMode,
        animated,
        shimmerPhase,
        livePalette.topSpecularHighlight,
        livePalette.glassRimTop,
        livePalette.glassRimBottom,
        livePalette.glassIridescentTint,
        livePalette.glassBottomCaustic,
    ) {
        if (cardBorderMode != CardBorderMode.GLASS_RIM) return@remember null
        if (animated) {
            val c1 = Color.hsv(shimmerPhase % 360f, 0.55f, 1.0f).copy(alpha = 0.72f)
            val c2 = Color.hsv((shimmerPhase + 110f) % 360f, 0.60f, 1.0f).copy(alpha = 0.54f)
            val c3 = Color.hsv((shimmerPhase + 220f) % 360f, 0.55f, 1.0f).copy(alpha = 0.68f)
            return@remember Brush.linearGradient(
                0.0f to c1,
                0.5f to c2,
                1.0f to c3,
            )
        }
        val topRim = when {
            livePalette.topSpecularHighlight != Color.Transparent -> livePalette.topSpecularHighlight
            livePalette.glassRimTop != Color.Transparent -> livePalette.glassRimTop
            else -> Color.White.copy(alpha = 0.28f)
        }
        val bottomRim = if (livePalette.glassRimBottom != Color.Transparent) {
            livePalette.glassRimBottom
        } else {
            Color.White.copy(alpha = 0.14f)
        }
        if (livePalette.glassIridescentTint != Color.Transparent && livePalette.glassBottomCaustic != Color.Transparent) {
            Brush.linearGradient(
                0.0f to topRim,
                0.32f to livePalette.glassIridescentTint,
                0.68f to bottomRim,
                1.0f to livePalette.glassBottomCaustic,
            )
        } else {
            val midRim = topRim.copy(alpha = topRim.alpha * 0.22f)
            Brush.verticalGradient(
                0.0f to topRim,
                0.28f to midRim,
                0.72f to midRim,
                1.0f to bottomRim
            )
        }
    }
}

@Composable
internal fun BoxScope.KeyboardEdgeBackdropStrips(
    isFloating: Boolean,
    showBottomStrip: Boolean,
    config: KeyboardConfig,
    livePalette: KeyboardPalette,
    cardRadiusPx: Float,
    cardRadiusDp: Float,
    effectiveTopDp: Dp,
    effectiveBottomDp: Dp,
    topBackdropShape: Shape,
    backdropShape: Shape,
) {
    var topStripSize by remember { mutableStateOf(Size.Zero) }
    var bottomStripSize by remember { mutableStateOf(Size.Zero) }
    val stripIsDark = livePalette.keyBackground.luminance() < 0.48f
    val topStripGlassMod = if (config.borderGlassStretchEnabled && config.topBackdropType != BottomBackdropType.NONE) {
        rememberLiquidGlassBackdropModifier(
            enabled = true,
            size = topStripSize,
            cornerRadiusPx = cardRadiusPx,
            blurDp = config.cardBackdropBlurDp.dp,
            shape = topBackdropShape,
            isDark = stripIsDark,
            touchPos = Offset(-1f, -1f),
            touchStrength = 0f,
            thickness = 1.0f,
        )
    } else if (config.cardBackdropBlurDp > 0.5f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(config.cardBackdropBlurDp.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
    } else Modifier
    val bottomStripGlassMod = if (config.borderGlassStretchEnabled && config.bottomBackdropType != BottomBackdropType.NONE) {
        rememberLiquidGlassBackdropModifier(
            enabled = true,
            size = bottomStripSize,
            cornerRadiusPx = cardRadiusPx,
            blurDp = config.cardBackdropBlurDp.dp,
            shape = backdropShape,
            isDark = stripIsDark,
            touchPos = Offset(-1f, -1f),
            touchStrength = 0f,
            thickness = 1.0f,
        )
    } else if (config.cardBackdropBlurDp > 0.5f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(config.cardBackdropBlurDp.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
    } else Modifier

    if (!isFloating && config.topStripEnabled) {
        BackdropLayer(
            backdropType = config.topBackdropType,
            colorArgb = config.topBackdropColorArgb,
            path = config.topBackdropPath,
            palette = livePalette,
            smoothVideoLoop = config.smoothVideoLoop,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(effectiveTopDp + cardRadiusDp.dp)
                .onSizeChanged { topStripSize = Size(it.width.toFloat(), it.height.toFloat()) }
                .clip(topBackdropShape)
                .clipToBounds()
                .then(if (config.topBackdropType != BottomBackdropType.NONE) topStripGlassMod else Modifier)
        )
    }

    if (showBottomStrip) {
        BottomBackdropLayer(
            config = config,
            palette = livePalette,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(effectiveBottomDp + cardRadiusDp.dp)
                .onSizeChanged { bottomStripSize = Size(it.width.toFloat(), it.height.toFloat()) }
                .clip(backdropShape)
                .clipToBounds()
                .then(if (config.bottomBackdropType != BottomBackdropType.NONE) bottomStripGlassMod else Modifier)
        )
    }
}

@Composable
internal fun rememberKeyboardLivePalette(
    config: KeyboardConfig,
    systemDark: Boolean,
    palette: KeyboardPalette,
    uiContext: Context,
    backdropSample: BackdropLightSample,
    onClearBackdropSample: () -> Unit,
): KeyboardPalette {
    LaunchedEffect(config.cardBackdropType) {
        if (config.cardBackdropType == BottomBackdropType.NONE) {
            onClearBackdropSample()
        }
    }
    val useBackdropSampling = config.keyOpacity < 0.99f && backdropSample.isActive
    val animBackdropTint by animateColorAsState(
        targetValue = if (useBackdropSampling) backdropSample.tint else palette.keyBackground,
        animationSpec = tween(360),
        label = "BackdropTint"
    )
    val animBackdropLum by animateFloatAsState(
        targetValue = if (useBackdropSampling) backdropSample.luminance else 0.5f,
        animationSpec = tween(360),
        label = "BackdropLum"
    )
    return if (config.keyOpacity < 0.99f) {
        val effectiveTint = if (useBackdropSampling) animBackdropTint else Color.Transparent
        val effectiveLum = if (useBackdropSampling) animBackdropLum else 0.5f
        remember(config, systemDark, palette, effectiveTint, effectiveLum, useBackdropSampling) {
            KeyboardThemeEngine.resolve(
                context = uiContext,
                config = config,
                isSystemDark = systemDark,
                backdropTint = effectiveTint,
                backdropLuminance = effectiveLum,
                hasBackdropSample = useBackdropSampling,
                preResolvedBase = palette
            )
        }
    } else {
        palette
    }
}

@Immutable
internal data class KeyboardLayoutMetrics(
    val cardRadiusDp: Float,
    val showBottomStrip: Boolean,
    val cardShape: Shape,
    val topPadDp: Float,
    val cardBottomPadDp: Float,
    val topBarExtraSideDp: Float,
    val cardRadiusPx: Float,
    val backdropShape: Shape,
    val topBackdropShape: Shape,
    val effectiveBottomDp: Dp,
    val effectiveTopDp: Dp,
    val floatingBottomRestDp: Float,
    val concentricBottomStartDp: Float,
    val concentricBottomEndDp: Float,
    val concentricTopOuterDp: Float,
)

@Composable
internal fun rememberKeyboardLayoutMetrics(
    config: KeyboardConfig,
    effectiveConfig: KeyboardConfig,
    isFloating: Boolean,
    effectiveOneHandedMode: OneHandedMode,
): KeyboardLayoutMetrics {
    val cardRadiusDp = config.topCornerRadiusDp.coerceAtLeast(0f)
    val showBottomStrip = !config.floatingModeEnabled && config.bottomStripEnabled
    val cardShape = remember(cardRadiusDp, showBottomStrip, isFloating) {
        when {
            cardRadiusDp <= 0f -> RoundedCornerShape(0.dp)
            showBottomStrip || isFloating -> RoundedCornerShape(cardRadiusDp.dp)
            else -> RoundedCornerShape(
                topStart = cardRadiusDp.dp,
                topEnd = cardRadiusDp.dp,
                bottomStart = 0.dp,
                bottomEnd = 0.dp,
            )
        }
    }
    val topPadDp = when {
        cardRadiusDp <= 0f -> 6f
        isFloating -> maxOf(effectiveConfig.sidePaddingDp, 7f)
        else -> maxOf(effectiveConfig.sidePaddingDp, 10f)
    }
    val cardBottomPadDp = if (cardRadiusDp > 0f) maxOf(effectiveConfig.sidePaddingDp, 3f) else 3f
    val topBarExtraSideDp = if (cardRadiusDp > 0f) (topPadDp - effectiveConfig.sidePaddingDp).coerceAtLeast(0f) else 0f
    val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val cardRadiusPx = with(LocalDensity.current) { cardRadiusDp.dp.toPx() }
    val (backdropShape, topBackdropShape) = rememberKeyboardCutoutShapes(cardRadiusPx)
    val effectiveBottomDp = maxOf(config.bottomPaddingDp.dp, navBottomDp + 6.dp)
    val effectiveTopDp = config.topPaddingDp.coerceAtLeast(2f).dp
    val floatingBottomRestDp = (navBottomDp.value + 24f).coerceAtLeast(36f)
    val concentricBottomOuterDp = if (cardRadiusDp > 0f && showBottomStrip && !isFloating) {
        (cardRadiusDp - maxOf(config.sidePaddingDp, cardBottomPadDp)).coerceAtLeast(config.funcCornerRadiusDp)
    } else {
        config.funcCornerRadiusDp
    }
    val concentricBottomStartDp = if (effectiveOneHandedMode != OneHandedMode.RIGHT) concentricBottomOuterDp else config.funcCornerRadiusDp
    val concentricBottomEndDp = if (effectiveOneHandedMode != OneHandedMode.LEFT) concentricBottomOuterDp else config.funcCornerRadiusDp
    val concentricTopOuterDp = if (config.topCornerRadiusDp > 0f) {
        (config.topCornerRadiusDp - topPadDp).coerceAtLeast(config.topBarCornerRadiusDp)
    } else {
        config.topBarCornerRadiusDp
    }
    return KeyboardLayoutMetrics(
        cardRadiusDp = cardRadiusDp,
        showBottomStrip = showBottomStrip,
        cardShape = cardShape,
        topPadDp = topPadDp,
        cardBottomPadDp = cardBottomPadDp,
        topBarExtraSideDp = topBarExtraSideDp,
        cardRadiusPx = cardRadiusPx,
        backdropShape = backdropShape,
        topBackdropShape = topBackdropShape,
        effectiveBottomDp = effectiveBottomDp,
        effectiveTopDp = effectiveTopDp,
        floatingBottomRestDp = floatingBottomRestDp,
        concentricBottomStartDp = concentricBottomStartDp,
        concentricBottomEndDp = concentricBottomEndDp,
        concentricTopOuterDp = concentricTopOuterDp,
    )
}

@Composable
internal fun Modifier.keyboardCardRimBorder(
    cardRimBrush: Brush?,
    showBottomStrip: Boolean,
    isFloating: Boolean,
    cardRadiusPx: Float,
    cardBorderWidthDp: Float,
    cardShape: Shape,
): Modifier {
    if (cardRimBrush == null) return this
    return if (showBottomStrip || isFloating) {
        border(cardBorderWidthDp.coerceIn(0.5f, 3.0f).dp, cardRimBrush, cardShape)
    } else {
        val density = LocalDensity.current
        val rimStrokePx = with(density) { cardBorderWidthDp.coerceIn(0.5f, 3.0f).dp.toPx() }
        val rimPath = remember { Path() }
        val rimStroke = remember(rimStrokePx) { Stroke(width = rimStrokePx, cap = StrokeCap.Butt) }
        drawWithContent {
            drawContent()
            val half = rimStrokePx * 0.5f
            val r = cardRadiusPx.coerceAtMost(minOf(size.width, size.height) * 0.5f)
            rimPath.rewind()
            rimPath.apply {
                moveTo(half, size.height)
                lineTo(half, r)
                if (r > 0.5f) {
                    arcTo(
                        rect = Rect(half, half, r * 2f - half, r * 2f - half),
                        startAngleDegrees = 180f,
                        sweepAngleDegrees = 90f,
                        forceMoveTo = false,
                    )
                } else {
                    lineTo(half, half)
                }
                lineTo(size.width - r, half)
                if (r > 0.5f) {
                    arcTo(
                        rect = Rect(size.width - r * 2f + half, half, size.width - half, r * 2f - half),
                        startAngleDegrees = 270f,
                        sweepAngleDegrees = 90f,
                        forceMoveTo = false,
                    )
                } else {
                    lineTo(size.width - half, half)
                }
                lineTo(size.width - half, size.height)
            }
            drawPath(path = rimPath, brush = cardRimBrush, style = rimStroke)
        }
    }
}

