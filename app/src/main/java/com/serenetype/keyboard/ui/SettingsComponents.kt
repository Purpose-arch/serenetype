package com.serenetype.keyboard.ui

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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.luminance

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
    val topRadius = if (config.topCornerRadiusDp > 0f) (config.topCornerRadiusDp * 0.85f).dp else SereneTokens.RadiusOuter
    val bottomPreviewRadius = if (config.floatingModeEnabled) topRadius else SereneTokens.RadiusOuter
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
        enabled = config.snowfallEnabled,
        layerMode = config.snowfallLayer,
        speed = config.snowfallSpeed,
        directionDeg = config.snowfallDirectionDeg,
    )
    val miniIsDark = palette.keyBackground.luminance() < 0.48f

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
            if (config.snowfallEnabled && (config.snowfallLayer == SnowLayerMode.BACKGROUND || config.snowfallLayer == SnowLayerMode.BOTH)) {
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
                                .drawWithContent {
                                    drawContent()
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
                                }
                                .then(
                                    if (showBorder) Modifier.border(0.75.dp, palette.keyBorder, btnShape)
                                    else Modifier
                                ),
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
                                    Modifier
                                        .offset(y = 1.5.dp)
                                        .background(palette.keyShadow, RoundedCornerShape(keyRadius))
                                        .offset(y = (-1.5).dp)
                                } else Modifier
                            )
                            .clip(RoundedCornerShape(keyRadius))
                            .background(keyBg)
                            .drawWithContent {
                                drawContent()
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
                            }
                            .then(
                                if (showBorder) {
                                    Modifier.border(0.75.dp, palette.keyBorder, RoundedCornerShape(keyRadius))
                                } else Modifier
                            ),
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
                                    Modifier
                                        .offset(y = 1.5.dp)
                                        .background(palette.keyShadow, RoundedCornerShape(keyRadius))
                                        .offset(y = (-1.5).dp)
                                } else Modifier
                            )
                            .clip(RoundedCornerShape(keyRadius))
                            .background(keyBg)
                            .drawWithContent {
                                drawContent()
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
                            }
                            .then(
                                if (showBorder) {
                                    Modifier.border(0.75.dp, palette.keyBorder, RoundedCornerShape(keyRadius))
                                } else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(k, color = palette.keyText, fontSize = fontSize, fontFamily = fontFamily, maxLines = 1)
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(hGap)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1.4f)
                        .height(30.dp)
                        .clip(RoundedCornerShape(funcRadius))
                        .background(funcBg)
                        .drawWithContent {
                            drawContent()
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
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("123", color = palette.keyText, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
                Box(
                    modifier = Modifier
                        .weight(4.3f)
                        .height(30.dp)
                        .clip(RoundedCornerShape(keyRadius))
                        .background(keyBg)
                        .drawWithContent {
                            drawContent()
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
                        }
                        .then(
                            if (showBorder) {
                                Modifier.border(0.75.dp, palette.keyBorder, RoundedCornerShape(keyRadius))
                            } else Modifier
                        ),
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
                        .clip(RoundedCornerShape(funcRadius))
                        .background(accentBg)
                        .drawWithContent {
                            drawContent()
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
            if (config.snowfallEnabled && (config.snowfallLayer == SnowLayerMode.FOREGROUND || config.snowfallLayer == SnowLayerMode.BOTH)) {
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

internal fun expressiveShape(index: Int, count: Int, outerRadius: androidx.compose.ui.unit.Dp = SereneTokens.RadiusOuter): Shape {
    if (count <= 1) return RoundedCornerShape(outerRadius)
    return when (index) {
        0 -> RoundedCornerShape(topStart = outerRadius, topEnd = outerRadius, bottomStart = 6.dp, bottomEnd = 6.dp)
        count - 1 -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = outerRadius, bottomEnd = outerRadius)
        else -> RoundedCornerShape(6.dp)
    }
}

@Composable
internal fun DictDownloadRow(
    title: String,
    isDownloaded: Boolean,
    isEnabled: Boolean,
    isLoading: Boolean,
    progress: Float?,
    shape: Shape,
    onDownload: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val s = LocalAppStrings.current
    Surface(
        onClick = { if (!BuildConfig.IS_OFFLINE_BUILD && !isLoading && !isDownloaded) onDownload() },
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Medium)
                if (isLoading && progress != null) {
                    Text(
                        text = "${(progress * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else if (isDownloaded && !isEnabled) {
                    Text(
                        text = s.dictDisabledLabel(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            when {
                isLoading -> {
                    if (progress != null) {
                        CircularProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.4.dp
                        )
                    } else {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.4.dp)
                    }
                }
                isDownloaded -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LiquidGlassSwitch(
                        checked = isEnabled,
                        onCheckedChange = onToggleEnabled
                    )
                    if (!BuildConfig.IS_OFFLINE_BUILD) {
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = s.actionDelete,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
                else -> Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = s.emojiDownloadDesc,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
internal fun CleanNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.98f else 1f,
        animationSpec = SereneMotion.PressSpring,
        label = "NavRowScale"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .clickable(interactionSource = interactionSource, indication = LocalIndication.current, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun ExpressiveRadioRow(
    title: String,
    selected: Boolean,
    shape: Shape,
    subtitle: String? = null,
    onSelect: () -> Unit
) {
    val rowColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = SereneMotion.ColorTween,
        label = "ExpressiveRadioRowBg"
    )
    Surface(
        onClick = onSelect,
        shape = shape,
        color = rowColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrEmpty()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            LiquidGlassRadioButton(selected = selected, onClick = onSelect)
        }
    }
}

@Composable
internal fun ExpressiveSwitchRow(
    title: String,
    checked: Boolean,
    shape: Shape,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
            LiquidGlassSwitch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
internal fun SliderItem(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    onChangeFinished: () -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(valueText, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
        }
        LiquidGlassSlider(
            value = value,
            onValueChange = onChange,
            onValueChangeFinished = onChangeFinished,
            valueRange = range
        )
    }
}
