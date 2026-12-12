package com.serenetype.keyboard.ui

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
    val sliderBackdropState = rememberLiquidGlassBackdropState()
    var trackWidthPx by remember { mutableIntStateOf(0) }
    var isDragging by remember { mutableStateOf(false) }
    var dragVelX by remember { mutableFloatStateOf(0f) }
    val animDragVelX by animateFloatAsState(
        targetValue = if (isDragging) dragVelX else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 480f),
        label = "SliderGlassVelX"
    )

    val latestValue by rememberUpdatedState(value)
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestOnFinished by rememberUpdatedState(onValueChangeFinished)

    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    val thumbWidth by animateDpAsState(
        targetValue = if (isDragging) 34.dp else 26.dp,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow),
        label = "GlassThumbW"
    )
    val thumbHeight by animateDpAsState(
        targetValue = if (isDragging) 24.dp else 20.dp,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow),
        label = "GlassThumbH"
    )
    val thumbFillAlpha by animateFloatAsState(
        targetValue = if (isDragging) 0.06f else 0.86f,
        animationSpec = tween(140),
        label = "GlassThumbAlpha"
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (isDragging) 1.08f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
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
    val switchBackdropState = rememberLiquidGlassBackdropState()
    var pressed by remember { mutableStateOf(false) }
    val latestChecked by rememberUpdatedState(checked)
    val latestOnCheckedChange by rememberUpdatedState(onCheckedChange)
    val trackColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
        animationSpec = tween(180),
        label = "GlassSwitchTrack"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) (if (pressed) 19.dp else 24.dp) else 3.dp,
        animationSpec = spring(dampingRatio = 0.92f, stiffness = 580f),
        label = "GlassSwitchOffset"
    )
    val thumbWidth by animateDpAsState(
        targetValue = if (pressed) 29.dp else 24.dp,
        animationSpec = spring(dampingRatio = 0.92f, stiffness = 580f),
        label = "GlassSwitchThumbW"
    )
    val thumbAlpha by animateFloatAsState(
        targetValue = if (pressed) 0.08f else 0.88f,
        animationSpec = tween(120),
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
@Composable
fun LiquidGlassCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var pressed by remember { mutableStateOf(false) }
    val latestChecked by rememberUpdatedState(checked)
    val latestOnCheckedChange by rememberUpdatedState(onCheckedChange)
    val bg by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(180),
        label = "GlassCheckBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) Color.White.copy(alpha = 0.42f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
        animationSpec = tween(180),
        label = "GlassCheckBorder"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "GlassCheckPress"
    )
    val popScale = remember { Animatable(1f) }
    val checkProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(durationMillis = if (checked) 210 else 130, easing = FastOutSlowInEasing),
        label = "GlassCheckPath"
    )

    var firstRender by remember { mutableStateOf(true) }
    LaunchedEffect(checked) {
        if (firstRender) {
            firstRender = false
            return@LaunchedEffect
        }
        if (checked) {
            popScale.snapTo(0.88f)
            popScale.animateTo(1f, spring(dampingRatio = 0.52f, stiffness = 480f))
        }
    }

    val checkTint = MaterialTheme.colorScheme.onPrimary
    val srcPath = remember { Path() }
    val dstPath = remember { Path() }
    val pathMeasure = remember { PathMeasure() }

    Box(
        modifier = modifier
            .size(24.dp)
            .graphicsLayer {
                val s = pressScale * popScale.value
                scaleX = s
                scaleY = s
            }
            .then(
                if (checked) Modifier.shadow(2.dp, CircleShape, ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f))
                else Modifier
            )
            .clip(CircleShape)
            .background(bg)
            .border(1.5.dp, borderColor, CircleShape)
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
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val p = checkProgress
            if (p > 0.01f) {
                val w = size.width
                val h = size.height
                srcPath.rewind()
                srcPath.moveTo(w * 0.28f, h * 0.52f)
                srcPath.lineTo(w * 0.44f, h * 0.68f)
                srcPath.lineTo(w * 0.73f, h * 0.35f)

                dstPath.rewind()
                pathMeasure.setPath(srcPath, false)
                pathMeasure.getSegment(0f, pathMeasure.length * p, dstPath, true)

                drawPath(
                    path = dstPath,
                    color = checkTint,
                    style = Stroke(
                        width = (w / 24f) * 2.2f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
    }
}

/**
 * iOS-consistent circular radio button with smooth spring dot & subtle orb pulse.
 */
@Composable
fun LiquidGlassRadioButton(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pressed by remember { mutableStateOf(false) }
    val latestOnClick by rememberUpdatedState(onClick)
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(180),
        label = "GlassRadioBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) Color.White.copy(alpha = 0.42f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
        animationSpec = tween(180),
        label = "GlassRadioBorder"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "GlassRadioPress"
    )
    val popScale = remember { Animatable(1f) }
    val dotScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.54f, stiffness = 440f),
        label = "GlassRadioDot"
    )

    var firstRender by remember { mutableStateOf(true) }
    LaunchedEffect(selected) {
        if (firstRender) {
            firstRender = false
            return@LaunchedEffect
        }
        if (selected) {
            popScale.snapTo(0.88f)
            popScale.animateTo(1f, spring(dampingRatio = 0.54f, stiffness = 460f))
        }
    }

    Box(
        modifier = modifier
            .size(24.dp)
            .graphicsLayer {
                val s = pressScale * popScale.value
                scaleX = s
                scaleY = s
            }
            .then(
                if (selected) Modifier.shadow(2.dp, CircleShape, ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f))
                else Modifier
            )
            .clip(CircleShape)
            .background(bg)
            .border(1.5.dp, borderColor, CircleShape)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { latestOnClick() }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .graphicsLayer {
                    scaleX = dotScale
                    scaleY = dotScale
                    alpha = dotScale.coerceIn(0f, 1f)
                }
                .shadow(1.5.dp, CircleShape)
                .background(Color.White.copy(alpha = 0.96f), CircleShape)
        )
    }
}

