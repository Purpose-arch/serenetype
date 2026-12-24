package com.serenetype.keyboard.ime

import java.util.Locale

import com.serenetype.keyboard.data.cdReturn
import com.serenetype.keyboard.data.cdEmoji
import com.serenetype.keyboard.data.cdLanguage
import com.serenetype.keyboard.data.LocalAppStrings
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import com.serenetype.keyboard.theme.SereneMotion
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.KeyboardLayouts
import com.serenetype.keyboard.data.LanguageLayout
import com.serenetype.keyboard.theme.KeyboardPalette

@Composable
internal fun KeyboardBottomRow(
    currentLayer: KeyboardLayer,
    langLayout: LanguageLayout,
    isIncognito: Boolean = false,
    config: KeyboardConfig,
    palette: KeyboardPalette,
    fontFamily: FontFamily,
    uniformFontSp: Float,
    concentricBottomStartDp: Float = config.funcCornerRadiusDp,
    concentricBottomEndDp: Float = config.funcCornerRadiusDp,
    previewController: KeyPreviewController,
    rootWidthPx: Float,
    isSplit: Boolean = false,
    quickSymbols: List<String>,
    showQuickSymOverlay: Boolean,
    quickSymSelectedIdx: Int,
    quickSymOverlayBounds: Rect?,
    showLangMenu: Boolean,
    onShowQuickSymOverlayChange: (Boolean) -> Unit,
    onQuickSymSelectedIdxChange: (Int) -> Unit,
    onQuickSymAnchorXChange: (Float) -> Unit,
    onShowLangMenuChange: (Boolean) -> Unit,
    canTriggerUtilityTap: (Long) -> Boolean,
    onSwitchLayer: (KeyboardLayer) -> Unit,
    onHaptic: () -> Unit,
    onChar: (String) -> Unit,
    onSpace: () -> Unit,
    onEnter: () -> Unit,
    onCycleLanguage: (Int) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onMoveCursor: (Int) -> Unit = {},
    onToggleSplit: () -> Unit = {},
    onToggleFloating: () -> Unit = {},
    onToggleOneHanded: () -> Unit = {},
    onTriggerVoice: () -> Unit = {},
    onLightHaptic: () -> Unit = {},
    onMarkTypingActivity: () -> Unit
) {
    val density = LocalDensity.current
    val splitGapDp = if (isSplit) {
        val totalDp = if (rootWidthPx > 0f) with(density) { rootWidthPx.toDp() } else 600.dp
        (totalDp * 0.14f).coerceIn(40.dp, 88.dp)
    } else 0.dp
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(config.horizontalGapDp.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        config.bottomRowOrder.forEachIndexed { idx, btnId ->
            val isFirst = idx == 0
            val isLast = idx == config.bottomRowOrder.lastIndex
            key(btnId) {
                when (btnId) {
                    "123" -> {
                        Sym123KeyCap(
                            modifier = Modifier.weight(config.symKeyWeight),
                            label = if (currentLayer == KeyboardLayer.LETTERS) "123" else "abc",
                            isLettersLayer = currentLayer == KeyboardLayer.LETTERS,
                            height = config.keyHeightDp.dp,
                            radius = config.funcCornerRadiusDp.dp,
                            fontFamily = fontFamily,
                            config = config,
                            palette = palette,
                            quickSymbols = quickSymbols,
                            showOverlay = showQuickSymOverlay,
                            selectedIdx = quickSymSelectedIdx,
                            overlayBounds = quickSymOverlayBounds,
                            bottomStartOverrideDp = if (isFirst) concentricBottomStartDp else null,
                            bottomEndOverrideDp = if (isLast) concentricBottomEndDp else null,
                            onShowOverlayChange = onShowQuickSymOverlayChange,
                            onSelectedIdxChange = onQuickSymSelectedIdxChange,
                            onAnchorXChange = onQuickSymAnchorXChange,
                            onHaptic = onHaptic,
                            onTapSwitch = {
                                onSwitchLayer(if (currentLayer == KeyboardLayer.LETTERS) KeyboardLayer.SYM1 else KeyboardLayer.LETTERS)
                            },
                            onCommitSymbol = onChar
                        )
                    }

                    "COMMA" -> {
                        val (commaLabel, commaAlts) = when (langLayout.code) {
                            "zh" -> "，" to listOf(",", "、", ";")
                            "ar" -> "،" to listOf(",", ";", "؛")
                            else -> "," to listOf(";")
                        }
                        CharKeyCap(
                            modifier = Modifier.weight(config.punctWeight),
                            label = commaLabel,
                            alts = commaAlts,
                            height = config.keyHeightDp.dp,
                            radius = config.funcCornerRadiusDp.dp,
                            fontSizeSp = uniformFontSp,
                            fontFamily = fontFamily,
                            config = config,
                            palette = palette,
                            previewController = previewController,
                            containerWidthPx = rootWidthPx,
                            onHaptic = onHaptic,
                            bottomStartOverrideDp = if (isFirst) concentricBottomStartDp else null,
                            bottomEndOverrideDp = if (isLast) concentricBottomEndDp else null,
                            onCommit = onChar
                        )
                    }

                    "PERIOD" -> {
                        val (periodLabel, periodAlts) = when (langLayout.code) {
                            "zh" -> "。" to listOf(".", "？", "！", "…")
                            "ar" -> "." to listOf("؟", "!", ":", "…")
                            "hi" -> "।" to listOf(".", "?", "!", "…")
                            "es" -> "." to listOf("?", "¿", "!", "¡", "…")
                            else -> "." to listOf("?", "!", ":", "…")
                        }
                        CharKeyCap(
                            modifier = Modifier.weight(config.punctWeight),
                            label = periodLabel,
                            alts = periodAlts,
                            height = config.keyHeightDp.dp,
                            radius = config.funcCornerRadiusDp.dp,
                            fontSizeSp = uniformFontSp,
                            fontFamily = fontFamily,
                            config = config,
                            palette = palette,
                            previewController = previewController,
                            containerWidthPx = rootWidthPx,
                            onHaptic = onHaptic,
                            bottomStartOverrideDp = if (isFirst) concentricBottomStartDp else null,
                            bottomEndOverrideDp = if (isLast) concentricBottomEndDp else null,
                            onCommit = onChar
                        )
                    }

                    "GLOBE" -> {
                        Box(modifier = Modifier.weight(config.punctWeight.coerceAtLeast(0.95f))) {
                            FuncKeyCap(
                                modifier = Modifier.fillMaxWidth(),
                                height = config.keyHeightDp.dp,
                                radius = config.funcCornerRadiusDp.dp,
                                config = config,
                                palette = palette,
                                bottomStartOverrideDp = if (isFirst) concentricBottomStartDp else null,
                                bottomEndOverrideDp = if (isLast) concentricBottomEndDp else null,
                                onClick = { onCycleLanguage(1) },
                                onLongClick = { onHaptic(); onShowLangMenuChange(true) }
                            ) {
                                Icon(
                                    imageVector = KeyboardIcons.globeIcon(),
                                    contentDescription = LocalAppStrings.current.cdLanguage,
                                    tint = palette.keyText,
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            var renderLangMenu by remember { mutableStateOf(showLangMenu) }
                            val menuAnim = remember { Animatable(if (showLangMenu) 1f else 0f) }
                            LaunchedEffect(showLangMenu) {
                                if (showLangMenu) {
                                    renderLangMenu = true
                                    menuAnim.animateTo(1f, SereneMotion.PressSpring)
                                } else if (renderLangMenu) {
                                    menuAnim.animateTo(0f, tween(110, easing = SereneMotion.AppleEase))
                                    renderLangMenu = false
                                }
                            }
                            if (renderLangMenu) {
                                var menuHeightPx by remember { mutableIntStateOf(with(density) { 120.dp.roundToPx() }) }
                                val menuGapPx = with(density) { 8.dp.roundToPx() }
                                Popup(
                                    alignment = Alignment.TopStart,
                                    offset = IntOffset(0, -(menuHeightPx + menuGapPx)),
                                    onDismissRequest = { onShowLangMenuChange(false) },
                                    properties = PopupProperties(focusable = false, clippingEnabled = true)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .graphicsLayer {
                                                val p = menuAnim.value
                                                val s = 0.88f + 0.12f * p
                                                transformOrigin = TransformOrigin(0.15f, 1f)
                                                scaleX = s
                                                scaleY = s
                                                alpha = p.coerceIn(0f, 1f)
                                                translationY = (1f - p) * 16f
                                            }
                                            .onSizeChanged { menuHeightPx = it.height }
                                            .sereneGlassSurface(
                                                shape = RoundedCornerShape(16.dp),
                                                backgroundColor = palette.keyBackground,
                                                palette = palette,
                                                showBorder = config.glassSpecularRim || config.showKeyBorder
                                            )
                                            .heightIn(max = 260.dp)
                                            .verticalScroll(rememberScrollState())
                                            .padding(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        val latestOnSelectLanguage by rememberUpdatedState(onSelectLanguage)
                                        val latestOnShowLangMenuChange by rememberUpdatedState(onShowLangMenuChange)
                                        config.enabledLanguages.forEach { code ->
                                            val info = KeyboardLayouts.languages[code] ?: return@forEach
                                            val active = code == config.activeLanguage
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (active) palette.accent else Color.Transparent)
                                                    .pointerInput(code) {
                                                        detectTapGestures(onTap = {
                                                            latestOnSelectLanguage(code)
                                                            latestOnShowLangMenuChange(false)
                                                        })
                                                    }
                                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                            ) {
                                                Text(
                                                    text = info.displayName.lowercase(Locale.ROOT),
                                                    color = if (active) palette.accentText else palette.keyText,
                                                    fontSize = 14.sp,
                                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    "EMOJI" -> {
                        FuncKeyCap(
                            modifier = Modifier.weight(config.punctWeight.coerceAtLeast(0.95f)),
                            height = config.keyHeightDp.dp,
                            radius = config.funcCornerRadiusDp.dp,
                            config = config,
                            palette = palette,
                            commitOnRelease = true,
                            canTrigger = canTriggerUtilityTap,
                            bottomStartOverrideDp = if (isFirst) concentricBottomStartDp else null,
                            bottomEndOverrideDp = if (isLast) concentricBottomEndDp else null,
                            onClick = {
                                onHaptic()
                                onSwitchLayer(if (currentLayer == KeyboardLayer.EMOJI) KeyboardLayer.LETTERS else KeyboardLayer.EMOJI)
                            }
                        ) {
                            Icon(
                                imageVector = KeyboardIcons.emojiIcon(),
                                contentDescription = LocalAppStrings.current.cdEmoji,
                                tint = palette.keyText,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    "SPACE" -> {
                        if (isSplit) {
                            SpacebarKeyCap(
                                modifier = Modifier.weight(config.spaceWeight * 0.5f),
                                label = if (config.showSpacebarLabel) langLayout.spaceLabel else "",
                                height = config.keyHeightDp.dp,
                                radius = config.cornerRadiusDp.dp,
                                fontFamily = fontFamily,
                                config = config,
                                palette = palette,
                                bottomStartOverrideDp = if (isFirst) concentricBottomStartDp else null,
                                onSpace = {
                                    onMarkTypingActivity()
                                    onSpace()
                                },
                                onSwipeLanguage = onCycleLanguage,
                                onMoveCursor = onMoveCursor,
                                onToggleSplit = onToggleSplit,
                                onToggleFloating = onToggleFloating,
                                onToggleOneHanded = onToggleOneHanded,
                                onTriggerVoice = onTriggerVoice,
                                onLightHaptic = onLightHaptic
                            )
                            Spacer(modifier = Modifier.width((splitGapDp - config.horizontalGapDp.dp * 2).coerceAtLeast(16.dp)))
                        }
                        SpacebarKeyCap(
                            modifier = Modifier.weight(if (isSplit) config.spaceWeight * 0.5f else config.spaceWeight),
                            label = when {
                                !config.showSpacebarLabel -> ""
                                isIncognito -> "${langLayout.spaceLabel} · incognito"
                                else -> langLayout.spaceLabel
                            },
                            height = config.keyHeightDp.dp,
                            radius = config.cornerRadiusDp.dp,
                            fontFamily = fontFamily,
                            config = config,
                            palette = palette,
                            bottomStartOverrideDp = if (!isSplit && isFirst) concentricBottomStartDp else null,
                            bottomEndOverrideDp = if (isLast) concentricBottomEndDp else null,
                            onSpace = {
                                onMarkTypingActivity()
                                onSpace()
                            },
                            onSwipeLanguage = onCycleLanguage,
                            onMoveCursor = onMoveCursor,
                            onToggleSplit = onToggleSplit,
                            onToggleFloating = onToggleFloating,
                            onToggleOneHanded = onToggleOneHanded,
                            onTriggerVoice = onTriggerVoice,
                            onLightHaptic = onLightHaptic
                        )
                    }

                    "ENTER" -> {
                        FuncKeyCap(
                            modifier = Modifier.weight(config.enterWeight),
                            height = config.keyHeightDp.dp,
                            radius = config.funcCornerRadiusDp.dp,
                            config = config,
                            palette = palette,
                            isActive = true,
                            activeColor = palette.enterBackground,
                            bottomStartOverrideDp = if (isFirst) concentricBottomStartDp else null,
                            bottomEndOverrideDp = if (isLast) concentricBottomEndDp else null,
                            onClick = onEnter
                        ) {
                            Icon(
                                imageVector = KeyboardIcons.returnIcon(),
                                contentDescription = LocalAppStrings.current.cdReturn,
                                tint = palette.enterText,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
