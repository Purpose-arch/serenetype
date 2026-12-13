package com.serenetype.keyboard.theme

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

/**
 * Real iOS 26 Liquid Glass AGSL shader (Android 13 / API 33+):
 * - Analytic rounded-rect SDF (sdRoundRect)
 * - True convex circular meniscus edge refraction (1 - sqrt(1 - t^2)) that pulls & stretches
 *   background content along curved edges
 * - Subtle interior dome magnification so text/graphics beneath a moving glass lens warp smoothly
 * - Velocity-reactive optical stretch along the motion vector
 * - Edge-only optical chromatic dispersion along the steep meniscus bevel
 * - Luma-preserving vibrancy + crisp, minimal directional rim specular (no muddy white wash)
 */
internal const val IOS26_LIQUID_GLASS_AGSL = """
uniform shader content;
uniform float2 resolution;
uniform float cornerRadius;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float domeZoom;
uniform float dispersion;
uniform float vibrancy;
uniform float2 touchPos;
uniform float touchStrength;
uniform float2 velocity;
uniform float isDark;

float sdRoundRect(float2 p, float2 halfSize, float r) {
    float2 q = abs(p) - (halfSize - float2(r));
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 fragCoord) {
    float2 safeRes = max(resolution, float2(2.0));
    float2 halfSize = safeRes * 0.5;
    float r = clamp(cornerRadius, 0.0, min(halfSize.x, halfSize.y) - 1.0);
    float2 p = fragCoord - halfSize;

    float d = sdRoundRect(p, halfSize, r);
    float edgeDist = max(-d, 0.0);

    // Smooth SDF gradient normal + medial-axis fade
    float eps = 1.5;
    float dx = sdRoundRect(p + float2(eps, 0.0), halfSize, r) - sdRoundRect(p - float2(eps, 0.0), halfSize, r);
    float dy = sdRoundRect(p + float2(0.0, eps), halfSize, r) - sdRoundRect(p - float2(0.0, eps), halfSize, r);
    float2 grad = float2(dx, dy);
    float gradLen = length(grad);
    float2 normal = gradLen > 0.0001 ? (grad / gradLen) : float2(0.0);
    float medialFade = smoothstep(0.0, 0.42, gradLen / (2.0 * eps));

    // Meniscus bevel band width & normalized rim ramp (0 in flat center -> 1 at outer rim)
    float bevelW = clamp(refractionHeight, 6.0, min(halfSize.x, halfSize.y));
    float t = clamp(1.0 - edgeDist / bevelW, 0.0, 1.0);

    // Circular convex meniscus lens slope: y = 1 - sqrt(1 - t^2)
    float lensCurve = 1.0 - sqrt(max(0.0, 1.0 - t * t));

    // Motion-reactive edge stretch along velocity vector
    float vLen = clamp(length(velocity), 0.0, 1.6);
    float2 vDir = vLen > 0.001 ? (velocity / max(length(velocity), 0.0001)) : float2(0.0);
    float vAlign = abs(dot(normal, vDir));
    float motionFactor = 1.0 + vLen * (0.28 + 0.48 * vAlign);

    // Depth effect: blend edge normal subtly toward radial dome vector (matches Kyant0/iOS 26 optics)
    float pLen = length(p);
    float2 radialDir = pLen > 0.001 ? (p / pLen) : float2(0.0);
    float2 opticDir = normalize(mix(normal, radialDir, 0.24 * (1.0 - t * 0.5)) + float2(0.0001));

    // Quadratic safe cap for small controls (refractionNoFold) + strong edge stretching
    float shortHalf = min(halfSize.x, halfSize.y);
    float safeRefrAmt = min(refractionAmount, shortHalf * 1.45);
    float refractMag = lensCurve * safeRefrAmt * motionFactor * medialFade;
    float2 motionLag = -vDir * (vLen * 9.0 * lensCurve);
    float2 domeOffset = -(p / max(halfSize, float2(1.0))) * (domeZoom * shortHalf) * (1.0 - t * 0.40);
    float2 sampleCoord = fragCoord - opticDir * refractMag + motionLag + domeOffset;

    // Touch-reactive optical bulge
    float touchMask = 0.0;
    float2 touchBias = float2(0.0);
    if (touchStrength > 0.001 && touchPos.x >= 0.0 && touchPos.y >= 0.0) {
        float2 toTouch = fragCoord - touchPos;
        float distSq = dot(toTouch, toTouch);
        float radiusSq = 128.0 * 128.0;
        touchMask = exp(-distSq / (radiusSq * 0.42)) * touchStrength;
        float2 touchDir = distSq > 1.0 ? (toTouch / sqrt(distSq)) : float2(0.0);
        sampleCoord -= touchDir * (touchMask * 14.0);
        touchBias = ((touchPos - halfSize) / max(halfSize, float2(1.0))) * (0.28 * touchStrength);
    }

    float2 maxCoord = safeRes - float2(1.0);
    float2 baseCoord = clamp(sampleCoord, float2(1.0), maxCoord);

    // Edge-only optical chromatic dispersion along the steep meniscus rim
    float dispScale = (lensCurve * medialFade + touchMask * 0.22) * dispersion * safeRefrAmt;
    float2 dispOffset = normal * dispScale;
    float2 rCoord = clamp(baseCoord - dispOffset, float2(1.0), maxCoord);
    float2 bCoord = clamp(baseCoord + dispOffset, float2(1.0), maxCoord);

    half4 gSample = content.eval(baseCoord);
    half rChan = content.eval(rCoord).r;
    half bChan = content.eval(bCoord).b;
    float3 rgb = float3(rChan, gSample.g, bChan);

    // Luma-preserving vibrancy boost
    float luma = dot(rgb, float3(0.2126, 0.7152, 0.0722));
    rgb = clamp(mix(float3(luma), rgb, vibrancy), 0.0, 1.0);

    // Crisp, thin optical rim specular (no muddy white gradient wash)
    float2 lightDir = normalize(float2(-0.62, -0.78) + touchBias + vDir * (0.22 * vLen));
    float tSafe = max(t, 0.0001);
    float rimPow = pow(tSafe, 3.6);
    float primaryArc = pow(max(dot(normal, lightDir), 0.0001), 2.8) * rimPow * medialFade;
    float bounceArc = pow(max(dot(normal, -lightDir), 0.0001), 3.4) * pow(tSafe, 4.2) * medialFade;
    float rimFresnel = pow(tSafe, 5.2) * (isDark > 0.5 ? 0.08 : 0.14);
    float touchBloom = touchMask * (isDark > 0.5 ? 0.05 : 0.08);

    float specStrength = isDark > 0.5 ? 0.26 : 0.36;
    float bounceStrength = isDark > 0.5 ? 0.11 : 0.16;
    float totalHighlight = rimFresnel + touchBloom + primaryArc * specStrength + bounceArc * bounceStrength;

    rgb = clamp(rgb + float3(totalHighlight), 0.0, 1.0);

    return half4(half3(rgb), gSample.a);
}
"""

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
            val blurEffect = if (abs(clampedBlur - cachedBlurPx) < 0.25f && cachedBlurEffect != null) {
                cachedBlurEffect!!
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
    val lensLayer = rememberGraphicsLayer()
    val controller = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) LiquidGlassShaderController() else null
    }
    val originHolder = remember { LensOriginHolder() }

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
                val blurPx = with(density) { blurDp.toPx() }
                val refrHPx = with(density) { refractionHeightDp.toPx() }
                val refrAmtPx = with(density) { refractionAmountDp.toPx() }
                val effect = controller.buildRenderEffect(
                    size = size,
                    cornerRadiusPx = cornerPx,
                    blurPx = blurPx,
                    refractionHeightPx = refrHPx,
                    refractionAmountPx = refrAmtPx,
                    domeZoom = domeZoom,
                    dispersion = dispersion,
                    vibrancy = vibrancy,
                    touchPos = touchPos,
                    touchStrength = touchStrength,
                    velocity = velocity,
                    isDark = isDark,
                )
                lensLayer.renderEffect = effect?.asComposeRenderEffect()
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurDp > 0.5.dp) {
                val blurPx = with(density) { blurDp.toPx() }.coerceIn(0.75f, 48f)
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
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && enabled) {
        val controller = remember { LiquidGlassShaderController() }
        return Modifier.graphicsLayer {
            val blurPx = with(density) { blurDp.toPx() }
            val refrHPx = with(density) { 26.dp.toPx() } * thickness.coerceIn(0.6f, 1.5f)
            val refrAmtPx = with(density) { 36.dp.toPx() } * thickness.coerceIn(0.6f, 1.5f)
            val effect = controller.buildRenderEffect(
                size = size,
                cornerRadiusPx = cornerRadiusPx,
                blurPx = blurPx,
                refractionHeightPx = refrHPx,
                refractionAmountPx = refrAmtPx,
                domeZoom = 0.025f,
                dispersion = 0.015f,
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
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurDp > 0.5.dp) {
        return Modifier.blur(blurDp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
    }
    return Modifier
}

internal const val TAP_WAVE_AGSL = """
uniform shader content;
uniform float2 resolution;
uniform float4 wave0;
uniform float4 wave1;
uniform float4 wave2;
uniform float4 wave3;
uniform float4 wave4;
uniform float4 wave5;
uniform float styleMode;
uniform float intensity;
uniform float isDark;
uniform float3 tintColor;
uniform float bandWidth;

void accumWave(
    float2 fragCoord,
    float4 w,
    inout float2 totalSlope,
    inout float totalHeight,
    inout float totalEnergy,
    inout float totalGlow
) {
    if (w.w <= 0.002) return;
    float2 delta = fragCoord - w.xy;
    float dist = length(delta);
    float2 dir = dist > 0.5 ? (delta / dist) : float2(0.0);
    float amp = w.w * intensity;

    if (styleMode < 0.5) {
        // RIPPLE: true signed-height wave interference (primary + trailing harmonic)
        float dr = dist - w.z;
        float bw = max(bandWidth, 10.0);
        if (abs(dr) > bw * 4.2 && dist > w.z + bw * 2.0) return;

        float env1 = exp(-(dr * dr) / (2.0 * bw * bw));
        float phase1 = dr * (2.6 / bw);
        float h1 = cos(phase1) * env1;
        float dh1 = (-sin(phase1) * (2.6 / bw) - (dr / (bw * bw)) * cos(phase1)) * env1;

        float dr2 = dist - max(0.0, w.z - bw * 1.45);
        float bw2 = bw * 0.72;
        float env2 = exp(-(dr2 * dr2) / (2.0 * bw2 * bw2)) * 0.42;
        float phase2 = dr2 * (3.2 / bw2);
        float h2 = cos(phase2) * env2;
        float dh2 = (-sin(phase2) * (3.2 / bw2) - (dr2 / (bw2 * bw2)) * cos(phase2)) * env2;

        float h = (h1 + h2) * amp;
        float dh = (dh1 + dh2) * amp * bw;
        totalHeight += h;
        totalSlope += dir * dh;
        totalEnergy += (env1 + env2) * amp;
        totalGlow += env1 * amp * 0.22;
    } else if (styleMode < 1.5) {
        // GLOW: soft localized bioluminescent pool
        float rad = max(w.z, 26.0);
        if (dist > rad * 2.1) return;
        float normD = dist / rad;
        float bloom = exp(-normD * normD * 2.1) * amp;
        totalHeight += bloom * 0.48;
        totalSlope -= dir * (bloom * 0.32 * min(normD, 1.0));
        totalGlow += bloom * 1.15;
        totalEnergy += bloom * 0.35;
    } else if (styleMode < 2.5) {
        // LIQUID: smooth convex glass-lens wave with interference
        float dr = dist - w.z;
        float bw = max(bandWidth * 1.15, 12.0);
        if (abs(dr) > bw * 3.8 && dist > w.z + bw * 2.0) return;
        float env = exp(-(dr * dr) / (2.0 * bw * bw));
        float dh = (-dr / bw) * env * 1.35 * amp;
        totalHeight += env * amp;
        totalSlope += dir * dh;
        totalEnergy += env * amp * 0.90;
        totalGlow += env * amp * 0.24;
    } else {
        // PARTICLES: subtle micro-shock ripple
        float dr = dist - w.z;
        float bw = max(bandWidth * 0.85, 9.0);
        if (abs(dr) > bw * 3.2) return;
        float env = exp(-(dr * dr) / (2.0 * bw * bw));
        totalSlope -= dir * (sin(dr * (2.8 / bw)) * env * amp * 0.55);
        totalGlow += env * amp * 0.22;
    }
}

half4 main(float2 fragCoord) {
    float2 safeRes = max(resolution, float2(2.0));
    float2 maxCoord = safeRes - float2(1.0);

    float2 totalSlope = float2(0.0);
    float totalHeight = 0.0;
    float totalEnergy = 0.0;
    float totalGlow = 0.0;

    accumWave(fragCoord, wave0, totalSlope, totalHeight, totalEnergy, totalGlow);
    accumWave(fragCoord, wave1, totalSlope, totalHeight, totalEnergy, totalGlow);
    accumWave(fragCoord, wave2, totalSlope, totalHeight, totalEnergy, totalGlow);
    accumWave(fragCoord, wave3, totalSlope, totalHeight, totalEnergy, totalGlow);
    accumWave(fragCoord, wave4, totalSlope, totalHeight, totalEnergy, totalGlow);
    accumWave(fragCoord, wave5, totalSlope, totalHeight, totalEnergy, totalGlow);

    // Soft-clamp interference so fast typing never blows out or flickers
    float slopeLen = length(totalSlope);
    float2 softSlope = slopeLen > 0.001
        ? (totalSlope / slopeLen) * (slopeLen / (1.0 + slopeLen * 0.75))
        : float2(0.0);
    float2 refractOffset = -softSlope * 18.0;

    float2 baseCoord = clamp(fragCoord + refractOffset, float2(1.0), maxCoord);
    half4 gSample = content.eval(baseCoord);
    float3 rgb;

    float dispMag = clamp(totalEnergy / (1.0 + totalEnergy * 0.65), 0.0, 1.0);
    if (dispMag > 0.01 && slopeLen > 0.01) {
        float2 dispDir = softSlope / max(length(softSlope), 0.001);
        float dispPx = min(dispMag * 2.4, 3.6);
        float2 rCoord = clamp(baseCoord - dispDir * dispPx, float2(1.0), maxCoord);
        float2 bCoord = clamp(baseCoord + dispDir * dispPx, float2(1.0), maxCoord);
        rgb = float3(content.eval(rCoord).r, gSample.g, content.eval(bCoord).b);
    } else {
        rgb = float3(gSample.rgb);
    }

    // Directional water-surface specular reflection (key light from top-left)
    float2 lightDir = normalize(float2(-0.55, -0.83));
    float spec = max(dot(softSlope, lightDir), 0.0);
    spec = pow(spec, 2.2) * (isDark > 0.5 ? 0.16 : 0.20);

    float softGlow = totalGlow / (1.0 + totalGlow * 0.85);
    float lumaLift = softGlow * (isDark > 0.5 ? 0.12 : 0.08);
    float3 glowTint = tintColor * (softGlow * (isDark > 0.5 ? 0.24 : 0.14));

    rgb = clamp(rgb + (glowTint + float3(lumaLift + spec)) * gSample.a, 0.0, gSample.a);
    return half4(half3(rgb), gSample.a);
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class TapWaveBackdropShaderController {
    private val shader = RuntimeShader(TAP_WAVE_AGSL)

    fun buildRenderEffect(
        size: Size,
        waves: Array<FloatArray>,
        styleMode: Float,
        intensity: Float,
        isDark: Boolean,
        tintColor: Color,
        bandWidthPx: Float,
    ): RenderEffect? {
        if (size.width <= 2f || size.height <= 2f) return null
        var anyActive = false
        for (i in 0 until 6) {
            if (waves[i][3] > 0.002f) {
                anyActive = true
                break
            }
        }
        if (!anyActive) return null
        shader.setFloatUniform("resolution", size.width, size.height)
        shader.setFloatUniform("wave0", waves[0][0], waves[0][1], waves[0][2], waves[0][3])
        shader.setFloatUniform("wave1", waves[1][0], waves[1][1], waves[1][2], waves[1][3])
        shader.setFloatUniform("wave2", waves[2][0], waves[2][1], waves[2][2], waves[2][3])
        shader.setFloatUniform("wave3", waves[3][0], waves[3][1], waves[3][2], waves[3][3])
        shader.setFloatUniform("wave4", waves[4][0], waves[4][1], waves[4][2], waves[4][3])
        shader.setFloatUniform("wave5", waves[5][0], waves[5][1], waves[5][2], waves[5][3])
        shader.setFloatUniform("styleMode", styleMode)
        shader.setFloatUniform("intensity", intensity.coerceIn(0.2f, 1.0f))
        shader.setFloatUniform("isDark", if (isDark) 1f else 0f)
        shader.setFloatUniform("tintColor", tintColor.red, tintColor.green, tintColor.blue)
        shader.setFloatUniform("bandWidth", bandWidthPx.coerceIn(8f, 44f))
        return RenderEffect.createRuntimeShaderEffect(shader, "content")
    }
}