/**
 * iOS-inspired capsule segmented control with a sliding frosted-glass pill:
 * - Full capsule geometry (CircleShape) matching iOS segmented controls.
 * - Supports tap AND smooth finger drag across segments with haptic detents.
 * - Uses graphicsLayer translation + single-pass gradient (zero RenderEffect blur stalls).
 */
@Composable
fun <T> LiquidGlassSegmentedRow(
    items: List<T>,
    selectedItem: T?,
    labelProvider: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val isDark = isSystemInDarkTheme()

    val count = items.size
    val selectedIdx = items.indexOf(selectedItem).coerceIn(0, count - 1)
    var trackWidthPx by remember { mutableIntStateOf(0) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(selectedIdx.toFloat()) }

    val latestItems by rememberUpdatedState(items)
    val latestOnSelect by rememberUpdatedState(onSelect)

    val padPx = with(density) { 3.dp.toPx() }
    val innerWidthPx = (trackWidthPx - padPx * 2f).coerceAtLeast(1f)
    val segWidthPx = innerWidthPx / count.toFloat()

    val segBackdropState = rememberLiquidGlassBackdropState()
    val segAnim = remember { Animatable(selectedIdx.toFloat()) }
    var dragVelX by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isDragging, dragFraction, selectedIdx) {
        if (isDragging) {
            val prev = segAnim.value
            segAnim.snapTo(dragFraction)
            dragVelX = (dragVelX * 0.5f + ((dragFraction - prev) * 14f).coerceIn(-1.5f, 1.5f) * 0.5f)
        } else {
            dragVelX = 0f
            segAnim.animateTo(
                targetValue = selectedIdx.toFloat(),
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 460f)
            )
        }
    }
    val animatedIndex = segAnim.value
    val segVelocity = if (isDragging) dragVelX else (segAnim.velocity / 9f).coerceIn(-1.5f, 1.5f)
    val segStretch = (abs(segVelocity) * 0.11f).coerceIn(0f, 0.18f)
    val pillScale by animateFloatAsState(
        targetValue = if (isDragging) 1.10f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 340f),
        label = "FrostedSegScale"
    )

    val trackBg = if (isDark) Color.Black.copy(alpha = 0.28f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val pillBrush = remember(isDark, isDragging) {
        if (isDark) {
            Brush.verticalGradient(
                listOf(
                    Color(0xFF434754).copy(alpha = if (isDragging) 0.86f else 0.96f),
                    Color(0xFF2B2E37).copy(alpha = if (isDragging) 0.82f else 0.94f)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (isDragging) 0.88f else 0.97f),
                    Color(0xFFF1F2F6).copy(alpha = if (isDragging) 0.84f else 0.95f)
                )
            )
        }
    }
    val pillRim = remember(isDark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (isDark) 0.36f else 0.92f),
                Color.White.copy(alpha = if (isDark) 0.08f else 0.25f)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .onSizeChanged { trackWidthPx = it.width }
            .pointerInput(count) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val curInner = (size.width - padPx * 2f).coerceAtLeast(1f)
                    val curSegW = curInner / count.toFloat()
                    val downX = down.position.x
                    val downY = down.position.y
                    val touchSlop = viewConfiguration.touchSlop
                    var startedDrag = false
                    var cancelledByScroll = false
                    var lastHapticIdx = ((downX - padPx) / curSegW).toInt().coerceIn(0, count - 1)

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (!cancelledByScroll && !change.isConsumed) {
                                    change.consume()
                                    val chosenIdx = ((change.position.x - padPx) / curSegW)
                                        .toInt()
                                        .coerceIn(0, count - 1)
                                    latestOnSelect(latestItems[chosenIdx])
                                }
                                break
                            }
                            if (change.isConsumed) {
                                cancelledByScroll = true
                                break
                            }
                            val dx = change.position.x - downX
                            val dy = change.position.y - downY
                            if (!startedDrag) {
                                if (abs(dy) > touchSlop && abs(dy) > abs(dx)) {
                                    cancelledByScroll = true
                                    break
                                }
                                if (abs(dx) > touchSlop) {
                                    startedDrag = true
                                    isDragging = true
                                }
                            }
                            if (startedDrag) {
                                change.consume()
                                dragFraction = ((change.position.x - padPx - curSegW * 0.5f) / curSegW)
                                    .coerceIn(0f, (count - 1).toFloat())
                                val hoveredIdx = ((change.position.x - padPx) / curSegW).toInt().coerceIn(0, count - 1)
                                if (hoveredIdx != lastHapticIdx) {
                                    lastHapticIdx = hoveredIdx
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        }
                    } finally {
                        isDragging = false
                    }
                }
            }
            .padding(3.dp)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(CircleShape)
                .background(trackBg)
                .border(0.7.dp, Color.White.copy(alpha = if (isDark) 0.10f else 0.24f), CircleShape)
        )
        val activeIdxFloat = if (isDragging) dragFraction.roundToInt().coerceIn(0, count - 1) else selectedIdx
        Row(
            modifier = Modifier
                .fillMaxSize()
                .liquidGlassBackdropSource(segBackdropState),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { idx, item ->
                val isCurrent = idx == activeIdxFloat
                val textColor by animateColorAsState(
                    targetValue = if (isCurrent) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(140),
                    label = "SegTextColor"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    AutoShrinkSingleLineText(
                        text = labelProvider(item),
                        color = textColor,
                        maxFontSize = if (count >= 4) 11.sp else 12.sp,
                        minFontSize = 8.sp,
                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }

        if (trackWidthPx > 0) {
            val pillWidthDp = with(density) { segWidthPx.toDp() }
            val lensTint = if (isDragging || abs(segVelocity) > 0.08f) {
                if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.10f)
            } else {
                if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.26f)
            }
            Box(
                modifier = Modifier
                    .width(pillWidthDp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = animatedIndex * segWidthPx
                        scaleX = pillScale * (1f + segStretch)
                        scaleY = pillScale * (1f - segStretch * 0.45f)
                    }
                    .shadow(
                        elevation = if (isDragging) 6.dp else 2.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = 0.22f),
                        spotColor = Color.Black.copy(alpha = 0.22f)
                    )
                    .clip(CircleShape)
                    .liquidGlassLens(
                        backdropState = segBackdropState,
                        enabled = true,
                        cornerRadiusDp = 20.dp,
                        isDark = isDark,
                        tintColor = lensTint,
                        refractionHeightDp = 12.dp,
                        refractionAmountDp = if (isDragging || abs(segVelocity) > 0.08f) 32.dp else 18.dp,
                        domeZoom = if (isDragging) 0.13f else 0.065f,
                        dispersion = 0.018f,
                        velocity = Offset(segVelocity, 0f),
                        backdropOffsetProvider = { Offset(animatedIndex * segWidthPx, 0f) },
                    )
                    .border(0.9.dp, pillRim, CircleShape)
            )
        }
    }
}

