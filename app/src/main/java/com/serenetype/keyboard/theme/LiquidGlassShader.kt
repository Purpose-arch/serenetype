package com.serenetype.keyboard.theme

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class LiquidGlassShaderController {
    private val shader = RuntimeShader(IOS26_LIQUID_GLASS_AGSL)
    private var cachedBlurPx = -1f
    private var cachedBlurEffect: RenderEffect? = null
    private var lastWidth = -1f
    private var lastHeight = -1f
    private var lastCorner = -1f
    private var lastBlur = -1f
    private var lastRefractionHeight = -1f
    private var lastRefractionAmount = -1f
    private var lastDomeZoom = -1f
    private var lastDispersion = -1f
    private var lastVibrancy = -1f
    private var lastTouchX = -999f
    private var lastTouchY = -999f
    private var lastTouchStrength = -1f
    private var lastVelX = 0f
    private var lastVelY = 0f
    private var lastIsDark: Boolean? = null
    private var cachedFinalEffect: RenderEffect? = null

    fun buildRenderEffect(
        size: Size,
        cornerRadiusPx: Float,
        blurPx: Float,
        refractionHeightPx: Float,
        refractionAmountPx: Float,
        domeZoom: Float,
        dispersion: Float,
        vibrancy: Float,
        touchPos: Offset,
        touchStrength: Float,
        velocity: Offset,
        isDark: Boolean,
    ): RenderEffect? {
        if (size.width <= 2f || size.height <= 2f) return null
        val clampedCorner = cornerRadiusPx.coerceAtLeast(0f)
        val clampedRefrH = refractionHeightPx.coerceIn(6f, 64f)
        val clampedRefrAmt = refractionAmountPx.coerceIn(0f, 64f)
        val clampedZoom = domeZoom.coerceIn(0f, 0.18f)
        val clampedDisp = dispersion.coerceIn(0f, 0.04f)
        val clampedVib = vibrancy.coerceIn(1.0f, 1.45f)
        val clampedTouchStr = touchStrength.coerceIn(0f, 1f)
        val clampedVelX = velocity.x.coerceIn(-1.6f, 1.6f)
        val clampedVelY = velocity.y.coerceIn(-1.6f, 1.6f)
        val clampedBlur = if (blurPx > 0.75f) blurPx.coerceIn(0.75f, 72f) else 0f

        if (cachedFinalEffect != null &&
            abs(lastWidth - size.width) < 0.5f &&
            abs(lastHeight - size.height) < 0.5f &&
            abs(lastCorner - clampedCorner) < 0.25f &&
            abs(lastBlur - clampedBlur) < 0.25f &&
            abs(lastRefractionHeight - clampedRefrH) < 0.25f &&
            abs(lastRefractionAmount - clampedRefrAmt) < 0.25f &&
            abs(lastDomeZoom - clampedZoom) < 0.002f &&
            abs(lastDispersion - clampedDisp) < 0.001f &&
            abs(lastVibrancy - clampedVib) < 0.01f &&
            abs(lastTouchX - touchPos.x) < 0.5f &&
            abs(lastTouchY - touchPos.y) < 0.5f &&
            abs(lastTouchStrength - clampedTouchStr) < 0.01f &&
            abs(lastVelX - clampedVelX) < 0.03f &&
            abs(lastVelY - clampedVelY) < 0.03f &&
            lastIsDark == isDark
        ) {
            return cachedFinalEffect
        }

        shader.setFloatUniform("resolution", size.width, size.height)
        shader.setFloatUniform("cornerRadius", clampedCorner)
        shader.setFloatUniform("refractionHeight", clampedRefrH)
        shader.setFloatUniform("refractionAmount", clampedRefrAmt)
        shader.setFloatUniform("domeZoom", clampedZoom)
        shader.setFloatUniform("dispersion", clampedDisp)
        shader.setFloatUniform("vibrancy", clampedVib)
        shader.setFloatUniform("touchPos", touchPos.x, touchPos.y)
        shader.setFloatUniform("touchStrength", clampedTouchStr)
        shader.setFloatUniform("velocity", clampedVelX, clampedVelY)
        shader.setFloatUniform("isDark", if (isDark) 1f else 0f)

        val glassEffect = RenderEffect.createRuntimeShaderEffect(shader, "content")
        val finalEffect = if (clampedBlur > 0.75f) {
            val existingBlur = cachedBlurEffect
            val blurEffect = if (abs(clampedBlur - cachedBlurPx) < 0.25f && existingBlur != null) {
                existingBlur
            } else {
                RenderEffect.createBlurEffect(clampedBlur, clampedBlur, Shader.TileMode.MIRROR).also {
                    cachedBlurPx = clampedBlur
                    cachedBlurEffect = it
                }
            }
            RenderEffect.createChainEffect(glassEffect, blurEffect)
        } else {
            glassEffect
        }

        lastWidth = size.width
        lastHeight = size.height
        lastCorner = clampedCorner
        lastBlur = clampedBlur
        lastRefractionHeight = clampedRefrH
        lastRefractionAmount = clampedRefrAmt
        lastDomeZoom = clampedZoom
        lastDispersion = clampedDisp
        lastVibrancy = clampedVib
        lastTouchX = touchPos.x
        lastTouchY = touchPos.y
        lastTouchStrength = clampedTouchStr
        lastVelX = clampedVelX
        lastVelY = clampedVelY
        lastIsDark = isDark
        cachedFinalEffect = finalEffect
        return finalEffect
    }
}

