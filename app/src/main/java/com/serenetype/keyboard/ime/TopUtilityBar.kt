package com.serenetype.keyboard.ime

import java.util.Locale
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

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

    val animEnabled = config.animPreset != AnimationPreset.OFF
    val translateState by TranslateStateBus.state.collectAsState()
    val externalCopyTick by ClipFeedbackBus.copyTick.collectAsState()
    val externalPasteTick by ClipFeedbackBus.pasteTick.collectAsState()

    val translateDone = translateState as? TranslateUiState.Done
    val translateWaiting = translateState is TranslateUiState.Waiting
    val translateErrorTick = (translateState as? TranslateUiState.Error)?.tick ?: 0

    // Full-bar radial wave for PRISM_WAVE done animation
    val prismWave = remember { Animatable(0f) }
    val translateIdx = buttons.indexOf("TRANSLATE")
    val clipboardIdx = buttons.indexOf("CLIPBOARD")
    val waveOriginFrac = if (translateIdx >= 0 && buttons.isNotEmpty()) {
        (translateIdx + 0.5f) / buttons.size.toFloat()
    } else 0.5f

    LaunchedEffect(translateDone?.tick) {
        if (translateDone != null && animEnabled && config.translateDoneAnim == TranslateDoneAnim.PRISM_WAVE) {
            prismWave.snapTo(0f)
            prismWave.animateTo(1f, tween(520, easing = SereneMotion.ButterEase))
            prismWave.snapTo(0f)
        }
    }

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

    val barShape = remember(concentricOuterDp, config.topBarCornerRadiusDp) {
        RoundedCornerShape(
            topStart = concentricOuterDp.dp,
            topEnd = concentricOuterDp.dp,
            bottomStart = config.topBarCornerRadiusDp.dp,
            bottomEnd = config.topBarCornerRadiusDp.dp,
        )
    }

    val copyStyle = if (animEnabled) config.copyPasteAnimStyle else CopyPasteAnimStyle.NONE
    val density = LocalDensity.current
    var buttonWidthPx by remember { mutableStateOf(0f) }

    Box(modifier = modifier.fillMaxWidth().height(34.dp)) {
        // Full-bar prism wave behind/over the buttons when PRISM_WAVE finishes
        if (prismWave.value > 0f && prismWave.value < 1f) {
            TopBarPrismWaveOverlay(
                progress = prismWave.value,
                originFractionX = waveOriginFrac,
                accent = palette.accent,
                modifier = Modifier.matchParentSize().clip(barShape),
            )
        }

        Row(
            modifier = Modifier.fillMaxSize(),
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
                val isSpecialTopAction = id == "EMOJI" || id == "CLIPBOARD"
                val isConfirmed = confirmedId == id
                val isPulsing = pulseId == id
                val actionSpec = KeyboardActionRegistry.specFor(id)
                val isTranslateBtn = actionSpec.supportsTranslateFeedback
                val isTranslateDone = isTranslateBtn && translateDone != null &&
                    animEnabled && config.translateDoneAnim != TranslateDoneAnim.NONE
                val isTranslateWaiting = isTranslateBtn && translateWaiting && animEnabled
                val supportsConfirm = actionSpec.supportsConfirm
                val supportsPulse = actionSpec.supportsPulse

                val icon: ImageVector = KeyboardIcons.topBarIcon(id)

                var pressed by remember { mutableStateOf(false) }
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
                        selected && isSpecialTopAction -> palette.topActionHighlight
                        selected -> palette.accent
                        pressed -> palette.funcKeyPressedBackground
                        else -> palette.funcKeyBackground
                    },
                    animationSpec = if (animEnabled) tween(80) else tween(0),
                    label = "TopBtnBg"
                )

                val iconAlpha by animateFloatAsState(
                    targetValue = when {
                        isTranslateDone -> 0f
                        isConfirmed && copyStyle != CopyPasteAnimStyle.LIQUID_GLASS -> 0f
                        else -> 1f
                    },
                    animationSpec = tween(130),
                    label = "TopBtnIconAlpha"
                )

                // Subtle neighbor ripple during PRISM_WAVE
                val wp = prismWave.value
                val waveNeighborBoost = if (wp > 0f && wp < 1f && translateIdx >= 0) {
                    val dist = abs(idx - translateIdx).toFloat() / buttons.size.coerceAtLeast(1).toFloat()
                    val diff = abs(wp * 1.15f - dist)
                    if (diff < 0.22f) (1f - diff / 0.22f) * 0.035f else 0f
                } else 0f

                val iconScale by animateFloatAsState(
                    targetValue = when {
                        isTranslateDone -> 0.72f
                        isConfirmed && copyStyle == CopyPasteAnimStyle.LIQUID_GLASS && id == "PASTE" -> 1.14f
                        isConfirmed && copyStyle == CopyPasteAnimStyle.LIQUID_GLASS -> 0.90f
                        isConfirmed -> 0.72f
                        isPulsing && id == "SELECT_ALL" -> 1.18f
                        else -> 1f
                    },
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium),
                    label = "TopBtnIconScale"
                )
                val iconRotation by animateFloatAsState(
                    targetValue = when {
                        isPulsing && id == "UNDO" -> -28f
                        isPulsing && id == "REDO" -> 28f
                        isConfirmed && copyStyle == CopyPasteAnimStyle.LIQUID_GLASS && id == "PASTE" -> -6f
                        else -> 0f
                    },
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium),
                    label = "TopBtnIconRot"
                )
                val iconTint by animateColorAsState(
                    targetValue = when {
                        selected && isSpecialTopAction -> palette.topActionHighlightText
                        selected -> palette.accentText
                        (pressed || isPulsing) && id == "SELECT_ALL" -> palette.topActionHighlight
                        isConfirmed && copyStyle == CopyPasteAnimStyle.LIQUID_GLASS -> palette.accent
                        isPulsing -> palette.accent
                        else -> palette.keyText
                    },
                    animationSpec = tween(120),
                    label = "TopBtnIconTint"
                )

                val shadowOffsetPx = with(density) { 1.5.dp.toPx() }
                val shadowScratchPath = remember { Path() }
                val sheenBrush = remember(palette.keyInnerHighlight, palette.glassBottomCaustic) {
                    buildLiquidGlassSheenBrush(palette)
                }
                val tapEffectController = LocalKeyTapEffectController.current
                var btnRootOrigin by remember { mutableStateOf(Offset.Zero) }
                var btnRootCenter by remember { mutableStateOf(Offset.Zero) }
                val deltaToClipboardPx = if (id == "COPY" || id == "CUT") {
                    if (clipboardIdx >= 0) (clipboardIdx - idx) * (buttonWidthPx + with(density) { config.horizontalGapDp.dp.toPx() })
                    else -buttonWidthPx * 0.5f
                } else 0f

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = 1f + waveNeighborBoost
                            scaleY = 1f + waveNeighborBoost
                        }
                        .onPlaced {
                            btnRootOrigin = it.positionInRoot()
                            btnRootCenter = it.boundsInRoot().center
                            if (it.size.width > 0) buttonWidthPx = it.size.width.toFloat()
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .sereneTactileCapsule(
                                enabled = animEnabled,
                                shape = shape,
                                pressScale = 1.04f,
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
                                if (config.showKeyShadow) {
                                    drawKeyShadowOutline(
                                        shadowColor = palette.keyShadow,
                                        keyBgAlpha = bg.alpha,
                                        outline = outline,
                                        offsetPx = shadowOffsetPx,
                                        scratchPath = shadowScratchPath,
                                    )
                                }
                                drawOutline(outline = outline, color = bg)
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
                        if (isTranslateBtn && animEnabled) {
                            TranslateWaitOverlay(
                                active = isTranslateWaiting,
                                style = config.translateWaitAnim,
                                accent = palette.accent,
                                shape = shape,
                            )
                        }

                        if (id == "PASTE" && animEnabled) {
                            PasteLiquidPourOverlay(
                                tick = externalPasteTick,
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

                        if (isTranslateBtn && animEnabled) {
                            TranslateDoneOverlay(
                                doneState = translateDone,
                                errorTick = translateErrorTick,
                                style = config.translateDoneAnim,
                                palette = palette,
                                shape = shape,
                            )
                        }

                        if (supportsConfirm && copyStyle == CopyPasteAnimStyle.MINIMAL) {
                            AnimatedCheckCircle(
                                visible = isConfirmed,
                                tint = palette.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        if (id == "CLIPBOARD" && animEnabled) {
                            ClipboardVacuumPulseOverlay(
                                tick = externalCopyTick,
                                style = copyStyle,
                                accent = palette.accent,
                            )
                        }

                        if ((id == "COPY" || id == "CUT") && animEnabled) {
                            CopyGhostOverlay(
                                tick = if (confirmedId == id) confirmTick else 0,
                                style = copyStyle,
                                accent = palette.accent,
                                targetDeltaX = deltaToClipboardPx,
                            )
                        }
                    }
                }
                }
            }
        }
    }
}
