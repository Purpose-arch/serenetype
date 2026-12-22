package com.serenetype.keyboard.ime
import com.serenetype.keyboard.data.*

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import android.graphics.Paint
import androidx.core.graphics.PaintCompat
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.AnimationPreset
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.emojiCategoryLabel
import com.serenetype.keyboard.data.emojiEmptyRecentLabel
import com.serenetype.keyboard.data.emojiRecentLabel
import com.serenetype.keyboard.data.emojiSearchLabel
import com.serenetype.keyboard.data.KeyboardLayouts
import com.serenetype.keyboard.data.PanelAnim
import com.serenetype.keyboard.data.ScrollAnim
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.SereneMotion
import com.serenetype.keyboard.theme.liquidGlassBackdropSource
import com.serenetype.keyboard.theme.liquidGlassLens
import com.serenetype.keyboard.theme.rememberLiquidGlassBackdropState
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val EMOJI_CATEGORY_ICONS = listOf(
    Icons.Rounded.Schedule,
    Icons.Rounded.Mood,
    Icons.Rounded.Pets,
    Icons.Rounded.Restaurant,
    Icons.Rounded.SportsSoccer,
    Icons.Rounded.DirectionsCar,
    Icons.Rounded.Lightbulb,
    Icons.Rounded.FavoriteBorder,
    Icons.Rounded.Flag,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun IosEmojiPickerPanel(
    config: KeyboardConfig,
    palette: KeyboardPalette,
    recentEmojis: List<String>,
    emojiFontFamily: FontFamily,
    concentricBottomStartDp: Float = config.funcCornerRadiusDp,
    concentricBottomEndDp: Float = config.funcCornerRadiusDp,
    onOpenSearch: () -> Unit = {},
    onEmojiClick: (String) -> Unit,
    onBackspace: () -> Unit,
    onDeleteWord: () -> Unit,
    onBackToLetters: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val usingSystemFont = emojiFontFamily == FontFamily.Default
    var categories by remember { mutableStateOf(KeyboardLayouts.emojiCategories) }
    LaunchedEffect(usingSystemFont) {
        categories = com.serenetype.keyboard.data.EmojiFontManager.getFilteredCategories(usingSystemFont)
    }
    val totalPages = 1 + categories.size
    val pagerState = rememberPagerState(initialPage = 1, pageCount = { totalPages })
    var initialWavePlayed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(220L)
        initialWavePlayed = true
    }

    val s = LocalAppStrings.current
    val pagerFraction = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
        .coerceIn(0f, (totalPages - 1).toFloat())
    var barPreviewPage by remember { mutableStateOf<Int?>(null) }
    var isBarScrollingPager by remember { mutableStateOf(false) }
    val swipePreviewPage = when {
        pagerState.currentPageOffsetFraction > 0.20f -> (pagerState.currentPage + 1).coerceAtMost(totalPages - 1)
        pagerState.currentPageOffsetFraction < -0.20f -> (pagerState.currentPage - 1).coerceAtLeast(0)
        else -> pagerState.targetPage.coerceIn(0, totalPages - 1)
    }
    val activePage = barPreviewPage ?: swipePreviewPage
    val pageTitle = if (activePage == 0) {
        s.emojiRecentLabel()
    } else {
        s.emojiCategoryLabel(categories[activePage - 1].title)
    }

    val rowCount = if (config.showNumberRow) 5 else 4
    val panelHeight = (config.keyHeightDp * rowCount + config.verticalGapDp * (rowCount - 1)).dp
    val baseTextStyle = LocalTextStyle.current
    val emojiTextStyle = remember(emojiFontFamily, baseTextStyle) {
        baseTextStyle.copy(fontFamily = emojiFontFamily)
    }
    val latestOnEmojiClick by rememberUpdatedState(onEmojiClick)
    val animEnabled = config.animPreset != AnimationPreset.OFF

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(panelHeight)
            .systemGestureExclusion(),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        val showBorder = (config.showKeyBorder || config.glassSpecularRim) && palette.keyBorder != Color.Transparent
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .sereneGlassSurface(
                        shape = CircleShape,
                        backgroundColor = palette.funcKeyBackground,
                        palette = palette,
                        showBorder = showBorder
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                AnimatedContent(
                    targetState = pageTitle,
                    transitionSpec = {
                        if (animEnabled) {
                            (fadeIn(tween(130, easing = SereneMotion.ButterEase)) +
                                slideInVertically(tween(140, easing = SereneMotion.ButterEase)) { it / 3 })
                                .togetherWith(
                                    fadeOut(tween(90, easing = SereneMotion.AppleEase)) +
                                        slideOutVertically(tween(90, easing = SereneMotion.AppleEase)) { -it / 3 }
                                )
                        } else {
                            androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
                        }
                    },
                    label = "EmojiPageTitle",
                ) { title ->
                    Text(
                        text = title,
                        color = palette.secondaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            val searchInteraction = remember { MutableInteractionSource() }
            val searchPressed by searchInteraction.collectIsPressedAsState()
            val searchScale by animateFloatAsState(
                targetValue = if (searchPressed) 0.88f else 1f,
                animationSpec = if (animEnabled) SereneMotion.PressSpring else tween(0),
                label = "EmojiSearchBtnScale"
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .graphicsLayer { scaleX = searchScale; scaleY = searchScale }
                    .sereneGlassSurface(
                        shape = CircleShape,
                        backgroundColor = palette.funcKeyBackground,
                        palette = palette,
                        showBorder = showBorder,
                        isPressed = searchPressed
                    )
                    .clickable(interactionSource = searchInteraction, indication = null, onClick = onOpenSearch),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = s.emojiSearchLabel(),
                    tint = palette.topActionHighlight,
                    modifier = Modifier.size(15.dp),
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 0,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) { page ->
            val emojis = if (page == 0) recentEmojis else categories[page - 1].emojis
            val shouldPlayWave = animEnabled &&
                config.emojiPanelAnim == PanelAnim.WAVE &&
                page == 1 &&
                !initialWavePlayed
            val scrollAnimStyle = if (animEnabled && !shouldPlayWave) config.emojiScrollAnim else ScrollAnim.NONE
            if (emojis.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = s.emojiEmptyRecentLabel(),
                        color = palette.secondaryText,
                        fontSize = 13.sp,
                    )
                }
            } else {
                val pageWave = remember(page) { Animatable(if (shouldPlayWave) 0f else 1f) }
                LaunchedEffect(page, shouldPlayWave) {
                    if (shouldPlayWave) {
                        pageWave.animateTo(1f, tween(240, easing = SereneMotion.AppleEase))
                    } else if (pageWave.value < 1f) {
                        pageWave.snapTo(1f)
                    }
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(8),
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    itemsIndexed(emojis, key = { idx, item -> "${page}_${idx}_$item" }, contentType = { _, _ -> "emoji_cell" }) { idx, emoji ->
                        var emojiPressed by remember(emoji) { mutableStateOf(false) }
                        val pressScale by animateFloatAsState(
                            targetValue = if (emojiPressed) 0.80f else 1f,
                            animationSpec = if (animEnabled) SereneMotion.PressSpring else tween(0),
                            label = "EmojiPressScale",
                        )
                        val scrollProgress = remember(page, idx, scrollAnimStyle) {
                            Animatable(if (scrollAnimStyle != ScrollAnim.NONE) 0f else 1f)
                        }
                        if (scrollAnimStyle != ScrollAnim.NONE) {
                            LaunchedEffect(page, idx, scrollAnimStyle) {
                                if (scrollAnimStyle == ScrollAnim.WAVE) {
                                    delay(((idx % 8) * 5L).coerceAtMost(35L))
                                    scrollProgress.animateTo(1f, tween(150, easing = SereneMotion.ButterEase))
                                } else {
                                    scrollProgress.animateTo(1f, tween(130, easing = SereneMotion.ButterEase))
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .height(40.dp)
                                .graphicsLayer {
                                    val cw = if (shouldPlayWave && idx < 24) {
                                        val stagger = (((idx / 8) + (idx % 8)) * 0.045f).coerceAtMost(0.36f)
                                        ((pageWave.value - stagger) / (1f - stagger)).coerceIn(0f, 1f)
                                    } else 1f
                                    val sp = scrollProgress.value
                                    val ws = 0.78f + 0.22f * cw
                                    val ss = when (scrollAnimStyle) {
                                        ScrollAnim.SCALE -> 0.86f + 0.14f * sp
                                        ScrollAnim.WAVE -> 0.90f + 0.10f * sp
                                        else -> 1f
                                    }
                                    val sTy = when (scrollAnimStyle) {
                                        ScrollAnim.SLIDE -> (1f - sp) * 16f
                                        ScrollAnim.WAVE -> (1f - sp) * 18f
                                        else -> 0f
                                    }
                                    scaleX = pressScale * ws * ss
                                    scaleY = pressScale * ws * ss
                                    alpha = (cw * sp).coerceIn(0f, 1f)
                                    translationY = (1f - cw) * 14f + sTy
                                }
                                .clip(RoundedCornerShape(10.dp))
                                .pointerInput(emoji) {
                                    detectTapGestures(
                                        onPress = {
                                            emojiPressed = true
                                            tryAwaitRelease()
                                            emojiPressed = false
                                        },
                                        onTap = { latestOnEmojiClick(emoji) },
                                    )
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = emoji,
                                fontSize = 26.sp,
                                style = emojiTextStyle,
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FuncKeyCap(
                modifier = Modifier.width(42.dp),
                height = 32.dp,
                radius = 16.dp,
                config = config,
                palette = palette,
                onClick = onBackToLetters,
            ) {
                Text(
                    text = "abc",
                    color = palette.keyText,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            EmojiFrostedCategoryBar(
                icons = EMOJI_CATEGORY_ICONS,
                selectedIndex = activePage,
                pagerFraction = pagerFraction,
                isPagerScrolling = pagerState.isScrollInProgress,
                suppressPagerSync = isBarScrollingPager,
                animEnabled = animEnabled,
                palette = palette,
                contentDescriptions = EMOJI_CATEGORY_ICONS.indices.map { idx ->
                    if (idx == 0) s.emojiRecentLabel() else s.emojiCategoryLabel(categories.getOrNull(idx - 1)?.title ?: "")
                },
                onPreviewChange = { previewIdx -> barPreviewPage = previewIdx },
                onSelect = { idx ->
                    barPreviewPage = idx
                    isBarScrollingPager = true
                    scope.launch {
                        try {
                            if (animEnabled) {
                                pagerState.animateScrollToPage(
                                    page = idx,
                                    animationSpec = tween(220, easing = SereneMotion.AppleEase),
                                )
                            } else {
                                pagerState.scrollToPage(idx)
                            }
                        } finally {
                            isBarScrollingPager = false
                            barPreviewPage = null
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
            )

            BackspaceKeyCap(
                modifier = Modifier.width(42.dp),
                height = 32.dp,
                radius = config.funcCornerRadiusDp.dp,
                config = config,
                palette = palette,
                bottomEndOverrideDp = concentricBottomEndDp,
                onBackspace = onBackspace,
                onDeleteWord = onDeleteWord,
            )
        }
    }
}
