package com.serenetype.keyboard.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.introDemoCursor
import com.serenetype.keyboard.data.introDemoHoldPastePin
import com.serenetype.keyboard.data.introDemoLangSwitch
import com.serenetype.keyboard.data.introDemoSpaceLabel
import com.serenetype.keyboard.data.introDemoTapOpen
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt

private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun cosineEase(t: Float): Float = (0.5f - 0.5f * cos(t.coerceIn(0f, 1f) * PI)).toFloat()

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
    pressed: Boolean = false,
    pressScaleTarget: Float = 0.93f,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressScaleTarget else 1f,
        animationSpec = SereneMotion.PressSpring,
        label = "IntroKeyScale",
    )
    val rimBrush = rememberKeyRimBrush(palette)
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (pressed) 0.5.dp else 2.dp,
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
        val cardRimBrush = rememberCardRimBrush(palette)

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
                                0 -> IntroBackspaceDemo(palette)
                                1 -> IntroQuick123Demo(palette)
                                2 -> IntroSpacebarDemo(palette)
                                3 -> IntroTopBarClipboardDemo(palette)
                                else -> IntroFloatingDockDemo(palette, cardRimBrush)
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
private fun IntroFingerDot(
    palette: KeyboardPalette,
    pressed: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val scale by animateFloatAsState(
        targetValue = if (pressed) 1f else 0.78f,
        animationSpec = SereneMotion.PressSpring,
        label = "IntroFingerScale",
    )
    Box(
        modifier = modifier
            .size(24.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(4.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.25f))
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.88f))
            .border(1.5.dp, palette.accent.copy(alpha = 0.85f), CircleShape),
    )
}

