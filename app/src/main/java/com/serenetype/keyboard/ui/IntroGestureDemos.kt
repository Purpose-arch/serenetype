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
internal fun IntroBackspaceDemo(palette: KeyboardPalette, isActive: Boolean) {
    val s = LocalAppStrings.current
    val fingerAlpha = remember { Animatable(0f) }
    val fingerX = remember { Animatable(48f) }
    val pressFrac = remember { Animatable(0f) }
    val word2Vis = remember { Animatable(1f) }

    LaunchedEffect(isActive) {
        fingerAlpha.snapTo(0f)
        fingerX.snapTo(48f)
        pressFrac.snapTo(0f)
        word2Vis.snapTo(1f)
        if (!isActive) return@LaunchedEffect

        while (true) {
            delay(280L)
            fingerAlpha.animateTo(1f, tween(180, easing = IntroEaseOut))
            pressFrac.animateTo(1f, SereneMotion.PressSpring)
            delay(140L)

            // Swipe left across keys -> word deletes smoothly
            coroutineScope {
                launch { fingerX.animateTo(-34f, tween(460, easing = IntroEaseInOut)) }
                launch {
                    delay(140L)
                    word2Vis.animateTo(0f, tween(220, easing = IntroEaseOut))
                }
            }
            delay(460L)

            // Swipe right without lifting -> word restores with spring
            coroutineScope {
                launch { fingerX.animateTo(48f, tween(460, easing = IntroEaseInOut)) }
                launch {
                    delay(140L)
                    word2Vis.animateTo(1f, spring(dampingRatio = 0.76f, stiffness = 420f))
                }
            }
            delay(360L)

            // Release
            pressFrac.animateTo(0f, SereneMotion.PressSpring)
            fingerAlpha.animateTo(0f, tween(180, easing = IntroEaseOut))
            delay(420L)
        }
    }

    val bsBg = lerp(palette.funcKeyBackground, palette.funcKeyPressedBackground, pressFrac.value)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(palette.funcKeyBackground.copy(alpha = 0.55f))
                .border(0.75.dp, palette.keyBorder.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                .padding(horizontal = 16.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(s.introDemoWord1(), color = palette.keyText, fontSize = 17.sp, fontWeight = FontWeight.Medium)
            if (word2Vis.value > 0.03f) {
                Text(
                    text = s.introDemoWord2(),
                    color = palette.accent,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.graphicsLayer {
                        val v = word2Vis.value
                        alpha = v
                        val sc = 0.85f + 0.15f * v
                        scaleX = sc
                        scaleY = sc
                        translationX = -(1f - v) * 10f
                    },
                )
            }
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(18.dp)
                    .clip(CircleShape)
                    .background(palette.accent)
            )
        }

        Box(contentAlignment = Alignment.Center) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf("m", "n").forEach { letter ->
                    IntroKeyTile(
                        palette = palette,
                        backgroundColor = palette.keyBackground,
                        modifier = Modifier.size(width = 40.dp, height = 46.dp),
                    ) {
                        Text(letter, color = palette.keyText, fontSize = 17.sp)
                    }
                }
                IntroKeyTile(
                    palette = palette,
                    backgroundColor = bsBg,
                    pressFraction = pressFrac.value,
                    shape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 10.dp, bottomEnd = 14.dp),
                    modifier = Modifier.size(width = 68.dp, height = 46.dp),
                ) {
                    Icon(
                        imageVector = KeyboardIcons.backspaceIcon(),
                        contentDescription = null,
                        tint = palette.keyText,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
            IntroFingerDot(
                palette = palette,
                alpha = fingerAlpha.value,
                pressFraction = pressFrac.value,
                modifier = Modifier.offset { IntOffset(fingerX.value.dp.roundToPx(), 10.dp.roundToPx()) },
            )
        }
    }
}

