package com.serenetype.keyboard.ime

import com.serenetype.keyboard.theme.*
import kotlin.math.abs
import kotlin.math.roundToInt

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ClipboardFrostedTabPill(
    labels: List<String>,
    selectedIndex: Int,
    palette: KeyboardPalette,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val count = labels.size.coerceAtLeast(1)
    val latestOnSelect by rememberUpdatedState(onSelect)
    var trackWidthPx by remember { mutableIntStateOf(0) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(selectedIndex.toFloat()) }
    val haptic = LocalHapticFeedback.current

    val padPx = with(density) { 2.5.dp.toPx() }
    val innerW = (trackWidthPx - padPx * 2f).coerceAtLeast(1f)
    val segW = innerW / count.toFloat()

    val animIdx by animateFloatAsState(
        targetValue = if (isDragging) dragFraction else selectedIndex.toFloat(),
        animationSpec = if (isDragging) {
            spring(dampingRatio = 0.95f, stiffness = Spring.StiffnessHigh)
        } else {
            spring(dampingRatio = 0.78f, stiffness = 360f)
        },
        label = "ClipTabPos"
    )
    val pillScale by animateFloatAsState(
        targetValue = if (isDragging) 1.06f else 1f,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 400f),
        label = "ClipTabScale"
    )
    val targetIdx = if (isDragging) dragFraction else selectedIndex.toFloat()
    val liquidStretch = (abs(animIdx - targetIdx) * 0.24f).coerceIn(0f, 0.14f)
    val pillScaleX = pillScale * (1f + liquidStretch)
    val pillScaleY = pillScale / (1f + liquidStretch * 0.65f)

    Box(
        modifier = modifier
            .height(32.dp)
            .clip(CircleShape)
            .background(palette.funcKeyBackground.copy(alpha = 0.65f))
            .border(0.6.dp, palette.divider, CircleShape)
            .onSizeChanged { trackWidthPx = it.width }
            .pointerInput(count) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val curInner = (size.width - padPx * 2f).coerceAtLeast(1f)
                    val curSegW = curInner / count.toFloat()
                    val downX = down.position.x
                    val touchSlop = viewConfiguration.touchSlop * 0.5f
                    var startedDrag = false
                    var lastIdx = ((downX - padPx) / curSegW).toInt().coerceIn(0, count - 1)

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                val chosen = ((change.position.x - padPx) / curSegW).toInt().coerceIn(0, count - 1)
                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                latestOnSelect(chosen)
                                break
                            }
                            if (!startedDrag && abs(change.position.x - downX) > touchSlop) {
                                startedDrag = true
                                isDragging = true
                            }
                            if (startedDrag) {
                                change.consume()
                                val frac = ((change.position.x - padPx - curSegW * 0.5f) / curSegW)
                                    .coerceIn(0f, (count - 1).toFloat())
                                dragFraction = frac
                                val curIdx = frac.roundToInt().coerceIn(0, count - 1)
                                if (curIdx != lastIdx) {
                                    lastIdx = curIdx
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                }
                            }
                        }
                    } finally {
                        isDragging = false
                    }
                }
            }
            .padding(2.5.dp)
    ) {
        if (trackWidthPx > 0) {
            val pillW = with(density) { segW.toDp() }
            Box(
                modifier = Modifier
                    .width(pillW)
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = animIdx * segW
                        scaleX = pillScaleX
                        scaleY = pillScaleY
                    }
                    .sereneGlassSurface(
                        shape = CircleShape,
                        backgroundColor = palette.keyBackground,
                        palette = palette,
                        showBorder = true
                    )
            )
        }

        val activeIdx = if (isDragging) dragFraction.roundToInt().coerceIn(0, count - 1) else selectedIndex
        Row(
            modifier = Modifier.fillMaxSize().zIndex(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            labels.forEachIndexed { idx, title ->
                val isCur = idx == activeIdx
                val labelColor by animateColorAsState(
                    targetValue = if (isCur) palette.keyText else palette.secondaryText,
                    animationSpec = tween(130),
                    label = "ClipTabLabelColor"
                )
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        color = labelColor,
                        fontSize = 12.sp,
                        fontWeight = if (isCur) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

