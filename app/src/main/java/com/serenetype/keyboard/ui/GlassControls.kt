package com.serenetype.keyboard.ui
import com.serenetype.keyboard.data.*

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.collapseLabel
import com.serenetype.keyboard.data.expandLabel
import androidx.compose.ui.geometry.Offset
import com.serenetype.keyboard.theme.SereneMotion
import com.serenetype.keyboard.theme.liquidGlassBackdropSource
import com.serenetype.keyboard.theme.liquidGlassLens
import com.serenetype.keyboard.theme.rememberLiquidGlassBackdropState
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Unified concentric design system tokens for SereneType Settings:
 * - Level 1 (Outer section cards): 24.dp
 * - Level 2 (Nested rows, previews, inputs): 16.dp (24.dp - 8.dp padding)
 * - Level 3 (Small badges, key tiles): 10.dp
 * - Interactive selectors (Switch, Radio, Checkbox, Segmented Pill): CircleShape (full capsule/circle)
 */
object SereneTokens {
    val RadiusOuter = 24.dp
    val RadiusInner = 16.dp
    val RadiusSmall = 10.dp
    val OuterShape = RoundedCornerShape(RadiusOuter)
    val InnerShape = RoundedCornerShape(RadiusInner)
    val SmallShape = RoundedCornerShape(RadiusSmall)
}

/**
 * Checks the system animator duration scale so settings controls respect Reduce Motion.
 */
@Composable
internal fun rememberReducedMotion(): Boolean {
    val context = androidx.compose.ui.platform.LocalContext.current
    return remember(context) {
        runCatching {
            android.provider.Settings.Global.getFloat(
                context.contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
}

/**
 * Lightweight iOS-inspired Liquid Glass slider:
 * - Crisp frosted track with subtle specular rim.
 * - Glass capsule thumb that gently expands and turns translucent frosted glass while dragging.
 */
@Composable
fun LiquidGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    onValueChangeFinished: () -> Unit = {}
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val isDark = isSystemInDarkTheme()
    val reducedMotion = rememberReducedMotion()
    val sliderBackdropState = rememberLiquidGlassBackdropState()
    var trackWidthPx by remember { mutableIntStateOf(0) }
    var isDragging by remember { mutableStateOf(false) }
    var dragVelX by remember { mutableFloatStateOf(0f) }
    val animDragVelX by animateFloatAsState(
        targetValue = if (isDragging) dragVelX else 0f,
        animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.78f, stiffness = 480f),
        label = "SliderGlassVelX"
    )

    val latestValue by rememberUpdatedState(value)
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestOnFinished by rememberUpdatedState(onValueChangeFinished)

    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    val thumbWidth by animateDpAsState(
        targetValue = if (isDragging) 34.dp else 26.dp,
        animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.92f, stiffness = Spring.StiffnessMedium),
        label = "GlassThumbW"
    )
    val thumbHeight by animateDpAsState(
        targetValue = if (isDragging) 24.dp else 20.dp,
        animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.92f, stiffness = Spring.StiffnessMedium),
        label = "GlassThumbH"
    )
    val thumbFillAlpha by animateFloatAsState(
        targetValue = if (isDragging) 0.06f else 0.86f,
        animationSpec = if (reducedMotion) tween(0) else tween(140),
        label = "GlassThumbAlpha"
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (isDragging) 1.08f else 1f,
        animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.90f, stiffness = Spring.StiffnessMedium),
        label = "GlassThumbScale"
    )

    val thumbWidthPx = with(density) { thumbWidth.toPx() }
    val usablePx = (trackWidthPx - thumbWidthPx).coerceAtLeast(1f)

    val activeColor = MaterialTheme.colorScheme.primary
    val activeTrackBrush = remember(activeColor) {
        Brush.horizontalGradient(listOf(activeColor.copy(alpha = 0.82f), activeColor))
    }
    val trackBg = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val rimBrush = remember {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.85f),
                Color.White.copy(alpha = 0.22f)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .onSizeChanged { trackWidthPx = it.width }
            .pointerInput(valueRange) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val touchSlop = viewConfiguration.touchSlop
                    val baseThumbPx = with(density) { 26.dp.toPx() }
                    fun updateFromX(x: Float) {
                        val curUsable = (size.width - baseThumbPx).coerceAtLeast(1f)
                        val halfThumb = baseThumbPx / 2f
                        val newFrac = ((x - halfThumb) / curUsable).coerceIn(0f, 1f)
                        val newVal = valueRange.start + newFrac * span
                        if ((newFrac == 0f || newFrac == 1f) && newVal != latestValue) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        latestOnChange(newVal)
                    }

                    var horizontalLocked = false
                    var cancelledByVertical = false
                    var lastX = down.position.x

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            lastX = change.position.x
                            if (!change.pressed) {
                                if (!horizontalLocked && !cancelledByVertical) {
                                    updateFromX(lastX)
                                    latestOnFinished()
                                }
                                break
                            }
                            if (!horizontalLocked) {
                                val dx = kotlin.math.abs(change.position.x - down.position.x)
                                val dy = kotlin.math.abs(change.position.y - down.position.y)
                                if (dy > touchSlop && dy > dx) {
                                    cancelledByVertical = true
                                    break
                                }
                                if (dx > touchSlop && dx >= dy) {
                                    horizontalLocked = true
                                    isDragging = true
                                    change.consume()
                                    dragVelX = ((change.position.x - down.position.x) / 14f).coerceIn(-1.4f, 1.4f)
                                    updateFromX(change.position.x)
                                }
                            } else {
                                val stepDx = change.position.x - change.previousPosition.x
                                dragVelX = (dragVelX * 0.55f + (stepDx / 8f).coerceIn(-1.4f, 1.4f) * 0.45f)
                                change.consume()
                                updateFromX(change.position.x)
                            }
                        }
                    } finally {
                        if (horizontalLocked) {
                            isDragging = false
                            dragVelX = 0f
                            latestOnFinished()
                        }
                    }
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .liquidGlassBackdropSource(sliderBackdropState),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(CircleShape)
                    .background(trackBg)
                    .border(0.6.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction.coerceAtLeast(0.02f))
                        .fillMaxHeight()
                        .background(activeTrackBrush, CircleShape)
                )
            }
        }

        val velStretch = (abs(animDragVelX) * 0.12f).coerceIn(0f, 0.20f)
        val thumbOffsetXFloat = fraction * usablePx
        val backdropHeightPx = with(density) { 28.dp.toPx() }
        val thumbHeightPx = with(density) { thumbHeight.toPx() }
        Box(
            modifier = Modifier
                .size(thumbWidth, thumbHeight)
                .graphicsLayer {
                    translationX = thumbOffsetXFloat
                    scaleX = thumbScale * (1f + velStretch)
                    scaleY = thumbScale * (1f - velStretch * 0.45f)
                }
                .shadow(
                    elevation = if (isDragging) 8.dp else 4.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.28f),
                    spotColor = Color.Black.copy(alpha = 0.28f)
                )
                .clip(CircleShape)
                .liquidGlassLens(
                    backdropState = sliderBackdropState,
                    enabled = true,
                    cornerRadiusDp = 16.dp,
                    isDark = isDark,
                    tintColor = Color.White.copy(alpha = thumbFillAlpha),
                    refractionHeightDp = 10.dp,
                    refractionAmountDp = if (isDragging) 30.dp else 16.dp,
                    domeZoom = if (isDragging) 0.14f else 0.055f,
                    dispersion = 0.018f,
                    velocity = Offset(animDragVelX, 0f),
                    backdropOffsetProvider = { Offset(thumbOffsetXFloat, (backdropHeightPx - thumbHeightPx) * 0.5f) },
                )
                .border(1.0.dp, rimBrush, CircleShape)
        )
    }
}

