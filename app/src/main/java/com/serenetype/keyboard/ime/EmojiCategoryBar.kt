package com.serenetype.keyboard.ime

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.liquidGlassBackdropSource
import com.serenetype.keyboard.theme.liquidGlassLens
import com.serenetype.keyboard.theme.rememberLiquidGlassBackdropState
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun EmojiFrostedCategoryBar(
    icons: List<ImageVector>,
    selectedIndex: Int,
    pagerFraction: Float,
    isPagerScrolling: Boolean,
    suppressPagerSync: Boolean = false,
    animEnabled: Boolean,
    palette: KeyboardPalette,
    contentDescriptions: List<String>,
    onPreviewChange: (Int?) -> Unit,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val count = icons.size.coerceAtLeast(1)
    val maxIdxF = (count - 1).toFloat()
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestOnPreviewChange by rememberUpdatedState(onPreviewChange)
    var trackWidthPx by remember { mutableIntStateOf(0) }
    var trackHeightPx by remember { mutableIntStateOf(0) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(selectedIndex.toFloat()) }

    val padPx = with(density) { 2.5.dp.toPx() }
    val innerW = (trackWidthPx - padPx * 2f).coerceAtLeast(1f)
    val innerH = (trackHeightPx - padPx * 2f).coerceAtLeast(1f)
    val segW = innerW / count.toFloat()
    val pillWidthPx = segW.coerceAtLeast(innerH).coerceAtMost(innerW)

    fun fractionAtLocalX(localX: Float, curSegW: Float): Float {
        return ((localX - curSegW * 0.5f) / curSegW).coerceIn(0f, maxIdxF)
    }

    fun indexAtLocalX(localX: Float, curSegW: Float): Int {
        return (localX / curSegW).toInt().coerceIn(0, count - 1)
    }

    val catBackdropState = rememberLiquidGlassBackdropState()
    val catAnim = remember { Animatable(pagerFraction.coerceIn(0f, maxIdxF)) }
    var dragVelX by remember { mutableFloatStateOf(0f) }
    val targetFraction = (if (suppressPagerSync) selectedIndex.toFloat() else pagerFraction).coerceIn(0f, maxIdxF)

    LaunchedEffect(isDragging, dragFraction, targetFraction, isPagerScrolling, suppressPagerSync, animEnabled) {
        when {
            isDragging -> {
                val prev = catAnim.value
                catAnim.snapTo(dragFraction.coerceIn(0f, maxIdxF))
                val delta = dragFraction - prev
                dragVelX = (dragVelX * 0.5f + (delta * 14f).coerceIn(-1.5f, 1.5f) * 0.5f)
            }
            !animEnabled -> {
                dragVelX = 0f
                catAnim.snapTo(targetFraction)
            }
            isPagerScrolling && !suppressPagerSync -> {
                val prev = catAnim.value
                catAnim.snapTo(pagerFraction.coerceIn(0f, maxIdxF))
                val delta = pagerFraction - prev
                dragVelX = (dragVelX * 0.5f + (delta * 14f).coerceIn(-1.5f, 1.5f) * 0.5f)
            }
            else -> {
                dragVelX = 0f
                // Critically damped spring prevents edge overshoot/bounce at first & last category.
                catAnim.animateTo(
                    targetValue = targetFraction,
                    animationSpec = spring(dampingRatio = 1.0f, stiffness = 520f),
                )
            }
        }
    }

    val animIdx = catAnim.value.coerceIn(0f, maxIdxF)
    val pillTranslationX = (animIdx * segW + segW * 0.5f - pillWidthPx * 0.5f)
        .coerceIn(0f, (innerW - pillWidthPx).coerceAtLeast(0f))
    // Taper stretch smoothly to zero at both track ends so the glass pill never pushes past the capsule rim.
    val edgeDist = minOf(animIdx, maxIdxF - animIdx).coerceAtLeast(0f)
    val edgeFactor = (edgeDist / 0.65f).coerceIn(0f, 1f)
    val rawVelocity = if (isDragging || isPagerScrolling) dragVelX else (catAnim.velocity / 9f).coerceIn(-1.5f, 1.5f)
    val catVelocity = rawVelocity * edgeFactor
    val catStretch = (abs(catVelocity) * 0.09f).coerceIn(0f, 0.14f)
    val isMoving = isDragging || (isPagerScrolling && !suppressPagerSync)
    val pillScale by animateFloatAsState(
        targetValue = if (isMoving) 1.04f + 0.04f * edgeFactor else 1f,
        animationSpec = if (animEnabled) spring(dampingRatio = 0.88f, stiffness = 420f) else tween(0),
        label = "EmojiCatScale",
    )
    val isDark = palette.trayBackground.red * 0.299f + palette.trayBackground.green * 0.587f + palette.trayBackground.blue * 0.114f < 0.45f
    val trackBg = if (isDark) Color.Black.copy(alpha = 0.28f) else palette.keyText.copy(alpha = 0.08f)
    val pillRim = remember(isDark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (isDark) 0.36f else 0.92f),
                Color.White.copy(alpha = if (isDark) 0.08f else 0.25f),
            )
        )
    }

    Box(
        modifier = modifier
            .height(32.dp)
            .clip(CircleShape)
            .background(trackBg)
            .border(0.7.dp, Color.White.copy(alpha = if (isDark) 0.10f else 0.24f), CircleShape)
            .onSizeChanged {
                trackWidthPx = it.width
                trackHeightPx = it.height
            }
            .pointerInput(count) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val curInner = (size.width - padPx * 2f).coerceAtLeast(1f)
                    val curSegW = curInner / count.toFloat()
                    val downX = down.position.x
                    val touchSlop = viewConfiguration.touchSlop * 0.5f
                    var startedDrag = false
                    var selectedOnRelease = false
                    var lastHapticIdx = indexAtLocalX((downX - padPx).coerceIn(0f, curInner), curSegW)

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                val chosen = indexAtLocalX((change.position.x - padPx).coerceIn(0f, curInner), curSegW)
                                selectedOnRelease = true
                                isDragging = false
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                // Keep preview pinned to chosen index; EmojiPickerPanel clears it when pager settles.
                                latestOnSelect(chosen)
                                break
                            }
                            if (!startedDrag && abs(change.position.x - downX) > touchSlop) {
                                startedDrag = true
                                val localX = (change.position.x - padPx).coerceIn(0f, curInner)
                                dragFraction = fractionAtLocalX(localX, curSegW)
                                isDragging = true
                                latestOnPreviewChange(lastHapticIdx)
                            }
                            if (startedDrag) {
                                change.consume()
                                val localX = (change.position.x - padPx).coerceIn(0f, curInner)
                                val frac = fractionAtLocalX(localX, curSegW)
                                dragFraction = frac
                                val curIdx = frac.roundToInt().coerceIn(0, count - 1)
                                if (curIdx != lastHapticIdx) {
                                    lastHapticIdx = curIdx
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestOnPreviewChange(curIdx)
                                }
                            }
                        }
                    } finally {
                        isDragging = false
                        // Only clear preview on cancel; on normal release keep chosen index pinned until pager finishes.
                        if (startedDrag && !selectedOnRelease) {
                            latestOnPreviewChange(null)
                        }
                    }
                }
            }
            .padding(2.5.dp),
    ) {
        val activeIdx = when {
            isDragging -> dragFraction.roundToInt().coerceIn(0, count - 1)
            isPagerScrolling && !suppressPagerSync -> pagerFraction.roundToInt().coerceIn(0, count - 1)
            else -> selectedIndex
        }
        Row(
            modifier = Modifier
                .fillMaxSize()
                .liquidGlassBackdropSource(catBackdropState),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icons.forEachIndexed { idx, vec ->
                val active = idx == activeIdx
                val iconTint by animateColorAsState(
                    targetValue = if (active) palette.keyText else palette.secondaryText,
                    animationSpec = if (animEnabled) tween(120) else tween(0),
                    label = "EmojiTabTint",
                )
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = vec,
                        contentDescription = contentDescriptions.getOrNull(idx),
                        tint = iconTint,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }

        if (trackWidthPx > 0) {
            val pillW = with(density) { pillWidthPx.toDp() }
            val lensTint = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.26f)
            val refractionAmount by animateDpAsState(
                targetValue = if (isMoving) 24.dp else 16.dp,
                animationSpec = tween(150),
                label = "EmojiCatRefraction",
            )
            val domeZoom by animateFloatAsState(
                targetValue = if (isMoving) 0.10f else 0.065f,
                animationSpec = tween(150),
                label = "EmojiCatDomeZoom",
            )
            Box(
                modifier = Modifier
                    .width(pillW)
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = pillTranslationX
                        scaleX = pillScale * (1f + catStretch)
                        scaleY = pillScale * (1f - catStretch * 0.40f)
                    }
                    .shadow(
                        elevation = if (isMoving) 5.dp else 2.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = 0.22f),
                        spotColor = Color.Black.copy(alpha = 0.22f),
                    )
                    .clip(CircleShape)
                    .liquidGlassLens(
                        backdropState = catBackdropState,
                        enabled = true,
                        cornerRadiusDp = 16.dp,
                        isDark = isDark,
                        tintColor = lensTint,
                        refractionHeightDp = 10.dp,
                        refractionAmountDp = refractionAmount,
                        domeZoom = domeZoom,
                        dispersion = 0.018f,
                        velocity = Offset(catVelocity, 0f),
                        backdropOffsetProvider = { Offset(pillTranslationX, 0f) },
                    )
                    .border(0.9.dp, pillRim, CircleShape),
            )
        }
    }
}
