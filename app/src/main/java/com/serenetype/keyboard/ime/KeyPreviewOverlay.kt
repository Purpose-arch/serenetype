package com.serenetype.keyboard.ime

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.LocalLiquidGlassBackdrop
import com.serenetype.keyboard.theme.liquidGlassLens
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Immutable
internal data class KeyPreviewState(
    val pointerId: PointerId,
    val label: String,
    val centerX: Float,
    val topY: Float,
    val shownAtMs: Long
)

@Stable
internal class KeyPreviewController(private val scope: CoroutineScope) {
    var active by mutableStateOf<KeyPreviewState?>(null)
        private set
    private var hideJob: Job? = null

    fun show(pointerId: PointerId, label: String, centerX: Float, topY: Float) {
        hideJob?.cancel()
        hideJob = null
        active = KeyPreviewState(
            pointerId = pointerId,
            label = label,
            centerX = centerX,
            topY = topY,
            shownAtMs = SystemClock.uptimeMillis()
        )
    }

    fun hide(pointerId: PointerId) {
        val cur = active ?: return
        if (cur.pointerId != pointerId) return
        val elapsed = SystemClock.uptimeMillis() - cur.shownAtMs
        val lingerMs = (95L - elapsed).coerceAtLeast(30L)
        hideJob?.cancel()
        hideJob = scope.launch {
            delay(lingerMs)
            if (active?.pointerId == pointerId) {
                active = null
            }
        }
    }

    fun hideImmediate(pointerId: PointerId) {
        hideJob?.cancel()
        hideJob = null
        if (active?.pointerId == pointerId) {
            active = null
        }
    }

    fun clear() {
        hideJob?.cancel()
        hideJob = null
        active = null
    }
}

