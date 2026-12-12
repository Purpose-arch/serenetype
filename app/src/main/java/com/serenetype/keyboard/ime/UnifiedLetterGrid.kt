package com.serenetype.keyboard.ime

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
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.unit.IntSize
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.LiquidGlassShaderController
import com.serenetype.keyboard.theme.LocalLiquidGlassBackdrop
import kotlin.math.roundToInt
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
    var gridRootOrigin by remember { mutableStateOf(Offset.Zero) }
    var gridAltsKey by remember { mutableStateOf<String?>(null) }
    var gridAltsSelectedIdx by remember { mutableIntStateOf(0) }
    var gridAltsTouchRootX by remember { mutableFloatStateOf(Float.NaN) }
    val glidePoints = remember(keyDetector) { ArrayList<Offset>(64) }
    val glideTimestamps = remember(keyDetector) { ArrayList<Long>(64) }
    var glidePointerId by remember(keyDetector) { mutableStateOf<PointerId?>(null) }
    var isGliding by remember(keyDetector) { mutableStateOf(false) }
    var glideTrailVersion by remember(keyDetector) { mutableIntStateOf(0) }
    var glideStartKeyId by remember(keyDetector) { mutableStateOf("") }
    var glideCrossedSecondKey by remember(keyDetector) { mutableStateOf(false) }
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
    val keyRimBrushes = remember(rimTopColor, rimBotColor, glassIridescent, glassCaustic, gridRootOrigin, keyDetector.boundsVersion) { HashMap<String, Brush>(48) }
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
                            val hText = if (isUpperCase) meta.alts.first().uppercase() else meta.alts.first()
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

    val glassClipPath = remember { Path() }
    val graphicsContext = LocalGraphicsContext.current
    val backdropState = LocalLiquidGlassBackdrop.current
    val useRealGlass = config.realLiquidGlassEnabled && backdropState != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val glassIsDark = palette.keyBackground.luminance() < 0.48f
    val glassRefrHPx = remember(density) { with(density) { 11.dp.toPx() } }
    val glassClarity = config.liquidGlassTransparency.coerceIn(0f, 1f)
    val glassRefrScale = 0.72f + 0.48f * glassClarity
    val glassRefrAmtPx = remember(density, glassRefrScale) { with(density) { 22.dp.toPx() * glassRefrScale } }
    val glassPressedRefrAmtPx = remember(density, glassRefrScale) { with(density) { 30.dp.toPx() * glassRefrScale } }
    val keyGlassLayers = remember(keyDetector) { HashMap<String, GraphicsLayer>(40) }
    val keyGlassControllers = remember(keyDetector) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) HashMap<String, LiquidGlassShaderController>(40) else HashMap()
    }

    DisposableEffect(keyDetector) {
        onDispose {
            keyGlassLayers.values.forEach { graphicsContext.releaseGraphicsLayer(it) }
            keyGlassLayers.clear()
            keyGlassControllers.clear()
            pointerQueue.clear()
            latestOnActivePointersChanged(0)
            pressedKeyCounts.clear()
            gridAltsKey = null
            isGliding = false
            glidePoints.clear()
            glideTimestamps.clear()
            glidePointerId = null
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
            .onPlaced { coords -> gridRootOrigin = coords.positionInRoot() }
            .then(
                if (useUnifiedGrid) {
                    Modifier
                        .drawBehind {
                            keyDetector.boundsVersion
                            val entries = keyDetector.getDrawEntries()
                            val cr = gridCornerRad
                            val showShadow = config.showKeyShadow
                            val showBorder = (config.showKeyBorder || config.glassSpecularRim) && palette.keyBorder != Color.Transparent
                            val originX = gridRootOrigin.x
                            val originY = gridRootOrigin.y
                            val keyBg = palette.keyBackground
                            for (i in entries.indices) {
                                val e = entries[i]
                                val keyId = e.key
                                val rect = e.rect
                                val left = rect.left - originX
                                val top = rect.top - originY
                                val sz = Size(rect.width, rect.height)
                                if (showShadow) {
                                    drawKeyShadowRoundRect(
                                        shadowColor = palette.keyShadow,
                                        keyBgAlpha = keyBg.alpha,
                                        topLeft = Offset(left, top),
                                        size = sz,
                                        cornerRadius = cr,
                                        offsetPx = shadowOffsetPx,
                                        scratchPath = shadowScratchPath,
                                    )
                                }
                                if (useRealGlass && backdropState != null && backdropState.hasRecorded && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val kw = sz.width.roundToInt()
                                    val kh = sz.height.roundToInt()
                                    if (kw > 2 && kh > 2) {
                                        val layer = keyGlassLayers.getOrPut(keyId) { graphicsContext.createGraphicsLayer() }
                                        val ctrl = keyGlassControllers.getOrPut(keyId) { LiquidGlassShaderController() }
                                        val effect = ctrl.buildRenderEffect(
                                            size = sz,
                                            cornerRadiusPx = cornerPx,
                                            blurPx = 0f,
                                            refractionHeightPx = glassRefrHPx,
                                            refractionAmountPx = glassRefrAmtPx,
                                            domeZoom = 0.045f,
                                            dispersion = 0.014f,
                                            vibrancy = if (glassIsDark) 1.24f else 1.32f,
                                            touchPos = Offset(-1f, -1f),
                                            touchStrength = 0f,
                                            velocity = Offset.Zero,
                                            isDark = glassIsDark,
                                        )
                                        layer.renderEffect = effect?.asComposeRenderEffect()
                                        val bx = rect.left - backdropState.originInRoot.x
                                        val by = rect.top - backdropState.originInRoot.y
                                        layer.record(this, layoutDirection, IntSize(kw, kh)) {
                                            translate(-bx, -by) {
                                                drawLayer(backdropState.graphicsLayer)
                                            }
                                        }
                                        glassClipPath.rewind()
                                        glassClipPath.addRoundRect(
                                            RoundRect(left, top, left + sz.width, top + sz.height, cr)
                                        )
                                        clipPath(glassClipPath) {
                                            translate(left, top) {
                                                drawLayer(layer)
                                            }
                                        }
                                    }
                                }
                                drawRoundRect(
                                    color = keyBg,
                                    topLeft = Offset(left, top),
                                    size = sz,
                                    cornerRadius = cr
                                )
                                if (innerHighlight != Color.Transparent) {
                                    val sheenKey = (top.toBits().toLong() shl 32) or (sz.height.toBits().toLong() and 0xFFFFFFFFL)
                                    val keySheenBrush = rowSheenBrushes.getOrPut(sheenKey) {
                                        if (glassCaustic != Color.Transparent) {
                                            Brush.verticalGradient(
                                                0.0f to innerHighlight.copy(alpha = (innerHighlight.alpha * 1.25f).coerceAtMost(0.55f)),
                                                0.28f to innerHighlight.copy(alpha = innerHighlight.alpha * 0.42f),
                                                0.58f to Color.Transparent,
                                                1.0f to glassCaustic,
                                                startY = top,
                                                endY = top + sz.height
                                            )
                                        } else {
                                            Brush.verticalGradient(
                                                colors = listOf(innerHighlight, Color.Transparent),
                                                startY = top,
                                                endY = top + sz.height
                                            )
                                        }
                                    }
                                    drawRoundRect(
                                        brush = keySheenBrush,
                                        topLeft = Offset(left, top),
                                        size = sz,
                                        cornerRadius = cr
                                    )
                                }
                                if (showBorder) {
                                    val keyRimBrush = if (usePrismaticRim) {
                                        keyRimBrushes.getOrPut(keyId) {
                                            Brush.linearGradient(
                                                0.0f to rimTopColor,
                                                0.34f to glassIridescent,
                                                0.68f to rimBotColor,
                                                1.0f to glassCaustic,
                                                start = Offset(left, top),
                                                end = Offset(left + sz.width, top + sz.height)
                                            )
                                        }
                                    } else {
                                        val cacheKey = (top.toBits().toLong() shl 32) or (sz.height.toBits().toLong() and 0xFFFFFFFFL)
                                        rowRimBrushes.getOrPut(cacheKey) {
                                            Brush.verticalGradient(
                                                colors = listOf(rimTopColor, rimBotColor),
                                                startY = top,
                                                endY = top + sz.height
                                            )
                                        }
                                    }
                                    drawRoundRect(
                                        brush = keyRimBrush,
                                        topLeft = Offset(left, top),
                                        size = sz,
                                        cornerRadius = cr,
                                        style = gridBorderStroke
                                    )
                                }
                                if (config.keySnowCapsEnabled) {
                                    KeySnowCapRenderer.drawSnowCap(
                                        drawScope = this,
                                        left = left,
                                        top = top,
                                        width = sz.width,
                                        height = sz.height,
                                        topLeftRadiusPx = cornerPx,
                                        topRightRadiusPx = cornerPx,
                                        seed = keyId.hashCode(),
                                        isDarkKey = glassIsDark,
                                    )
                                }
                                val layouts = labelLayouts[keyId]
                                if (layouts != null) {
                                    val mainLayout = layouts.first
                                    val tx = left + (sz.width - mainLayout.size.width) * 0.5f
                                    val ty = top + (sz.height - mainLayout.size.height) * 0.5f
                                    drawText(mainLayout, topLeft = Offset(tx, ty))
                                    val hintLayout = layouts.second
                                    if (hintLayout != null) {
                                        val hx = left + sz.width - hintLayout.size.width - 4.5f
                                        val hy = top + 2.5f
                                        drawText(hintLayout, topLeft = Offset(hx, hy))
                                    }
                                }
                            }
                        }
                        .drawBehind {
                            if (pressedKeyCounts.isEmpty()) return@drawBehind
                            val entries = keyDetector.getDrawEntries()
                            val cr = gridCornerRad
                            val showBorder = (config.showKeyBorder || config.glassSpecularRim) && palette.keyBorder != Color.Transparent
                            val originX = gridRootOrigin.x
                            val originY = gridRootOrigin.y
                            val pressedBg = palette.keyPressedBackground
                            for (i in entries.indices) {
                                val e = entries[i]
                                if ((pressedKeyCounts[e.key] ?: 0) <= 0) continue
                                val rect = e.rect
                                val left = rect.left - originX
                                val top = rect.top - originY
                                val sz = Size(rect.width, rect.height)
                                if (useRealGlass && backdropState != null && backdropState.hasRecorded && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val kw = sz.width.roundToInt()
                                    val kh = sz.height.roundToInt()
                                    if (kw > 2 && kh > 2) {
                                        val layer = keyGlassLayers.getOrPut(e.key) { graphicsContext.createGraphicsLayer() }
                                        val ctrl = keyGlassControllers.getOrPut(e.key) { LiquidGlassShaderController() }
                                        val effect = ctrl.buildRenderEffect(
                                            size = sz,
                                            cornerRadiusPx = cornerPx,
                                            blurPx = 0f,
                                            refractionHeightPx = glassRefrHPx,
                                            refractionAmountPx = glassPressedRefrAmtPx,
                                            domeZoom = 0.09f,
                                            dispersion = 0.018f,
                                            vibrancy = if (glassIsDark) 1.28f else 1.36f,
                                            touchPos = Offset(sz.width * 0.5f, sz.height * 0.5f),
                                            touchStrength = 0.7f,
                                            velocity = Offset.Zero,
                                            isDark = glassIsDark,
                                        )
                                        layer.renderEffect = effect?.asComposeRenderEffect()
                                        val bx = rect.left - backdropState.originInRoot.x
                                        val by = rect.top - backdropState.originInRoot.y
                                        layer.record(this, layoutDirection, IntSize(kw, kh)) {
                                            translate(-bx, -by) {
                                                drawLayer(backdropState.graphicsLayer)
                                            }
                                        }
                                        glassClipPath.rewind()
                                        glassClipPath.addRoundRect(
                                            RoundRect(left, top, left + sz.width, top + sz.height, cr)
                                        )
                                        clipPath(glassClipPath) {
                                            translate(left, top) {
                                                drawLayer(layer)
                                            }
                                        }
                                    }
                                }
                                drawRoundRect(
                                    color = pressedBg,
                                    topLeft = Offset(left, top),
                                    size = sz,
                                    cornerRadius = cr
                                )
                                if (innerHighlight != Color.Transparent) {
                                    drawRoundRect(
                                        color = innerHighlight.copy(alpha = (innerHighlight.alpha * 1.55f).coerceAtMost(0.52f)),
                                        topLeft = Offset(left, top),
                                        size = sz,
                                        cornerRadius = cr
                                    )
                                }
                                if (useRealGlass) {
                                    drawRoundRect(
                                        color = Color.White.copy(alpha = if (glassIsDark) 0.24f else 0.42f),
                                        topLeft = Offset(left, top),
                                        size = sz,
                                        cornerRadius = cr,
                                        style = gridBorderStroke
                                    )
                                }
                                if (showBorder) {
                                    val keyRimBrush = if (usePrismaticRim) {
                                        keyRimBrushes[e.key]
                                    } else {
                                        val cacheKey = (top.toBits().toLong() shl 32) or (sz.height.toBits().toLong() and 0xFFFFFFFFL)
                                        rowRimBrushes[cacheKey]
                                    }
                                    if (keyRimBrush != null) {
                                        drawRoundRect(
                                            brush = keyRimBrush,
                                            topLeft = Offset(left, top),
                                            size = sz,
                                            cornerRadius = cr,
                                            style = gridBorderStroke
                                        )
                                    }
                                }
                                if (config.keySnowCapsEnabled) {
                                    KeySnowCapRenderer.drawSnowCap(
                                        drawScope = this,
                                        left = left,
                                        top = top,
                                        width = sz.width,
                                        height = sz.height,
                                        topLeftRadiusPx = cornerPx,
                                        topRightRadiusPx = cornerPx,
                                        seed = e.key.hashCode(),
                                        isDarkKey = glassIsDark,
                                    )
                                }
                                val layouts = labelLayouts[e.key]
                                if (layouts != null) {
                                    val mainLayout = layouts.first
                                    val tx = left + (sz.width - mainLayout.size.width) * 0.5f
                                    val ty = top + (sz.height - mainLayout.size.height) * 0.5f
                                    drawText(mainLayout, topLeft = Offset(tx, ty))
                                    val hintLayout = layouts.second
                                    if (hintLayout != null) {
                                        val hx = left + sz.width - hintLayout.size.width - 4.5f
                                        val hy = top + 2.5f
                                        drawText(hintLayout, topLeft = Offset(hx, hy))
                                    }
                                }
                            }
                        }
                        .drawWithContent {
                            drawContent()
                            if (glideTrailVersion >= 0) {
                                with(glideTrailController) {
                                    drawTrail(
                                        isGliding = isGliding,
                                        glidePoints = glidePoints,
                                        glideTrailPath = glideTrailPath,
                                        originX = gridRootOrigin.x,
                                        originY = gridRootOrigin.y,
                                        palette = palette,
                                    )
                                }
                            }
                        }
                } else Modifier
            )
            .then(
                if (useUnifiedGrid) {
                    Modifier.pointerInput(keyDetector, pointerQueue) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                val nowMs = android.os.SystemClock.uptimeMillis()
                                for (change in event.changes) {
                                    if (change.changedToDown() && !change.isConsumed) {
                                        val rootPos = gridRootOrigin + change.position
                                        if (pointerQueue.isNoiseTap(rootPos, nowMs, keyDetector.avgKeyWidthPx)) {
                                            continue
                                        }
                                        val best = keyDetector.detectKey(
                                            rootPos = rootPos,
                                            priors = latestPriorsProvider(),
                                            alphaWeight = latestSmartAlpha,
                                            biasXProvider = latestBiasXProvider,
                                            biasYProvider = latestBiasYProvider
                                        ) ?: continue

                                        val (bestKey, rect) = best
                                        val label = if (latestShiftState > 0) bestKey.uppercase() else bestKey
                                        typingRecorder.onKeyInput(nowMs)

                                        pressedKeyCounts[bestKey] = (pressedKeyCounts[bestKey] ?: 0) + 1
                                        previewController.show(
                                            pointerId = change.id,
                                            label = label,
                                            centerX = rect.center.x,
                                            topY = rect.top
                                        )

                                        val alts = KeyboardLayouts.altChars[bestKey.lowercase()].orEmpty()
                                        val instant = latestInstantCommit && alts.isEmpty()
                                        val ptr = ActivePointer(
                                            pointerId = change.id,
                                            keyId = bestKey,
                                            label = label,
                                            rect = rect,
                                            downTimeMs = nowMs,
                                            downPos = rootPos,
                                            lastPos = rootPos
                                        )
                                        val wasEmpty = pointerQueue.activeCount == 0
                                        pointerQueue.add(ptr)
                                        latestOnActivePointersChanged(pointerQueue.activeCount)
                                        if (latestGlideActive && wasEmpty && !instant) {
                                            glidePointerId = change.id
                                            isGliding = false
                                            glideStartKeyId = bestKey
                                            glideCrossedSecondKey = false
                                            glidePoints.clear()
                                            glidePoints.add(rootPos)
                                            glideTimestamps.clear()
                                            glideTimestamps.add(nowMs)
                                        } else {
                                            if (isGliding) glideTrailVersion++
                                            isGliding = false
                                            glideStartKeyId = ""
                                            glideCrossedSecondKey = false
                                            glidePoints.clear()
                                            glideTimestamps.clear()
                                            glidePointerId = null
                                            glideTrailController.onEnd()
                                        }

                                        if (instant) {
                                            commitPointerKey(ptr, rootPos)
                                        } else if (alts.isNotEmpty()) {
                                            ptr.holdJob = scope.launch {
                                                delay(latestAltDelayMs.toLong())
                                                ptr.altsTriggered = true
                                                if (!ptr.visualReleased) {
                                                    ptr.visualReleased = true
                                                    val c = (pressedKeyCounts[ptr.keyId] ?: 1) - 1
                                                    if (c <= 0) pressedKeyCounts.remove(ptr.keyId) else pressedKeyCounts[ptr.keyId] = c
                                                }
                                                previewController.hideImmediate(change.id)
                                                gridAltsTouchRootX = ptr.lastPos.x
                                                gridAltsSelectedIdx = computeAltPopupIndex(
                                                    touchRootX = ptr.lastPos.x,
                                                    anchorCenterX = ptr.rect.center.x,
                                                    itemCount = alts.size,
                                                    cellPx = altCellPx,
                                                    gapPx = altGapPx,
                                                    padPx = altPadPx,
                                                    containerWidthPx = rootWidthPx,
                                                    marginPx = altMarginPx
                                                )
                                                gridAltsKey = ptr.keyId
                                                latestOnHaptic()
                                            }
                                        }
                                    } else if (change.pressed) {
                                        val ptr = pointerQueue.find(change.id) ?: continue
                                        val rootPos = gridRootOrigin + change.position
                                        if (ptr.altsTriggered) {
                                            gridAltsTouchRootX = rootPos.x
                                            val alts = KeyboardLayouts.altChars[ptr.keyId.lowercase()].orEmpty()
                                            if (alts.size > 1) {
                                                val idx = computeAltPopupIndex(
                                                    touchRootX = rootPos.x,
                                                    anchorCenterX = ptr.rect.center.x,
                                                    itemCount = alts.size,
                                                    cellPx = altCellPx,
                                                    gapPx = altGapPx,
                                                    padPx = altPadPx,
                                                    containerWidthPx = rootWidthPx,
                                                    marginPx = altMarginPx
                                                )
                                                if (idx != gridAltsSelectedIdx) {
                                                    gridAltsSelectedIdx = idx
                                                    latestOnHaptic()
                                                }
                                            }
                                            continue
                                        }
                                        if (ptr.committed) continue
                                        ptr.lastPos = rootPos
                                        // Edge back-gesture guard: cancel if started at extreme edge and swiped inward horizontally
                                        val startedAtEdge = ptr.downPos.x <= edgeGuardPx || (rootWidthPx > 0f && ptr.downPos.x >= rootWidthPx - edgeGuardPx)
                                        if (startedAtEdge && kotlin.math.abs(rootPos.x - ptr.downPos.x) > edgeSwipeCancelPx &&
                                            kotlin.math.abs(rootPos.y - ptr.downPos.y) < flickUpPx
                                        ) {
                                            releaseVisualForPointer(ptr)
                                            pointerQueue.remove(change.id)
                                            latestOnActivePointersChanged(pointerQueue.activeCount)
                                            continue
                                        }
                                        // Quick upward flick commits primary alt-char immediately
                                        if (latestKeyFlicks && (rootPos.y - ptr.downPos.y) <= -flickUpPx &&
                                            (nowMs - ptr.downTimeMs) <= 220L
                                        ) {
                                            val flickAlt = altHintMap[ptr.keyId]
                                            if (flickAlt != null) {
                                                ptr.holdJob?.cancel()
                                                ptr.committed = true
                                                val outAlt = if (latestShiftState > 0) flickAlt.uppercase() else flickAlt
                                                typingRecorder.markActivity(nowMs)
                                                latestOnCharWithPos(outAlt, null, null)
                                                latestOnHaptic()
                                                releaseVisualForPointer(ptr)
                                                continue
                                            }
                                        }
                                        if (latestGlideActive && pointerQueue.activeCount == 1 && change.id == glidePointerId) {
                                            val lastPt = glidePoints.lastOrNull()
                                            if (lastPt == null || hypot(rootPos.x - lastPt.x, rootPos.y - lastPt.y) >= 4f) {
                                                glidePoints.add(rootPos)
                                                glideTimestamps.add(nowMs)
                                                if (isGliding) {
                                                    glideTrailVersion++
                                                    glideTrailController.onMove(rootPos.x, rootPos.y)
                                                }
                                            }
                                            val travel = hypot(rootPos.x - ptr.downPos.x, rootPos.y - ptr.downPos.y)
                                            val minThreshold = (keyDetector.avgKeyWidthPx * 1.12f).coerceAtLeast(36f)
                                            if (!glideCrossedSecondKey && travel > keyDetector.avgKeyWidthPx * 0.55f) {
                                                val curHover = keyDetector.detectKey(
                                                    rootPos = rootPos,
                                                    priors = emptyMap(),
                                                    alphaWeight = 0f,
                                                    biasXProvider = { 0f },
                                                    biasYProvider = { 0f }
                                                )
                                                if (curHover != null && curHover.first != glideStartKeyId) {
                                                    glideCrossedSecondKey = true
                                                }
                                            }
                                            val strongTravel = (keyDetector.avgKeyWidthPx * 1.45f).coerceAtLeast(48f)
                                            if (!isGliding && travel > minThreshold && (glideCrossedSecondKey || travel > strongTravel)) {
                                                isGliding = true
                                                glideTrailVersion++
                                                ptr.holdJob?.cancel()
                                                releaseVisualForPointer(ptr)
                                            }
                                        } else if (isGliding) {
                                            isGliding = false
                                            glideTrailVersion++
                                            glideStartKeyId = ""
                                            glideCrossedSecondKey = false
                                            glidePoints.clear()
                                            glideTimestamps.clear()
                                            glidePointerId = null
                                            glideTrailController.onEnd()
                                        }
                                        if (isGliding && change.id == glidePointerId) {
                                            continue
                                        }
                                        if (keyDetector.isMajorEnoughMove(ptr.rect, rootPos)) {
                                            val moved = keyDetector.detectKey(
                                                rootPos = rootPos,
                                                priors = emptyMap(),
                                                alphaWeight = 0f,
                                                biasXProvider = latestBiasXProvider,
                                                biasYProvider = latestBiasYProvider
                                            )
                                            if (moved != null && moved.first != ptr.keyId) {
                                                ptr.holdJob?.cancel()
                                                if (!ptr.visualReleased) {
                                                    val oldC = (pressedKeyCounts[ptr.keyId] ?: 1) - 1
                                                    if (oldC <= 0) pressedKeyCounts.remove(ptr.keyId) else pressedKeyCounts[ptr.keyId] = oldC
                                                }
                                                ptr.visualReleased = false
                                                ptr.keyId = moved.first
                                                ptr.rect = moved.second
                                                ptr.label = if (latestShiftState > 0) moved.first.uppercase() else moved.first
                                                pressedKeyCounts[ptr.keyId] = (pressedKeyCounts[ptr.keyId] ?: 0) + 1
                                                previewController.show(
                                                    pointerId = change.id,
                                                    label = ptr.label,
                                                    centerX = ptr.rect.center.x,
                                                    topY = ptr.rect.top
                                                )
                                                val newAlts = KeyboardLayouts.altChars[ptr.keyId.lowercase()].orEmpty()
                                                if (newAlts.isNotEmpty()) {
                                                    ptr.holdJob = scope.launch {
                                                        delay(latestAltDelayMs.toLong())
                                                        ptr.altsTriggered = true
                                                        if (!ptr.visualReleased) {
                                                            ptr.visualReleased = true
                                                            val c = (pressedKeyCounts[ptr.keyId] ?: 1) - 1
                                                            if (c <= 0) pressedKeyCounts.remove(ptr.keyId) else pressedKeyCounts[ptr.keyId] = c
                                                        }
                                                        previewController.hideImmediate(change.id)
                                                        gridAltsTouchRootX = ptr.lastPos.x
                                                        gridAltsSelectedIdx = computeAltPopupIndex(
                                                            touchRootX = ptr.lastPos.x,
                                                            anchorCenterX = ptr.rect.center.x,
                                                            itemCount = newAlts.size,
                                                            cellPx = altCellPx,
                                                            gapPx = altGapPx,
                                                            padPx = altPadPx,
                                                            containerWidthPx = rootWidthPx,
                                                            marginPx = altMarginPx
                                                        )
                                                        gridAltsKey = ptr.keyId
                                                        latestOnHaptic()
                                                    }
                                                }
                                            }
                                        }
                                    } else if (!change.pressed) {
                                        val rootPos = gridRootOrigin + change.position
                                        val notCancelled = !change.isConsumed
                                        if (notCancelled) {
                                            pointerQueue.recordUp(rootPos, nowMs)
                                            pointerQueue.releaseOlderThan(change.id) { older ->
                                                releaseVisualForPointer(older)
                                                if (older.altsTriggered) {
                                                    val alts = KeyboardLayouts.altChars[older.keyId.lowercase()].orEmpty()
                                                    val rawAlt = alts.getOrNull(gridAltsSelectedIdx)
                                                    if (rawAlt != null) {
                                                        val outAlt = if (latestShiftState > 0) rawAlt.uppercase() else rawAlt
                                                        latestOnCharWithPos(outAlt, null, null)
                                                    }
                                                    if (gridAltsKey == older.keyId) gridAltsKey = null
                                                } else {
                                                    commitPointerKey(older, older.lastPos)
                                                }
                                            }
                                        }
                                        val ptr = pointerQueue.remove(change.id)
                                        latestOnActivePointersChanged(pointerQueue.activeCount)
                                        if (ptr != null) {
                                            releaseVisualForPointer(ptr)
                                            if (!notCancelled) {
                                                if (change.id == glidePointerId) {
                                                    isGliding = false
                                                    glidePoints.clear()
                                                    glideTimestamps.clear()
                                                    glidePointerId = null
                                                }
                                                if (gridAltsKey == ptr.keyId) gridAltsKey = null
                                            } else if (ptr.altsTriggered) {
                                                val alts = KeyboardLayouts.altChars[ptr.keyId.lowercase()].orEmpty()
                                                val rawAlt = alts.getOrNull(gridAltsSelectedIdx)
                                                if (rawAlt != null) {
                                                    val outAlt = if (latestShiftState > 0) rawAlt.uppercase() else rawAlt
                                                    latestOnCharWithPos(outAlt, null, null)
                                                }
                                                gridAltsKey = null
                                            } else if (isGliding && change.id == glidePointerId) {
                                                val totalTravel = hypot(rootPos.x - ptr.downPos.x, rootPos.y - ptr.downPos.y)
                                                if (!glideCrossedSecondKey && totalTravel < keyDetector.avgKeyWidthPx * 1.55f) {
                                                    commitPointerKey(ptr, ptr.downPos)
                                                } else {
                                                    ptr.committed = true
                                                    val lastPt = glidePoints.lastOrNull()
                                                    if (lastPt == null || hypot(rootPos.x - lastPt.x, rootPos.y - lastPt.y) >= 1f) {
                                                        glidePoints.add(rootPos)
                                                        glideTimestamps.add(nowMs)
                                                    }
                                                    if (glidePoints.size >= 2) {
                                                        val pts = glidePoints.mapIndexed { idx, off ->
                                                            GlidePoint(off.x, off.y, glideTimestamps.getOrElse(idx) { nowMs })
                                                        }
                                                        val geomMap = HashMap<Char, KeyGeometry>(40)
                                                        keyDetector.getAllBounds().forEach { (k, r) ->
                                                            if (k.length == 1 && k[0].isLetter()) {
                                                                val ch = k[0].lowercaseChar()
                                                                val bx = latestBiasXProvider(ch).coerceIn(-r.width * 0.25f, r.width * 0.25f)
                                                                val by = latestBiasYProvider(ch).coerceIn(-r.height * 0.25f, r.height * 0.25f)
                                                                geomMap[ch] = KeyGeometry(ch, r.center.x + bx, r.center.y + by, r.width, r.height)
                                                            }
                                                        }
                                                        latestOnGlideSwipe(pts, geomMap, keyDetector.avgKeyWidthPx)
                                                    }
                                                }
                                                isGliding = false
                                                glideTrailVersion++
                                                glideStartKeyId = ""
                                                glideCrossedSecondKey = false
                                                glidePoints.clear()
                                                glideTimestamps.clear()
                                                glidePointerId = null
                                                glideTrailController.onEnd()
                                            } else if (!ptr.committed) {
                                                val w = ptr.rect.width.coerceAtLeast(1f)
                                                val h = ptr.rect.height.coerceAtLeast(1f)
                                                val inBounds = rootPos.x in (ptr.rect.left - w * 0.45f)..(ptr.rect.right + w * 0.45f) &&
                                                    rootPos.y in (ptr.rect.top - h * 0.6f)..(ptr.rect.bottom + h * 0.6f)
                                                if (inBounds) {
                                                    commitPointerKey(ptr, rootPos)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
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
                                            contentDescription = "shift",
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
                                        val onDismiss = remember { { gridAltsKey = null; gridAltsTouchRootX = Float.NaN } }
                                        GridLetterKeyCap(
                                            modifier = Modifier.width(rowKeyWidth),
                                            alts = alts,
                                            uppercaseAlts = shiftState > 0,
                                            height = config.keyHeightDp.dp,
                                            fontFamily = fontFamily,
                                            palette = palette,
                                            glassRimEnabled = config.glassSpecularRim,
                                            showKeyBorder = config.showKeyBorder,
                                            morphedFromPreview = config.showKeyPopup,
                                            containerWidthPx = rootWidthPx,
                                            showAlts = gridAltsKey == key,
                                            altsSelectedIdx = if (gridAltsKey == key) gridAltsSelectedIdx else -1,
                                            altsTouchRootX = if (gridAltsKey == key) gridAltsTouchRootX else Float.NaN,
                                            onDismissAlts = onDismiss,
                                            onBoundsChanged = onBounds,
                                            onCommitAlt = onChar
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
