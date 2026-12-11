package com.serenetype.keyboard.ime

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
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
import com.serenetype.keyboard.data.AnimationPreset
import com.serenetype.keyboard.data.ClipDeleteAnim
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.clipClearLabel
import com.serenetype.keyboard.data.clipEmptyLabel
import com.serenetype.keyboard.data.clipSearchHint
import com.serenetype.keyboard.data.clipTabLabel
import com.serenetype.keyboard.data.PanelAnim
import com.serenetype.keyboard.data.ScrollAnim
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ClipboardPanel(
    config: KeyboardConfig,
    palette: KeyboardPalette,
    clips: List<String>,
    pinnedClips: List<String>,
    onPaste: (String) -> Unit,
    onRemove: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onRemovePinned: (String) -> Unit,
    onClearAll: () -> Unit,
    onClearPinned: () -> Unit,
    onBackToLetters: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
    val pinnedSet = remember(pinnedClips) { pinnedClips.toHashSet() }
    var searchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val baseRecentClips = remember(clips, pinnedSet) { clips.filter { it !in pinnedSet } }
    val recentClips = remember(baseRecentClips, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) baseRecentClips else baseRecentClips.filter { it.contains(q, ignoreCase = true) }
    }
    val visiblePinnedClips = remember(pinnedClips, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) pinnedClips else pinnedClips.filter { it.contains(q, ignoreCase = true) }
    }
    val playedWavePages = remember { BooleanArray(2) }
    val haptic = LocalHapticFeedback.current
    val deleteThresholdPx = with(density) { 96.dp.toPx() }
    val maxSwipePx = with(density) { 132.dp.toPx() }
    val armedRedBrush = remember {
        Brush.verticalGradient(
            listOf(
                Color(0xFFBA4440).copy(alpha = 0.88f),
                Color(0xFF93302C).copy(alpha = 0.92f)
            )
        )
    }
    val unarmedRedBrush = remember {
        Brush.verticalGradient(
            listOf(
                Color(0xFFBA4440).copy(alpha = 0.68f),
                Color(0xFF93302C).copy(alpha = 0.76f)
            )
        )
    }
    val rowCount = if (config.showNumberRow) 5 else 4
    val animEnabled = config.animPreset != AnimationPreset.OFF
    val totalHeight = (config.keyHeightDp * rowCount + config.verticalGapDp * (rowCount - 1)).dp
    val s = LocalAppStrings.current
    val pinnedLabel = s.clipTabLabel(pinned = true)
    val latestOnRemove by rememberUpdatedState(onRemove)
    val latestOnRemovePinned by rememberUpdatedState(onRemovePinned)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(totalHeight)
            .systemGestureExclusion(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ClipboardFrostedTabPill(
                labels = listOf(s.clipTabLabel(pinned = false), pinnedLabel),
                selectedIndex = pagerState.targetPage,
                palette = palette,
                onSelect = { idx ->
                    scope.launch { pagerState.animateScrollToPage(idx) }
                },
                modifier = Modifier.weight(1f)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                FuncKeyCap(
                    modifier = Modifier.width(34.dp),
                    height = 32.dp,
                    radius = 16.dp,
                    config = config,
                    palette = palette,
                    onClick = {
                        searchActive = !searchActive
                        if (!searchActive) searchQuery = ""
                    }
                ) {
                    Icon(
                        imageVector = if (searchActive) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = "Search",
                        tint = if (searchActive) palette.accent else palette.keyText,
                        modifier = Modifier.size(16.dp)
                    )
                }
                val activeHasItems = if (pagerState.targetPage == 0) recentClips.isNotEmpty() else visiblePinnedClips.isNotEmpty()
                val clearAlpha by animateFloatAsState(
                    targetValue = if (activeHasItems) 1f else 0.35f,
                    animationSpec = tween(140),
                    label = "ClearBtnAlpha"
                )
                val clearText = s.clipClearLabel()
                var clearFontSp by remember(clearText) { mutableFloatStateOf(12f) }
                FuncKeyCap(
                    modifier = Modifier.width(74.dp).graphicsLayer { alpha = clearAlpha },
                    height = 32.dp,
                    radius = 16.dp,
                    config = config,
                    palette = palette,
                    onClick = {
                        if (activeHasItems) {
                            if (pagerState.targetPage == 0) onClearAll() else onClearPinned()
                        }
                    }
                ) {
                    Text(
                        text = clearText,
                        color = if (activeHasItems) Color(0xFFE0524B) else palette.secondaryText,
                        fontSize = clearFontSp.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { res ->
                            if (res.hasVisualOverflow && clearFontSp > 8.5f) {
                                clearFontSp = (clearFontSp * 0.90f).coerceAtLeast(8.5f)
                            }
                        },
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
                FuncKeyCap(
                    modifier = Modifier.width(48.dp),
                    height = 32.dp,
                    radius = 16.dp,
                    config = config,
                    palette = palette,
                    onClick = onBackToLetters
                ) {
                    Text(
                        text = "abc",
                        color = palette.keyText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        if (searchActive) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .height(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.keyBackground.copy(alpha = 0.72f))
                    .border(0.75.dp, palette.keyBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = s.clipSearchHint(),
                        color = palette.secondaryText.copy(alpha = 0.7f),
                        fontSize = 12.5.sp
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = TextStyle(color = palette.keyText, fontSize = 12.5.sp),
                    cursorBrush = SolidColor(palette.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            userScrollEnabled = false,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 6.dp)
        ) { page ->
            val list = if (page == 0) recentClips else visiblePinnedClips
            AnimatedContent(
                targetState = list.isEmpty(),
                transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(100)) },
                label = "ClipEmptyTransition"
            ) { isEmpty ->
                if (isEmpty) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = s.clipEmptyLabel(pinned = page == 1),
                            color = palette.secondaryText,
                            fontSize = 13.sp
                        )
                    }
                } else {
                val shouldCascade = remember(page, config.clipboardPanelAnim, animEnabled) {
                    animEnabled && (config.clipboardPanelAnim == PanelAnim.WAVE || config.clipboardPanelAnim == PanelAnim.SLIDE_UP) && !playedWavePages[page]
                }
                LaunchedEffect(page) {
                    if (!playedWavePages[page]) {
                        kotlinx.coroutines.delay(220L)
                        playedWavePages[page] = true
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(list, key = { _, it -> "${page}_$it" }, contentType = { _, _ -> "clip_card" }) { idx, item ->
                        val isPinned = item in pinnedSet
                        var dragX by remember(item) { mutableFloatStateOf(0f) }
                        var isDragging by remember(item) { mutableStateOf(false) }
                        var isDismissing by remember(item) { mutableStateOf(false) }
                        var cardWidthPx by remember(item) { mutableFloatStateOf(0f) }
                        var wasArmed by remember(item) { mutableStateOf(false) }

                        val scrollAnimStyle = if (animEnabled) config.clipboardScrollAnim else ScrollAnim.NONE
                        val animateEnter = remember(page, item) {
                            shouldCascade && idx < 7 && !playedWavePages[page]
                        }
                        val animateScroll = remember(page, item, scrollAnimStyle) {
                            !animateEnter && scrollAnimStyle != ScrollAnim.NONE
                        }
                        val enterProgress = remember(page, animateEnter) { Animatable(if (animateEnter) 0f else 1f) }
                        val scrollProgress = remember(page, item, animateScroll) { Animatable(if (animateScroll) 0f else 1f) }
                        LaunchedEffect(page, animateEnter) {
                            if (animateEnter) {
                                kotlinx.coroutines.delay((idx * 18L).coerceAtMost(90L))
                                enterProgress.animateTo(1f, SereneMotion.WaveSpring)
                            } else {
                                enterProgress.snapTo(1f)
                            }
                        }
                        LaunchedEffect(page, item, animateScroll, scrollAnimStyle) {
                            if (animateScroll) {
                                scrollProgress.snapTo(0f)
                                if (scrollAnimStyle == ScrollAnim.WAVE) {
                                    kotlinx.coroutines.delay(((idx % 5) * 14L).coerceAtMost(56L))
                                    scrollProgress.animateTo(1f, SereneMotion.WaveSpring)
                                } else {
                                    scrollProgress.animateTo(1f, tween(180, easing = SereneMotion.SmoothEase))
                                }
                            } else {
                                scrollProgress.snapTo(1f)
                            }
                        }

                        val dismissProgress = remember(item) { Animatable(0f) }
                        LaunchedEffect(isDismissing) {
                            if (isDismissing) {
                                if (config.clipboardDeleteAnim != ClipDeleteAnim.NONE) {
                                    dismissProgress.animateTo(1f, SereneMotion.DismissTween)
                                }
                                if (page == 0) latestOnRemove(item) else latestOnRemovePinned(item)
                            }
                        }

                        val flyOutX = when (config.clipboardDeleteAnim) {
                            ClipDeleteAnim.SLIDE_LEFT -> -(if (cardWidthPx > 0f) cardWidthPx * 1.1f else maxSwipePx * 2.5f)
                            else -> if (cardWidthPx > 0f) cardWidthPx * 1.15f else maxSwipePx * 3f
                        }
                        val settleOffsetX by animateFloatAsState(
                            targetValue = if (isDragging) dragX else 0f,
                            animationSpec = if (isDragging) {
                                spring(dampingRatio = 0.95f, stiffness = Spring.StiffnessHigh)
                            } else {
                                SereneMotion.SettleSpring
                            },
                            label = "ClipSwipeX"
                        )
                        val isArmed = dragX >= deleteThresholdPx
                        val dragProgress = (settleOffsetX / deleteThresholdPx).coerceIn(0f, 1f)
                        val contentScale by animateFloatAsState(
                            targetValue = if (isArmed) 1.06f else (0.85f + 0.15f * dragProgress),
                            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                            label = "ClipDelScale"
                        )
                        val frostedRedBrush = if (isArmed) armedRedBrush else unarmedRedBrush

                        fun computeOffsetX(dp: Float): Float = if (isDismissing) {
                            when (config.clipboardDeleteAnim) {
                                ClipDeleteAnim.SHRINK_FADE, ClipDeleteAnim.NONE -> dragX
                                else -> dragX + (flyOutX - dragX) * dp
                            }
                        } else {
                            settleOffsetX
                        }

                        Box(
                            modifier = Modifier
                                .animateItem()
                                .fillMaxWidth()
                                .onSizeChanged { cardWidthPx = it.width.toFloat() }
                                .graphicsLayer {
                                    val ep = enterProgress.value
                                    val sp = scrollProgress.value
                                    val dp = dismissProgress.value
                                    val cardDismissScale = when (config.clipboardDeleteAnim) {
                                        ClipDeleteAnim.SHRINK_FADE -> 1f - 0.30f * dp
                                        ClipDeleteAnim.FLY_RIGHT -> 1f - 0.22f * dp
                                        ClipDeleteAnim.SLIDE_LEFT -> 1f - 0.10f * dp
                                        ClipDeleteAnim.NONE -> 1f
                                    }
                                    val cardDismissAlpha = if (config.clipboardDeleteAnim == ClipDeleteAnim.NONE) 1f else (1f - dp).coerceIn(0f, 1f)
                                    val enterTy = if (!isDismissing && ep < 1f) (1f - ep) * 24f else 0f
                                    val scrollTy = if (!isDismissing && animateScroll) {
                                        when (scrollAnimStyle) {
                                            ScrollAnim.SLIDE -> (1f - sp) * 22f
                                            ScrollAnim.WAVE -> (1f - sp) * 24f
                                            else -> 0f
                                        }
                                    } else 0f
                                    translationY = enterTy + scrollTy
                                    val enterScale = 0.95f + 0.05f * ep
                                    val scrollScale = if (animateScroll) {
                                        when (scrollAnimStyle) {
                                            ScrollAnim.SCALE -> 0.92f + 0.08f * sp
                                            ScrollAnim.WAVE -> 0.94f + 0.06f * sp
                                            else -> 1f
                                        }
                                    } else 1f
                                    scaleX = cardDismissScale * enterScale * scrollScale
                                    scaleY = cardDismissScale * enterScale * scrollScale
                                    alpha = (cardDismissAlpha * ep * sp).coerceIn(0f, 1f)
                                }
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.keyBackground)
                                .pointerInput(item, page, isDismissing) {
                                    if (isDismissing) return@pointerInput
                                    detectHorizontalDragGestures(
                                        onDragStart = {
                                            isDragging = true
                                            wasArmed = false
                                            dragX = 0f
                                        },
                                        onDragEnd = {
                                            val triggered = dragX >= deleteThresholdPx
                                            isDragging = false
                                            wasArmed = false
                                            if (triggered) {
                                                isDismissing = true
                                            } else {
                                                dragX = 0f
                                            }
                                        },
                                        onDragCancel = {
                                            isDragging = false
                                            wasArmed = false
                                            dragX = 0f
                                        },
                                        onHorizontalDrag = { change, dragAmount ->
                                            if (dragX + dragAmount > 0f || dragX > 0f) {
                                                change.consume()
                                                dragX = (dragX + dragAmount).coerceIn(0f, maxSwipePx)
                                                val armedNow = dragX >= deleteThresholdPx
                                                if (armedNow != wasArmed) {
                                                    wasArmed = armedNow
                                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                                }
                                            }
                                        }
                                    )
                                },
                            contentAlignment = Alignment.CenterStart
                        ) {
                            // Frosted red reveal on the left (zero gap, matches card height & corner)
                            if (isDragging || isDismissing || settleOffsetX > 1f) {
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .background(frostedRedBrush)
                                        .border(
                                            width = 0.6.dp,
                                            color = Color.White.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Row(
                                        modifier = Modifier.graphicsLayer {
                                            val prog = (computeOffsetX(dismissProgress.value) / deleteThresholdPx).coerceIn(0f, 1f)
                                            alpha = ((prog - 0.12f) / 0.88f).coerceIn(0f, 1f)
                                            scaleX = contentScale
                                            scaleY = contentScale
                                        },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = s.actionDelete,
                                            tint = Color.White.copy(alpha = 0.92f),
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Text(
                                            text = s.actionDelete,
                                            color = Color.White.copy(alpha = 0.92f),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer { translationX = computeOffsetX(dismissProgress.value) }
                                    .background(palette.keyBackground)
                                    .combinedClickable(
                                        onClick = { if (!isDismissing) onPaste(item) },
                                        onLongClick = { if (!isDismissing) onTogglePin(item) }
                                    )
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item,
                                    color = palette.keyText,
                                    fontSize = 14.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                AnimatedVisibility(
                                    visible = isPinned,
                                    enter = fadeIn(tween(120)) + scaleIn(tween(140), initialScale = 0.5f),
                                    exit = fadeOut(tween(100)) + scaleOut(tween(100), targetScale = 0.5f)
                                ) {
                                    Row {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(palette.accent)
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

@Composable
private fun ClipboardFrostedTabPill(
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
    var dragFraction by remember(selectedIndex) { mutableFloatStateOf(selectedIndex.toFloat()) }

    val padPx = with(density) { 2.5.dp.toPx() }
    val innerW = (trackWidthPx - padPx * 2f).coerceAtLeast(1f)
    val segW = innerW / count.toFloat()

    val animIdx by animateFloatAsState(
        targetValue = if (isDragging) dragFraction else selectedIndex.toFloat(),
        animationSpec = if (isDragging) {
            spring(dampingRatio = 0.95f, stiffness = Spring.StiffnessHigh)
        } else {
            spring(dampingRatio = 0.86f, stiffness = 480f)
        },
        label = "ClipTabPos"
    )
    val pillScale by animateFloatAsState(
        targetValue = if (isDragging) 1.04f else 1f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
        label = "ClipTabScale"
    )

    val pillBrush = remember(palette.keyBackground) {
        Brush.verticalGradient(
            listOf(
                palette.keyBackground.copy(alpha = 0.95f),
                palette.funcKeyBackground.copy(alpha = 0.90f)
            )
        )
    }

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
                    val touchSlop = viewConfiguration.touchSlop
                    var startedDrag = false

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                val chosen = ((change.position.x - padPx) / curSegW).toInt().coerceIn(0, count - 1)
                                latestOnSelect(chosen)
                                break
                            }
                            if (!startedDrag && abs(change.position.x - downX) > touchSlop) {
                                startedDrag = true
                                isDragging = true
                            }
                            if (startedDrag) {
                                change.consume()
                                dragFraction = ((change.position.x - padPx - curSegW * 0.5f) / curSegW)
                                    .coerceIn(0f, (count - 1).toFloat())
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
                        scaleX = pillScale
                        scaleY = pillScale
                    }
                    .clip(CircleShape)
                    .background(pillBrush)
                    .border(0.7.dp, Color.White.copy(alpha = 0.22f), CircleShape)
            )
        }

        val activeIdx = if (isDragging) dragFraction.roundToInt().coerceIn(0, count - 1) else selectedIndex
        Row(
            modifier = Modifier.fillMaxSize().zIndex(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            labels.forEachIndexed { idx, title ->
                val isCur = idx == activeIdx
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        color = if (isCur) palette.keyText else palette.secondaryText,
                        fontSize = 12.sp,
                        fontWeight = if (isCur) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