@Composable
internal fun KeyPreviewOverlay(
    controller: KeyPreviewController,
    palette: KeyboardPalette,
    fontFamily: FontFamily,
    containerWidthPx: Float,
    glassRimEnabled: Boolean = false,
    showKeyBorder: Boolean = false,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val preview = controller.active
    var lastLabel by remember { mutableStateOf("") }
    val lastPos = remember {
        object {
            var centerX = 0f
            var topY = 0f
        }
    }
    if (preview != null) {
        lastPos.centerX = preview.centerX
        lastPos.topY = preview.topY
    }
    SideEffect {
        if (preview != null && preview.label != lastLabel) {
            lastLabel = preview.label
        }
    }
    val displayLabel = preview?.label ?: lastLabel
    val boxW = if (displayLabel.length >= 2) 58.dp else 50.dp
    val boxH = 58.dp
    val boxWPx = with(density) { boxW.toPx() }
    val boxHPx = with(density) { boxH.toPx() }
    val minXPx = with(density) { 4.dp.toPx() }
    val minYPx = with(density) { 2.dp.toPx() }
    val gapYPx = with(density) { 8.dp.toPx() }
    val liftStartPx = with(density) { 10.dp.toPx() }
    val settleDropPx = with(density) { 3.dp.toPx() }
    val slideMaxDistXPx = with(density) { 130.dp.toPx() }
    val slideMaxDistYPx = with(density) { 90.dp.toPx() }
    val shape = remember { RoundedCornerShape(16.dp) }
    val isDark = palette.keyBackground.luminance() < 0.5f
    val glassSheenBrush = remember(palette.keyBackground, isDark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (isDark) 0.10f else 0.35f),
                Color.Transparent,
                Color.Black.copy(alpha = if (isDark) 0.08f else 0.03f)
            )
        )
    }
    val showRim = (glassRimEnabled || showKeyBorder) &&
        (palette.glassRimTop != Color.Transparent || palette.glassRimBottom != Color.Transparent || palette.keyBorder != Color.Transparent)
    val rimBrush = remember(palette.glassRimTop, palette.glassRimBottom, palette.keyBorder) {
        val topCol = if (palette.glassRimTop != Color.Transparent) palette.glassRimTop else palette.keyBorder
        val botCol = if (palette.glassRimBottom != Color.Transparent) palette.glassRimBottom else palette.keyBorder
        Brush.verticalGradient(listOf(topCol, botCol))
    }
    val cornerRadPx = with(density) { 16.dp.toPx() }
    val rimWidthPx = with(density) { 0.9.dp.toPx() }
    val shadowDropPx = with(density) { 2.5.dp.toPx() }

    val isVisible = preview != null
    var wasVisible by remember { mutableStateOf(false) }
    val animAlpha = remember { Animatable(0f) }
    val popScale = remember { Animatable(0.82f) }
    val liftOffsetPx = remember { Animatable(0f) }
    val animCenterX = remember { Animatable(0f) }
    val animTopY = remember { Animatable(0f) }

    LaunchedEffect(isVisible, preview?.pointerId, preview?.label) {
        val currentPreview = preview
        if (currentPreview != null) {
            val freshOpen = !wasVisible
            wasVisible = true
            if (freshOpen) {
                animCenterX.snapTo(currentPreview.centerX)
                animTopY.snapTo(currentPreview.topY)
                coroutineScope {
                    launch {
                        animAlpha.snapTo(0.35f)
                        animAlpha.animateTo(1f, tween(65, easing = SereneMotion.SmoothEase))
                    }
                    launch {
                        popScale.snapTo(0.80f)
                        popScale.animateTo(1f, SereneMotion.AppleSnappy)
                    }
                    launch {
                        liftOffsetPx.snapTo(liftStartPx)
                        liftOffsetPx.animateTo(0f, SereneMotion.AppleInteractive)
                    }
                }
            } else {
                val dx = kotlin.math.abs(currentPreview.centerX - animCenterX.value)
                val dy = kotlin.math.abs(currentPreview.topY - animTopY.value)
                val closeMove = dx <= slideMaxDistXPx && dy <= slideMaxDistYPx
                coroutineScope {
                    launch { animAlpha.snapTo(1f) }
                    launch { liftOffsetPx.snapTo(0f) }
                    if (closeMove) {
                        val posSpec = spring<Float>(dampingRatio = 0.92f, stiffness = 1400f)
                        launch { animCenterX.animateTo(currentPreview.centerX, posSpec) }
                        launch { animTopY.animateTo(currentPreview.topY, posSpec) }
                        launch {
                            popScale.snapTo(0.95f)
                            popScale.animateTo(1f, SereneMotion.AppleInteractive)
                        }
                    } else {
                        animCenterX.snapTo(currentPreview.centerX)
                        animTopY.snapTo(currentPreview.topY)
                        launch {
                            popScale.snapTo(0.88f)
                            popScale.animateTo(1f, SereneMotion.AppleInteractive)
                        }
                    }
                }
            }
        } else {
            wasVisible = false
            coroutineScope {
                launch { animAlpha.animateTo(0f, tween(85, easing = SereneMotion.AppleEase)) }
                launch { popScale.animateTo(0.88f, tween(85, easing = SereneMotion.AppleEase)) }
                launch { liftOffsetPx.animateTo(settleDropPx, tween(85, easing = SereneMotion.AppleEase)) }
            }
        }
    }

    if (!isVisible && animAlpha.value <= 0.001f) return

    val fittedSp = when {
        displayLabel.length <= 1 -> 30.sp
        displayLabel.length == 2 -> 24.sp
        else -> 18.sp
    }

    val backdropState = LocalLiquidGlassBackdrop.current
    val previewShape = remember { RoundedCornerShape(14.dp) }
    val previewVelX = (animCenterX.velocity / 1400f).coerceIn(-1.5f, 1.5f)
    val previewVelY = (animTopY.velocity / 1400f).coerceIn(-1.5f, 1.5f)
    val previewStretch = (kotlin.math.abs(previewVelX) * 0.12f).coerceIn(0f, 0.16f)

    Box(
        modifier = modifier
            .graphicsLayer {
                val a = animAlpha.value
                alpha = a
                val s = popScale.value
                scaleX = s * (1f + previewStretch)
                scaleY = s * (1f - previewStretch * 0.45f)
                if (a > 0.001f) {
                    val maxXPx = if (containerWidthPx > boxWPx + minXPx * 2f) {
                        containerWidthPx - boxWPx - minXPx
                    } else minXPx
                    val cx = if (animCenterX.value > 0f) animCenterX.value else lastPos.centerX
                    val ty = if (animTopY.value > 0f) animTopY.value else lastPos.topY
                    translationX = (cx - boxWPx / 2f).coerceIn(minXPx, maxXPx)
                    translationY = (ty - boxHPx - gapYPx).coerceAtLeast(minYPx) + liftOffsetPx.value
                }
            }
            .width(boxW)
            .height(boxH)
            .then(
                if (backdropState != null) {
                    Modifier
                        .clip(previewShape)
                        .liquidGlassLens(
                            backdropState = backdropState,
                            enabled = true,
                            cornerRadiusDp = 14.dp,
                            isDark = isDark,
                            tintColor = palette.keyBackground,
                            refractionHeightDp = 12.dp,
                            refractionAmountDp = 18.dp,
                            domeZoom = 0.085f,
                            dispersion = 0.016f,
                            velocity = Offset(previewVelX, previewVelY),
                        )
                } else Modifier
            )
            .drawBehind {
                val cr = CornerRadius(cornerRadPx, cornerRadPx)
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.16f),
                    topLeft = Offset(0f, shadowDropPx),
                    size = Size(size.width, size.height),
                    cornerRadius = cr
                )
                if (backdropState == null) {
                    drawRoundRect(
                        color = palette.keyBackground,
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = cr
                    )
                }
                if (glassRimEnabled) {
                    drawRoundRect(
                        brush = glassSheenBrush,
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = cr
                    )
                }
                if (showRim) {
                    drawRoundRect(
                        brush = rimBrush,
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = cr,
                        style = Stroke(width = rimWidthPx)
                    )
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = displayLabel,
            color = palette.keyText,
            fontSize = fittedSp,
            fontWeight = FontWeight.Medium,
            fontFamily = fontFamily,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
internal fun CandidateStrip(
    candidates: List<String>,
    palette: KeyboardPalette,
    fontFamily: FontFamily,
    baseCornerDp: Float = 8f,
    firstTopStartDp: Float = baseCornerDp,
    lastTopEndDp: Float = baseCornerDp,
    showBorder: Boolean = false,
    animEnabled: Boolean = true,
    onCandidateClick: (String) -> Unit,
    onCandidateLongPress: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (idx in 0 until 3) {
            val cand = candidates.getOrNull(idx)
            val nextCand = candidates.getOrNull(idx + 1)
            val chipShape = remember(baseCornerDp, firstTopStartDp, lastTopEndDp, idx) {
                RoundedCornerShape(
                    topStart = (if (idx == 0) firstTopStartDp else baseCornerDp).dp,
                    topEnd = (if (idx == 2) lastTopEndDp else baseCornerDp).dp,
                    bottomStart = baseCornerDp.dp,
                    bottomEnd = baseCornerDp.dp
                )
            }
            var chipPressed by remember(idx) { mutableStateOf(false) }
            val chipScale by animateFloatAsState(
                targetValue = if (chipPressed && cand != null) 0.94f else 1f,
                animationSpec = if (animEnabled) SereneMotion.PressSpring else tween(0),
                label = "CandChipScale"
            )
            val latestCand by rememberUpdatedState(cand)
            val latestOnClick by rememberUpdatedState(onCandidateClick)
            val latestOnLongPress by rememberUpdatedState(onCandidateLongPress)
            val isPrimary = idx == 0 && cand != null

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .graphicsLayer { scaleX = chipScale; scaleY = chipScale }
                    .then(
                        if (isPrimary) {
                            Modifier.sereneGlassSurface(
                                shape = chipShape,
                                backgroundColor = palette.funcKeyBackground,
                                palette = palette,
                                showBorder = showBorder && palette.accent == Color.Transparent,
                                isPressed = chipPressed
                            )
                        } else {
                            Modifier.clip(chipShape)
                        }
                    )
                    .then(
                        if (isPrimary && palette.accent != Color.Transparent) {
                            Modifier.border(0.9.dp, palette.accent.copy(alpha = 0.35f), chipShape)
                        } else Modifier
                    )
                    .pointerInput(idx) {
                        detectTapGestures(
                            onPress = {
                                if (latestCand != null) {
                                    chipPressed = true
                                    tryAwaitRelease()
                                    chipPressed = false
                                }
                            },
                            onTap = {
                                latestCand?.let { latestOnClick(it) }
                            },
                            onLongPress = {
                                latestCand?.let { latestOnLongPress(it) }
                            }
                        )
                    }
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = cand,
                    transitionSpec = {
                        if (!animEnabled) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            (fadeIn(tween(110, easing = SereneMotion.SmoothEase)) +
                                scaleIn(tween(120, easing = SereneMotion.SmoothEase), initialScale = 0.94f))
                                .togetherWith(fadeOut(tween(80)))
                        }
                    },
                    label = "CandSlot$idx"
                ) { text ->
                    if (text != null) {
                        Text(
                            text = text,
                            color = if (idx == 0) palette.keyText else palette.secondaryText,
                            fontSize = 14.sp,
                            fontWeight = if (idx == 0) FontWeight.SemiBold else FontWeight.Normal,
                            fontFamily = fontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (idx < 2) {
                Box(
                    modifier = Modifier
                        .width(0.8.dp)
                        .height(16.dp)
                        .background(
                            if (cand != null && nextCand != null) palette.divider else Color.Transparent
                        )
                )
            }
        }
    }
}