@Composable
private fun IntroBackspaceDemo(palette: KeyboardPalette) {
    val s = LocalAppStrings.current
    val inf = rememberInfiniteTransition(label = "IntroBackspace")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Restart),
        label = "BsPhase",
    )
    val swipeLeft = smoothstep(0.12f, 0.48f, phase)
    val swipeBack = smoothstep(0.56f, 0.86f, phase)
    val swipeX = (-68f * swipeLeft) + (68f * swipeBack)
    val isPressed = phase in 0.08f..0.88f
    val word2Visible = phase < 0.30f || phase > 0.74f

    val word2Alpha by animateFloatAsState(
        targetValue = if (word2Visible) 1f else 0.14f,
        animationSpec = tween(180, easing = SereneMotion.AppleEase),
        label = "BsWordAlpha",
    )
    val word2Scale by animateFloatAsState(
        targetValue = if (word2Visible) 1f else 0.90f,
        animationSpec = SereneMotion.AppleSnappy,
        label = "BsWordScale",
    )
    val bsBg by animateColorAsState(
        targetValue = if (isPressed) palette.funcKeyPressedBackground else palette.funcKeyBackground,
        animationSpec = tween(90),
        label = "BsBg",
    )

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
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(s.introDemoWord1(), color = palette.keyText, fontSize = 17.sp, fontWeight = FontWeight.Medium)
            Text(
                text = s.introDemoWord2(),
                color = palette.accent,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.graphicsLayer {
                    alpha = word2Alpha
                    scaleX = word2Scale
                    scaleY = word2Scale
                },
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
                    pressed = isPressed,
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
                pressed = isPressed,
                modifier = Modifier.offset { IntOffset((46f + swipeX).roundToInt(), 12) },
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
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "SymPhase",
    )
    val popupVisible = phase in 0.20f..0.88f
    val popupAnim by animateFloatAsState(
        targetValue = if (popupVisible) 1f else 0f,
        animationSpec = SereneMotion.AppleSnappy,
        label = "QuickPopupVis",
    )
    val targetIdx = when {
        phase < 0.42f -> 0
        phase < 0.66f -> 1
        else -> 2
    }
    val pillIdx by animateFloatAsState(
        targetValue = targetIdx.toFloat(),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f),
        label = "QuickPillIdx",
    )
    val key123Bg by animateColorAsState(
        targetValue = if (popupVisible) palette.funcKeyPressedBackground else palette.funcKeyBackground,
        animationSpec = tween(90),
        label = "123Bg",
    )

    val density = LocalDensity.current
    val cellDp = 36.dp
    val gapDp = 4.dp
    val cellPx = with(density) { cellDp.toPx() }
    val stepPx = with(density) { (cellDp + gapDp).toPx() }
    val pillRadiusPx = with(density) { 10.dp.toPx() }
    val rimBrush = rememberKeyRimBrush(palette)
    val syms = remember { listOf("*", "\"", "'") }
    val fingerSlideDp = (pillIdx * 36f) - 36f

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    alpha = popupAnim
                    val s = 0.88f + 0.12f * popupAnim
                    scaleX = s
                    scaleY = s
                    translationY = (1f - popupAnim) * 14f
                }
                .shadow(10.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = 0.24f))
                .clip(RoundedCornerShape(16.dp))
                .background(palette.keyBackground)
                .then(if (rimBrush != null) Modifier.border(0.85.dp, rimBrush, RoundedCornerShape(16.dp)) else Modifier)
                .padding(6.dp)
                .drawBehind {
                    val left = (pillIdx * stepPx).coerceIn(0f, (size.width - cellPx).coerceAtLeast(0f))
                    val cr = CornerRadius(pillRadiusPx, pillRadiusPx)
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
                            color = if (idx == targetIdx) palette.accentText else palette.keyText,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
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
                    backgroundColor = key123Bg,
                    pressed = popupVisible,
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
            IntroFingerDot(
                palette = palette,
                pressed = popupVisible,
                modifier = Modifier.offset(
                    x = (-76).dp + (if (popupVisible) fingerSlideDp.dp else 0.dp),
                    y = if (popupVisible) (-8).dp else 10.dp,
                ),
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
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "SpacePhase",
    )
    val wave = (cosineEase(smoothstep(0f, 0.5f, phase)) - cosineEase(smoothstep(0.5f, 1f, phase)))
    val slideX = (wave * 2f - 1f) * 52f
    val showCursorMode = slideX < 0f
    val spaceBg by animateColorAsState(
        targetValue = palette.keyPressedBackground,
        animationSpec = tween(120),
        label = "SpaceDemoBg",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(palette.funcKeyBackground)
                .border(0.75.dp, palette.keyBorder.copy(alpha = 0.45f), CircleShape)
                .padding(horizontal = 16.dp, vertical = 7.dp),
        ) {
            AnimatedContent(
                targetState = showCursorMode,
                transitionSpec = {
                    (fadeIn(tween(150, easing = SereneMotion.AppleEase)) +
                        scaleIn(tween(150), initialScale = 0.94f))
                        .togetherWith(fadeOut(tween(110)))
                },
                label = "SpaceHintSwitch",
            ) { cursor ->
                Text(
                    text = if (cursor) s.introDemoCursor() else s.introDemoLangSwitch(),
                    color = palette.keyText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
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
                    pressed = true,
                    pressScaleTarget = 0.97f,
                    modifier = Modifier.size(width = 136.dp, height = 44.dp),
                ) {
                    Text(s.introDemoSpaceLabel(), color = palette.secondaryText, fontSize = 12.sp)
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
                modifier = Modifier.offset { IntOffset(slideX.roundToInt(), 10) },
            )
        }
    }
}

