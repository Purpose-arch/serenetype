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
internal fun IntroSpacebarDemo(palette: KeyboardPalette, isActive: Boolean) {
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
internal fun IntroTopBarDemo(palette: KeyboardPalette, isActive: Boolean) {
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

