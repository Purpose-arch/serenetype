package com.serenetype.keyboard.ime

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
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
    val shownAtMs: Long,
    val id: Long = 0L,
)

@Stable
internal class KeyPreviewController(private val scope: CoroutineScope) {
    val maxSlots = 6
    val slots = mutableStateListOf<KeyPreviewState?>(*arrayOfNulls(maxSlots))
    private val hideJobs = arrayOfNulls<Job>(maxSlots)
    private var nextId = 1L
    private var nextSlot = 0

    var active: KeyPreviewState? by mutableStateOf(null)
        private set

    fun show(pointerId: PointerId, label: String, centerX: Float, topY: Float) {
        val now = SystemClock.uptimeMillis()
        // If this pointer already owns an active preview on a DIFFERENT key, smoothly release the old slot
        // instead of flying the letter across the keyboard.
        for (i in 0 until maxSlots) {
            val existing = slots[i] ?: continue
            if (existing.pointerId == pointerId) {
                val sameKey = existing.label == label &&
                    kotlin.math.abs(existing.centerX - centerX) < 12f &&
                    kotlin.math.abs(existing.topY - topY) < 12f
                if (sameKey) {
                    hideJobs[i]?.cancel()
                    hideJobs[i] = null
                    val refreshed = existing.copy(centerX = centerX, topY = topY, shownAtMs = now)
                    slots[i] = refreshed
                    active = refreshed
                    return
                } else {
                    hideSlotImmediate(i)
                }
            }
        }

        val slotIdx = pickSlotIndex()
        hideJobs[slotIdx]?.cancel()
        hideJobs[slotIdx] = null
        val state = KeyPreviewState(
            pointerId = pointerId,
            label = label,
            centerX = centerX,
            topY = topY,
            shownAtMs = now,
            id = nextId++,
        )
        slots[slotIdx] = state
        active = state
    }

    private fun pickSlotIndex(): Int {
        for (i in 0 until maxSlots) {
            if (slots[i] == null) return i
        }
        val chosen = nextSlot
        nextSlot = (nextSlot + 1) % maxSlots
        return chosen
    }

    fun hide(pointerId: PointerId) {
        val now = SystemClock.uptimeMillis()
        for (i in 0 until maxSlots) {
            val cur = slots[i] ?: continue
            if (cur.pointerId == pointerId) {
                val elapsed = now - cur.shownAtMs
                val lingerMs = (75L - elapsed).coerceAtLeast(24L)
                val targetId = cur.id
                hideJobs[i]?.cancel()
                hideJobs[i] = scope.launch {
                    delay(lingerMs)
                    if (slots[i]?.id == targetId) {
                        slots[i] = null
                        if (active?.id == targetId) {
                            active = slots.lastOrNull { it != null }
                        }
                    }
                }
            }
        }
    }

    fun hideImmediate(pointerId: PointerId) {
        for (i in 0 until maxSlots) {
            val cur = slots[i] ?: continue
            if (cur.pointerId == pointerId) {
                hideSlotImmediate(i)
            }
        }
    }

    private fun hideSlotImmediate(idx: Int) {
        hideJobs[idx]?.cancel()
        hideJobs[idx] = null
        val old = slots[idx]
        slots[idx] = null
        if (old != null && active?.id == old.id) {
            active = slots.lastOrNull { it != null }
        }
    }

    fun clear() {
        for (i in 0 until maxSlots) {
            hideJobs[i]?.cancel()
            hideJobs[i] = null
            slots[i] = null
        }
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
    val isDark = palette.keyBackground.luminance() < 0.5f
    val sheenScale = palette.keyBackground.alpha.coerceIn(0.30f, 1f)
    val glassSheenBrush = remember(palette.keyBackground, isDark, sheenScale) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = (if (isDark) 0.14f else 0.42f) * sheenScale),
                Color.Transparent,
                Color.Black.copy(alpha = (if (isDark) 0.08f else 0.03f) * sheenScale)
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
    val shadowDropPx = with(density) { 3.dp.toPx() }
    val minXPx = with(density) { 4.dp.toPx() }
    val minYPx = with(density) { 2.dp.toPx() }
    val gapYPx = with(density) { 8.dp.toPx() }
    val liftStartPx = with(density) { 10.dp.toPx() }
    val settleDropPx = with(density) { 4.dp.toPx() }

