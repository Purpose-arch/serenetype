package com.serenetype.keyboard.ui
import com.serenetype.keyboard.data.*

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.serenetype.keyboard.data.AppStrings
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.floatingDockLabel
import com.serenetype.keyboard.data.introDemoClip1
import com.serenetype.keyboard.data.introDemoClip2
import com.serenetype.keyboard.data.introDemoTopHold
import com.serenetype.keyboard.data.introDemoTopTap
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
import com.serenetype.keyboard.data.introSlide6Desc
import com.serenetype.keyboard.data.introSlide6Title
import com.serenetype.keyboard.data.spacebarCursorLabel
import com.serenetype.keyboard.ime.KeyboardIcons
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun IntroClipboardDemo(palette: KeyboardPalette, isActive: Boolean) {
    val s = LocalAppStrings.current
    val density = LocalDensity.current
    val deleteThresholdDp = 82f
    val fingerAlpha = remember { Animatable(0f) }
    val fingerX = remember { Animatable(0f) }
    val fingerY = remember { Animatable(-24f) }
    val holdRing = remember { Animatable(0f) }
    val clip1Press = remember { Animatable(0f) }
    val swipeDp = remember { Animatable(0f) }
    val dismissProgress = remember { Animatable(0f) }
    var isPinned by remember { mutableStateOf(false) }

    val armedRedBrush = remember {
        Brush.verticalGradient(
            listOf(
                Color(0xFFBA4440).copy(alpha = 0.88f),
                Color(0xFF93302C).copy(alpha = 0.92f),
            )
        )
    }
    val unarmedRedBrush = remember {
        Brush.verticalGradient(
            listOf(
                Color(0xFFBA4440).copy(alpha = 0.68f),
                Color(0xFF93302C).copy(alpha = 0.76f),
            )
        )
    }

    LaunchedEffect(isActive) {
        fingerAlpha.snapTo(0f)
        fingerX.snapTo(0f)
        fingerY.snapTo(-24f)
        holdRing.snapTo(0f)
        clip1Press.snapTo(0f)
        swipeDp.snapTo(0f)
        dismissProgress.snapTo(0f)
        isPinned = false
        if (!isActive) return@LaunchedEffect

        while (true) {
            // Beat A: Long-press first clip -> 7.dp accent pin dot pops in (exact ClipboardPanel.kt)
            delay(280L)
            isPinned = false
            dismissProgress.snapTo(0f)
            swipeDp.snapTo(0f)
            fingerX.snapTo(24f)
            fingerY.snapTo(-24f)
            fingerAlpha.animateTo(1f, tween(180, easing = IntroEaseOut))
            clip1Press.animateTo(1f, SereneMotion.PressSpring)
            holdRing.animateTo(1f, tween(280, easing = IntroEaseOut))
            holdRing.snapTo(0f)
            isPinned = true
            clip1Press.animateTo(0f, SereneMotion.PressSpring)
            delay(360L)
            fingerAlpha.animateTo(0f, tween(160))
            delay(260L)

            // Beat B: Swipe right on second clip -> exact ClipboardPanel frosted red reveal + shrink-fade delete
            fingerX.snapTo(-40f)
            fingerY.snapTo(24f)
            fingerAlpha.animateTo(1f, tween(180, easing = IntroEaseOut))
            coroutineScope {
                launch { fingerX.animateTo(68f, tween(480, easing = IntroEaseInOut)) }
                launch { swipeDp.animateTo(108f, tween(480, easing = IntroEaseInOut)) }
            }
            delay(340L)
            fingerAlpha.animateTo(0f, tween(140))
            dismissProgress.animateTo(1f, tween(210, easing = CubicBezierEasing(0.32f, 0f, 0.67f, 1f)))
            delay(360L)

            // Reset cleanly for next loop
            isPinned = false
            swipeDp.snapTo(0f)
            dismissProgress.snapTo(0f)
            delay(260L)
        }
    }

    val isArmed = swipeDp.value >= deleteThresholdDp
    val dragProg = (swipeDp.value / deleteThresholdDp).coerceIn(0f, 1f)
    val contentScale = if (isArmed) 1.06f else (0.85f + 0.15f * dragProg)
    val swipePx = with(density) { swipeDp.value.dp.toPx() }

    Box(contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.width(218.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val sc = 1f - 0.03f * clip1Press.value
                        scaleX = sc
                        scaleY = sc
                    }
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.keyBackground),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = s.introDemoClip1(),
                        color = palette.keyText,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    AnimatedVisibility(
                        visible = isPinned,
                        enter = fadeIn(tween(120)) + scaleIn(tween(140), initialScale = 0.5f),
                        exit = fadeOut(tween(100)) + scaleOut(tween(100), targetScale = 0.5f),
                    ) {
                        Row {
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(palette.accent),
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val dp = dismissProgress.value
                        val cardDismissScale = 1f - 0.30f * dp
                        scaleX = cardDismissScale
                        scaleY = cardDismissScale
                        alpha = (1f - dp).coerceIn(0f, 1f)
                    }
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.keyBackground),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (swipeDp.value > 0.5f || dismissProgress.value > 0f) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(if (isArmed) armedRedBrush else unarmedRedBrush)
                            .border(
                                width = 0.6.dp,
                                color = Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(16.dp),
                            )
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Row(
                            modifier = Modifier.graphicsLayer {
                                alpha = ((dragProg - 0.12f) / 0.88f).coerceIn(0f, 1f)
                                scaleX = contentScale
                                scaleY = contentScale
                            },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = s.actionDelete,
                                tint = Color.White.copy(alpha = 0.92f),
                                modifier = Modifier.size(17.dp),
                            )
                            Text(
                                text = s.actionDelete,
                                color = Color.White.copy(alpha = 0.92f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { translationX = swipePx }
                        .background(palette.keyBackground)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = s.introDemoClip2(),
                        color = palette.keyText,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        IntroFingerDot(
            palette = palette,
            alpha = fingerAlpha.value,
            pressFraction = clip1Press.value,
            holdRingProgress = holdRing.value,
            modifier = Modifier.offset { IntOffset(fingerX.value.dp.roundToPx(), fingerY.value.dp.roundToPx()) },
        )
    }
}

@Composable
internal fun IntroFloatingDockDemo(palette: KeyboardPalette, cardRimBrush: Brush, isActive: Boolean) {
    val s = LocalAppStrings.current
    val liftDp = remember { Animatable(0f) }
    val floatX = remember { Animatable(0f) }
    val widthFrac = remember { Animatable(0f) }
    val isDragging = remember { Animatable(0f) }
    val dockZone = remember { Animatable(0f) }
    val fingerAlpha = remember { Animatable(0f) }

    LaunchedEffect(isActive) {
        liftDp.snapTo(0f)
        floatX.snapTo(0f)
        widthFrac.snapTo(0f)
        isDragging.snapTo(0f)
        dockZone.snapTo(0f)
        fingerAlpha.snapTo(0f)
        if (!isActive) return@LaunchedEffect

        while (true) {
            delay(320L)
            fingerAlpha.animateTo(1f, tween(180, easing = IntroEaseOut))
            isDragging.animateTo(1f, SereneMotion.AppleSnappy)
            coroutineScope {
                launch { widthFrac.animateTo(1f, SereneMotion.AppleSnappy) }
                launch { floatX.animateTo(14f, tween(500, easing = IntroEaseInOut)) }
                launch { liftDp.animateTo(-40f, tween(500, easing = IntroEaseInOut)) }
            }
            delay(460L)

            // Drag down into dock snap zone
            coroutineScope {
                launch { floatX.animateTo(0f, tween(440, easing = IntroEaseInOut)) }
                launch { liftDp.animateTo(4f, tween(440, easing = IntroEaseInOut)) }
                launch {
                    delay(260L)
                    dockZone.animateTo(1f, tween(160, easing = IntroEaseOut))
                }
            }
            delay(280L)

            // Snap dock cleanly
            coroutineScope {
                launch { dockZone.animateTo(0f, tween(160)) }
                launch { isDragging.animateTo(0f, SereneMotion.AppleSnappy) }
                launch { widthFrac.animateTo(0f, SereneMotion.AppleSnappy) }
                launch { liftDp.animateTo(0f, SereneMotion.AppleSnappy) }
                launch { fingerAlpha.animateTo(0f, tween(180)) }
            }
            delay(460L)
        }
    }

    val cardWidthDp = 216f - (42f * widthFrac.value)
    val cardScale = 1f + 0.018f * isDragging.value - 0.045f * dockZone.value
    val handleScaleX = 1f + 0.28f * dockZone.value

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 10.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        if (isDragging.value > 0.05f) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .graphicsLayer {
                        alpha = isDragging.value
                        val sc = 0.90f + 0.10f * dockZone.value
                        scaleX = sc
                        scaleY = sc
                    }
                    .clip(CircleShape)
                    .background(
                        lerp(
                            palette.funcKeyBackground.copy(alpha = 0.85f),
                            palette.accent,
                            dockZone.value,
                        )
                    )
                    .padding(horizontal = 10.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = lerp(palette.secondaryText, palette.accentText, dockZone.value),
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = s.floatingDockLabel(),
                    color = lerp(palette.secondaryText, palette.accentText, dockZone.value),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        Box(
            modifier = Modifier
                .width(cardWidthDp.dp)
                .height(106.dp)
                .graphicsLayer {
                    translationX = floatX.value * density
                    translationY = liftDp.value * density
                    scaleX = cardScale
                    scaleY = cardScale
                }
                .shadow(
                    elevation = (6f + 14f * isDragging.value).dp,
                    shape = SereneTokens.OuterShape,
                    ambientColor = Color.Black.copy(alpha = 0.25f),
                )
                .clip(SereneTokens.OuterShape)
                .background(palette.keyBackground)
                .border(1.dp, cardRimBrush, SereneTokens.OuterShape),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    repeat(6) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(22.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.funcKeyBackground),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.funcKeyBackground),
                    )
                    Box(
                        modifier = Modifier
                            .weight(2.6f)
                            .height(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.funcKeyBackground),
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.enterBackground),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Spacer(modifier = Modifier.size(14.dp))
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(4.dp)
                            .graphicsLayer { scaleX = handleScaleX }
                            .clip(CircleShape)
                            .background(
                                lerp(
                                    palette.secondaryText.copy(alpha = 0.5f),
                                    palette.accent,
                                    dockZone.value,
                                ),
                            ),
                    )
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .graphicsLayer { alpha = widthFrac.value }
                            .clip(CircleShape)
                            .background(palette.funcKeyBackground.copy(alpha = 0.7f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = null,
                            tint = palette.secondaryText,
                            modifier = Modifier.size(10.dp),
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = dockZone.value }
                    .border(2.dp, palette.accent, SereneTokens.OuterShape),
            )
        }

        IntroFingerDot(
            palette = palette,
            alpha = fingerAlpha.value,
            pressFraction = isDragging.value,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset {
                    IntOffset(
                        x = floatX.value.dp.roundToPx(),
                        y = (liftDp.value - 4f).dp.roundToPx(),
                    )
                },
        )
    }
}
