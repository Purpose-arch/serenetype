package com.serenetype.keyboard.ime
import com.serenetype.keyboard.data.*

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
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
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
    onOpenSearch: () -> Unit = {},
    onBackToLetters: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
    val pinnedSet = remember(pinnedClips) { pinnedClips.toHashSet() }
    val recentClips = remember(clips, pinnedSet) { clips.filter { it !in pinnedSet } }
    val visiblePinnedClips = pinnedClips
    val showBorder = config.showKeyBorder || config.glassSpecularRim
    val cardShape = remember(config.cornerRadiusDp) { RoundedCornerShape(config.cornerRadiusDp.dp) }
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
    var editingClip by remember { mutableStateOf<String?>(null) }
    var editDraft by remember { mutableStateOf("") }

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
                    onClick = onOpenSearch
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "search",
                        tint = palette.topActionHighlight,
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

        if (editingClip != null) {
            ClipboardEditBeforePasteCard(
                config = config,
                palette = palette,
                cardShape = cardShape,
                showBorder = showBorder,
                editDraft = editDraft,
                onEditDraftChange = { editDraft = it },
                onCancel = { editingClip = null },
                onPaste = { textToPaste ->
                    editingClip = null
                    onPaste(textToPaste)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = 6.dp),
            )
        } else {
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

                        val cardInteraction = remember(item) { MutableInteractionSource() }
                        val cardPressed by cardInteraction.collectIsPressedAsState()
                        val cardPressScale by animateFloatAsState(
                            targetValue = if (cardPressed && !isDragging) 0.97f else 1f,
                            animationSpec = if (animEnabled) SereneMotion.PressSpring else tween(0),
                            label = "ClipCardPressScale"
                        )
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
                                    scaleX = cardDismissScale * enterScale * scrollScale * cardPressScale
                                    scaleY = cardDismissScale * enterScale * scrollScale * cardPressScale
                                    alpha = (cardDismissAlpha * ep * sp).coerceIn(0f, 1f)
                                }
                                .clip(cardShape)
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
                                            shape = cardShape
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
                                    .sereneGlassSurface(
                                        shape = cardShape,
                                        backgroundColor = palette.keyBackground,
                                        palette = palette,
                                        showBorder = showBorder
                                    )
                                    .combinedClickable(
                                        interactionSource = cardInteraction,
                                        indication = null,
                                        onClick = { if (!isDismissing) onPaste(item) },
                                        onLongClick = { if (!isDismissing) onTogglePin(item) }
                                    )
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val clipKind = remember(item) { classifyClipKind(item) }
                                val kindLabel = if (clipKind != ClipKind.TEXT) s.clipKindLabel(clipKind.name) else ""
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    if (kindLabel.isNotEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(palette.accent.copy(alpha = 0.16f))
                                                .border(0.6.dp, palette.accent.copy(alpha = 0.35f), CircleShape)
                                                .padding(horizontal = 7.dp, vertical = 1.dp)
                                        ) {
                                            Text(
                                                text = kindLabel,
                                                color = palette.accent,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    Text(
                                        text = item,
                                        color = palette.keyText,
                                        fontSize = 14.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(palette.keyText.copy(alpha = 0.08f))
                                            .clickable {
                                                if (!isDismissing) {
                                                    editingClip = item
                                                    editDraft = item
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = s.clipEditTitle(),
                                            tint = palette.secondaryText,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    AnimatedVisibility(
                                        visible = isPinned,
                                        enter = fadeIn(tween(120)) + scaleIn(tween(140), initialScale = 0.5f),
                                        exit = fadeOut(tween(100)) + scaleOut(tween(100), targetScale = 0.5f)
                                    ) {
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
}