/**
 * Collapsible card for slider-heavy sections so accidental swipes during scrolling don't alter values.
 */
@Composable
fun ExpandableGlassSection(
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "ExpandChevron"
    )

    Surface(
        shape = SereneTokens.OuterShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, fontWeight = FontWeight.Medium)
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (expanded) LocalAppStrings.current.collapseLabel() else LocalAppStrings.current.expandLabel(),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.graphicsLayer { rotationZ = chevronRotation }
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(SereneMotion.AppleResize) + fadeIn(tween(170, easing = SereneMotion.AppleEase)),
                exit = shrinkVertically(SereneMotion.AppleResize) + fadeOut(tween(120, easing = SereneMotion.AppleEase))
            ) {
                Column {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        content = content
                    )
                }
            }
        }
    }
}

@Composable
fun GlassSheetDragHandle(modifier: Modifier = Modifier) {
    val isDark = isSystemInDarkTheme()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(48.dp)
                .height(4.5.dp)
                .clip(CircleShape)
                .background(
                    if (isDark) Color.White.copy(alpha = 0.28f)
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                )
        )
    }
}

@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 6,
    isError: Boolean = false,
    shape: Shape = SereneTokens.InnerShape,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
) {
    val isDark = isSystemInDarkTheme()
    var focused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        targetValue = when {
            isError -> MaterialTheme.colorScheme.error
            focused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)
            isDark -> Color.White.copy(alpha = 0.14f)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        },
        animationSpec = tween(140),
        label = "GlassFieldBorder"
    )
    val bgColor = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(bgColor)
                .border(if (focused || isError) 1.2.dp else 0.85.dp, borderColor, shape)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty() && !placeholder.isNullOrBlank()) {
                Text(
                    text = placeholder,
                    style = textStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                minLines = minLines,
                maxLines = maxLines,
                textStyle = textStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused }
            )
        }
    }
}

