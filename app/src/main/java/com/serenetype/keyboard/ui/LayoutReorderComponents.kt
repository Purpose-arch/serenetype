package com.serenetype.keyboard.ui
import com.serenetype.keyboard.data.*

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import com.serenetype.keyboard.ime.KeyboardIcons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.labelFor
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.SettingsRepository
import com.serenetype.keyboard.data.TopBarButton
import com.serenetype.keyboard.theme.KeyboardPalette
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
internal fun LabeledSlider(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    onChangeFinished: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            Text(valueText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
        }
        LiquidGlassSlider(
            value = value,
            onValueChange = onChange,
            onValueChangeFinished = onChangeFinished,
            valueRange = range
        )
    }
}


/**
 * Shared two-phase horizontal hold-and-drag reorder bar:
 * - Uses actual root-relative Rects (no approximate weight division).
 * - Smoothly shifts sibling items aside while dragging; commits new order once on release.
 * - Works symmetrically left-to-right and right-to-left for any item widths (including SPACE).
 */
@Composable
internal fun HorizontalReorderRow(
    items: List<String>,
    itemWeight: (String) -> Float,
    itemHeight: androidx.compose.ui.unit.Dp,
    spacing: androidx.compose.ui.unit.Dp,
    onCommitOrder: (List<String>) -> Unit,
    itemContent: @Composable (id: String, isDragging: Boolean) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val spacingPx = with(androidx.compose.ui.platform.LocalDensity.current) { spacing.toPx() }
    val latestItems by rememberUpdatedState(items)
    val latestOnCommit by rememberUpdatedState(onCommitOrder)
    val itemRects = remember { mutableStateMapOf<String, Rect>() }

    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var targetIndex by remember { mutableIntStateOf(-1) }

    LaunchedEffect(items) {
        itemRects.keys.removeAll { it !in items }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .systemGestureExclusion()
            .pointerInput(Unit) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { startPos ->
                        val hit = itemRects.entries.firstOrNull { (_, r) -> r.contains(startPos) }?.key
                            ?: latestItems.minByOrNull { id ->
                                val r = itemRects[id]
                                if (r == null) Float.MAX_VALUE else kotlin.math.abs(startPos.x - r.center.x)
                            }
                        if (hit != null) {
                            draggingId = hit
                            dragOffsetX = 0f
                            targetIndex = latestItems.indexOf(hit)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    },
                    onDragEnd = {
                        val activeId = draggingId
                        val dst = targetIndex
                        val list = latestItems
                        draggingId = null
                        dragOffsetX = 0f
                        targetIndex = -1
                        if (activeId != null) {
                            val src = list.indexOf(activeId)
                            if (src >= 0 && dst in list.indices && src != dst) {
                                val mutable = list.toMutableList()
                                mutable.removeAt(src)
                                mutable.add(dst, activeId)
                                latestOnCommit(mutable)
                            }
                        }
                    },
                    onDragCancel = {
                        draggingId = null
                        dragOffsetX = 0f
                        targetIndex = -1
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val activeId = draggingId ?: return@detectDragGesturesAfterLongPress
                        val startRect = itemRects[activeId] ?: return@detectDragGesturesAfterLongPress
                        val list = latestItems
                        val minDx = (itemRects[list.firstOrNull()]?.left ?: 0f) - startRect.left
                        val maxDx = (itemRects[list.lastOrNull()]?.right ?: startRect.right) - startRect.right
                        dragOffsetX = (dragOffsetX + dragAmount.x).coerceIn(minDx, maxDx)

                        val fingerX = change.position.x
                        var newIdx = 0
                        for (id in list) {
                            if (id == activeId) continue
                            val r = itemRects[id] ?: continue
                            if (fingerX > r.center.x) {
                                newIdx++
                            }
                        }
                        val clampedIdx = newIdx.coerceIn(0, (list.size - 1).coerceAtLeast(0))
                        if (clampedIdx != targetIndex) {
                            targetIndex = clampedIdx
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                )
            },
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val activeId = draggingId
        val srcIdx = if (activeId != null) items.indexOf(activeId) else -1
        val activeWidthPx = if (activeId != null) (itemRects[activeId]?.width ?: 0f) else 0f

        items.forEachIndexed { idx, btnId ->
            key(btnId) {
                val isDraggingThis = activeId == btnId
                val shiftTargetPx = when {
                    activeId == null || isDraggingThis || srcIdx < 0 || targetIndex < 0 -> 0f
                    srcIdx < targetIndex && idx in (srcIdx + 1)..targetIndex -> -(activeWidthPx + spacingPx)
                    srcIdx > targetIndex && idx in targetIndex until srcIdx -> (activeWidthPx + spacingPx)
                    else -> 0f
                }
                val siblingShiftX by animateFloatAsState(
                    targetValue = shiftTargetPx,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                    label = "ReorderShift"
                )
                val dragScale by animateFloatAsState(
                    targetValue = if (isDraggingThis) 1.10f else 1f,
                    animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
                    label = "ReorderScale"
                )

                Box(
                    modifier = Modifier
                        .weight(itemWeight(btnId))
                        .height(itemHeight)
                        .zIndex(if (isDraggingThis) 12f else 0f)
                        .onGloballyPositioned { coords ->
                            if (draggingId == null) {
                                itemRects[btnId] = coords.boundsInParent()
                            }
                        }
                        .graphicsLayer {
                            translationX = when {
                                isDraggingThis -> dragOffsetX
                                activeId != null -> siblingShiftX
                                else -> 0f
                            }
                            scaleX = dragScale
                            scaleY = dragScale
                        }
                ) {
                    itemContent(btnId, isDraggingThis)
                }
            }
        }
    }
}
