package com.serenetype.keyboard.ime

import java.util.Locale

import com.serenetype.keyboard.data.cdShift
import com.serenetype.keyboard.data.LocalAppStrings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.AnimationPreset
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.KeyboardLayouts
import com.serenetype.keyboard.data.SymEnterAnim
import com.serenetype.keyboard.data.SymReturnAnim
import com.serenetype.keyboard.data.SymSwitchAnim
import com.serenetype.keyboard.gesture.GlidePoint
import com.serenetype.keyboard.gesture.KeyGeometry
import com.serenetype.keyboard.input.ActivePointer
import kotlin.math.hypot
import com.serenetype.keyboard.input.KeyDetector
import com.serenetype.keyboard.input.PointerTrackerQueue
import com.serenetype.keyboard.input.TypingTimeRecorder
import android.os.Build
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.IntSize
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.LocalLiquidGlassBackdrop
import kotlin.math.roundToInt
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Immutable
internal data class LetterKeyMeta(
    val raw: String,
    val lower: String,
    val upper: String,
    val alts: List<String>
)

@Composable
internal fun KeyRowsGrid(
    currentLayer: KeyboardLayer,
    prevLayer: KeyboardLayer,
    rowMeta: List<List<LetterKeyMeta>>,
    maxRowLen: Int,
    uniformFontSp: Float,
    shiftState: Int,
    config: KeyboardConfig,
    palette: KeyboardPalette,
    fontFamily: FontFamily,
    emojiFontFamily: FontFamily = FontFamily.Default,
    previewController: KeyPreviewController,
    rootWidthPx: Float,
    isSplit: Boolean = false,
    typingRecorder: TypingTimeRecorder,
    onActivePointersChanged: (Int) -> Unit,
    nextCharPriorsProvider: () -> Map<Char, Float>,
    touchBiasXProvider: (Char) -> Float,
    touchBiasYProvider: (Char) -> Float,
    onTouchSample: (Char, Float, Float, Float, Float) -> Unit,
    onKeyGeometryUpdate: (Map<Char, Pair<Float, Float>>, Float) -> Unit,
    onChar: (String) -> Unit,
    onCharWithPos: (String, Float?, Float?) -> Unit,
    onBackspace: () -> Unit,
    onDeleteWord: () -> Unit,
    onSwipeDeleteStart: () -> Unit = {},
    onSwipeDeleteStep: () -> Unit = {},
    onSwipeRestoreStep: () -> Unit = {},
    glideAvailable: Boolean = false,
    onGlideSwipe: (List<GlidePoint>, Map<Char, KeyGeometry>, Float) -> Unit = { _, _, _ -> },
    onShiftTap: () -> Unit,
    onSwitchLayer: (KeyboardLayer) -> Unit,
    onHaptic: () -> Unit
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val useUnifiedGrid = currentLayer == KeyboardLayer.LETTERS
    val keyDetector = remember(currentLayer, config.activeLanguage, config.showNumberRow, rowMeta) {
        KeyDetector()
    }
    val pointerQueue = remember(keyDetector) {
        PointerTrackerQueue()
    }
    val pressedKeyCounts = remember(keyDetector) {
        mutableStateMapOf<String, Int>()
    }
    val gridState = remember(keyDetector) { UnifiedGridMutableState() }
    val glidePoints = remember(keyDetector) { ArrayList<Offset>(64) }
    val glideTimestamps = remember(keyDetector) { ArrayList<Long>(64) }
    val glideTrailPath = remember { Path() }
    val glideTrailController = rememberGlideTrailController(
        config = config,
        palette = palette,
        emojiFontFamily = emojiFontFamily,
        density = density.density,
    )

    val altCellPx = remember(density) { with(density) { 40.dp.toPx() } }
    val altGapPx = remember(density) { with(density) { 4.dp.toPx() } }
    val altPadPx = remember(density) { with(density) { 6.dp.toPx() } }
    val altMarginPx = remember(density) { with(density) { 4.dp.toPx() } }
    val flickUpPx = remember(density) { with(density) { 24.dp.toPx() } }
    val edgeGuardPx = remember(density) { with(density) { 14.dp.toPx() } }
    val edgeSwipeCancelPx = remember(density) { with(density) { 22.dp.toPx() } }
    val textMeasurer = rememberTextMeasurer(cacheSize = 96)
    val rimTopColor = if (palette.glassRimTop != Color.Transparent) palette.glassRimTop else palette.keyBorder
    val rimBotColor = if (palette.glassRimBottom != Color.Transparent) palette.glassRimBottom else palette.keyBorder
    val glassIridescent = palette.glassIridescentTint
    val glassCaustic = palette.glassBottomCaustic
    val usePrismaticRim = glassIridescent != Color.Transparent && glassCaustic != Color.Transparent
    val rowRimBrushes = remember(rimTopColor, rimBotColor, glassIridescent, glassCaustic) { HashMap<Long, Brush>(8) }
    val keyRimBrushes = remember(rimTopColor, rimBotColor, glassIridescent, glassCaustic, gridState.gridRootOrigin, keyDetector.boundsVersion) { HashMap<String, Brush>(48) }
    val innerHighlight = palette.keyInnerHighlight
    val rowSheenBrushes = remember(innerHighlight, glassCaustic) { HashMap<Long, Brush>(8) }
    val altHintMap = remember(rowMeta) {
        buildMap<String, String> {
            rowMeta.forEach { row ->
                row.forEach { m ->
                    if (m.alts.isNotEmpty()) put(m.raw, m.alts.first())
                }
            }
        }
    }
    val isUpperCase = currentLayer == KeyboardLayer.LETTERS && shiftState > 0
    val labelLayouts = remember(
        useUnifiedGrid, rowMeta, isUpperCase, uniformFontSp, palette.keyText, palette.secondaryText, config.showKeyHints, fontFamily
    ) {
        if (!useUnifiedGrid) emptyMap()
        else buildMap<String, Pair<TextLayoutResult, TextLayoutResult?>> {
            val baseMainStyle = TextStyle(
                color = palette.keyText,
                fontSize = uniformFontSp.sp,
                fontWeight = FontWeight.Normal,
                fontFamily = fontFamily
            )
            val hintStyle = TextStyle(
                color = palette.secondaryText.copy(alpha = 0.72f),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = fontFamily
            )
            rowMeta.forEach { row ->
                row.forEach { meta ->
                    val raw = meta.raw
                    if (raw != "SHIFT" && raw != "BACK" && raw != "ALT_SYM" && raw != "ALT_123") {
                        val disp = if (isUpperCase) meta.upper else raw
                        val fittedSp = when {
                            disp.length <= 1 -> uniformFontSp
                            disp.length == 2 -> (uniformFontSp * 0.78f).coerceAtLeast(13f)
                            disp.length == 3 -> (uniformFontSp * 0.62f).coerceAtLeast(11f)
                            else -> (uniformFontSp * 0.50f).coerceIn(9.5f, 12.5f)
                        }
                        val styleForKey = if (fittedSp == uniformFontSp) baseMainStyle else baseMainStyle.copy(fontSize = fittedSp.sp)
                        val mainRes = textMeasurer.measure(
                            text = disp,
                            style = styleForKey,
                            maxLines = 1,
                            softWrap = false
                        )
                        val hintRes = if (config.showKeyHints && meta.alts.isNotEmpty()) {
                            val hText = if (isUpperCase) meta.alts.first().uppercase(Locale.ROOT) else meta.alts.first()
                            textMeasurer.measure(text = hText, style = hintStyle, maxLines = 1, softWrap = false)
                        } else null
                        put(raw, mainRes to hintRes)
                    }
                }
            }
        }
    }

    val latestShiftState by rememberUpdatedState(shiftState)
    val latestSmartAlpha by rememberUpdatedState(config.smartTapMode.alphaWeight)
    val latestInstantCommit by rememberUpdatedState(config.instantKeyCommit)
    val latestKeyFlicks by rememberUpdatedState(config.keyFlicksEnabled)
    val latestAltDelayMs by rememberUpdatedState(config.altCharPopupDelayMs)
    val latestPriorsProvider by rememberUpdatedState(nextCharPriorsProvider)
    val latestBiasXProvider by rememberUpdatedState(touchBiasXProvider)
    val latestBiasYProvider by rememberUpdatedState(touchBiasYProvider)
    val latestOnTouchSample by rememberUpdatedState(onTouchSample)
    val latestOnGeometryUpdate by rememberUpdatedState(onKeyGeometryUpdate)
    val latestOnCharWithPos by rememberUpdatedState(onCharWithPos)
    val latestOnActivePointersChanged by rememberUpdatedState(onActivePointersChanged)
    val latestOnHaptic by rememberUpdatedState(onHaptic)
    val latestGlideActive by rememberUpdatedState(useUnifiedGrid && glideAvailable && config.glideTypingEnabled && config.activeLanguage != "zh")
    val latestOnGlideSwipe by rememberUpdatedState(onGlideSwipe)
    val tapEffectController = LocalKeyTapEffectController.current
    val latestOnTapEffect by rememberUpdatedState<(Float, Float) -> Unit> { x, y ->
        tapEffectController?.emitTap(x, y)
    }

    DisposableEffect(keyDetector) {
        onDispose {
            pointerQueue.clear()
            latestOnActivePointersChanged(0)
            pressedKeyCounts.clear()
            gridState.gridAltsKey = null
            gridState.isGliding = false
            glidePoints.clear()
            glideTimestamps.clear()
            gridState.glidePointerId = null
        }
    }

    LaunchedEffect(keyDetector.boundsVersion) {
        if (useUnifiedGrid && keyDetector.boundsVersion > 0) {
            delay(16L)
            val (centers, avgW) = keyDetector.snapshotGeometry()
            if (centers.size >= 20) {
                latestOnGeometryUpdate(centers, avgW)
            }
        }
    }

    val cornerPx = remember(density, config.cornerRadiusDp) { with(density) { config.cornerRadiusDp.dp.toPx() } }
    val shadowOffsetPx = remember(density) { with(density) { 1.5.dp.toPx() } }
    val shadowScratchPath = remember { Path() }

    val borderWidthPx = remember(density) { with(density) { 0.75.dp.toPx() } }
    val gridCornerRad = remember(cornerPx) { CornerRadius(cornerPx, cornerPx) }
    val gridBorderStroke = remember(borderWidthPx) { Stroke(width = borderWidthPx) }
    val waveSample = remember { WaveReactionSample() }

    fun commitPointerKey(p: ActivePointer, rootPos: Offset) {
        if (p.committed || p.altsTriggered) return
        p.committed = true
        typingRecorder.markActivity(android.os.SystemClock.uptimeMillis())
        latestOnCharWithPos(p.label, rootPos.x, rootPos.y)
        if (p.keyId.length == 1 && p.keyId[0].isLetter()) {
            latestOnTouchSample(
                p.keyId[0],
                rootPos.x - p.rect.center.x,
                rootPos.y - p.rect.center.y,
                p.rect.width,
                p.rect.height
            )
        }
    }

    fun releaseVisualForPointer(p: ActivePointer) {
        p.holdJob?.cancel()
        if (!p.visualReleased && !p.altsTriggered) {
            p.visualReleased = true
            val c = (pressedKeyCounts[p.keyId] ?: 1) - 1
            if (c <= 0) pressedKeyCounts.remove(p.keyId) else pressedKeyCounts[p.keyId] = c
        }
        previewController.hide(p.pointerId)
    }

    val shiftIcon = KeyboardIcons.shiftIcon(shiftState)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onPlaced { coords -> gridState.gridRootOrigin = coords.positionInRoot() }
            .then(
                if (useUnifiedGrid) {
                    Modifier
                        .unifiedGridCanvas(
                            keyDetector = keyDetector,
                            gridCornerRad = gridCornerRad,
                            cornerPx = cornerPx,
                            config = config,
                            palette = palette,
                            gridRootOriginProvider = { gridState.gridRootOrigin },
                            shadowOffsetPx = shadowOffsetPx,
                            shadowScratchPath = shadowScratchPath,
                            innerHighlight = innerHighlight,
                            glassCaustic = glassCaustic,
                            glassIridescent = glassIridescent,
                            usePrismaticRim = usePrismaticRim,
                            rimTopColor = rimTopColor,
                            rimBotColor = rimBotColor,
                            rowSheenBrushes = rowSheenBrushes,
                            keyRimBrushes = keyRimBrushes,
                            rowRimBrushes = rowRimBrushes,
                            gridBorderStroke = gridBorderStroke,
                            glassIsDark = palette.keyBackground.luminance() < 0.48f,
                            labelLayouts = labelLayouts,
                            pressedKeyCounts = pressedKeyCounts,
                            glideTrailVersionProvider = { gridState.glideTrailVersion },
                            glideTrailController = glideTrailController,
                            isGlidingProvider = { gridState.isGliding },
                            glidePoints = glidePoints,
                            glideTrailPath = glideTrailPath,
                            tapEffectController = tapEffectController,
                            densityPx = density.density,
                            waveSample = waveSample,
                        )
                } else Modifier
            )
            .then(
                if (useUnifiedGrid) {
                    Modifier.unifiedGridPointerInput(
                        keyDetector = keyDetector,
                        pointerQueue = pointerQueue,
                        state = gridState,
                        pressedKeyCounts = pressedKeyCounts,
                        previewController = previewController,
                        typingRecorder = typingRecorder,
                        scope = scope,
                        glidePoints = glidePoints,
                        glideTimestamps = glideTimestamps,
                        glideTrailController = glideTrailController,
                        rootWidthPx = rootWidthPx,
                        altCellPx = altCellPx,
                        altGapPx = altGapPx,
                        altPadPx = altPadPx,
                        altMarginPx = altMarginPx,
                        flickUpPx = flickUpPx,
                        edgeGuardPx = edgeGuardPx,
                        edgeSwipeCancelPx = edgeSwipeCancelPx,
                        latestShiftStateProvider = { latestShiftState },
                        latestSmartAlphaProvider = { latestSmartAlpha },
                        latestInstantCommitProvider = { latestInstantCommit },
                        latestKeyFlicksProvider = { latestKeyFlicks },
                        latestAltDelayMsProvider = { latestAltDelayMs.toLong() },
                        latestPriorsProvider = latestPriorsProvider,
                        latestBiasXProvider = latestBiasXProvider,
                        latestBiasYProvider = latestBiasYProvider,
                        latestOnActivePointersChanged = latestOnActivePointersChanged,
                        latestOnHaptic = latestOnHaptic,
                        altHintMap = altHintMap,
                        latestGlideActiveProvider = { latestGlideActive },
                        latestOnGlideSwipe = latestOnGlideSwipe,
                        latestOnCharWithPos = latestOnCharWithPos,
                        latestOnTapEffect = { x, y -> latestOnTapEffect(x, y) },
                        commitPointerKey = ::commitPointerKey,
                        releaseVisualForPointer = ::releaseVisualForPointer,
                    )
                } else Modifier
            ),
        verticalArrangement = Arrangement.spacedBy(config.verticalGapDp.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val gridMaxWidth = maxWidth
            val splitGapDp = if (isSplit) (gridMaxWidth * 0.14f).coerceIn(40.dp, 88.dp) else 0.dp
            val effectiveGridWidth = if (isSplit) (gridMaxWidth - splitGapDp).coerceAtLeast(180.dp) else gridMaxWidth
            val gapDp = if (maxRowLen >= 11) {
                (config.horizontalGapDp - 0.5f).coerceAtLeast(2.2f).dp
            } else {
                config.horizontalGapDp.dp
            }
            val unitKeyWidth = ((effectiveGridWidth - gapDp * (maxRowLen - 1)) / maxRowLen).coerceAtLeast(22.dp)

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(config.verticalGapDp.dp)
            ) {
                val totalRows = rowMeta.size
                rowMeta.forEachIndexed { rowIdx, rowKeys ->
                    val funcKeysInRow = rowKeys.count { it.raw == "SHIFT" || it.raw == "BACK" || it.raw == "ALT_SYM" || it.raw == "ALT_123" }
                    val letterKeysInRow = rowKeys.size - funcKeysInRow
                    val minFuncWidth = unitKeyWidth * if (maxRowLen >= 11) 1.24f else 1.32f
                    val rawRemaining = effectiveGridWidth - unitKeyWidth * letterKeysInRow - gapDp * (rowKeys.size - 1)
                    val (rowKeyWidth, funcWidth) = if (currentLayer == KeyboardLayer.NUMPAD || funcKeysInRow == 0) {
                        unitKeyWidth to unitKeyWidth
                    } else if (rawRemaining / funcKeysInRow >= minFuncWidth) {
                        unitKeyWidth to (rawRemaining / funcKeysInRow)
                    } else if (letterKeysInRow > 0) {
                        val rowLetterW = ((effectiveGridWidth - minFuncWidth * funcKeysInRow - gapDp * (rowKeys.size - 1)) / letterKeysInRow)
                            .coerceAtLeast(20.dp)
                        rowLetterW to minFuncWidth
                    } else {
                        unitKeyWidth to (rawRemaining / funcKeysInRow).coerceAtLeast(unitKeyWidth)
                    }
                    val splitIdx = (rowKeys.size + 1) / 2

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gapDp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val isSymLayer = currentLayer == KeyboardLayer.SYM1 || currentLayer == KeyboardLayer.SYM2
                        val wasSymLayer = prevLayer == KeyboardLayer.SYM1 || prevLayer == KeyboardLayer.SYM2
                        val isSymEnterWave = isSymLayer && prevLayer == KeyboardLayer.LETTERS && config.symEnterAnim == SymEnterAnim.WAVE
                        val isSymSwitchWave = isSymLayer && wasSymLayer && prevLayer != currentLayer && config.symSwitchAnim == SymSwitchAnim.WAVE
                        val isReturnWave = currentLayer == KeyboardLayer.LETTERS && wasSymLayer && config.symReturnAnim == SymReturnAnim.WAVE
                        val isSymWave = isSymEnterWave || isSymSwitchWave || isReturnWave
                        rowKeys.forEachIndexed { colIdx, meta ->
                            if (isSplit && colIdx == splitIdx) {
                                Spacer(modifier = Modifier.width((splitGapDp - gapDp * 2).coerceAtLeast(16.dp)))
                            }
                            key(rowIdx, colIdx, meta.raw) {
                                val key = meta.raw
                            val distFrom123 = (totalRows - 1 - rowIdx).coerceAtLeast(0) * 16 + colIdx * 9
                            val keyWaveDelay = if (isSymWave) distFrom123.coerceAtMost(95) else 0
                            val keyWaveTag = if (isSymWave) currentLayer else null
                            when (key) {
                                "SHIFT" -> {
                                    FuncKeyCap(
                                        modifier = Modifier.width(funcWidth),
                                        height = config.keyHeightDp.dp,
                                        radius = config.funcCornerRadiusDp.dp,
                                        config = config,
                                        palette = palette,
                                        isActive = shiftState > 0,
                                        onClick = onShiftTap
                                    ) {
                                        Icon(
                                            imageVector = shiftIcon,
                                            contentDescription = LocalAppStrings.current.cdShift,
                                            tint = if (shiftState > 0) palette.accentText else palette.keyText,
                                            modifier = Modifier.size(23.dp)
                                        )
                                    }
                                }

                                "BACK" -> {
                                    BackspaceKeyCap(
                                        modifier = Modifier.width(funcWidth),
                                        height = config.keyHeightDp.dp,
                                        radius = config.funcCornerRadiusDp.dp,
                                        config = config,
                                        palette = palette,
                                        waveDelayMs = keyWaveDelay,
                                        waveKey = keyWaveTag,
                                        onSwipeDeleteStart = onSwipeDeleteStart,
                                        onSwipeDeleteStep = {
                                            typingRecorder.markActivity(android.os.SystemClock.uptimeMillis())
                                            onSwipeDeleteStep()
                                        },
                                        onSwipeRestoreStep = {
                                            typingRecorder.markActivity(android.os.SystemClock.uptimeMillis())
                                            onSwipeRestoreStep()
                                        },
                                        onBackspace = {
                                            typingRecorder.markActivity(android.os.SystemClock.uptimeMillis())
                                            onBackspace()
                                        },
                                        onDeleteWord = {
                                            typingRecorder.markActivity(android.os.SystemClock.uptimeMillis())
                                            onDeleteWord()
                                        }
                                    )
                                }

                                "ALT_SYM" -> {
                                    FuncKeyCap(
                                        modifier = Modifier.width(funcWidth),
                                        height = config.keyHeightDp.dp,
                                        radius = config.funcCornerRadiusDp.dp,
                                        config = config,
                                        palette = palette,
                                        waveDelayMs = keyWaveDelay,
                                        waveKey = keyWaveTag,
                                        onClick = { onHaptic(); onSwitchLayer(KeyboardLayer.SYM2) }
                                    ) {
                                        Text(
                                            text = "#+=",
                                            color = palette.keyText,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            fontFamily = fontFamily,
                                            letterSpacing = 0.5.sp,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }

                                "ALT_123" -> {
                                    FuncKeyCap(
                                        modifier = Modifier.width(funcWidth),
                                        height = config.keyHeightDp.dp,
                                        radius = config.funcCornerRadiusDp.dp,
                                        config = config,
                                        palette = palette,
                                        waveDelayMs = keyWaveDelay,
                                        waveKey = keyWaveTag,
                                        onClick = { onHaptic(); onSwitchLayer(KeyboardLayer.SYM1) }
                                    ) {
                                        Text(
                                            text = "123",
                                            color = palette.keyText,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            fontFamily = fontFamily,
                                            letterSpacing = 0.5.sp,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }

                                else -> {
                                    val label = if (currentLayer == KeyboardLayer.LETTERS && shiftState > 0) {
                                        meta.upper
                                    } else key
                                    val alts = meta.alts

                                    if (useUnifiedGrid) {
                                        val onBounds = remember(keyDetector, key) {
                                            { rect: Rect -> keyDetector.updateKeyBounds(key, rect) }
                                        }
                                        val onDismiss = remember { { gridState.gridAltsKey = null; gridState.gridAltsTouchRootX = Float.NaN } }
                                        GridLetterKeyCap(
                                            modifier = Modifier.width(rowKeyWidth),
                                            accessibilityLabel = label,
                                            alts = alts,
                                            uppercaseAlts = shiftState > 0,
                                            height = config.keyHeightDp.dp,
                                            fontFamily = fontFamily,
                                            palette = palette,
                                            glassRimEnabled = config.glassSpecularRim,
                                            showKeyBorder = config.showKeyBorder,
                                            morphedFromPreview = config.showKeyPopup,
                                            containerWidthPx = rootWidthPx,
                                            showAlts = gridState.gridAltsKey == key,
                                            altsSelectedIdx = if (gridState.gridAltsKey == key) gridState.gridAltsSelectedIdx else -1,
                                            altsTouchRootX = if (gridState.gridAltsKey == key) gridState.gridAltsTouchRootX else Float.NaN,
                                            onDismissAlts = onDismiss,
                                            onBoundsChanged = onBounds,
                                            onCommitAlt = onChar,
                                            onAccessibilityActivate = { onChar(label) },
                                        )
                                    } else {
                                        CharKeyCap(
                                            modifier = Modifier.width(rowKeyWidth),
                                            label = label,
                                            alts = alts,
                                            uppercaseAlts = false,
                                            height = config.keyHeightDp.dp,
                                            radius = config.cornerRadiusDp.dp,
                                            fontSizeSp = uniformFontSp,
                                            fontFamily = fontFamily,
                                            config = config,
                                            palette = palette,
                                            previewController = previewController,
                                            containerWidthPx = rootWidthPx,
                                            onHaptic = onHaptic,
                                            waveDelayMs = keyWaveDelay,
                                            waveKey = keyWaveTag,
                                            onCommit = onChar
                                        )
                                    }
                                }
                            }
                            }
                        }
                    }
                }
            }
        }
    }
}
