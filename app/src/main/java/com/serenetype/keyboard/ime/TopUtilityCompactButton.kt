package com.serenetype.keyboard.ime

import java.util.Locale
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.data.AnimationPreset
import com.serenetype.keyboard.data.CopyPasteAnimStyle
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.TopBarButton
import com.serenetype.keyboard.data.TranslateDoneAnim
import com.serenetype.keyboard.data.labelFor
import com.serenetype.keyboard.theme.KeyboardPalette
import kotlinx.coroutines.launch

@Composable
internal fun AnimatedCheckCircle(
    visible: Boolean,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val circleProgress = remember { Animatable(0f) }
    val checkProgress = remember { Animatable(0f) }
    val overallAlpha = remember { Animatable(0f) }
    val overallScale = remember { Animatable(0.85f) }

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
    val spec = KeyboardActionRegistry.specFor(id)
    val animEnabled = config.animPreset != AnimationPreset.OFF
    val translateState by TranslateStateBus.state.collectAsState()
    val copyTick by ClipFeedbackBus.copyTick.collectAsState()
    val pasteTick by ClipFeedbackBus.pasteTick.collectAsState()
    val translateDone = if (spec.supportsTranslateFeedback) translateState as? TranslateUiState.Done else null
    val translateWaiting = spec.supportsTranslateFeedback && translateState is TranslateUiState.Waiting && animEnabled
    val copyStyle = if (animEnabled) config.copyPasteAnimStyle else CopyPasteAnimStyle.NONE

    var pressed by remember { mutableStateOf(false) }
    val isSpecialTopAction = id == "EMOJI" || id == "CLIPBOARD"
    val bgState = animateColorAsState(
        targetValue = when {
            selected && isSpecialTopAction -> palette.topActionHighlight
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
    val sheenBrush = remember(palette.keyInnerHighlight, palette.glassBottomCaustic) {
        buildLiquidGlassSheenBrush(palette)
    }
    val tapEffectController = LocalKeyTapEffectController.current
    var btnRootOrigin by remember { mutableStateOf(Offset.Zero) }
    var btnRootCenter by remember { mutableStateOf(Offset.Zero) }
    val iconAlpha by animateFloatAsState(
        targetValue = if (translateDone != null && animEnabled && config.translateDoneAnim != TranslateDoneAnim.NONE) 0f else 1f,
        animationSpec = tween(130),
        label = "CompactIconAlpha",
    )

    Box(
        modifier = Modifier
            .size(34.dp)
            .onPlaced {
                btnRootOrigin = it.positionInRoot()
                btnRootCenter = it.boundsInRoot().center
            }
            .sereneTactileCapsule(
                enabled = animEnabled,
                shape = shape,
                pressScale = 1.045f,
                maxDragDp = 3f,
                glowAlpha = 0.20f,
            )
            .keyTapWaveReaction(
                shape = shape,
                config = config,
                palette = palette,
                keyCenterProvider = { btnRootCenter },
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
                drawOutline(outline = outline, color = bgColor)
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
                    tapEffectController?.emitTap(btnRootOrigin.x + down.position.x, btnRootOrigin.y + down.position.y)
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
        if (spec.supportsTranslateFeedback && animEnabled) {
            TranslateWaitOverlay(
                active = translateWaiting,
                style = config.translateWaitAnim,
                accent = palette.accent,
                shape = shape,
            )
        }
        if (spec.supportsPastePour && animEnabled) {
            PasteLiquidPourOverlay(
                tick = pasteTick,
                style = copyStyle,
                accent = palette.accent,
                shape = shape,
            )
        }
        Icon(
            imageVector = icon,
            contentDescription = TopBarButton.entries.find { it.id == id }
                ?.let { LocalAppStrings.current.labelFor(it) }
                ?: id.replace('_', ' ').lowercase(Locale.ROOT),
            tint = if (selected) (if (isSpecialTopAction) palette.topActionHighlightText else palette.accentText) else palette.keyText,
            modifier = Modifier.size(18.dp).graphicsLayer { alpha = iconAlpha }
        )
        if (spec.supportsTranslateFeedback && animEnabled) {
            TranslateDoneOverlay(
                doneState = translateDone,
                errorTick = (translateState as? TranslateUiState.Error)?.tick ?: 0,
                style = config.translateDoneAnim,
                palette = palette,
                shape = shape,
            )
        }
        if (spec.supportsClipboardVacuum && animEnabled) {
            ClipboardVacuumPulseOverlay(
                tick = copyTick,
                style = copyStyle,
                accent = palette.accent,
            )
        }
    }
}