@Composable
internal fun IntroQuick123Demo(palette: KeyboardPalette, isActive: Boolean) {
    val fingerAlpha = remember { Animatable(0f) }
    val pressFrac = remember { Animatable(0f) }
    val holdRing = remember { Animatable(0f) }
    val popupVis = remember { Animatable(0f) }
    val pillIdx = remember { Animatable(0f) }
    val fingerX = remember { Animatable(33f) }
    val fingerY = remember { Animatable(-23f) }
    var selectedIdx by remember { mutableIntStateOf(0) }

    LaunchedEffect(isActive) {
        fingerAlpha.snapTo(0f)
        pressFrac.snapTo(0f)
        holdRing.snapTo(0f)
        popupVis.snapTo(0f)
        pillIdx.snapTo(0f)
        fingerX.snapTo(33f)
        fingerY.snapTo(-23f)
        selectedIdx = 0
        if (!isActive) return@LaunchedEffect

        while (true) {
            delay(280L)
            fingerX.snapTo(33f)
            fingerY.snapTo(-23f)
            fingerAlpha.animateTo(1f, tween(180, easing = IntroEaseOut))
            pressFrac.animateTo(1f, SereneMotion.PressSpring)
            holdRing.animateTo(1f, tween(280, easing = IntroEaseOut))
            holdRing.snapTo(0f)

            // Hold -> glass popup springs open above 123, finger glides up onto first symbol
            selectedIdx = 0
            pillIdx.snapTo(0f)
            coroutineScope {
                launch { popupVis.animateTo(1f, SereneMotion.AppleSnappy) }
                launch { fingerX.animateTo(25f, tween(220, easing = IntroEaseOut)) }
                launch { fingerY.animateTo(-83f, tween(240, easing = IntroEaseOut)) }
            }
            delay(180L)

            // Slide smoothly across symbols 0 -> 1 -> 2 (aligned 1:1 with cell centers 25, 67, 109)
            selectedIdx = 1
            coroutineScope {
                launch { pillIdx.animateTo(1f, spring(dampingRatio = 0.84f, stiffness = 380f)) }
                launch { fingerX.animateTo(67f, tween(260, easing = IntroEaseInOut)) }
            }
            delay(220L)
            selectedIdx = 2
            coroutineScope {
                launch { pillIdx.animateTo(2f, spring(dampingRatio = 0.84f, stiffness = 380f)) }
                launch { fingerX.animateTo(109f, tween(260, easing = IntroEaseInOut)) }
            }
            delay(360L)

            // Release cleanly right where finger is
            coroutineScope {
                launch { popupVis.animateTo(0f, tween(160, easing = IntroEaseOut)) }
                launch { pressFrac.animateTo(0f, SereneMotion.PressSpring) }
                launch { fingerAlpha.animateTo(0f, tween(160, easing = IntroEaseOut)) }
            }
            selectedIdx = 0
            pillIdx.snapTo(0f)
            delay(420L)
        }
    }

    val density = LocalDensity.current
    val cellDp = 38.dp
    val gapDp = 4.dp
    val cellPx = with(density) { cellDp.toPx() }
    val stepPx = with(density) { (cellDp + gapDp).toPx() }
    val pillRadiusPx = with(density) { 10.dp.toPx() }
    val cornerRadPx = with(density) { 16.dp.toPx() }
    val shadowDropPx = with(density) { 2.5.dp.toPx() }
    val rimWidthPx = with(density) { 0.9.dp.toPx() }
    val rimBrush = rememberKeyRimBrush(palette)
    val isDark = palette.keyBackground.luminance() < 0.5f
    val glassSheenBrush = remember(palette.keyBackground, isDark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (isDark) 0.10f else 0.35f),
                Color.Transparent,
                Color.Black.copy(alpha = if (isDark) 0.08f else 0.03f),
            )
        )
    }
    val syms = remember { listOf("*", "\"", "'") }
    val key123Bg = lerp(palette.funcKeyBackground, palette.funcKeyPressedBackground, pressFrac.value)

    Box(
        modifier = Modifier
            .width(222.dp)
            .height(114.dp),
        contentAlignment = Alignment.BottomStart,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        val p = popupVis.value
                        alpha = p
                        val s = 0.86f + 0.14f * p
                        scaleX = s
                        scaleY = s
                        translationY = (1f - p) * 14f
                    }
                    .drawBehind {
                        val cr = CornerRadius(cornerRadPx, cornerRadPx)
                        drawRoundRect(
                            color = Color.Black.copy(alpha = 0.16f),
                            topLeft = Offset(0f, shadowDropPx),
                            size = size,
                            cornerRadius = cr,
                        )
                        drawRoundRect(
                            color = palette.keyBackground,
                            topLeft = Offset.Zero,
                            size = size,
                            cornerRadius = cr,
                        )
                        drawRoundRect(
                            brush = glassSheenBrush,
                            topLeft = Offset.Zero,
                            size = size,
                            cornerRadius = cr,
                        )
                        if (rimBrush != null) {
                            drawRoundRect(
                                brush = rimBrush,
                                topLeft = Offset.Zero,
                                size = size,
                                cornerRadius = cr,
                                style = Stroke(width = rimWidthPx),
                            )
                        }
                    }
                    .padding(6.dp)
                    .drawBehind {
                        val left = (pillIdx.value * stepPx).coerceIn(0f, (size.width - cellPx).coerceAtLeast(0f))
                        val cr = CornerRadius(pillRadiusPx, pillRadiusPx)
                        val velX = (abs(pillIdx.velocity) / 10f).coerceIn(0f, 0.20f)
                        val sx = 1f / (1f - velX * 0.70f)
                        val sy = 1f - velX * 0.22f
                        scale(scaleX = sx, scaleY = sy, pivot = Offset(left + cellPx / 2f, cellPx / 2f)) {
                            drawRoundRect(
                                color = palette.accent,
                                topLeft = Offset(left, 0f),
                                size = Size(cellPx, cellPx),
                                cornerRadius = cr,
                            )
                            if (rimBrush != null) {
                                drawRoundRect(
                                    brush = rimBrush,
                                    topLeft = Offset(left + 0.5f, 0.5f),
                                    size = Size(cellPx - 1f, cellPx - 1f),
                                    cornerRadius = cr,
                                    style = Stroke(width = 1f),
                                )
                            }
                        }
                    },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(gapDp)) {
                    syms.forEachIndexed { idx, sym ->
                        Box(
                            modifier = Modifier.size(cellDp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = sym,
                                color = if (idx == selectedIdx) palette.accentText else palette.keyText,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IntroKeyTile(
                    palette = palette,
                    backgroundColor = key123Bg,
                    pressFraction = pressFrac.value,
                    shape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 14.dp, bottomEnd = 10.dp),
                    modifier = Modifier.size(width = 66.dp, height = 46.dp),
                ) {
                    Text("123", color = palette.keyText, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
                IntroKeyTile(
                    palette = palette,
                    backgroundColor = palette.keyBackground,
                    modifier = Modifier.size(width = 92.dp, height = 46.dp),
                ) { }
                IntroKeyTile(
                    palette = palette,
                    backgroundColor = palette.enterBackground,
                    shape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 10.dp, bottomEnd = 14.dp),
                    modifier = Modifier.size(width = 52.dp, height = 46.dp),
                ) {
                    Icon(
                        imageVector = KeyboardIcons.returnIcon(),
                        contentDescription = null,
                        tint = palette.enterText,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        IntroFingerDot(
            palette = palette,
            alpha = fingerAlpha.value,
            pressFraction = pressFrac.value,
            holdRingProgress = holdRing.value,
            modifier = Modifier.offset {
                IntOffset(
                    x = (fingerX.value - 18f).dp.roundToPx(),
                    y = (fingerY.value + 18f).dp.roundToPx(),
                )
            },
        )
    }
}

