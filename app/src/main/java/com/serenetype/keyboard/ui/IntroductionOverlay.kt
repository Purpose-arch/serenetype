package com.serenetype.keyboard.ui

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

private val IntroEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val IntroEaseInOut = CubicBezierEasing(0.42f, 0f, 0.2f, 1f)
private const val INTRO_SLIDE_COUNT = 6

@Composable
private fun rememberCardRimBrush(palette: KeyboardPalette): Brush {
    return remember(palette.topSpecularHighlight, palette.glassRimTop, palette.glassRimBottom, palette.keyBorder) {
        val topRim = when {
            palette.topSpecularHighlight != Color.Transparent -> palette.topSpecularHighlight
            palette.glassRimTop != Color.Transparent -> palette.glassRimTop
            palette.keyBorder != Color.Transparent -> palette.keyBorder
            else -> Color.White.copy(alpha = 0.28f)
        }
        val botRim = when {
            palette.glassRimBottom != Color.Transparent -> palette.glassRimBottom
            palette.keyBorder != Color.Transparent -> palette.keyBorder
            else -> Color.White.copy(alpha = 0.14f)
        }
        val midRim = topRim.copy(alpha = topRim.alpha * 0.22f)
        Brush.verticalGradient(
            0.0f to topRim,
            0.30f to midRim,
            0.70f to midRim,
            1.0f to botRim,
        )
    }
}

@Composable
private fun rememberKeyRimBrush(palette: KeyboardPalette): Brush? {
    return remember(palette.glassRimTop, palette.glassRimBottom, palette.keyBorder) {
        val top = if (palette.glassRimTop != Color.Transparent) palette.glassRimTop else palette.keyBorder
        val bot = if (palette.glassRimBottom != Color.Transparent) palette.glassRimBottom else palette.keyBorder
        if (top == Color.Transparent && bot == Color.Transparent) null
        else Brush.verticalGradient(listOf(top, bot))
    }
}

@Composable
private fun IntroKeyTile(
    palette: KeyboardPalette,
    backgroundColor: Color,
    shape: Shape = RoundedCornerShape(10.dp),
    pressFraction: Float = 0f,
    pressScaleTarget: Float = 0.93f,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val rimBrush = rememberKeyRimBrush(palette)
    val scale = 1f - (1f - pressScaleTarget) * pressFraction.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = (2f * (1f - pressFraction * 0.7f)).dp,
                shape = shape,
                ambientColor = palette.keyShadow,
                spotColor = palette.keyShadow,
            )
            .clip(shape)
            .background(backgroundColor)
            .then(
                if (rimBrush != null) Modifier.border(0.75.dp, rimBrush, shape) else Modifier
            ),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
private fun IntroFingerDot(
    palette: KeyboardPalette,
    alpha: Float,
    pressFraction: Float = 0f,
    holdRingProgress: Float = 0f,
    modifier: Modifier = Modifier,
) {
    if (alpha <= 0.01f) return
    val pressScale = 1f - 0.12f * pressFraction.coerceIn(0f, 1f)
    Box(
        modifier = modifier.size(36.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (holdRingProgress > 0.02f) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .drawBehind {
                        drawArc(
                            color = palette.accent.copy(alpha = 0.85f * alpha),
                            startAngle = -90f,
                            sweepAngle = 360f * holdRingProgress.coerceIn(0f, 1f),
                            useCenter = false,
                            style = Stroke(width = 2.2.dp.toPx()),
                        )
                    }
            )
        }
        Box(
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    this.alpha = alpha
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .shadow(4.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.25f))
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.92f))
                .border(
                    width = (1.5f + 0.6f * pressFraction).dp,
                    color = palette.accent.copy(alpha = 0.75f + 0.25f * pressFraction),
                    shape = CircleShape,
                ),
        )
    }
}

