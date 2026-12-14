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
    val rawSelectedIdx = if (selectedItem != null) items.indexOf(selectedItem) else -1
    val hasSelection = rawSelectedIdx >= 0
    val selectedIdx = if (hasSelection) rawSelectedIdx else 0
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
                val isCurrent = if (isDragging) idx == activeIdxFloat else (hasSelection && idx == selectedIdx)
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

        if (trackWidthPx > 0 && (hasSelection || isDragging)) {
            val pillWidthDp = with(density) { segWidthPx.toDp() }
            val lensTint = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.26f)
            val refractionAmount by animateDpAsState(
                targetValue = if (isDragging) 28.dp else 18.dp,
                animationSpec = tween(160),
                label = "SegRefractionAmt"
            )
            val domeZoom by animateFloatAsState(
                targetValue = if (isDragging) 0.12f else 0.065f,
                animationSpec = tween(160),
                label = "SegDomeZoom"
            )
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
                        refractionAmountDp = refractionAmount,
                        domeZoom = domeZoom,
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