@Composable
fun AutoShrinkSingleLineText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    maxFontSize: TextUnit = 14.sp,
    minFontSize: TextUnit = 8.5.sp,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    textAlign: TextAlign? = null,
) {
    var fontSize by remember(text, maxFontSize) { mutableStateOf(maxFontSize) }
    var readyToDraw by remember(text, maxFontSize) { mutableStateOf(false) }

    Text(
        text = text,
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        textAlign = textAlign,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { result ->
            if (result.hasVisualOverflow && fontSize > minFontSize) {
                fontSize = (fontSize.value * 0.90f).coerceAtLeast(minFontSize.value).sp
            } else {
                readyToDraw = true
            }
        },
        modifier = modifier.drawWithContent {
            if (readyToDraw) drawContent()
        }
    )
}

@Composable
fun LiquidGlassPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    compact: Boolean = false,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    shape: Shape = CircleShape,
) {
    val isDark = isSystemInDarkTheme()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.95f else 1f,
        animationSpec = SereneMotion.PressSpring,
        label = "GlassPillScale"
    )
    val rimColor = if (isDark) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .clip(shape)
            .background(containerColor)
            .border(0.8.dp, rimColor, shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
            .padding(
                horizontal = if (compact) 11.dp else 16.dp,
                vertical = if (compact) 5.dp else 10.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        AutoShrinkSingleLineText(
            text = text,
            color = contentColor,
            maxFontSize = if (compact) 12.sp else 14.sp,
            minFontSize = 8.5.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun GlassDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    content: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    confirmButton: @Composable () -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val rimBrush = remember(isDark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (isDark) 0.22f else 0.70f),
                Color.White.copy(alpha = if (isDark) 0.05f else 0.15f)
            )
        )
    }
    Dialog(onDismissRequest = onDismissRequest) {
        Surface(
            shape = SereneTokens.OuterShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp,
            shadowElevation = 18.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(0.9.dp, rimBrush, SereneTokens.OuterShape)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                title()
                content()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (dismissButton != null) {
                        dismissButton()
                    }
                    confirmButton()
                }
            }
        }
    }
}