/**
 * Lightweight iOS-inspired Liquid Glass switch with spring thumb stretch.
 */
@Composable
fun LiquidGlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val reducedMotion = rememberReducedMotion()
    val switchBackdropState = rememberLiquidGlassBackdropState()
    var pressed by remember { mutableStateOf(false) }
    val latestChecked by rememberUpdatedState(checked)
    val latestOnCheckedChange by rememberUpdatedState(onCheckedChange)
    val trackColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
        animationSpec = if (reducedMotion) tween(0) else tween(180),
        label = "GlassSwitchTrack"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) (if (pressed) 19.dp else 24.dp) else 3.dp,
        animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.92f, stiffness = 580f),
        label = "GlassSwitchOffset"
    )
    val thumbWidth by animateDpAsState(
        targetValue = if (pressed) 29.dp else 24.dp,
        animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.92f, stiffness = 580f),
        label = "GlassSwitchThumbW"
    )
    val thumbAlpha by animateFloatAsState(
        targetValue = if (pressed) 0.08f else 0.88f,
        animationSpec = if (reducedMotion) tween(0) else tween(120),
        label = "GlassSwitchThumbAlpha"
    )

    val rimBrush = remember {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.85f),
                Color.White.copy(alpha = 0.25f)
            )
        )
    }

    Box(
        modifier = modifier
            .size(width = 51.dp, height = 30.dp)
            .clip(CircleShape)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { latestOnCheckedChange(!latestChecked) }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .liquidGlassBackdropSource(switchBackdropState)
                .background(trackColor, CircleShape)
                .border(0.7.dp, Color.White.copy(alpha = 0.18f), CircleShape)
        )
        val switchDensity = LocalDensity.current
        Box(
            modifier = Modifier
                .size(width = thumbWidth, height = 24.dp)
                .graphicsLayer {
                    translationX = with(switchDensity) { thumbOffset.toPx() }
                }
                .shadow(3.dp, CircleShape)
                .clip(CircleShape)
                .liquidGlassLens(
                    backdropState = switchBackdropState,
                    enabled = true,
                    cornerRadiusDp = 12.dp,
                    isDark = isDark,
                    tintColor = Color.White.copy(alpha = thumbAlpha),
                    refractionHeightDp = 9.dp,
                    refractionAmountDp = if (pressed) 20.dp else 12.dp,
                    domeZoom = if (pressed) 0.11f else 0.05f,
                    dispersion = 0.016f,
                    velocity = Offset(if (pressed) (if (checked) -0.8f else 0.8f) else 0f, 0f),
                    backdropOffsetProvider = {
                        with(switchDensity) { Offset(thumbOffset.toPx(), 3.dp.toPx()) }
                    },
                )
                .border(1.dp, rimBrush, CircleShape)
        )
    }
}

/**
 * iOS-consistent circular multi-select checkmark with PathMeasure stroke-draw animation.
 */