@Composable
internal fun IntroductionOverlay(
    visible: Boolean,
    palette: KeyboardPalette,
    onDismiss: () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(240, easing = SereneMotion.AppleEase)) +
            scaleIn(SereneMotion.AppleSmooth, initialScale = 0.96f),
        exit = fadeOut(tween(180, easing = SereneMotion.AppleEase)) +
            scaleOut(SereneMotion.AppleSmooth, targetScale = 0.96f),
        modifier = Modifier.zIndex(100f),
    ) {
        val configuration = LocalConfiguration.current
        val introStrings = remember(configuration) {
            val sysLocales = Resources.getSystem().configuration.locales
            val sysCode = if (!sysLocales.isEmpty) sysLocales[0].language.lowercase(Locale.ROOT)
            else Locale.getDefault().language.lowercase(Locale.ROOT)
            AppStrings.forCode(sysCode)
        }
        CompositionLocalProvider(LocalAppStrings provides introStrings) {
        val s = LocalAppStrings.current
        val scope = rememberCoroutineScope()
        val pagerState = rememberPagerState(pageCount = { INTRO_SLIDE_COUNT })
        val cardRimBrush = rememberCardRimBrush(palette)

        val titles = listOf(
            s.introSlide1Title(),
            s.introSlide2Title(),
            s.introSlide3Title(),
            s.introSlide4Title(),
            s.introSlide5Title(),
            s.introSlide6Title(),
        )
        val descs = listOf(
            s.introSlide1Desc(),
            s.introSlide2Desc(),
            s.introSlide3Desc(),
            s.introSlide4Desc(),
            s.introSlide5Desc(),
            s.introSlide6Desc(),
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
                    val pageOffset = abs((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
                    val isPageActive = pagerState.currentPage == page && pageOffset < 0.35f
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp)
                            .graphicsLayer {
                                val sc = 1f - 0.045f * pageOffset
                                scaleX = sc
                                scaleY = sc
                                alpha = 1f - 0.38f * pageOffset
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(236.dp)
                                .shadow(
                                    elevation = 12.dp,
                                    shape = SereneTokens.OuterShape,
                                    ambientColor = Color.Black.copy(alpha = 0.16f),
                                    spotColor = Color.Black.copy(alpha = 0.22f),
                                )
                                .clip(SereneTokens.OuterShape)
                                .background(palette.trayBackground)
                                .border(1.dp, cardRimBrush, SereneTokens.OuterShape)
                                .padding(14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            when (page) {
                                0 -> IntroBackspaceDemo(palette, isPageActive)
                                1 -> IntroQuick123Demo(palette, isPageActive)
                                2 -> IntroSpacebarDemo(palette, isPageActive)
                                3 -> IntroTopBarDemo(palette, isPageActive)
                                4 -> IntroClipboardDemo(palette, isPageActive)
                                else -> IntroFloatingDockDemo(palette, cardRimBrush, isPageActive)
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
                    repeat(INTRO_SLIDE_COUNT) { idx ->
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
                                )
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) {
                                    scope.launch {
                                        pagerState.animateScrollToPage(
                                            page = idx,
                                            animationSpec = SereneMotion.AppleSmooth,
                                        )
                                    }
                                },
                        )
                    }
                }

                val isLast = pagerState.currentPage == INTRO_SLIDE_COUNT - 1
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
                    AnimatedContent(
                        targetState = isLast,
                        transitionSpec = {
                            (fadeIn(tween(150, easing = SereneMotion.AppleEase)) +
                                scaleIn(tween(160), initialScale = 0.94f))
                                .togetherWith(fadeOut(tween(100)))
                        },
                        label = "IntroButtonText",
                    ) { last ->
                        Text(
                            text = if (last) s.introDone() else s.introNext(),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun IntroBackspaceDemo(palette: KeyboardPalette, isActive: Boolean) {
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
private fun IntroQuick123Demo(palette: KeyboardPalette, isActive: Boolean) {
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

@Composable
private fun IntroSpacebarDemo(palette: KeyboardPalette, isActive: Boolean) {
    val s = LocalAppStrings.current
    val fullText = remember(s) { "${s.introDemoWord1()} ${s.introDemoWord2()}" }
    val primaryLang = remember(s) {
        when {
            s.introDemoWord1() == "привет" -> "русский"
            s.introDemoWord1() == "привіт" -> "українська"
            else -> "english"
        }
    }
    val secondaryLang = remember(primaryLang) {
        if (primaryLang == "english") "español" else "english"
    }
    val primaryCode = remember(primaryLang) {
        when (primaryLang) {
            "русский" -> "RU"
            "українська" -> "UK"
            else -> "EN"
        }
    }
    val secondaryCode = remember(secondaryLang) {
        if (secondaryLang == "english") "EN" else "ES"
    }

    val fingerAlpha = remember { Animatable(0f) }
    val fingerX = remember { Animatable(-34f) }
    val pressFrac = remember { Animatable(0f) }
    val holdRing = remember { Animatable(0f) }
    val cursorPos = remember { Animatable(fullText.length.toFloat()) }
    var cursorMode by remember { mutableStateOf(false) }
    var langSwitched by remember { mutableStateOf(false) }

    LaunchedEffect(isActive, fullText) {
        val endPos = fullText.length.toFloat()
        val leftPos = (fullText.length - s.introDemoWord2().length - 1).coerceAtLeast(2).toFloat()
        fingerAlpha.snapTo(0f)
        fingerX.snapTo(-34f)
        pressFrac.snapTo(0f)
        holdRing.snapTo(0f)
        cursorPos.snapTo(endPos)
        cursorMode = false
        langSwitched = false
        if (!isActive) return@LaunchedEffect

        while (true) {
            // Beat A: Swipe spacebar -> switch language (SpacebarKeyCap releases press on swipe threshold)
            delay(280L)
            cursorMode = false
            fingerX.snapTo(-34f)
            fingerAlpha.animateTo(1f, tween(180, easing = IntroEaseOut))
            pressFrac.animateTo(1f, SereneMotion.PressSpring)
            coroutineScope {
                launch { fingerX.animateTo(34f, tween(400, easing = IntroEaseInOut)) }
                launch {
                    delay(210L)
                    langSwitched = !langSwitched
                    pressFrac.animateTo(0f, SereneMotion.PressSpring)
                }
            }
            delay(240L)
            fingerAlpha.animateTo(0f, tween(180, easing = IntroEaseOut))
            delay(360L)

            // Beat B: Hold spacebar -> cursor mode ("◀  cursor  ▶") + scrub letter-by-letter
            fingerX.snapTo(0f)
            cursorPos.snapTo(endPos)
            fingerAlpha.animateTo(1f, tween(180, easing = IntroEaseOut))
            pressFrac.animateTo(1f, SereneMotion.PressSpring)
            holdRing.animateTo(1f, tween(300, easing = IntroEaseOut))
            holdRing.snapTo(0f)
            cursorMode = true
            delay(180L)

            coroutineScope {
                launch { fingerX.animateTo(-44f, tween(480, easing = IntroEaseInOut)) }
                launch { cursorPos.animateTo(leftPos, tween(480, easing = IntroEaseInOut)) }
            }
            delay(160L)
            coroutineScope {
                launch { fingerX.animateTo(38f, tween(520, easing = IntroEaseInOut)) }
                launch { cursorPos.animateTo(endPos, tween(520, easing = IntroEaseInOut)) }
            }
            delay(260L)
            pressFrac.animateTo(0f, SereneMotion.PressSpring)
            fingerAlpha.animateTo(0f, tween(180, easing = IntroEaseOut))
            cursorMode = false
            delay(380L)
        }
    }

    val spaceBg = lerp(palette.keyBackground, palette.keyPressedBackground, pressFrac.value)
    val activeLangLabel = if (langSwitched) secondaryLang else primaryLang
    val activeLangCode = if (langSwitched) secondaryCode else primaryCode
    val spaceLabel = if (cursorMode) "◀  ${s.spacebarCursorLabel()}  ▶" else activeLangLabel
    val splitIndex = cursorPos.value.roundToInt().coerceIn(0, fullText.length)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(palette.funcKeyBackground.copy(alpha = 0.55f))
                .border(0.75.dp, palette.keyBorder.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = fullText.take(splitIndex),
                    color = palette.keyText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(18.dp)
                        .clip(CircleShape)
                        .background(palette.accent),
                )
                Text(
                    text = fullText.drop(splitIndex),
                    color = palette.keyText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.keyBackground)
                    .border(0.75.dp, palette.keyBorder.copy(alpha = 0.45f), CircleShape)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = activeLangCode,
                    transitionSpec = {
                        (fadeIn(tween(150, easing = SereneMotion.AppleEase)) +
                            scaleIn(tween(160), initialScale = 0.88f))
                            .togetherWith(fadeOut(tween(100)))
                    },
                    label = "SpaceLangBadge",
                ) { code ->
                    Text(
                        text = code,
                        color = palette.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        Box(contentAlignment = Alignment.Center) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IntroKeyTile(
                    palette = palette,
                    backgroundColor = palette.funcKeyBackground,
                    shape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 14.dp, bottomEnd = 10.dp),
                    modifier = Modifier.size(width = 48.dp, height = 44.dp),
                ) {
                    Text("123", color = palette.keyText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
                IntroKeyTile(
                    palette = palette,
                    backgroundColor = spaceBg,
                    pressFraction = pressFrac.value,
                    pressScaleTarget = 0.97f,
                    modifier = Modifier.size(width = 136.dp, height = 44.dp),
                ) {
                    AnimatedContent(
                        targetState = spaceLabel,
                        transitionSpec = {
                            fadeIn(tween(140)) togetherWith fadeOut(tween(100))
                        },
                        label = "SpaceLabelSwitch",
                    ) { lbl ->
                        Text(
                            text = lbl,
                            color = palette.secondaryText,
                            fontSize = 13.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IntroKeyTile(
                    palette = palette,
                    backgroundColor = palette.enterBackground,
                    shape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 10.dp, bottomEnd = 14.dp),
                    modifier = Modifier.size(width = 48.dp, height = 44.dp),
                ) {
                    Icon(
                        imageVector = KeyboardIcons.returnIcon(),
                        contentDescription = null,
                        tint = palette.enterText,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
            IntroFingerDot(
                palette = palette,
                alpha = fingerAlpha.value,
                pressFraction = pressFrac.value,
                holdRingProgress = holdRing.value,
                modifier = Modifier.offset { IntOffset(fingerX.value.dp.roundToPx(), 10.dp.roundToPx()) },
            )
        }
    }
}

@Composable
private fun IntroTopBarDemo(palette: KeyboardPalette, isActive: Boolean) {
    val s = LocalAppStrings.current
    val fingerAlpha = remember { Animatable(0f) }
    val pressFrac = remember { Animatable(0f) }
    val holdRing = remember { Animatable(0f) }
    val activeHighlight = remember { Animatable(0f) }
    var isHoldMode by remember { mutableStateOf(false) }

    LaunchedEffect(isActive) {
        fingerAlpha.snapTo(0f)
        pressFrac.snapTo(0f)
        holdRing.snapTo(0f)
        activeHighlight.snapTo(0f)
        isHoldMode = false
        if (!isActive) return@LaunchedEffect

        while (true) {
            // Beat A: Quick tap on CLIPBOARD button
            delay(300L)
            isHoldMode = false
            fingerAlpha.animateTo(1f, tween(180, easing = IntroEaseOut))
            pressFrac.animateTo(1f, SereneMotion.PressSpring)
            activeHighlight.animateTo(1f, tween(150))
            delay(140L)
            pressFrac.animateTo(0f, SereneMotion.PressSpring)
            fingerAlpha.animateTo(0f, tween(160))
            delay(540L)
            activeHighlight.animateTo(0f, tween(180))
            delay(280L)

            // Beat B: Long-press with circular hold progress
            fingerAlpha.animateTo(1f, tween(180, easing = IntroEaseOut))
            pressFrac.animateTo(1f, SereneMotion.PressSpring)
            holdRing.animateTo(1f, tween(320, easing = IntroEaseOut))
            holdRing.snapTo(0f)
            isHoldMode = true
            activeHighlight.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 420f))
            delay(580L)
            pressFrac.animateTo(0f, SereneMotion.PressSpring)
            fingerAlpha.animateTo(0f, tween(180))
            activeHighlight.animateTo(0f, tween(200))
            delay(380L)
        }
    }

    val topButtons = remember { listOf("EMOJI", "CLIPBOARD", "UNDO", "PASTE") }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                topButtons.forEachIndexed { idx, id ->
                    val isTarget = idx == 1
                    val hl = if (isTarget) activeHighlight.value else 0f
                    val btnBg = lerp(palette.funcKeyBackground, palette.accent, hl)
                    val tint = lerp(palette.keyText, palette.accentText, hl)
                    val shape = RoundedCornerShape(
                        topStart = if (idx == 0) 14.dp else 9.dp,
                        topEnd = if (idx == topButtons.lastIndex) 14.dp else 9.dp,
                        bottomStart = 9.dp,
                        bottomEnd = 9.dp,
                    )
                    IntroKeyTile(
                        palette = palette,
                        backgroundColor = btnBg,
                        pressFraction = if (isTarget) pressFrac.value else 0f,
                        shape = shape,
                        modifier = Modifier.size(width = 48.dp, height = 34.dp),
                    ) {
                        Icon(
                            imageVector = KeyboardIcons.topBarIcon(id),
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            IntroFingerDot(
                palette = palette,
                alpha = fingerAlpha.value,
                pressFraction = pressFrac.value,
                holdRingProgress = holdRing.value,
                modifier = Modifier.offset { IntOffset((-27).dp.roundToPx(), 8.dp.roundToPx()) },
            )
        }

        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(palette.keyBackground)
                .border(
                    0.85.dp,
                    if (isHoldMode && activeHighlight.value > 0.3f) palette.accent.copy(alpha = 0.75f)
                    else palette.keyBorder.copy(alpha = 0.45f),
                    CircleShape,
                )
                .padding(horizontal = 14.dp, vertical = 7.dp),
        ) {
            AnimatedContent(
                targetState = isHoldMode,
                transitionSpec = {
                    (fadeIn(tween(180, easing = SereneMotion.AppleEase)) +
                        scaleIn(tween(180), initialScale = 0.94f))
                        .togetherWith(fadeOut(tween(120)))
                },
                label = "TopActionHint",
            ) { hold ->
                Text(
                    text = if (hold) s.introDemoTopHold() else s.introDemoTopTap(),
                    color = palette.keyText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun IntroClipboardDemo(palette: KeyboardPalette, isActive: Boolean) {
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
private fun IntroFloatingDockDemo(palette: KeyboardPalette, cardRimBrush: Brush, isActive: Boolean) {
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
