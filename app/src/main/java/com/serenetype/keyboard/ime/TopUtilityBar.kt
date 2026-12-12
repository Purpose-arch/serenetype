package com.serenetype.keyboard.ime

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.data.AnimationPreset
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.clipEmptyLabel
import com.serenetype.keyboard.data.clipSearchHint
import com.serenetype.keyboard.data.topBarCloseSearchDesc
import com.serenetype.keyboard.data.topBarDismissDesc
import com.serenetype.keyboard.data.topBarSearchLabel
import com.serenetype.keyboard.data.topBarPastePasswordLabel
import com.serenetype.keyboard.data.topBarSensitiveDesc
import androidx.compose.ui.graphics.luminance
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.LocalLiquidGlassBackdrop
import com.serenetype.keyboard.theme.liquidGlassLens
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun TopUtilityBar(
    buttons: List<String>,
    activeLayer: KeyboardLayer,
    config: KeyboardConfig,
    palette: KeyboardPalette,
    isSplitActive: Boolean = false,
    isOneHandedActive: Boolean = false,
    concentricOuterDp: Float = config.topBarCornerRadiusDp,
    modifier: Modifier = Modifier,
    canTriggerAction: (Long) -> Boolean = { true },
    onButtonClick: (String) -> Unit
) {
    val latestOnButtonClick by rememberUpdatedState(onButtonClick)
    val latestCanTrigger by rememberUpdatedState(canTriggerAction)
    var confirmedId by remember { mutableStateOf<String?>(null) }
    var confirmTick by remember { mutableIntStateOf(0) }
    var pulseId by remember { mutableStateOf<String?>(null) }
    var pulseTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(confirmTick) {
        if (confirmedId != null) {
            delay(600L)
            confirmedId = null
        }
    }

    LaunchedEffect(pulseTick) {
        if (pulseId != null) {
            delay(220L)
            pulseId = null
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp),
        horizontalArrangement = Arrangement.spacedBy(config.horizontalGapDp.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        buttons.forEachIndexed { idx, id ->
            key(id) {
            val isFirst = idx == 0
            val isLast = idx == buttons.lastIndex
            val selected = (id == "EMOJI" && activeLayer == KeyboardLayer.EMOJI) ||
                (id == "CLIPBOARD" && activeLayer == KeyboardLayer.CLIPBOARD) ||
                (id == "TEXT_EDIT" && activeLayer == KeyboardLayer.TEXT_EDIT) ||
                (id == "FLOATING" && config.floatingModeEnabled) ||
                (id == "SPLIT" && isSplitActive) ||
                (id == "ONE_HANDED" && isOneHandedActive)
            val isConfirmed = confirmedId == id
            val isPulsing = pulseId == id
            val supportsConfirm = id == "COPY" || id == "PASTE" || id == "CUT"
            val supportsPulse = id == "UNDO" || id == "REDO" || id == "SELECT_ALL"

            val icon: ImageVector = KeyboardIcons.topBarIcon(id)

            val animEnabled = config.animPreset != AnimationPreset.OFF
            var pressed by remember { mutableStateOf(false) }
            val scale by animateFloatAsState(
                targetValue = if (pressed) 0.92f else 1f,
                animationSpec = if (animEnabled) spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh) else tween(0),
                label = "TopBtnScale"
            )
            val baseR = config.topBarCornerRadiusDp
            val shape = remember(baseR, concentricOuterDp, isFirst, isLast) {
                RoundedCornerShape(
                    topStart = (if (isFirst) concentricOuterDp else baseR).dp,
                    topEnd = (if (isLast) concentricOuterDp else baseR).dp,
                    bottomStart = baseR.dp,
                    bottomEnd = baseR.dp
                )
            }
            val bg by animateColorAsState(
                targetValue = when {
                    selected -> palette.accent
                    pressed -> palette.funcKeyPressedBackground
                    else -> palette.funcKeyBackground
                },
                animationSpec = if (animEnabled) tween(80) else tween(0),
                label = "TopBtnBg"
            )

            val iconAlpha by animateFloatAsState(
                targetValue = if (isConfirmed) 0f else 1f,
                animationSpec = tween(130),
                label = "TopBtnIconAlpha"
            )
            val iconScale by animateFloatAsState(
                targetValue = when {
                    isConfirmed -> 0.72f
                    isPulsing && id == "SELECT_ALL" -> 1.18f
                    else -> 1f
                },
                animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
                label = "TopBtnIconScale"
            )
            val iconRotation by animateFloatAsState(
                targetValue = when { isPulsing && id == "UNDO" -> -28f; isPulsing && id == "REDO" -> 28f; else -> 0f },
                animationSpec = spring(dampingRatio = 0.60f, stiffness = Spring.StiffnessMedium),
                label = "TopBtnIconRot"
            )
            val iconTint by animateColorAsState(
                targetValue = when {
                    selected -> palette.accentText
                    isPulsing -> palette.accent
                    else -> palette.keyText
                },
                animationSpec = tween(120),
                label = "TopBtnIconTint"
            )

            val shadowOffsetPx = with(LocalDensity.current) { 1.5.dp.toPx() }
            val shadowScratchPath = remember { Path() }
            val sheenBrush = remember(palette.keyInnerHighlight, palette.glassBottomCaustic) {
                buildLiquidGlassSheenBrush(palette)
            }
            val backdropState = LocalLiquidGlassBackdrop.current
            val useRealGlass = config.realLiquidGlassEnabled && backdropState != null
            val glassIsDark = palette.keyBackground.luminance() < 0.48f
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .graphicsLayer { scaleX = scale; scaleY = scale }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (useRealGlass) {
                                Modifier
                                    .clip(shape)
                                    .liquidGlassLens(
                                        backdropState = backdropState,
                                        enabled = true,
                                        cornerRadiusDp = baseR.dp,
                                        isDark = glassIsDark,
                                        tintColor = bg,
                                        refractionHeightDp = 11.dp,
                                        refractionAmountDp = if (pressed) 22.dp else 16.dp,
                                        domeZoom = if (pressed) 0.085f else 0.045f,
                                        dispersion = 0.015f,
                                    )
                            } else Modifier
                        )
                        .drawBehind {
                            val outline = shape.createOutline(size, layoutDirection, this)
                            if (config.showKeyShadow) {
                                drawKeyShadowOutline(
                                    shadowColor = palette.keyShadow,
                                    keyBgAlpha = bg.alpha,
                                    outline = outline,
                                    offsetPx = shadowOffsetPx,
                                    scratchPath = shadowScratchPath,
                                )
                            }
                            if (!useRealGlass) drawOutline(outline = outline, color = bg)
                            drawLiquidGlassKeySheenOutline(
                                sheenBrush = sheenBrush,
                                innerHighlightColor = palette.keyInnerHighlight,
                                outline = outline,
                                isPressed = pressed,
                            )
                        }
                        .then(
                            if ((config.showKeyBorder || config.glassSpecularRim) && palette.keyBorder != Color.Transparent) {
                                val rimBrush = remember(
                                    config.glassSpecularRim, palette.glassRimTop, palette.glassRimBottom,
                                    palette.keyBorder, palette.glassIridescentTint, palette.glassBottomCaustic,
                                ) {
                                    if (config.glassSpecularRim) buildLiquidGlassRimBrush(palette)
                                    else Brush.verticalGradient(listOf(palette.keyBorder, palette.keyBorder))
                                }
                                Modifier.border(0.85.dp, rimBrush, shape)
                            } else Modifier
                        )
                        .drawWithContent {
                            if (config.keySnowCapsEnabled) {
                                KeySnowCapRenderer.drawSnowCap(
                                    drawScope = this,
                                    width = size.width,
                                    height = size.height,
                                    topLeftRadiusPx = (if (isFirst) concentricOuterDp else baseR).dp.toPx(),
                                    topRightRadiusPx = (if (isLast) concentricOuterDp else baseR).dp.toPx(),
                                    seed = id.hashCode(),
                                    isDarkKey = glassIsDark,
                                )
                            }
                            drawContent()
                        }
                        .pointerInput(id) {
                            val touchSlop = viewConfiguration.touchSlop
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val downTimeMs = android.os.SystemClock.uptimeMillis()
                                val downPos = down.position
                                if (!latestCanTrigger(downTimeMs)) {
                                    waitForUpOrCancellation()
                                    return@awaitEachGesture
                                }
                                pressed = true
                                var cancelled = false
                                var upInside = false
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        val pos = change.position
                                        val movedTooFar = (pos - downPos).getDistance() > touchSlop
                                        val inBounds = pos.x in 0f..size.width.toFloat() &&
                                            pos.y in 0f..size.height.toFloat()
                                        if (!change.pressed) {
                                            upInside = !cancelled && !movedTooFar && inBounds && !change.isConsumed
                                            break
                                        }
                                        if (movedTooFar || !inBounds) {
                                            cancelled = true
                                            pressed = false
                                        }
                                    }
                                } finally {
                                    pressed = false
                                }
                                if (upInside && latestCanTrigger(downTimeMs)) {
                                    latestOnButtonClick(id)
                                    if (supportsConfirm) {
                                        confirmedId = id
                                        confirmTick++
                                    } else if (supportsPulse) {
                                        pulseId = id
                                        pulseTick++
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = id.lowercase(),
                        tint = iconTint,
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer {
                                alpha = iconAlpha
                                scaleX = iconScale
                                scaleY = iconScale
                                rotationZ = iconRotation
                            }
                    )
                    if (supportsConfirm) {
                        AnimatedCheckCircle(
                            visible = isConfirmed,
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                }
            }
            }
        }
    }
}

