package com.serenetype.keyboard.ui
import com.serenetype.keyboard.data.*

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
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

internal val IntroEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
internal val IntroEaseInOut = CubicBezierEasing(0.42f, 0f, 0.2f, 1f)
private const val INTRO_SLIDE_COUNT = 6

@Composable
internal fun rememberCardRimBrush(palette: KeyboardPalette): Brush {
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
internal fun rememberKeyRimBrush(palette: KeyboardPalette): Brush? {
    return remember(palette.glassRimTop, palette.glassRimBottom, palette.keyBorder) {
        val top = if (palette.glassRimTop != Color.Transparent) palette.glassRimTop else palette.keyBorder
        val bot = if (palette.glassRimBottom != Color.Transparent) palette.glassRimBottom else palette.keyBorder
        if (top == Color.Transparent && bot == Color.Transparent) null
        else Brush.verticalGradient(listOf(top, bot))
    }
}

@Composable
internal fun IntroKeyTile(
    palette: KeyboardPalette,
    backgroundColor: Color,
    shape: Shape = SereneTokens.SmallShape,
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
internal fun IntroFingerDot(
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
            val density = LocalDensity.current
            val holdRingStroke = remember(density) { Stroke(width = with(density) { 2.2.dp.toPx() }) }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .drawBehind {
                        drawArc(
                            color = palette.accent.copy(alpha = 0.85f * alpha),
                            startAngle = -90f,
                            sweepAngle = 360f * holdRingProgress.coerceIn(0f, 1f),
                            useCenter = false,
                            style = holdRingStroke,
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
                    LiquidGlassPillButton(
                        text = s.introSkip(),
                        onClick = onDismiss,
                        compact = true,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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
                        val dotInteraction = remember { MutableInteractionSource() }
                        val dotPressed by dotInteraction.collectIsPressedAsState()
                        val dotScale by animateFloatAsState(
                            targetValue = if (dotPressed) 0.80f else 1f,
                            animationSpec = SereneMotion.PressSpring,
                            label = "IntroDotScale",
                        )
                        val dotWidth by animateDpAsState(
                            targetValue = if (active) 24.dp else 8.dp,
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 520f),
                            label = "IntroDotWidth",
                        )
                        val dotLabel = s.pick(
                            "slide ${idx + 1} of $INTRO_SLIDE_COUNT",
                            "слайд ${idx + 1} из $INTRO_SLIDE_COUNT",
                            "слайд ${idx + 1} з $INTRO_SLIDE_COUNT",
                        )
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .semantics {
                                    contentDescription = dotLabel
                                    role = Role.Tab
                                }
                                .clickable(
                                    interactionSource = dotInteraction,
                                    indication = null,
                                ) {
                                    scope.launch {
                                        pagerState.animateScrollToPage(
                                            page = idx,
                                            animationSpec = SereneMotion.AppleSmooth,
                                        )
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .height(8.dp)
                                    .width(dotWidth)
                                    .graphicsLayer {
                                        scaleX = dotScale
                                        scaleY = dotScale
                                    }
                                    .clip(CircleShape)
                                    .background(
                                        if (active) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                    ),
                            )
                        }
                    }
                }

                val isLast = pagerState.currentPage == INTRO_SLIDE_COUNT - 1
                LiquidGlassPillButton(
                    text = if (isLast) s.introDone() else s.introNext(),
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
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                )
            }
        }
        }
    }
}