@Composable
private fun IntroTopBarClipboardDemo(palette: KeyboardPalette) {
    val s = LocalAppStrings.current
    val inf = rememberInfiniteTransition(label = "IntroTopBar")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Restart),
        label = "TopPhase",
    )
    val showClip = phase in 0.22f..0.88f
    val swipeRight = smoothstep(0.45f, 0.72f, phase) - smoothstep(0.76f, 0.90f, phase)
    val clipSwipeDp = swipeRight * 44f
    val topButtons = remember { listOf("EMOJI", "CLIPBOARD", "UNDO", "SETTINGS") }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            topButtons.forEachIndexed { idx, id ->
                val highlight = idx == 1 && showClip
                val btnBg by animateColorAsState(
                    targetValue = if (highlight) palette.accent else palette.funcKeyBackground,
                    animationSpec = tween(140),
                    label = "TopDemoBg$idx",
                )
                val shape = RoundedCornerShape(
                    topStart = if (idx == 0) 14.dp else 9.dp,
                    topEnd = if (idx == topButtons.lastIndex) 14.dp else 9.dp,
                    bottomStart = 9.dp,
                    bottomEnd = 9.dp,
                )
                IntroKeyTile(
                    palette = palette,
                    backgroundColor = btnBg,
                    pressed = highlight,
                    shape = shape,
                    modifier = Modifier.size(width = 48.dp, height = 34.dp),
                ) {
                    Icon(
                        imageVector = KeyboardIcons.topBarIcon(id),
                        contentDescription = null,
                        tint = if (highlight) palette.accentText else palette.keyText,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .width(210.dp)
                .height(42.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .graphicsLayer {
                        alpha = (clipSwipeDp / 40f).coerceIn(0f, 1f)
                        val sc = 0.75f + 0.25f * (clipSwipeDp / 44f).coerceIn(0f, 1f)
                        scaleX = sc
                        scaleY = sc
                    }
                    .clip(CircleShape)
                    .background(Color(0xFFE53935)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .offset(x = clipSwipeDp.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.keyBackground)
                    .border(0.75.dp, palette.keyBorder.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (showClip) s.introDemoHoldPastePin() else s.introDemoTapOpen(),
                    color = palette.keyText,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = null,
                    tint = if (showClip) palette.accent else palette.secondaryText,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
private fun IntroFloatingDockDemo(palette: KeyboardPalette, cardRimBrush: Brush) {
    val inf = rememberInfiniteTransition(label = "IntroFloat")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Restart),
        label = "FloatPhase",
    )
    val liftProgress = smoothstep(0.08f, 0.42f, phase) - smoothstep(0.54f, 0.84f, phase)
    val liftY = -36f * liftProgress
    val isFloatingUp = liftProgress > 0.15f
    val isInDockSnap = phase in 0.78f..0.92f

    val cardScale by animateFloatAsState(
        targetValue = when {
            isInDockSnap -> 0.972f
            isFloatingUp -> 1.016f
            else -> 1f
        },
        animationSpec = SereneMotion.AppleSnappy,
        label = "IntroFloatScale",
    )
    val handleScaleX by animateFloatAsState(
        targetValue = if (isInDockSnap) 1.25f else 1f,
        animationSpec = SereneMotion.AppleSnappy,
        label = "IntroFloatHandle",
    )
    val dockBorderAlpha by animateFloatAsState(
        targetValue = if (isInDockSnap) 1f else 0f,
        animationSpec = tween(130, easing = SereneMotion.AppleEase),
        label = "IntroDockBorder",
    )
    val cardWidth: Dp by animateDpAsState(
        targetValue = if (isFloatingUp) 176.dp else 218.dp,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f),
        label = "IntroFloatWidth",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 10.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .width(cardWidth)
                .height(104.dp)
                .graphicsLayer {
                    translationY = liftY * density
                    scaleX = cardScale
                    scaleY = cardScale
                }
                .shadow(
                    elevation = if (isFloatingUp) 16.dp else 6.dp,
                    shape = RoundedCornerShape(18.dp),
                    ambientColor = Color.Black.copy(alpha = 0.25f),
                )
                .clip(RoundedCornerShape(18.dp))
                .background(palette.keyBackground)
                .border(1.dp, cardRimBrush, RoundedCornerShape(18.dp)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 9.dp),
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
                Box(
                    modifier = Modifier
                        .width(44.dp)
                        .height(4.dp)
                        .graphicsLayer { scaleX = handleScaleX }
                        .clip(CircleShape)
                        .background(
                            if (isInDockSnap) palette.keyText.copy(alpha = 0.9f)
                            else palette.secondaryText.copy(alpha = 0.5f),
                        ),
                )
            }

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = dockBorderAlpha }
                    .border(2.dp, palette.keyText, RoundedCornerShape(18.dp)),
            )
        }
    }
}