@Composable
private fun AnimatedCheckCircle(
    visible: Boolean,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val circleProgress = remember { androidx.compose.animation.core.Animatable(0f) }
    val checkProgress = remember { androidx.compose.animation.core.Animatable(0f) }
    val overallAlpha = remember { androidx.compose.animation.core.Animatable(0f) }
    val overallScale = remember { androidx.compose.animation.core.Animatable(0.85f) }

    LaunchedEffect(visible) {
        if (visible) {
            circleProgress.snapTo(0f)
            checkProgress.snapTo(0f)
            overallAlpha.snapTo(1f)
            overallScale.snapTo(0.85f)
            kotlinx.coroutines.coroutineScope {
                launch { overallScale.animateTo(1f, tween(170, easing = FastOutSlowInEasing)) }
                circleProgress.animateTo(1f, tween(170, easing = FastOutSlowInEasing))
            }
            checkProgress.animateTo(1f, tween(160, easing = FastOutSlowInEasing))
        } else {
            kotlinx.coroutines.coroutineScope {
                launch { overallScale.animateTo(0.85f, tween(140, easing = FastOutSlowInEasing)) }
                overallAlpha.animateTo(0f, tween(140))
            }
            circleProgress.snapTo(0f)
            checkProgress.snapTo(0f)
        }
    }

    val checkSrcPath = remember { Path() }
    val checkDstPath = remember { Path() }
    val pathMeasure = remember { PathMeasure() }

    Canvas(
        modifier = modifier.graphicsLayer {
            alpha = overallAlpha.value
            scaleX = overallScale.value
            scaleY = overallScale.value
        }
    ) {
        val strokePx = (size.minDimension / 24f) * 2.35f
        val inset = strokePx * 1.4f
        val arcSize = size.minDimension - inset * 2f

        val cp = circleProgress.value
        if (cp > 0f) {
            drawArc(
                color = tint,
                startAngle = -90f,
                sweepAngle = 360f * cp,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = androidx.compose.ui.geometry.Size(arcSize, arcSize),
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        val kp = checkProgress.value
        if (kp > 0f) {
            val w = size.width
            val h = size.height
            checkSrcPath.rewind()
            checkSrcPath.moveTo(w * 0.33f, h * 0.51f)
            checkSrcPath.lineTo(w * 0.45f, h * 0.63f)
            checkSrcPath.lineTo(w * 0.68f, h * 0.39f)

            checkDstPath.rewind()
            pathMeasure.setPath(checkSrcPath, false)
            pathMeasure.getSegment(0f, pathMeasure.length * kp, checkDstPath, true)

            drawPath(
                path = checkDstPath,
                color = tint,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}


@Composable
internal fun CompactTopBarButton(
    id: String,
    selected: Boolean,
    config: KeyboardConfig,
    palette: KeyboardPalette,
    topStartOverrideDp: Float? = null,
    canTriggerAction: (Long) -> Boolean = { true },
    onClick: () -> Unit
) {
    val icon: ImageVector = KeyboardIcons.topBarIcon(id)
    val baseR = config.topBarCornerRadiusDp
    val shape = remember(baseR, topStartOverrideDp) {
        RoundedCornerShape(
            topStart = (topStartOverrideDp ?: baseR).dp,
            topEnd = baseR.dp,
            bottomStart = baseR.dp,
            bottomEnd = baseR.dp
        )
    }
    val animEnabled = config.animPreset != AnimationPreset.OFF
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = if (animEnabled) SereneMotion.PressSpring else tween(0),
        label = "CompactBtnScale"
    )
    val bgState = animateColorAsState(
        targetValue = when {
            selected -> palette.accent
            pressed -> palette.funcKeyPressedBackground
            else -> palette.funcKeyBackground
        },
        animationSpec = if (animEnabled) tween(80) else tween(0),
        label = "CompactBtnBg"
    )
    val latestOnClick by rememberUpdatedState(onClick)
    val latestCanTrigger by rememberUpdatedState(canTriggerAction)
    val shadowOffsetPx = with(LocalDensity.current) { 1.5.dp.toPx() }
    val shadowScratchPath = remember { Path() }
    val backdropState = LocalLiquidGlassBackdrop.current
    val useRealGlass = config.realLiquidGlassEnabled && backdropState != null
    val glassIsDark = palette.keyBackground.luminance() < 0.48f
    Box(
        modifier = Modifier
            .size(34.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .then(
                if (useRealGlass) {
                    Modifier
                        .clip(shape)
                        .liquidGlassLens(
                            backdropState = backdropState,
                            enabled = true,
                            cornerRadiusDp = config.topBarCornerRadiusDp.dp,
                            isDark = glassIsDark,
                            tintColor = bgState.value,
                            refractionHeightDp = 10.dp,
                            refractionAmountDp = if (pressed) 20.dp else 14.dp,
                            domeZoom = if (pressed) 0.085f else 0.045f,
                            dispersion = 0.015f,
                        )
                } else Modifier
            )
            .drawBehind {
                val outline = shape.createOutline(size, layoutDirection, this)
                val bgColor = bgState.value
                if (config.showKeyShadow) {
                    drawKeyShadowOutline(
                        shadowColor = palette.keyShadow,
                        keyBgAlpha = bgColor.alpha,
                        outline = outline,
                        offsetPx = shadowOffsetPx,
                        scratchPath = shadowScratchPath,
                    )
                }
                if (!useRealGlass) drawOutline(outline = outline, color = bgColor)
            }
            .then(
                if ((config.showKeyBorder || config.glassSpecularRim) && palette.keyBorder != Color.Transparent) {
                    val topRim = if (config.glassSpecularRim && palette.glassRimTop != Color.Transparent) palette.glassRimTop else palette.keyBorder
                    val botRim = if (config.glassSpecularRim && palette.glassRimBottom != Color.Transparent) palette.glassRimBottom else palette.keyBorder
                    val rimBrush = remember(topRim, botRim) { Brush.verticalGradient(listOf(topRim, botRim)) }
                    Modifier.border(0.85.dp, rimBrush, shape)
                } else Modifier
            )
            .drawWithContent {
                if (config.keySnowCapsEnabled) {
                    val rPx = config.topBarCornerRadiusDp.dp.toPx()
                    KeySnowCapRenderer.drawSnowCap(
                        drawScope = this,
                        width = size.width,
                        height = size.height,
                        topLeftRadiusPx = rPx,
                        topRightRadiusPx = rPx,
                        seed = 0x544F5042,
                        isDarkKey = glassIsDark,
                    )
                }
                drawContent()
            }
            .pointerInput(id) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downTimeMs = android.os.SystemClock.uptimeMillis()
                    val downPos = down.position
                    if (!latestCanTrigger(downTimeMs)) {
                        waitForUpOrCancellation()
                        return@awaitEachGesture
                    }
                    pressed = true
                    var cancelled = false
                    var upInside = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val pos = change.position
                            val movedTooFar = (pos - downPos).getDistance() > touchSlop
                            val inBounds = pos.x in 0f..size.width.toFloat() && pos.y in 0f..size.height.toFloat()
                            if (!change.pressed) {
                                upInside = !cancelled && !movedTooFar && inBounds && !change.isConsumed
                                break
                            }
                            if (movedTooFar || !inBounds) {
                                cancelled = true
                                pressed = false
                            }
                        }
                    } finally {
                        pressed = false
                    }
                    if (upInside && latestCanTrigger(downTimeMs)) {
                        latestOnClick()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = id.lowercase(),
            tint = if (selected) palette.accentText else palette.keyText,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
internal fun OneTimeSensitivePasteChip(
    palette: KeyboardPalette,
    showBorder: Boolean,
    onPaste: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val chipInteraction = remember { MutableInteractionSource() }
    val chipPressed by chipInteraction.collectIsPressedAsState()
    val chipScale by animateFloatAsState(
        targetValue = if (chipPressed) 0.97f else 1f,
        animationSpec = SereneMotion.PressSpring,
        label = "SensitiveChipScale"
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .graphicsLayer { scaleX = chipScale; scaleY = chipScale }
            .sereneGlassSurface(
                shape = CircleShape,
                backgroundColor = palette.funcKeyBackground,
                palette = palette,
                showBorder = showBorder,
                isPressed = chipPressed
            )
            .clickable(interactionSource = chipInteraction, indication = null, onClick = onPaste)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = LocalAppStrings.current.topBarSensitiveDesc(),
            tint = palette.accent,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = LocalAppStrings.current.topBarPastePasswordLabel(),
            color = palette.keyText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
            maxLines = 1
        )
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(palette.keyBackground.copy(alpha = 0.7f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = LocalAppStrings.current.topBarDismissDesc(),
                tint = palette.secondaryText,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun EmojiSearchBarStrip(
    query: String,
    results: List<String>,
    emojiFontFamily: FontFamily,
    palette: KeyboardPalette,
    showBorder: Boolean,
    onSelectEmoji: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val baseStyle = LocalTextStyle.current
    val emojiStyle = remember(emojiFontFamily, baseStyle) {
        baseStyle.copy(fontFamily = emojiFontFamily)
    }
    val listState = rememberLazyListState()
    LaunchedEffect(query) {
        listState.scrollToItem(0)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .sereneGlassSurface(
                    shape = CircleShape,
                    backgroundColor = palette.funcKeyBackground,
                    palette = palette,
                    showBorder = showBorder
                )
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = LocalAppStrings.current.topBarSearchLabel(),
                tint = palette.accent,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = if (query.isEmpty()) "${LocalAppStrings.current.topBarSearchLabel()}..." else query,
                color = if (query.isEmpty()) palette.secondaryText else palette.keyText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }

        LazyRow(
            state = listState,
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(results, key = { it }, contentType = { "emoji_chip" }) { emoji ->
                val interaction = remember { MutableInteractionSource() }
                val chipPressed by interaction.collectIsPressedAsState()
                val chipScale by animateFloatAsState(
                    targetValue = if (chipPressed) 0.86f else 1f,
                    animationSpec = SereneMotion.PressSpring,
                    label = "EmojiSearchChipScale"
                )
                Box(
                    modifier = Modifier
                        .animateItem()
                        .size(34.dp)
                        .graphicsLayer { scaleX = chipScale; scaleY = chipScale }
                        .sereneGlassSurface(
                            shape = CircleShape,
                            backgroundColor = palette.keyBackground,
                            palette = palette,
                            showBorder = showBorder,
                            isPressed = chipPressed
                        )
                        .clickable(interactionSource = interaction, indication = null) { onSelectEmoji(emoji) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = emoji,
                        fontSize = 20.sp,
                        style = emojiStyle
                    )
                }
            }
        }

        val closeInteraction = remember { MutableInteractionSource() }
        val closePressed by closeInteraction.collectIsPressedAsState()
        val closeScale by animateFloatAsState(
            targetValue = if (closePressed) 0.88f else 1f,
            animationSpec = SereneMotion.PressSpring,
            label = "EmojiCloseScale"
        )
        Box(
            modifier = Modifier
                .size(32.dp)
                .graphicsLayer { scaleX = closeScale; scaleY = closeScale }
                .sereneGlassSurface(
                    shape = CircleShape,
                    backgroundColor = palette.funcKeyBackground,
                    palette = palette,
                    showBorder = showBorder,
                    isPressed = closePressed
                )
                .clickable(interactionSource = closeInteraction, indication = null, onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = LocalAppStrings.current.topBarCloseSearchDesc(),
                tint = palette.keyText,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ClipboardSearchBarStrip(
    query: String,
    results: List<String>,
    palette: KeyboardPalette,
    showBorder: Boolean,
    onSelectClip: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    val listState = rememberLazyListState()
    LaunchedEffect(query) {
        listState.scrollToItem(0)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .sereneGlassSurface(
                    shape = CircleShape,
                    backgroundColor = palette.funcKeyBackground,
                    palette = palette,
                    showBorder = showBorder
                )
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = s.topBarSearchLabel(),
                tint = palette.accent,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = if (query.isEmpty()) s.clipSearchHint() else query,
                color = if (query.isEmpty()) palette.secondaryText else palette.keyText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }

        LazyRow(
            state = listState,
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (results.isEmpty()) {
                item(key = "empty_clip_search") {
                    Text(
                        text = s.clipEmptyLabel(pinned = false),
                        color = palette.secondaryText,
                        fontSize = 12.sp,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
            } else {
                items(results.take(24), key = { it }, contentType = { "clip_chip" }) { clip ->
                    val interaction = remember { MutableInteractionSource() }
                    val chipPressed by interaction.collectIsPressedAsState()
                    val chipScale by animateFloatAsState(
                        targetValue = if (chipPressed) 0.94f else 1f,
                        animationSpec = SereneMotion.PressSpring,
                        label = "ClipSearchChipScale"
                    )
                    Box(
                        modifier = Modifier
                            .animateItem()
                            .height(32.dp)
                            .widthIn(max = 170.dp)
                            .graphicsLayer { scaleX = chipScale; scaleY = chipScale }
                            .sereneGlassSurface(
                                shape = CircleShape,
                                backgroundColor = palette.keyBackground,
                                palette = palette,
                                showBorder = showBorder,
                                isPressed = chipPressed
                            )
                            .clickable(interactionSource = interaction, indication = null) { onSelectClip(clip) }
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = clip.replace('\n', ' ').trim(),
                            color = palette.keyText,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        val closeInteraction = remember { MutableInteractionSource() }
        val closePressed by closeInteraction.collectIsPressedAsState()
        val closeScale by animateFloatAsState(
            targetValue = if (closePressed) 0.88f else 1f,
            animationSpec = SereneMotion.PressSpring,
            label = "ClipCloseScale"
        )
        Box(
            modifier = Modifier
                .size(32.dp)
                .graphicsLayer { scaleX = closeScale; scaleY = closeScale }
                .sereneGlassSurface(
                    shape = CircleShape,
                    backgroundColor = palette.funcKeyBackground,
                    palette = palette,
                    showBorder = showBorder,
                    isPressed = closePressed
                )
                .clickable(interactionSource = closeInteraction, indication = null, onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = s.topBarCloseSearchDesc(),
                tint = palette.keyText,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
