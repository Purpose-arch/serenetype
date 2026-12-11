package com.serenetype.keyboard.theme

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Clean, authentic iOS 26 Liquid Glass AGSL shader (Android 13 / API 33+):
 * - Analytic rounded-rect signed distance field (sdRoundRect)
 * - Surface normal gradient with medial-axis fade (no hard center seam)
 * - Rim edge refraction / lensing along outward normal + edge guard
 * - Mirrored edge reflection echo
 * - Subtle optical chromatic dispersion at the rim (achromatic, no artificial rainbow tint)
 * - Dual-lobe neutral specular highlights (top-left primary arc + bottom-right internal bounce)
 * - Luma-preserving vibrancy boost + curved meniscus sheen + touch-reactive optical bulge
 */
internal const val IOS26_LIQUID_GLASS_AGSL = """
uniform shader content;
uniform float2 resolution;
uniform float cornerRadius;
uniform float thickness;
uniform float dispersion;
uniform float vibrancy;
uniform float2 touchPos;
uniform float touchStrength;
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

    // Finite-difference surface normal; naturally fades along medial axis
    float eps = 1.5;
    float dx = sdRoundRect(p + float2(eps, 0.0), halfSize, r) - sdRoundRect(p - float2(eps, 0.0), halfSize, r);
    float dy = sdRoundRect(p + float2(0.0, eps), halfSize, r) - sdRoundRect(p - float2(0.0, eps), halfSize, r);
    float2 grad = float2(dx, dy);
    float gradLen = length(grad);
    float2 normal = gradLen > 0.0001 ? (grad / gradLen) : float2(0.0);
    float medialFade = smoothstep(0.0, 0.45, gradLen / (2.0 * eps));

    // iOS 26 physical meniscus bevel (~12-32px edge band)
    float rimWidth = clamp(min(safeRes.x, safeRes.y) * 0.14, 12.0, 32.0);
    float bevelNorm = clamp(edgeDist / rimWidth, 0.0, 1.0);
    float rimRamp = 1.0 - bevelNorm;
    float edgeGuard = smoothstep(0.0, 2.0, edgeDist);

    // Circular meniscus lens curve: y = 1 - sqrt(1 - x^2) (Snell's Law curved bezel)
    float lensCurve = 1.0 - sqrt(max(0.0, 1.0 - rimRamp * rimRamp));
    float refractMag = lensCurve * (15.0 * thickness) * edgeGuard * medialFade;
    float2 sampleCoord = fragCoord - normal * refractMag;

    // Touch-reactive fluid optical bulge + subtle light shift
    float touchMask = 0.0;
    float2 touchBias = float2(0.0);
    if (touchStrength > 0.001 && touchPos.x >= 0.0 && touchPos.y >= 0.0) {
        float2 toTouch = fragCoord - touchPos;
        float distSq = dot(toTouch, toTouch);
        float radiusSq = 136.0 * 136.0;
        touchMask = exp(-distSq / (radiusSq * 0.44)) * touchStrength;
        float2 touchDir = distSq > 1.0 ? (toTouch / sqrt(distSq)) : float2(0.0);
        sampleCoord -= touchDir * (touchMask * 11.0 * thickness);
        touchBias = ((touchPos - halfSize) / max(halfSize, float2(1.0))) * (0.28 * touchStrength);
    }

    float2 maxCoord = safeRes - float2(1.0);
    float2 baseCoord = clamp(sampleCoord, float2(1.0), maxCoord);

    // Edge-only optical chromatic dispersion (red bends less, blue bends more)
    float dispScale = (lensCurve * edgeGuard * medialFade + touchMask * 0.25) * dispersion * 22.0 * thickness;
    float2 dispOffset = normal * dispScale;
    float2 rCoord = clamp(baseCoord - dispOffset, float2(1.0), maxCoord);
    float2 bCoord = clamp(baseCoord + dispOffset, float2(1.0), maxCoord);

    half4 gSample = content.eval(baseCoord);
    half rChan = content.eval(rCoord).r;
    half bChan = content.eval(bCoord).b;
    float3 rgb = float3(rChan, gSample.g, bChan);

    // Mirrored edge reflection echo
    float echoMask = pow(rimRamp, 2.7) * 0.20 * edgeGuard * medialFade * clamp(thickness, 0.0, 1.4);
    if (echoMask > 0.002) {
        float2 echoCoord = clamp(fragCoord + normal * (edgeDist * 0.85), float2(1.0), maxCoord);
        float3 echoRgb = content.eval(echoCoord).rgb;
        rgb = mix(rgb, echoRgb, echoMask);
    }

    // Luma-preserving vibrancy boost
    float luma = dot(rgb, float3(0.2126, 0.7152, 0.0722));
    rgb = clamp(mix(float3(luma), rgb, vibrancy), 0.0, 1.0);

    // Clean, neutral dual-lobe specular highlights (top-left primary arc + bottom-right internal bounce)
    float2 lightDir = normalize(float2(-0.66, -0.75) + touchBias);
    float primaryArc = pow(max(dot(normal, lightDir), 0.0), 3.0) * pow(rimRamp, 2.3) * edgeGuard * medialFade;
    float bounceArc = pow(max(dot(normal, -lightDir), 0.0), 3.6) * pow(rimRamp, 2.8) * edgeGuard * medialFade;
    float fresnel = pow(rimRamp, 3.3) * (isDark > 0.5 ? 0.12 : 0.20) * edgeGuard;

    // Curved meniscus dome sheen + top-lip highlight
    float diag = clamp(1.0 - (fragCoord.x / safeRes.x * 0.52 + fragCoord.y / safeRes.y * 0.88), 0.0, 1.0);
    float sheen = pow(diag, 2.2) * (isDark > 0.5 ? 0.03 : 0.06);
    float topLip = exp(-pow((fragCoord.y - 5.0) / 10.0, 2.0)) * (isDark > 0.5 ? 0.035 : 0.065);
    float bloom = touchMask * (isDark > 0.5 ? 0.09 : 0.13);

    float specStrength = isDark > 0.5 ? 0.28 : 0.40;
    float bounceStrength = isDark > 0.5 ? 0.12 : 0.18;
    float totalHighlight = fresnel + sheen + topLip + bloom + primaryArc * specStrength + bounceArc * bounceStrength;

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
    private var lastThickness = -1f
    private var lastDispersion = -1f
    private var lastVibrancy = -1f
    private var lastTouchX = -999f
    private var lastTouchY = -999f
    private var lastTouchStrength = -1f
    private var lastIsDark: Boolean? = null
    private var cachedFinalEffect: RenderEffect? = null

    fun buildRenderEffect(
        size: Size,
        cornerRadiusPx: Float,
        blurPx: Float,
        thickness: Float,
        dispersion: Float,
        vibrancy: Float,
        touchPos: Offset,
        touchStrength: Float,
        isDark: Boolean,
    ): RenderEffect? {
        if (size.width <= 2f || size.height <= 2f) return null
        val clampedCorner = cornerRadiusPx.coerceAtLeast(0f)
        val clampedThick = thickness.coerceIn(0f, 1.8f)
        val clampedDisp = dispersion.coerceIn(0f, 0.04f)
        val clampedVib = vibrancy.coerceIn(1.0f, 1.45f)
        val clampedTouchStr = touchStrength.coerceIn(0f, 1f)
        val clampedBlur = if (blurPx > 0.75f) blurPx.coerceIn(0.75f, 72f) else 0f

        if (cachedFinalEffect != null &&
            lastWidth == size.width &&
            lastHeight == size.height &&
            lastCorner == clampedCorner &&
            lastBlur == clampedBlur &&
            lastThickness == clampedThick &&
            lastDispersion == clampedDisp &&
            lastVibrancy == clampedVib &&
            lastTouchX == touchPos.x &&
            lastTouchY == touchPos.y &&
            lastTouchStrength == clampedTouchStr &&
            lastIsDark == isDark
        ) {
            return cachedFinalEffect
        }

        shader.setFloatUniform("resolution", size.width, size.height)
        shader.setFloatUniform("cornerRadius", clampedCorner)
        shader.setFloatUniform("thickness", clampedThick)
        shader.setFloatUniform("dispersion", clampedDisp)
        shader.setFloatUniform("vibrancy", clampedVib)
        shader.setFloatUniform("touchPos", touchPos.x, touchPos.y)
        shader.setFloatUniform("touchStrength", clampedTouchStr)
        shader.setFloatUniform("isDark", if (isDark) 1f else 0f)

        val glassEffect = RenderEffect.createRuntimeShaderEffect(shader, "content")
        val finalEffect = if (clampedBlur > 0.75f) {
            val blurEffect = if (kotlin.math.abs(clampedBlur - cachedBlurPx) < 0.25f && cachedBlurEffect != null) {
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
        lastThickness = clampedThick
        lastDispersion = clampedDisp
        lastVibrancy = clampedVib
        lastTouchX = touchPos.x
        lastTouchY = touchPos.y
        lastTouchStrength = clampedTouchStr
        lastIsDark = isDark
        cachedFinalEffect = finalEffect
        return finalEffect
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
    thickness: Float = 1.05f,
): Modifier {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && enabled) {
        val controller = remember { LiquidGlassShaderController() }
        return Modifier.graphicsLayer {
            val blurPx = blurDp.toPx()
            val effect = controller.buildRenderEffect(
                size = size,
                cornerRadiusPx = cornerRadiusPx,
                blurPx = blurPx,
                thickness = thickness,
                dispersion = 0.014f,
                vibrancy = if (isDark) 1.32f else 1.40f,
                touchPos = touchPos,
                touchStrength = touchStrength,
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
        return Modifier.blur(blurDp)
    }
    return Modifier
}
