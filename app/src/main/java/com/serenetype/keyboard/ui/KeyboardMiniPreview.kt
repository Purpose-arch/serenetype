package com.serenetype.keyboard.ui
import com.serenetype.keyboard.data.*

import com.serenetype.keyboard.BuildConfig
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.BottomSideButtonAction
import com.serenetype.keyboard.data.CardBorderMode
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.KeyboardLayouts
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.OneHandedMode
import com.serenetype.keyboard.data.SplitKeyboardMode
import com.serenetype.keyboard.data.dictDisabledLabel
import com.serenetype.keyboard.ime.KeyboardIcons
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.SereneMotion
import com.serenetype.keyboard.data.SnowLayerMode
import com.serenetype.keyboard.ime.KeySnowCapRenderer
import com.serenetype.keyboard.ime.KeyboardSnowfallCanvas
import com.serenetype.keyboard.ime.SnowfallPlane
import com.serenetype.keyboard.ime.rememberKeyboardSnowfallState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import com.serenetype.keyboard.ime.drawKeyShadowOutline

@Composable
internal fun KeyboardMiniPreview(
    config: KeyboardConfig,
    palette: KeyboardPalette
) {
    val fontFamily = FontFamily.SansSerif
    val keyRadius = (config.cornerRadiusDp * 0.85f).dp
    val funcRadius = (config.funcCornerRadiusDp * 0.85f).dp
    val hGap = (config.horizontalGapDp * 0.85f).dp
    val vGap = (config.verticalGapDp * 0.85f).dp
    val fontSize = (config.keyTextSizeSp * 0.62f).sp
    val topRadius = if (config.topCornerRadiusDp > 0f) (config.topCornerRadiusDp * 0.85f).dp else 0.dp
    val showMiniBottomSideButtons = !config.floatingModeEnabled && config.bottomSideButtonsEnabled &&
        (config.bottomLeftButtonAction != BottomSideButtonAction.OFF || config.bottomRightButtonAction != BottomSideButtonAction.OFF)
    val showMiniBottomStrip = !config.floatingModeEnabled && config.bottomStripEnabled
    val bottomPreviewRadius = if (config.floatingModeEnabled || showMiniBottomStrip) topRadius else 0.dp
    val previewShape = RoundedCornerShape(
        topStart = topRadius,
        topEnd = topRadius,
        bottomStart = bottomPreviewRadius,
        bottomEnd = bottomPreviewRadius
    )
    val showBorder = (config.showKeyBorder || config.glassSpecularRim) && palette.keyBorder != Color.Transparent
    val trayBg by animateColorAsState(palette.trayBackground, SereneMotion.ColorTween, label = "MiniTrayBg")
    val keyBg by animateColorAsState(palette.keyBackground, SereneMotion.ColorTween, label = "MiniKeyBg")
    val funcBg by animateColorAsState(palette.funcKeyBackground, SereneMotion.ColorTween, label = "MiniFuncBg")
    val accentBg by animateColorAsState(palette.enterBackground, SereneMotion.ColorTween, label = "MiniAccentBg")
    val cardWidthFraction by animateFloatAsState(
        targetValue = when {
            config.floatingModeEnabled -> config.floatingWidthFraction
            config.oneHandedMode != OneHandedMode.OFF -> 0.86f
            else -> 1f
        },
        animationSpec = SereneMotion.AppleSnappy,
        label = "MiniPreviewWidth"
    )
    val borderCol = if (config.cardBorderMode == CardBorderMode.BORDERLESS) {
        Color.Transparent
    } else if (config.glassSpecularRim && palette.topSpecularHighlight != Color.Transparent) {
        palette.topSpecularHighlight
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    val miniTopBase = (config.topBarCornerRadiusDp * 0.85f)
    val miniPad = 10f
    val miniConcentric = if (config.topCornerRadiusDp > 0f) {
        ((config.topCornerRadiusDp * 0.85f) - miniPad).coerceAtLeast(miniTopBase)
    } else {
        miniTopBase
    }
    val previewAlignment = when {
        config.floatingModeEnabled -> Alignment.CenterHorizontally
        config.oneHandedMode == OneHandedMode.LEFT -> Alignment.Start
        config.oneHandedMode == OneHandedMode.RIGHT -> Alignment.End
        else -> Alignment.CenterHorizontally
    }
    val isSplitPreview = config.oneHandedMode == OneHandedMode.OFF && config.splitKeyboardMode == SplitKeyboardMode.ON

    val miniSnowState = rememberKeyboardSnowfallState(
        enabled = config.snowfallEnabled && config.animPreset != AnimationPreset.OFF,
        layerMode = config.snowfallLayer,
        speed = config.snowfallSpeed,
        directionDeg = config.snowfallDirectionDeg,
    )
    val miniIsDark = palette.keyBackground.luminance() < 0.48f
    val shadowScratchPath = remember { Path() }
    val keyShape = RoundedCornerShape(keyRadius)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = previewAlignment
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(cardWidthFraction)
                .clip(previewShape)
                .background(trayBg)
                .then(
                    if (borderCol != Color.Transparent) {
                        Modifier.border(config.cardBorderWidthDp.coerceIn(0.5f, 2.5f).dp, borderCol, previewShape)
                    } else Modifier
                )
        ) {
            if (config.snowfallEnabled && config.animPreset != AnimationPreset.OFF && (config.snowfallLayer == SnowLayerMode.BACKGROUND || config.snowfallLayer == SnowLayerMode.BOTH)) {
                KeyboardSnowfallCanvas(
                    state = miniSnowState,
                    plane = SnowfallPlane.BACKGROUND,
                    isLightSurface = !miniIsDark,
                    modifier = Modifier.matchParentSize(),
                )
            }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = miniPad.dp, vertical = miniPad.dp),
            verticalArrangement = Arrangement.spacedBy(vGap),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (config.showTopBar && config.topBarButtons.isNotEmpty()) {
                val previewBtns = config.topBarButtons.take(5)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(hGap)
                ) {
                    previewBtns.forEachIndexed { idx, btnId ->
                        val btnShape = RoundedCornerShape(
                            topStart = (if (idx == 0) miniConcentric else miniTopBase).dp,
                            topEnd = (if (idx == previewBtns.lastIndex) miniConcentric else miniTopBase).dp,
                            bottomStart = miniTopBase.dp,
                            bottomEnd = miniTopBase.dp
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(22.dp)
                                .clip(btnShape)
                                .background(funcBg)
                                .then(
                                    if (showBorder) Modifier.border(0.75.dp, palette.keyBorder, btnShape)
                                    else Modifier
                                )
                                .drawWithContent {
                                    if (config.keySnowCapsEnabled) {
                                        val tl = (if (idx == 0) miniConcentric else miniTopBase).dp.toPx()
                                        val tr = (if (idx == previewBtns.lastIndex) miniConcentric else miniTopBase).dp.toPx()
                                        KeySnowCapRenderer.drawSnowCap(
                                            drawScope = this,
                                            width = size.width,
                                            height = size.height,
                                            topLeftRadiusPx = tl,
                                            topRightRadiusPx = tr,
                                            seed = btnId.hashCode(),
                                            isDarkKey = miniIsDark,
                                        )
                                    }
                                    drawContent()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = KeyboardIcons.topBarIcon(btnId),
                                contentDescription = null,
                                tint = palette.keyText,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(hGap)
            ) {
                val (leftKeys, rightKeys) = when (config.activeLanguage) {
                    "ru", "uk" -> listOf("й", "ц", "у", "к", "е") to listOf("н", "г", "ш", "щ", "з")
                    "fr" -> listOf("a", "z", "e", "r", "t") to listOf("y", "u", "i", "o", "p")
                    "de" -> listOf("q", "w", "e", "r", "t") to listOf("z", "u", "i", "o", "p")
                    "ar" -> listOf("ض", "ص", "ث", "ق", "ف") to listOf("غ", "ع", "ه", "خ", "ح")
                    "hi" -> listOf("ौ", "ै", "ा", "ी", "ू") to listOf("ब", "ह", "ग", "द", "ज")
                    else -> listOf("q", "w", "e", "r", "t") to listOf("y", "u", "i", "o", "p")
                }
                leftKeys.forEach { k ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(30.dp)
                            .then(
                                if (config.showKeyShadow) {
                                    Modifier.drawBehind {
                                        val outline = keyShape.createOutline(size, layoutDirection, this)
                                        drawKeyShadowOutline(
                                            shadowColor = palette.keyShadow,
                                            keyBgAlpha = keyBg.alpha,
                                            outline = outline,
                                            offsetPx = 1.5.dp.toPx(),
                                            scratchPath = shadowScratchPath,
                                        )
                                    }
                                } else Modifier
                            )
                            .clip(keyShape)
                            .background(keyBg)
                            .then(
                                if (showBorder) {
                                    Modifier.border(0.75.dp, palette.keyBorder, keyShape)
                                } else Modifier
                            )
                            .drawWithContent {
                                if (config.keySnowCapsEnabled) {
                                    KeySnowCapRenderer.drawSnowCap(
                                        drawScope = this,
                                        width = size.width,
                                        height = size.height,
                                        topLeftRadiusPx = keyRadius.toPx(),
                                        topRightRadiusPx = keyRadius.toPx(),
                                        seed = k.hashCode(),
                                        isDarkKey = miniIsDark,
                                    )
                                }
                                drawContent()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(k, color = palette.keyText, fontSize = fontSize, fontFamily = fontFamily, maxLines = 1)
                    }
                }
                if (isSplitPreview) {
                    Spacer(modifier = Modifier.width(14.dp))
                }
                rightKeys.forEach { k ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(30.dp)
                            .then(
                                if (config.showKeyShadow) {
                                    Modifier.drawBehind {
                                        val outline = keyShape.createOutline(size, layoutDirection, this)
                                        drawKeyShadowOutline(
                                            shadowColor = palette.keyShadow,
                                            keyBgAlpha = keyBg.alpha,
                                            outline = outline,
                                            offsetPx = 1.5.dp.toPx(),
                                            scratchPath = shadowScratchPath,
                                        )
                                    }
                                } else Modifier
                            )
                            .clip(keyShape)
                            .background(keyBg)
                            .then(
                                if (showBorder) {
                                    Modifier.border(0.75.dp, palette.keyBorder, keyShape)
                                } else Modifier
                            )
                            .drawWithContent {
                                if (config.keySnowCapsEnabled) {
                                    KeySnowCapRenderer.drawSnowCap(
                                        drawScope = this,
                                        width = size.width,
                                        height = size.height,
                                        topLeftRadiusPx = keyRadius.toPx(),
                                        topRightRadiusPx = keyRadius.toPx(),
                                        seed = k.hashCode(),
                                        isDarkKey = miniIsDark,
                                    )
                                }
                                drawContent()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(k, color = palette.keyText, fontSize = fontSize, fontFamily = fontFamily, maxLines = 1)
                    }
                }
            }
            val miniBottomConcentric = if (showMiniBottomStrip && !showMiniBottomSideButtons && bottomPreviewRadius > 0.dp) {
                (bottomPreviewRadius.value - miniPad).coerceAtLeast(funcRadius.value).dp
            } else {
                funcRadius
            }
            val mini123Shape = RoundedCornerShape(
                topStart = funcRadius,
                topEnd = funcRadius,
                bottomStart = miniBottomConcentric,
                bottomEnd = funcRadius,
            )
            val miniEnterShape = RoundedCornerShape(
                topStart = funcRadius,
                topEnd = funcRadius,
                bottomStart = funcRadius,
                bottomEnd = miniBottomConcentric,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(hGap)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1.4f)
                        .height(30.dp)
                        .then(
                            if (config.showKeyShadow) {
                                Modifier.drawBehind {
                                    val outline = mini123Shape.createOutline(size, layoutDirection, this)
                                    drawKeyShadowOutline(
                                        shadowColor = palette.keyShadow,
                                        keyBgAlpha = funcBg.alpha,
                                        outline = outline,
                                        offsetPx = 1.5.dp.toPx(),
                                        scratchPath = shadowScratchPath,
                                    )
                                }
                            } else Modifier
                        )
                        .clip(mini123Shape)
                        .background(funcBg)
                        .then(
                            if (showBorder) {
                                Modifier.border(0.75.dp, palette.keyBorder, mini123Shape)
                            } else Modifier
                        )
                        .drawWithContent {
                            if (config.keySnowCapsEnabled) {
                                KeySnowCapRenderer.drawSnowCap(
                                    drawScope = this,
                                    width = size.width,
                                    height = size.height,
                                    topLeftRadiusPx = funcRadius.toPx(),
                                    topRightRadiusPx = funcRadius.toPx(),
                                    seed = 0x313233,
                                    isDarkKey = miniIsDark,
                                )
                            }
                            drawContent()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("123", color = palette.keyText, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
                Box(
                    modifier = Modifier
                        .weight(4.3f)
                        .height(30.dp)
                        .then(
                            if (config.showKeyShadow) {
                                Modifier.drawBehind {
                                    val outline = keyShape.createOutline(size, layoutDirection, this)
                                    drawKeyShadowOutline(
                                        shadowColor = palette.keyShadow,
                                        keyBgAlpha = keyBg.alpha,
                                        outline = outline,
                                        offsetPx = 1.5.dp.toPx(),
                                        scratchPath = shadowScratchPath,
                                    )
                                }
                            } else Modifier
                        )
                        .clip(keyShape)
                        .background(keyBg)
                        .then(
                            if (showBorder) {
                                Modifier.border(0.75.dp, palette.keyBorder, keyShape)
                            } else Modifier
                        )
                        .drawWithContent {
                            if (config.keySnowCapsEnabled) {
                                KeySnowCapRenderer.drawSnowCap(
                                    drawScope = this,
                                    width = size.width,
                                    height = size.height,
                                    topLeftRadiusPx = keyRadius.toPx(),
                                    topRightRadiusPx = keyRadius.toPx(),
                                    seed = 0x53504143,
                                    isDarkKey = miniIsDark,
                                )
                            }
                            drawContent()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (config.showSpacebarLabel) {
                        val spaceText = KeyboardLayouts.languages[config.activeLanguage]?.spaceLabel ?: "space"
                        Text(spaceText, color = palette.secondaryText, fontSize = 11.sp, fontFamily = fontFamily)
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1.65f)
                        .height(30.dp)
                        .then(
                            if (config.showKeyShadow) {
                                Modifier.drawBehind {
                                    val outline = miniEnterShape.createOutline(size, layoutDirection, this)
                                    drawKeyShadowOutline(
                                        shadowColor = palette.keyShadow,
                                        keyBgAlpha = accentBg.alpha,
                                        outline = outline,
                                        offsetPx = 1.5.dp.toPx(),
                                        scratchPath = shadowScratchPath,
                                    )
                                }
                            } else Modifier
                        )
                        .clip(miniEnterShape)
                        .background(accentBg)
                        .then(
                            if (showBorder) {
                                Modifier.border(0.75.dp, palette.keyBorder, miniEnterShape)
                            } else Modifier
                        )
                        .drawWithContent {
                            if (config.keySnowCapsEnabled) {
                                KeySnowCapRenderer.drawSnowCap(
                                    drawScope = this,
                                    width = size.width,
                                    height = size.height,
                                    topLeftRadiusPx = funcRadius.toPx(),
                                    topRightRadiusPx = funcRadius.toPx(),
                                    seed = 0x454E5452,
                                    isDarkKey = miniIsDark,
                                )
                            }
                            drawContent()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = KeyboardIcons.returnIcon(),
                        contentDescription = "return",
                        tint = palette.enterText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (!config.floatingModeEnabled && config.bottomSideButtonsEnabled &&
                (config.bottomLeftButtonAction != BottomSideButtonAction.OFF || config.bottomRightButtonAction != BottomSideButtonAction.OFF)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = maxOf(config.sidePaddingDp * 0.85f, 8f).dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(config.bottomLeftButtonAction, config.bottomRightButtonAction).forEach { act ->
                        val actIcon = KeyboardIcons.bottomSideIcon(act)
                        if (actIcon != null) {
                            Box(
                                modifier = Modifier
                                    .size(width = 24.dp, height = 18.dp)
                                    .clip(CircleShape)
                                    .background(palette.funcKeyBackground.copy(alpha = 0.72f))
                                    .then(
                                        if (config.glassSpecularRim || config.showKeyBorder) {
                                            Modifier.border(
                                                0.5.dp,
                                                (if (config.glassSpecularRim) palette.glassRimTop else palette.keyBorder).copy(alpha = 0.48f),
                                                CircleShape
                                            )
                                        } else Modifier
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = actIcon,
                                    contentDescription = null,
                                    tint = palette.keyText.copy(alpha = 0.88f),
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        } else {
                            Spacer(Modifier.size(width = 24.dp, height = 18.dp))
                        }
                    }
                }
            }
            if (config.floatingModeEnabled) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .width(28.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(palette.secondaryText.copy(alpha = 0.5f))
                )
            }
        }
            if (config.snowfallEnabled && config.animPreset != AnimationPreset.OFF && (config.snowfallLayer == SnowLayerMode.FOREGROUND || config.snowfallLayer == SnowLayerMode.BOTH)) {
                KeyboardSnowfallCanvas(
                    state = miniSnowState,
                    plane = SnowfallPlane.FOREGROUND,
                    isLightSurface = !miniIsDark,
                    modifier = Modifier.matchParentSize(),
                )
            }
        }
    }
}

