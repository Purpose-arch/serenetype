package com.serenetype.keyboard.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.serenetype.keyboard.data.AnimationPreset
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.PanelAnim
import com.serenetype.keyboard.data.SymEnterAnim
import com.serenetype.keyboard.data.SymReturnAnim
import com.serenetype.keyboard.data.SymSwitchAnim
import com.serenetype.keyboard.ime.KeyboardLayer
import com.serenetype.keyboard.ime.PanelGroup
import kotlin.math.PI

/**
 * Critically damped spring motion system (duration + bounce parameterization).
 */
object SereneMotion {
    fun appleSpring(durationSec: Float, bounce: Float = 0f): SpringSpec<Float> {
        val omega = (2.0 * PI / durationSec.coerceAtLeast(0.08f)).toFloat()
        return spring(
            dampingRatio = (1f - bounce).coerceIn(0.45f, 1.2f),
            stiffness = omega * omega
        )
    }

    val AppleEase = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)
    val ButterEase = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val SmoothEase = ButterEase

    // Material 3 Emphasized easing curves adapted from Seal's AnimationSpecs.kt
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 1f, 1f)
    val EmphasizedVariant = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    // Asymmetric shared-axis transitions adapted from ReadYou's ExpressiveTransitions.kt
    fun sharedYAxisTransition(forward: Boolean): ContentTransform {
        val dir = if (forward) 1 else -1
        val exitMs = 150
        val enterMs = exitMs * 2
        return (slideInVertically(AppleSmoothOffset) { it / 2 * dir } +
            fadeIn(tween(durationMillis = enterMs, delayMillis = exitMs, easing = EmphasizedDecelerate)))
            .togetherWith(
                slideOutVertically(AppleSmoothOffset) { -it / 4 * dir } +
                    fadeOut(tween(durationMillis = exitMs, easing = FastOutLinearInEasing)),
            )
    }

    fun sharedXAxisTransition(forward: Boolean): ContentTransform {
        val dir = if (forward) 1 else -1
        val exitMs = 140
        val enterMs = 260
        return (slideInHorizontally(AppleSmoothOffset) { (it * 0.1f * dir).toInt() } +
            fadeIn(tween(durationMillis = enterMs, delayMillis = exitMs, easing = EmphasizedDecelerate)))
            .togetherWith(
                slideOutHorizontally(AppleSmoothOffset) { (it * -0.1f * dir).toInt() } +
                    fadeOut(tween(durationMillis = exitMs, easing = FastOutLinearInEasing)),
            )
    }

    val AppleInteractive = appleSpring(durationSec = 0.18f, bounce = 0f)
    val AppleSnappy = appleSpring(durationSec = 0.26f, bounce = 0.06f)
    val AppleSmooth = appleSpring(durationSec = 0.36f, bounce = 0f)

    val AppleSmoothOffset = spring<IntOffset>(dampingRatio = 1.0f, stiffness = 310f)
    val AppleSnappyOffset = spring<IntOffset>(dampingRatio = 0.94f, stiffness = 460f)
    val AppleResize = spring<IntSize>(dampingRatio = 1.0f, stiffness = 340f)
    val PanelResize = spring<IntSize>(dampingRatio = 1.0f, stiffness = 500f)
    val SoftResize = spring<IntSize>(dampingRatio = 1.0f, stiffness = 220f)

    val PressSpring = AppleInteractive
    val SettleSpring = AppleSmooth
    val WaveSpring = AppleSmooth
    val ResizeSpring = AppleResize
    val ColorTween = tween<Color>(durationMillis = 150, easing = AppleEase)
    val DismissTween = tween<Float>(durationMillis = 180, easing = FastOutLinearInEasing)

    // Semantic motion presets (Serene Design Code v2)
    val Press = AppleInteractive
    val Snap = AppleSnappy
    val Settle = AppleSmooth
    val Feedback = appleSpring(durationSec = 0.28f, bounce = 0.14f)
    val Morph = appleSpring(durationSec = 0.34f, bounce = 0.08f)
    val DockJelly = appleSpring(durationSec = 0.32f, bounce = 0.18f)

    val PopupEnter = fadeIn(tween(110, easing = AppleEase)) + scaleIn(AppleSnappy, initialScale = 0.88f)
    val PopupExit = fadeOut(tween(90, easing = AppleEase))

    fun clipboardEditBarTransition(entering: Boolean): ContentTransform =
        if (entering) {
            ContentTransform(
                targetContentEnter = fadeIn(tween(260, delayMillis = 40, easing = ButterEase)) +
                    scaleIn(tween(340, easing = ButterEase), initialScale = 0.96f) +
                    slideInVertically(tween(340, easing = ButterEase)) { it / 10 },
                initialContentExit = fadeOut(tween(150, easing = AppleEase)),
                targetContentZIndex = 1f,
                sizeTransform = SizeTransform(clip = true) { _, _ -> SoftResize },
            )
        } else {
            ContentTransform(
                targetContentEnter = fadeIn(tween(260, delayMillis = 70, easing = ButterEase)) +
                    scaleIn(tween(280, delayMillis = 70, easing = ButterEase), initialScale = 0.97f),
                initialContentExit = fadeOut(tween(250, easing = ButterEase)) +
                    scaleOut(tween(280, easing = ButterEase), targetScale = 0.96f) +
                    slideOutVertically(tween(300, easing = ButterEase)) { it / 10 },
                targetContentZIndex = -1f,
                sizeTransform = SizeTransform(clip = true) { _, _ -> SoftResize },
            )
        }

    fun panelGroupTransition(
        from: PanelGroup,
        to: PanelGroup,
        config: KeyboardConfig,
        sizeSpec: androidx.compose.animation.core.FiniteAnimationSpec<IntSize> = PanelResize,
    ): ContentTransform {
        if (config.animPreset == AnimationPreset.OFF) {
            return ContentTransform(
                targetContentEnter = EnterTransition.None,
                initialContentExit = ExitTransition.None,
                sizeTransform = SizeTransform(clip = false) { _, _ -> tween(0) }
            )
        }
        val raw = panelGroupTransitionRaw(from, to, config)
        val isNone = raw.targetContentEnter == EnterTransition.None && raw.initialContentExit == ExitTransition.None
        return ContentTransform(
            targetContentEnter = raw.targetContentEnter,
            initialContentExit = raw.initialContentExit,
            targetContentZIndex = raw.targetContentZIndex,
            sizeTransform = SizeTransform(clip = false) { _, _ ->
                if (isNone) tween(0) else sizeSpec
            }
        )
    }

    private fun panelGroupTransitionRaw(
        from: PanelGroup,
        to: PanelGroup,
        config: KeyboardConfig
    ): ContentTransform {
        if ((from == PanelGroup.EMOJI && to == PanelGroup.CLIPBOARD) ||
            (from == PanelGroup.CLIPBOARD && to == PanelGroup.EMOJI)
        ) {
            val animStyle = if (to == PanelGroup.CLIPBOARD) config.clipboardPanelAnim else config.emojiPanelAnim
            if (animStyle == PanelAnim.NONE) {
                return EnterTransition.None togetherWith ExitTransition.None
            }
            val forward = to == PanelGroup.CLIPBOARD
            return (fadeIn(tween(180, easing = AppleEase)) +
                slideInHorizontally(AppleSmoothOffset) { if (forward) it / 6 else -it / 6 })
                .togetherWith(
                    fadeOut(tween(130, easing = AppleEase)) +
                        slideOutHorizontally(AppleSmoothOffset) { if (forward) -it / 7 else it / 7 }
                )
        }

        if (to == PanelGroup.EMOJI) return panelTransition(config.emojiPanelAnim)
        if (to == PanelGroup.CLIPBOARD) return panelTransition(config.clipboardPanelAnim)
        if (from == PanelGroup.EMOJI) return panelExitTransition(config.emojiPanelAnim)
        if (from == PanelGroup.CLIPBOARD) return panelExitTransition(config.clipboardPanelAnim)
        if (to == PanelGroup.TEXT_EDIT) return panelTransition(config.clipboardPanelAnim)
        if (from == PanelGroup.TEXT_EDIT) return panelExitTransition(config.clipboardPanelAnim)

        return EnterTransition.None togetherWith ExitTransition.None
    }

    fun keysLayerTransition(
        from: KeyboardLayer,
        to: KeyboardLayer,
        config: KeyboardConfig
    ): ContentTransform {
        if (config.animPreset == AnimationPreset.OFF) {
            return ContentTransform(
                targetContentEnter = EnterTransition.None,
                initialContentExit = ExitTransition.None,
                sizeTransform = SizeTransform(clip = false) { _, _ -> tween(0) }
            )
        }
        val raw = keysLayerTransitionRaw(from, to, config)
        val isNone = raw.targetContentEnter == EnterTransition.None && raw.initialContentExit == ExitTransition.None
        return ContentTransform(
            targetContentEnter = raw.targetContentEnter,
            initialContentExit = raw.initialContentExit,
            targetContentZIndex = raw.targetContentZIndex,
            sizeTransform = SizeTransform(clip = false) { _, _ ->
                if (isNone) tween(0) else PanelResize
            }
        )
    }

    private fun keysLayerTransitionRaw(
        from: KeyboardLayer,
        to: KeyboardLayer,
        config: KeyboardConfig
    ): ContentTransform {
        val isToSym = to == KeyboardLayer.SYM1 || to == KeyboardLayer.SYM2
        val isFromSym = from == KeyboardLayer.SYM1 || from == KeyboardLayer.SYM2
        val isSymSwitch = isFromSym && isToSym

        if (isSymSwitch) {
            return when (config.symSwitchAnim) {
                SymSwitchAnim.NONE -> EnterTransition.None togetherWith ExitTransition.None
                SymSwitchAnim.WAVE, SymSwitchAnim.FADE ->
                    (fadeIn(tween(150, easing = AppleEase)) +
                        scaleIn(AppleSmooth, initialScale = 0.975f))
                        .togetherWith(fadeOut(tween(110, easing = AppleEase)))
                SymSwitchAnim.SCALE ->
                    (fadeIn(tween(160, easing = AppleEase)) +
                        scaleIn(AppleSmooth, initialScale = 0.96f))
                        .togetherWith(
                            fadeOut(tween(110, easing = AppleEase)) +
                                scaleOut(AppleSmooth, targetScale = 0.985f)
                        )
                SymSwitchAnim.SLIDE -> {
                    val forward = to == KeyboardLayer.SYM2
                    (fadeIn(tween(160, easing = AppleEase)) +
                        slideInHorizontally(AppleSmoothOffset) { if (forward) it / 8 else -it / 8 })
                        .togetherWith(
                            fadeOut(tween(115, easing = AppleEase)) +
                                slideOutHorizontally(AppleSmoothOffset) { if (forward) -it / 8 else it / 8 }
                        )
                }
            }
        }

        if (isToSym) {
            return when (config.symEnterAnim) {
                SymEnterAnim.NONE -> EnterTransition.None togetherWith ExitTransition.None
                SymEnterAnim.WAVE, SymEnterAnim.FADE ->
                    (fadeIn(tween(160, easing = AppleEase)) +
                        scaleIn(AppleSmooth, initialScale = 0.97f))
                        .togetherWith(
                            fadeOut(tween(115, easing = AppleEase)) +
                                scaleOut(AppleSmooth, targetScale = 0.985f)
                        )
                SymEnterAnim.SLIDE_UP ->
                    (fadeIn(tween(160, easing = AppleEase)) +
                        slideInVertically(AppleSmoothOffset) { it / 12 })
                        .togetherWith(fadeOut(tween(115, easing = AppleEase)))
                SymEnterAnim.SCALE ->
                    (fadeIn(tween(160, easing = AppleEase)) +
                        scaleIn(AppleSmooth, initialScale = 0.96f))
                        .togetherWith(fadeOut(tween(115, easing = AppleEase)))
            }
        }

        return when (config.symReturnAnim) {
            SymReturnAnim.NONE -> EnterTransition.None togetherWith ExitTransition.None
            SymReturnAnim.WAVE, SymReturnAnim.FADE ->
                (fadeIn(tween(160, easing = AppleEase)) +
                    scaleIn(AppleSmooth, initialScale = 0.975f))
                    .togetherWith(
                        fadeOut(tween(115, easing = AppleEase)) +
                            scaleOut(AppleSmooth, targetScale = 0.985f)
                    )
            SymReturnAnim.SCALE ->
                (fadeIn(tween(160, easing = AppleEase)) +
                    scaleIn(AppleSmooth, initialScale = 0.96f))
                    .togetherWith(
                        fadeOut(tween(115, easing = AppleEase)) +
                            scaleOut(AppleSmooth, targetScale = 0.985f)
                    )
            SymReturnAnim.SLIDE_DOWN ->
                (fadeIn(tween(160, easing = AppleEase)) +
                    slideInVertically(AppleSmoothOffset) { -it / 12 })
                    .togetherWith(
                        fadeOut(tween(115, easing = AppleEase)) +
                            slideOutVertically(AppleSmoothOffset) { it / 12 }
                    )
        }
    }

    private fun panelTransition(style: PanelAnim): ContentTransform = when (style) {
        PanelAnim.NONE -> EnterTransition.None togetherWith ExitTransition.None
        PanelAnim.FADE -> fadeIn(tween(170, easing = AppleEase)) togetherWith fadeOut(tween(120, easing = AppleEase))
        PanelAnim.SCALE ->
            (fadeIn(tween(170, easing = AppleEase)) +
                scaleIn(AppleSmooth, initialScale = 0.96f))
                .togetherWith(fadeOut(tween(120, easing = AppleEase)))
        PanelAnim.SLIDE_UP, PanelAnim.WAVE ->
            (fadeIn(tween(175, easing = AppleEase)) +
                slideInVertically(AppleSmoothOffset) { it / 12 })
                .togetherWith(
                    fadeOut(tween(120, easing = AppleEase)) +
                        slideOutVertically(AppleSmoothOffset) { it / 14 }
                )
    }

    private fun panelExitTransition(style: PanelAnim): ContentTransform = when (style) {
        PanelAnim.NONE -> EnterTransition.None togetherWith ExitTransition.None
        PanelAnim.FADE -> fadeIn(tween(160, easing = AppleEase)) togetherWith fadeOut(tween(120, easing = AppleEase))
        PanelAnim.SCALE ->
            (fadeIn(tween(160, easing = AppleEase)) +
                scaleIn(AppleSmooth, initialScale = 0.97f))
                .togetherWith(
                    fadeOut(tween(120, easing = AppleEase)) +
                        scaleOut(AppleSmooth, targetScale = 0.965f)
                )
        PanelAnim.SLIDE_UP, PanelAnim.WAVE ->
            (fadeIn(tween(160, easing = AppleEase)) +
                slideInVertically(AppleSmoothOffset) { -it / 14 })
                .togetherWith(
                    fadeOut(tween(120, easing = AppleEase)) +
                        slideOutVertically(AppleSmoothOffset) { it / 12 }
                )
    }
}