    Box(modifier = modifier) {
        for (idx in 0 until controller.maxSlots) {
            val preview = controller.slots[idx]
            key(idx) {
                AnchoredKeyPreviewBubble(
                    preview = preview,
                    palette = palette,
                    fontFamily = fontFamily,
                    containerWidthPx = containerWidthPx,
                    glassRimEnabled = glassRimEnabled,
                    showRim = showRim,
                    glassSheenBrush = glassSheenBrush,
                    rimBrush = rimBrush,
                    cornerRadPx = cornerRadPx,
                    rimWidthPx = rimWidthPx,
                    shadowDropPx = shadowDropPx,
                    minXPx = minXPx,
                    minYPx = minYPx,
                    gapYPx = gapYPx,
                    liftStartPx = liftStartPx,
                    settleDropPx = settleDropPx,
                )
            }
        }
    }
}

@Composable
private fun AnchoredKeyPreviewBubble(
    preview: KeyPreviewState?,
    palette: KeyboardPalette,
    fontFamily: FontFamily,
    containerWidthPx: Float,
    glassRimEnabled: Boolean,
    showRim: Boolean,
    glassSheenBrush: Brush,
    rimBrush: Brush,
    cornerRadPx: Float,
    rimWidthPx: Float,
    shadowDropPx: Float,
    minXPx: Float,
    minYPx: Float,
    gapYPx: Float,
    liftStartPx: Float,
    settleDropPx: Float,
) {
    val density = LocalDensity.current
    var anchored by remember { mutableStateOf<KeyPreviewState?>(null) }
    val animAlpha = remember { Animatable(0f) }
    val popScale = remember { Animatable(0.78f) }
    val liftOffsetPx = remember { Animatable(liftStartPx) }
    val shadowScratchPath = remember { Path() }

    LaunchedEffect(preview?.id) {
        if (preview != null) {
            anchored = preview
            coroutineScope {
                launch {
                    animAlpha.snapTo(0.25f)
                    animAlpha.animateTo(1f, tween(55, easing = SereneMotion.SmoothEase))
                }
                launch {
                    popScale.snapTo(0.78f)
                    popScale.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 860f))
                }
                launch {
                    liftOffsetPx.snapTo(liftStartPx)
                    liftOffsetPx.animateTo(0f, spring(dampingRatio = 0.80f, stiffness = 780f))
                }
            }
        } else if (anchored != null) {
            coroutineScope {
                launch { animAlpha.animateTo(0f, tween(115, easing = SereneMotion.AppleEase)) }
                launch { popScale.animateTo(0.86f, tween(115, easing = SereneMotion.AppleEase)) }
                launch { liftOffsetPx.animateTo(settleDropPx, tween(115, easing = SereneMotion.AppleEase)) }
            }
            anchored = null
        }
    }

    val state = anchored ?: return
    if (preview == null && animAlpha.value <= 0.002f) return

    val displayLabel = state.label
    val boxW = if (displayLabel.length >= 2) 58.dp else 50.dp
    val boxH = 58.dp
    val boxWPx = with(density) { boxW.toPx() }
    val boxHPx = with(density) { boxH.toPx() }
    val fittedSp = when {
        displayLabel.length <= 1 -> 30.sp
        displayLabel.length == 2 -> 24.sp
        else -> 18.sp
    }

    Box(
        modifier = Modifier
            .graphicsLayer {
                val a = animAlpha.value
                alpha = a
                val s = popScale.value
                scaleX = s
                scaleY = s
                val maxXPx = if (containerWidthPx > boxWPx + minXPx * 2f) {
                    containerWidthPx - boxWPx - minXPx
                } else minXPx
                translationX = (state.centerX - boxWPx / 2f).coerceIn(minXPx, maxXPx)
                translationY = (state.topY - boxHPx - gapYPx).coerceAtLeast(minYPx) + liftOffsetPx.value
            }
            .width(boxW)
            .height(boxH)
            .drawBehind {
                val cr = CornerRadius(cornerRadPx, cornerRadPx)
                drawKeyShadowRoundRect(
                    shadowColor = Color.Black.copy(alpha = 0.20f),
                    keyBgAlpha = palette.keyBackground.alpha,
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = cr,
                    offsetPx = shadowDropPx,
                    scratchPath = shadowScratchPath,
                )
                drawRoundRect(
                    color = palette.keyBackground,
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = cr
                )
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