/**
 * Shared backdrop capture state for real Liquid Glass refraction.
 * A background composable records itself into [graphicsLayer] via [liquidGlassBackdropSource],
 * and foreground pills/keys/panels sample and refract that live backdrop via [liquidGlassLens].
 */
@Stable
internal class LiquidGlassBackdropState(
    val graphicsLayer: GraphicsLayer,
) {
    var originInRoot: Offset = Offset.Zero
    var hasRecorded: Boolean = false
}

private class LensOriginHolder(
    var originInRoot: Offset = Offset.Zero,
)

internal val LocalLiquidGlassBackdrop = compositionLocalOf<LiquidGlassBackdropState?> { null }

@Composable
internal fun rememberLiquidGlassBackdropState(): LiquidGlassBackdropState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { LiquidGlassBackdropState(layer) }
}

internal fun Modifier.liquidGlassBackdropSource(
    state: LiquidGlassBackdropState,
): Modifier = this
    .onGloballyPositioned { coords ->
        val pos = coords.positionInRoot()
        if (abs(pos.x - state.originInRoot.x) > 0.5f || abs(pos.y - state.originInRoot.y) > 0.5f) {
            state.originInRoot = pos
        }
    }
    .drawWithContent {
        val w = size.width.roundToInt()
        val h = size.height.roundToInt()
        if (w > 1 && h > 1) {
            state.graphicsLayer.record(this, layoutDirection, IntSize(w, h)) {
                this@drawWithContent.drawContent()
            }
            state.hasRecorded = true
            drawLayer(state.graphicsLayer)
        } else {
            drawContent()
        }
    }

/**
 * Applies real hardware-accelerated Liquid Glass backdrop refraction to a foreground element
 * (pill, slider thumb, keycap, popup, or panel) sampling [backdropState].
 */
