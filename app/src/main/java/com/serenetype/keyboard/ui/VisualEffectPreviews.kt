package com.serenetype.keyboard.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.EmojiFontManager
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.SnowLayerMode
import com.serenetype.keyboard.data.livePreviewLabel
import com.serenetype.keyboard.ime.KeyboardSnowfallCanvas
import com.serenetype.keyboard.ime.KeyboardTapEffectCanvas
import com.serenetype.keyboard.ime.SnowfallPlane
import com.serenetype.keyboard.ime.keyTapWaveReaction
import com.serenetype.keyboard.ime.rememberGlideTrailController
import com.serenetype.keyboard.ime.rememberKeyTapEffectController
import com.serenetype.keyboard.ime.rememberKeyboardCardRimBrush
import com.serenetype.keyboard.ime.rememberKeyboardSnowfallState
import com.serenetype.keyboard.theme.KeyboardPalette
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun GlideTrailLivePreview(
    config: KeyboardConfig,
    palette: KeyboardPalette,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    val density = LocalDensity.current.density
    val emojiFontFamily by EmojiFontManager.fontFamilyFlow.collectAsState()
    val trailController = rememberGlideTrailController(
        config = config,
        palette = palette,
        emojiFontFamily = emojiFontFamily,
        density = density,
    )
    val previewPoints = remember { mutableStateListOf<Offset>() }
    val trailPath = remember { Path() }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var isUserDragging by remember { mutableStateOf(false) }
    var trailVersion by remember { mutableIntStateOf(0) }

    LaunchedEffect(config.glideTrailEnabled, config.glideTrailStyle, boxSize, isUserDragging) {
        if (!config.glideTrailEnabled || isUserDragging || boxSize.width <= 0 || boxSize.height <= 0) {
            return@LaunchedEffect
        }
        val w = boxSize.width.toFloat()
        val h = boxSize.height.toFloat()
        while (true) {
            previewPoints.clear()
            val startNanos = withFrameNanos { it }
            val strokeDurNs = 1_350_000_000L
            while (true) {
                val now = withFrameNanos { it }
                val t = ((now - startNanos).toFloat() / strokeDurNs.toFloat()).coerceIn(0f, 1f)
                val x = rootOrigin.x + w * (0.14f + 0.72f * t)
                val y = rootOrigin.y + h * (0.52f + 0.24f * sin(t * 2.5f * PI.toFloat()) * cos(t * 0.8f))
                val pt = Offset(x, y)
                previewPoints.add(pt)
                trailController.onMove(x, y)
                trailVersion++
                if (t >= 1f) break
            }
            trailController.onEnd(previewPoints.toList())
            previewPoints.clear()
            trailVersion++
            delay(550)
        }
    }

    val cardRadius = (config.topCornerRadiusDp * 0.65f).coerceIn(8f, 20f).dp
    val shape = RoundedCornerShape(cardRadius)
    val rimBrush = rememberKeyboardCardRimBrush(config.cardBorderMode, palette, config.cardBorderAnimated)
    val keyShape = RoundedCornerShape((config.cornerRadiusDp * 0.8f).coerceIn(4f, 14f).dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(shape)
            .background(palette.trayBackground)
            .then(
                if (rimBrush != null) {
                    Modifier.border(config.cardBorderWidthDp.coerceIn(0.5f, 2.5f).dp, rimBrush, shape)
                } else Modifier
            )
            .onSizeChanged { boxSize = it }
            .onPlaced { rootOrigin = it.positionInRoot() }
            .pointerInput(trailController) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    isUserDragging = true
                    previewPoints.clear()
                    val startPt = Offset(rootOrigin.x + down.position.x, rootOrigin.y + down.position.y)
                    previewPoints.add(startPt)
                    trailController.onMove(startPt.x, startPt.y)
                    trailVersion++
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        ch.consume()
                        val pt = Offset(rootOrigin.x + ch.position.x, rootOrigin.y + ch.position.y)
                        previewPoints.add(pt)
                        trailController.onMove(pt.x, pt.y)
                        trailVersion++
                    }
                    trailController.onEnd(previewPoints.toList())
                    previewPoints.clear()
                    trailVersion++
                    isUserDragging = false
                }
            }
            .clipToBounds(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            listOf(
                listOf("q", "w", "e", "r", "t", "y", "u"),
                listOf("a", "s", "d", "f", "g", "h", "j"),
            ).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    row.forEach { label ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(keyShape)
                                .background(palette.keyBackground)
                                .then(
                                    if (config.showKeyBorder || config.glassSpecularRim) {
                                        Modifier.border(0.6.dp, palette.keyBorder, keyShape)
                                    } else Modifier
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                color = palette.keyText.copy(alpha = 0.72f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                            )
                        }
                    }
                }
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            if (trailVersion >= 0) {
                with(trailController) {
                    drawTrail(
                        isGliding = previewPoints.size >= 2,
                        glidePoints = previewPoints,
                        glideTrailPath = trailPath,
                        originX = rootOrigin.x,
                        originY = rootOrigin.y,
                        palette = palette,
                    )
                }
            }
        }

        Text(
            text = s.livePreviewLabel(),
            color = palette.secondaryText.copy(alpha = 0.65f),
            fontSize = 10.sp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
internal fun KeyTapEffectLivePreview(
    config: KeyboardConfig,
    palette: KeyboardPalette,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    val previewConfig = remember(config) {
        if (config.keyTapEffectEnabled) config else config.copy(keyTapEffectEnabled = true)
    }
    val controller = rememberKeyTapEffectController(previewConfig)
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    val keyCenters = remember { Array(5) { Offset.Zero } }
    val cardRadius = (config.topCornerRadiusDp * 0.65f).coerceIn(8f, 20f).dp
    val shape = RoundedCornerShape(cardRadius)
    val rimBrush = rememberKeyboardCardRimBrush(config.cardBorderMode, palette, config.cardBorderAnimated)
    val keyShape = RoundedCornerShape((config.cornerRadiusDp * 0.85f).coerceIn(4f, 14f).dp)

    LaunchedEffect(config.keyTapEffectEnabled, config.keyTapEffectStyle, config.keyTapEffectColorMode) {
        if (!config.keyTapEffectEnabled) return@LaunchedEffect
        var idx = 0
        val order = intArrayOf(0, 2, 4, 1, 3)
        while (true) {
            delay(540)
            val c = keyCenters[order[idx % order.size]]
            if (c.x > 0f || c.y > 0f) {
                controller.emitTap(c.x, c.y)
            }
            idx++
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(74.dp)
            .clip(shape)
            .background(palette.trayBackground)
            .then(
                if (rimBrush != null) {
                    Modifier.border(config.cardBorderWidthDp.coerceIn(0.5f, 2.5f).dp, rimBrush, shape)
                } else Modifier
            )
            .onPlaced { rootOrigin = it.positionInRoot() }
            .clipToBounds(),
    ) {
        KeyboardTapEffectCanvas(
            controller = controller,
            cardRootOriginProvider = { rootOrigin },
            config = previewConfig,
            palette = palette,
            isBackdropLayer = true,
            modifier = Modifier.matchParentSize(),
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf("s", "e", "r", "e", "n").forEachIndexed { idx, label ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .onPlaced { keyCenters[idx] = it.boundsInRoot().center }
                        .keyTapWaveReaction(
                            shape = keyShape,
                            config = previewConfig,
                            palette = palette,
                            keyCenterProvider = { keyCenters[idx] },
                        )
                        .pointerInput(controller) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                val c = keyCenters[idx]
                                if (c.x > 0f || c.y > 0f) controller.emitTap(c.x, c.y)
                            }
                        }
                        .clip(keyShape)
                        .background(palette.keyBackground)
                        .then(
                            if (config.showKeyBorder || config.glassSpecularRim) {
                                Modifier.border(0.6.dp, palette.keyBorder, keyShape)
                            } else Modifier
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = palette.keyText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        KeyboardTapEffectCanvas(
            controller = controller,
            cardRootOriginProvider = { rootOrigin },
            config = previewConfig,
            palette = palette,
            isBackdropLayer = false,
            modifier = Modifier.matchParentSize(),
        )

        Text(
            text = s.livePreviewLabel(),
            color = palette.secondaryText.copy(alpha = 0.65f),
            fontSize = 10.sp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
internal fun AmbientParticleLivePreview(
    config: KeyboardConfig,
    palette: KeyboardPalette,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    val snowState = rememberKeyboardSnowfallState(
        enabled = config.snowfallEnabled,
        layerMode = config.snowfallLayer,
        speed = config.snowfallSpeed,
        directionDeg = config.snowfallDirectionDeg,
        particleTheme = config.snowfallParticleTheme,
    )
    val isDark = palette.keyBackground.luminance() < 0.48f
    val cardRadius = (config.topCornerRadiusDp * 0.65f).coerceIn(8f, 20f).dp
    val shape = RoundedCornerShape(cardRadius)
    val rimBrush = rememberKeyboardCardRimBrush(config.cardBorderMode, palette, config.cardBorderAnimated)
    val keyShape = RoundedCornerShape((config.cornerRadiusDp * 0.85f).coerceIn(4f, 14f).dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(78.dp)
            .clip(shape)
            .background(palette.trayBackground)
            .then(
                if (rimBrush != null) {
                    Modifier.border(config.cardBorderWidthDp.coerceIn(0.5f, 2.5f).dp, rimBrush, shape)
                } else Modifier
            )
            .clipToBounds(),
    ) {
        if (config.snowfallEnabled && (config.snowfallLayer == SnowLayerMode.BACKGROUND || config.snowfallLayer == SnowLayerMode.BOTH)) {
            KeyboardSnowfallCanvas(
                state = snowState,
                plane = SnowfallPlane.BACKGROUND,
                isLightSurface = !isDark,
                particleTheme = config.snowfallParticleTheme,
                modifier = Modifier.matchParentSize(),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            listOf("a", "s", "d", "f", "g", "h").forEach { ch ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clip(keyShape)
                        .background(palette.keyBackground)
                        .then(
                            if (config.showKeyBorder || config.glassSpecularRim) {
                                Modifier.border(0.6.dp, palette.keyBorder, keyShape)
                            } else Modifier
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(ch, color = palette.keyText.copy(alpha = 0.85f), fontSize = 14.sp)
                }
            }
        }
        if (config.snowfallEnabled && (config.snowfallLayer == SnowLayerMode.FOREGROUND || config.snowfallLayer == SnowLayerMode.BOTH)) {
            KeyboardSnowfallCanvas(
                state = snowState,
                plane = SnowfallPlane.FOREGROUND,
                isLightSurface = !isDark,
                particleTheme = config.snowfallParticleTheme,
                modifier = Modifier.matchParentSize(),
            )
        }
        Text(
            text = s.livePreviewLabel(),
            color = palette.secondaryText.copy(alpha = 0.65f),
            fontSize = 10.sp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}
