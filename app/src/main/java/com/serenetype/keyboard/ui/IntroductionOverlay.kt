package com.serenetype.keyboard.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.introDemoCursor
import com.serenetype.keyboard.data.introDemoLangSwitch
import com.serenetype.keyboard.data.introDemoSpaceLabel
import com.serenetype.keyboard.data.introDemoWord1
import com.serenetype.keyboard.data.introDemoWord2
import com.serenetype.keyboard.data.introDone
import com.serenetype.keyboard.data.introNext
import com.serenetype.keyboard.data.introSkip
import com.serenetype.keyboard.data.introSlide1Desc
import com.serenetype.keyboard.data.introSlide1Title
import com.serenetype.keyboard.data.introSlide2Desc
import com.serenetype.keyboard.data.introSlide2Title
import com.serenetype.keyboard.data.introSlide3Desc
import com.serenetype.keyboard.data.introSlide3Title
import com.serenetype.keyboard.data.introSlide4Desc
import com.serenetype.keyboard.data.introSlide4Title
import com.serenetype.keyboard.data.introSlide5Desc
import com.serenetype.keyboard.data.introSlide5Title
import com.serenetype.keyboard.ime.KeyboardIcons
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
internal fun IntroductionOverlay(
    visible: Boolean,
    palette: KeyboardPalette,
    onDismiss: () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220, easing = SereneMotion.AppleEase)) +
            scaleIn(SereneMotion.AppleSmooth, initialScale = 0.96f),
        exit = fadeOut(tween(160, easing = SereneMotion.AppleEase)) +
            scaleOut(SereneMotion.AppleSmooth, targetScale = 0.96f),
        modifier = Modifier.zIndex(100f),
    ) {
        val s = LocalAppStrings.current
        val scope = rememberCoroutineScope()
        val pagerState = rememberPagerState(pageCount = { 5 })

        val titles = listOf(
            s.introSlide1Title(),
            s.introSlide2Title(),
            s.introSlide3Title(),
            s.introSlide4Title(),
            s.introSlide5Title(),
        )
        val descs = listOf(
            s.introSlide1Desc(),
            s.introSlide2Desc(),
            s.introSlide3Desc(),
            s.introSlide4Desc(),
            s.introSlide5Desc(),
        )

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background.copy(alpha = 0.97f),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = s.introSkip(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) { page ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(SereneTokens.OuterShape)
                                .background(palette.trayBackground)
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                    SereneTokens.OuterShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            when (page) {
                                0 -> IntroBackspaceDemo(palette)
                                1 -> IntroQuick123Demo(palette)
                                2 -> IntroSpacebarDemo(palette)
                                3 -> IntroTopBarClipboardDemo(palette)
                                else -> IntroFloatingDockDemo(palette)
                            }
                        }

                        Spacer(modifier = Modifier.height(28.dp))

                        Text(
                            text = titles[page],
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = descs[page],
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 20.dp),
                ) {
                    repeat(5) { idx ->
                        val active = pagerState.currentPage == idx
                        val dotWidth by animateDpAsState(
                            targetValue = if (active) 24.dp else 8.dp,
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 520f),
                            label = "IntroDotWidth",
                        )
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(dotWidth)
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                ),
                        )
                    }
                }

                val isLast = pagerState.currentPage == 4
                Button(
                    onClick = {
                        if (isLast) {
                            onDismiss()
                        } else {
                            scope.launch {
                                pagerState.animateScrollToPage(
                                    page = pagerState.currentPage + 1,
                                    animationSpec = SereneMotion.AppleSmooth,
                                )
                            }
                        }
                    },
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                ) {
                    Text(
                        text = if (isLast) s.introDone() else s.introNext(),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun IntroFingerDot(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.85f))
            .border(2.dp, Color.Black.copy(alpha = 0.2f), CircleShape),
    )
}

@Composable
private fun IntroBackspaceDemo(palette: KeyboardPalette) {
    val inf = rememberInfiniteTransition(label = "IntroBackspace")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "BsPhase",
    )
    val swipeX = when {
        phase < 0.45f -> -(phase / 0.45f) * 64f
        phase < 0.85f -> -64f + ((phase - 0.45f) / 0.40f) * 64f
        else -> 0f
    }
    val word2Visible = phase < 0.25f || phase > 0.68f

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        Row(
            modifier = Modifier
                .clip(SereneTokens.InnerShape)
                .background(palette.funcKeyBackground.copy(alpha = 0.65f))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val s = LocalAppStrings.current
            Text(s.introDemoWord1(), color = palette.keyText, fontSize = 18.sp, fontWeight = FontWeight.Medium)
            Text(
                text = s.introDemoWord2(),
                color = palette.accent,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.alpha(if (word2Visible) 1f else 0.15f),
            )
        }

        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .width(72.dp)
                    .height(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.funcKeyBackground),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = KeyboardIcons.backspaceIcon(),
                    contentDescription = null,
                    tint = palette.keyText,
                    modifier = Modifier.size(22.dp),
                )
            }
            IntroFingerDot(
                modifier = Modifier.offset { IntOffset(swipeX.roundToInt(), 12) },
            )
        }
    }
}

