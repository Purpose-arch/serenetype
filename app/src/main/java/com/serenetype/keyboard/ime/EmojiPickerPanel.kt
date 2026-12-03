package com.serenetype.keyboard.ime

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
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
    val categories by produceState(initialValue = KeyboardLayouts.emojiCategories, usingSystemFont) {
        value = com.serenetype.keyboard.data.EmojiFontManager.getFilteredCategories(usingSystemFont)
    }
    val totalPages = 1 + categories.size
    val playedWavePages = remember(totalPages) { BooleanArray(totalPages) }
    val pagerState = rememberPagerState(initialPage = 1, pageCount = { totalPages })

    val s = LocalAppStrings.current
    val activePage = pagerState.targetPage.coerceIn(0, totalPages - 1)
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
            .height(panelHeight),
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
                    .clip(CircleShape)
                    .background(palette.funcKeyBackground.copy(alpha = 0.55f))
                    .then(
                        if (showBorder) Modifier.border(0.7.dp, palette.keyBorder, CircleShape)
                        else Modifier
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                AnimatedContent(
                    targetState = pageTitle,
                    transitionSpec = {
                        if (animEnabled) {
                            fadeIn(tween(120)) togetherWith fadeOut(tween(90))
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

            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(palette.funcKeyBackground.copy(alpha = 0.72f))
                    .then(
                        if (showBorder) Modifier.border(0.75.dp, palette.keyBorder, CircleShape)
                        else Modifier
                    )
                    .clickable(onClick = onOpenSearch),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = s.emojiSearchLabel(),
                    tint = palette.secondaryText,
                    modifier = Modifier.size(15.dp),
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) { page ->
            val emojis = if (page == 0) recentEmojis else categories[page - 1].emojis
            val shouldPlayWave = remember(page, config.emojiPanelAnim, animEnabled) {
                animEnabled && config.emojiPanelAnim == PanelAnim.WAVE && !playedWavePages[page]
            }
            LaunchedEffect(page) {
                if (!playedWavePages[page]) {
                    delay(220L)
                    playedWavePages[page] = true
                }
            }
            if (emojis.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = s.emojiEmptyRecentLabel(),
                        color = palette.secondaryText,
                        fontSize = 13.sp,
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(8),
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    itemsIndexed(emojis, key = { idx, item -> "${page}_${idx}_$item" }) { idx, emoji ->
                        var emojiPressed by remember(emoji) { mutableStateOf(false) }
                        val pressScale by animateFloatAsState(
                            targetValue = if (emojiPressed) 0.80f else 1f,
                            animationSpec = if (animEnabled) SereneMotion.PressSpring else tween(0),
                            label = "EmojiPressScale",
                        )
                        val scrollAnimStyle = if (animEnabled) config.emojiScrollAnim else ScrollAnim.NONE
                        val animateWaveCell = remember(page, idx) {
                            shouldPlayWave && idx < 32 && !playedWavePages[page]
                        }
                        val animateScrollCell = remember(page, idx, scrollAnimStyle) {
                            !animateWaveCell && scrollAnimStyle != ScrollAnim.NONE
                        }
                        val cellWave = remember(page, animateWaveCell) {
                            Animatable(if (animateWaveCell) 0f else 1f)
                        }
                        val scrollProgress = remember(page, idx, animateScrollCell) {
                            Animatable(if (animateScrollCell) 0f else 1f)
                        }
                        if (animateWaveCell) {
                            LaunchedEffect(page) {
                                val r = idx / 8
                                val c = idx % 8
                                delay(((r + c) * 9L).coerceAtMost(85L))
                                cellWave.animateTo(1f, SereneMotion.WaveSpring)
                            }
                        } else if (animateScrollCell) {
                            LaunchedEffect(page, idx, scrollAnimStyle) {
                                scrollProgress.snapTo(0f)
                                if (scrollAnimStyle == ScrollAnim.WAVE) {
                                    delay(((idx % 8) * 10L).coerceAtMost(70L))
                                    scrollProgress.animateTo(1f, SereneMotion.WaveSpring)
                                } else {
                                    scrollProgress.animateTo(1f, tween(170, easing = SereneMotion.SmoothEase))
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .height(40.dp)
                                .graphicsLayer {
                                    val cw = cellWave.value
                                    val sp = scrollProgress.value
                                    val ws = 0.78f + 0.22f * cw
                                    val ss = when {
                                        !animateScrollCell -> 1f
                                        scrollAnimStyle == ScrollAnim.SCALE -> 0.76f + 0.24f * sp
                                        scrollAnimStyle == ScrollAnim.WAVE -> 0.78f + 0.22f * sp
                                        else -> 1f
                                    }
                                    scaleX = pressScale * ws * ss
                                    scaleY = pressScale * ws * ss
                                    alpha = (cw * sp).coerceIn(0f, 1f)
                                    translationY = (1f - cw) * 14f + when {
                                        !animateScrollCell -> 0f
                                        scrollAnimStyle == ScrollAnim.SLIDE -> (1f - sp) * 18f
                                        scrollAnimStyle == ScrollAnim.WAVE -> (1f - sp) * 14f
                                        else -> 0f
                                    }
                                }
                                .clip(RoundedCornerShape(8.dp))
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
                modifier = Modifier.width(46.dp),
                height = 34.dp,
                radius = config.funcCornerRadiusDp.dp,
                config = config,
                palette = palette,
                bottomStartOverrideDp = concentricBottomStartDp,
                onClick = onBackToLetters,
            ) {
                Text("abc", color = palette.keyText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp)
                    .clip(CircleShape)
                    .background(palette.funcKeyBackground.copy(alpha = 0.45f))
                    .then(
                        if ((config.showKeyBorder || config.glassSpecularRim) && palette.keyBorder != Color.Transparent) {
                            Modifier.border(0.6.dp, palette.keyBorder, CircleShape)
                        } else Modifier
                    )
                    .padding(horizontal = 3.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EMOJI_CATEGORY_ICONS.forEachIndexed { idx, vec ->
                    val active = idx == activePage
                    val bg by animateColorAsState(
                        targetValue = if (active) palette.keyBackground else Color.Transparent,
                        animationSpec = tween(140),
                        label = "EmojiTabBg",
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (active) 1.08f else 0.94f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                        label = "EmojiTabScale",
                    )
                    val iconTint by animateColorAsState(
                        targetValue = if (active) palette.keyText else palette.secondaryText,
                        animationSpec = tween(140),
                        label = "EmojiTabTint",
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp)
                            .clip(CircleShape)
                            .background(bg)
                            .pointerInput(idx) {
                                detectTapGestures(onTap = {
                                    scope.launch {
                                        if (animEnabled) {
                                            pagerState.animateScrollToPage(idx)
                                        } else {
                                            pagerState.scrollToPage(idx)
                                        }
                                    }
                                })
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = vec,
                            contentDescription = if (idx == 0) s.emojiRecentLabel() else s.emojiCategoryLabel(categories[idx - 1].title),
                            tint = iconTint,
                            modifier = Modifier
                                .size(17.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                },
                        )
                    }
                }
            }

            BackspaceKeyCap(
                modifier = Modifier.width(46.dp),
                height = 34.dp,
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