@Composable
internal fun Modifier.liquidGlassLens(
    backdropState: LiquidGlassBackdropState?,
    enabled: Boolean,
    cornerRadiusDp: Dp,
    isDark: Boolean,
    tintColor: Color = Color.Transparent,
    blurDp: Dp = 0.dp,
    refractionHeightDp: Dp = 14.dp,
    refractionAmountDp: Dp = 20.dp,
    domeZoom: Float = 0.055f,
    dispersion: Float = 0.015f,
    vibrancy: Float = if (isDark) 1.24f else 1.32f,
    velocity: Offset = Offset.Zero,
    touchPos: Offset = Offset(-1f, -1f),
    touchStrength: Float = 0f,
    backdropOffsetProvider: (() -> Offset)? = null,
): Modifier {
    if (!enabled || backdropState == null) return this
    val density = LocalDensity.current
    val policy = LocalRenderQualityPolicy.current
    val lensLayer = rememberGraphicsLayer()
    val controller = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) LiquidGlassShaderController() else null
    }
    val originHolder = remember { LensOriginHolder() }
    val effectiveBlurDp = if (policy.allowBackdropBlur) blurDp else 0.dp
    val effectiveDispersion = if (policy.allowChromaticDispersion) dispersion else 0f

    return this
        .then(
            if (backdropOffsetProvider == null) {
                Modifier.onGloballyPositioned { coords ->
                    originHolder.originInRoot = coords.positionInRoot()
                }
            } else {
                Modifier
            }
        )
        .drawBehind {
            if (!backdropState.hasRecorded) {
                val fallback = if (tintColor.alpha > 0.005f) tintColor else Color.White.copy(alpha = if (isDark) 0.16f else 0.35f)
                drawRect(color = fallback)
                return@drawBehind
            }
            val w = size.width.roundToInt()
            val h = size.height.roundToInt()
            if (w <= 2 || h <= 2) return@drawBehind

            val relOffset = backdropOffsetProvider?.invoke()
            val offsetX = relOffset?.x ?: (originHolder.originInRoot.x - backdropState.originInRoot.x)
            val offsetY = relOffset?.y ?: (originHolder.originInRoot.y - backdropState.originInRoot.y)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && controller != null) {
                val cornerPx = with(density) { cornerRadiusDp.toPx() }
                val blurPx = with(density) { effectiveBlurDp.toPx() }
                val refrHPx = with(density) { refractionHeightDp.toPx() }
                val refrAmtPx = with(density) { refractionAmountDp.toPx() }
                val effect = controller.buildRenderEffect(
                    size = size,
                    cornerRadiusPx = cornerPx,
                    blurPx = blurPx,
                    refractionHeightPx = refrHPx,
                    refractionAmountPx = refrAmtPx,
                    domeZoom = domeZoom,
                    dispersion = effectiveDispersion,
                    vibrancy = vibrancy,
                    touchPos = touchPos,
                    touchStrength = touchStrength,
                    velocity = velocity,
                    isDark = isDark,
                )
                lensLayer.renderEffect = effect?.asComposeRenderEffect()
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && effectiveBlurDp > 0.5.dp) {
                val blurPx = with(density) { effectiveBlurDp.toPx() }.coerceIn(0.75f, 48f)
                lensLayer.renderEffect = RenderEffect.createBlurEffect(
                    blurPx, blurPx, Shader.TileMode.MIRROR
                ).asComposeRenderEffect()
            } else {
                lensLayer.renderEffect = null
            }

            lensLayer.record(this, layoutDirection, IntSize(w, h)) {
                translate(-offsetX, -offsetY) {
                    drawLayer(backdropState.graphicsLayer)
                }
            }
            drawLayer(lensLayer)
            if (tintColor.alpha > 0.005f) {
                drawRect(color = tintColor)
            }
        }
}

@Composable
internal fun rememberLiquidGlassBackdropModifier(
    enabled: Boolean,
    size: Size,
    cornerRadiusPx: Float,
    blurDp: Dp,
    shape: Shape,
    isDark: Boolean,
    touchPos: Offset,
    touchStrength: Float,
    thickness: Float = 1.15f,
    velocity: Offset = Offset.Zero,
): Modifier {
    val density = LocalDensity.current
    val policy = LocalRenderQualityPolicy.current
    val effectiveBlurDp = if (policy.allowBackdropBlur) blurDp else 0.dp
    val effectiveDispersion = if (policy.allowChromaticDispersion) 0.015f else 0f

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && enabled) {
        val controller = remember { LiquidGlassShaderController() }
        return Modifier.graphicsLayer {
            val blurPx = with(density) { effectiveBlurDp.toPx() }
            val refrHPx = with(density) { 26.dp.toPx() } * thickness.coerceIn(0.6f, 1.5f)
            val refrAmtPx = with(density) { 36.dp.toPx() } * thickness.coerceIn(0.6f, 1.5f)
            val effect = controller.buildRenderEffect(
                size = size,
                cornerRadiusPx = cornerRadiusPx,
                blurPx = blurPx,
                refractionHeightPx = refrHPx,
                refractionAmountPx = refrAmtPx,
                domeZoom = 0.025f,
                dispersion = effectiveDispersion,
                vibrancy = if (isDark) 1.28f else 1.36f,
                touchPos = touchPos,
                touchStrength = touchStrength,
                velocity = velocity,
                isDark = isDark,
            )
            if (effect != null) {
                renderEffect = effect.asComposeRenderEffect()
            }
            this.shape = shape
            clip = cornerRadiusPx > 0f
        }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && effectiveBlurDp > 0.5.dp) {
        return Modifier.blur(effectiveBlurDp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
    }
    return Modifier
}