@Composable
private fun IntroQuick123Demo(palette: KeyboardPalette) {
    val inf = rememberInfiniteTransition(label = "Intro123")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "SymPhase",
    )
    val popupVisible = phase in 0.25f..0.85f
    val selectedIdx = if (phase in 0.45f..0.80f) 1 else 0

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier
                .graphicsLayer {
                    alpha = if (popupVisible) 1f else 0f
                    scaleX = if (popupVisible) 1f else 0.85f
                    scaleY = if (popupVisible) 1f else 0.85f
                }
                .clip(CircleShape)
                .background(palette.popupBackground)
                .border(1.dp, palette.keyBorder.copy(alpha = 0.4f), CircleShape)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf("*", "\"", "`").forEachIndexed { idx, sym ->
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (idx == selectedIdx) palette.accent else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = sym,
                        color = if (idx == selectedIdx) palette.accentText else palette.popupText,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .width(74.dp)
                    .height(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.funcKeyBackground),
                contentAlignment = Alignment.Center,
            ) {
                Text("123", color = palette.keyText, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
            IntroFingerDot(
                modifier = Modifier
                    .offset(x = if (popupVisible) 0.dp else 6.dp, y = if (popupVisible) (-6).dp else 10.dp)
                    .alpha(if (phase < 0.9f) 1f else 0.3f),
            )
        }
    }
}

@Composable
private fun IntroSpacebarDemo(palette: KeyboardPalette) {
    val s = LocalAppStrings.current
    val inf = rememberInfiniteTransition(label = "IntroSpace")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "SpacePhase",
    )
    val slideX = (kotlin.math.sin(phase * Math.PI * 2.0) * 48.0).toFloat()

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(palette.funcKeyBackground)
                .padding(horizontal = 16.dp, vertical = 7.dp),
        ) {
            Text(
                text = if (slideX >= 0f) s.introDemoLangSwitch() else s.introDemoCursor(),
                color = palette.keyText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )
        }

        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .width(190.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.keyBackground),
                contentAlignment = Alignment.Center,
            ) {
                Text(s.introDemoSpaceLabel(), color = palette.secondaryText, fontSize = 13.sp)
            }
            IntroFingerDot(
                modifier = Modifier.offset { IntOffset(slideX.roundToInt(), 10) },
            )
        }
    }
}

@Composable
private fun IntroTopBarClipboardDemo(palette: KeyboardPalette) {
    val inf = rememberInfiniteTransition(label = "IntroTopBar")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "TopPhase",
    )
    val showBadge = phase > 0.35f

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(
                Icons.Rounded.EmojiEmotions,
                Icons.Rounded.ContentPaste,
                Icons.Rounded.PushPin,
                Icons.Rounded.DeleteOutline,
            ).forEachIndexed { idx, icon ->
                val highlight = idx == 1 && showBadge
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (highlight) palette.accent else palette.funcKeyBackground),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (highlight) palette.accentText else palette.keyText,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .graphicsLayer { alpha = if (showBadge) 1f else 0.35f }
                .clip(CircleShape)
                .background(palette.keyBackground)
                .padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            Text(
                text = if (showBadge) "hold → paste / pin" else "tap → open",
                color = palette.keyText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun IntroFloatingDockDemo(palette: KeyboardPalette) {
    val inf = rememberInfiniteTransition(label = "IntroFloat")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "FloatPhase",
    )
    val liftY = when {
        phase < 0.45f -> -(phase / 0.45f) * 34f
        phase < 0.85f -> -34f + ((phase - 0.45f) / 0.40f) * 34f
        else -> 0f
    }
    val cardWidth = if (liftY < -4f) 168.dp else 210.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 18.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .width(cardWidth)
                .height(92.dp)
                .offset { IntOffset(0, liftY.roundToInt()) }
                .clip(RoundedCornerShape(18.dp))
                .background(palette.keyBackground)
                .border(
                    width = if (liftY > -3f && phase in 0.70f..0.90f) 2.dp else 1.dp,
                    color = if (liftY > -3f && phase in 0.70f..0.90f) palette.accent else palette.keyBorder.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(18.dp),
                )
                .padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(6) {
                    Box(
                        modifier = Modifier
                            .size(width = 20.dp, height = 22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.funcKeyBackground),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(palette.secondaryText.copy(alpha = 0.6f)),
            )
        }
    }
}
