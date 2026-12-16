package com.serenetype.keyboard.theme

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import kotlin.math.abs

/**
 * Real iOS 26 Liquid Glass AGSL shader (Android 13 / API 33+):
 * - Analytic rounded-rect SDF (sdRoundRect)
 * - True convex circular meniscus edge refraction (1 - sqrt(1 - t^2))
 * - Optional edge-only chromatic dispersion (skipped cleanly when dispersion <= 0.0005)
 * - Luma-preserving vibrancy + crisp directional rim specular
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

    float eps = 1.5;
    float dx = sdRoundRect(p + float2(eps, 0.0), halfSize, r) - sdRoundRect(p - float2(eps, 0.0), halfSize, r);
    float dy = sdRoundRect(p + float2(0.0, eps), halfSize, r) - sdRoundRect(p - float2(0.0, eps), halfSize, r);
    float2 grad = float2(dx, dy);
    float gradLen = length(grad);
    float2 normal = gradLen > 0.0001 ? (grad / gradLen) : float2(0.0);
    float medialFade = smoothstep(0.0, 0.42, gradLen / (2.0 * eps));

    float bevelW = clamp(refractionHeight, 6.0, min(halfSize.x, halfSize.y));
    float t = clamp(1.0 - edgeDist / bevelW, 0.0, 1.0);
    float lensCurve = 1.0 - sqrt(max(0.0, 1.0 - t * t));

    float vLen = clamp(length(velocity), 0.0, 1.6);
    float2 vDir = vLen > 0.001 ? (velocity / max(length(velocity), 0.0001)) : float2(0.0);
    float vAlign = abs(dot(normal, vDir));
    float motionFactor = 1.0 + vLen * (0.28 + 0.48 * vAlign);

    float pLen = length(p);
    float2 radialDir = pLen > 0.001 ? (p / pLen) : float2(0.0);
    float2 opticDir = normalize(mix(normal, radialDir, 0.24 * (1.0 - t * 0.5)) + float2(0.0001));

    float shortHalf = min(halfSize.x, halfSize.y);
    float safeRefrAmt = min(refractionAmount, shortHalf * 1.45);
    float refractMag = lensCurve * safeRefrAmt * motionFactor * medialFade;
    float2 motionLag = -vDir * (vLen * 9.0 * lensCurve);
    float2 domeOffset = -(p / max(halfSize, float2(1.0))) * (domeZoom * shortHalf) * (1.0 - t * 0.40);
    float2 sampleCoord = fragCoord - opticDir * refractMag + motionLag + domeOffset;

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
    half4 gSample = content.eval(baseCoord);

    float3 rgb;
    if (dispersion > 0.0005) {
        float dispScale = (lensCurve * medialFade + touchMask * 0.22) * dispersion * safeRefrAmt;
        float2 dispOffset = normal * dispScale;
        float2 rCoord = clamp(baseCoord - dispOffset, float2(1.0), maxCoord);
        float2 bCoord = clamp(baseCoord + dispOffset, float2(1.0), maxCoord);
        rgb = float3(content.eval(rCoord).r, gSample.g, content.eval(bCoord).b);
    } else {
        rgb = float3(gSample.rgb);
    }

    float luma = dot(rgb, float3(0.2126, 0.7152, 0.0722));
    rgb = clamp(mix(float3(luma), rgb, vibrancy), 0.0, 1.0);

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
uniform float allowDispersion;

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
        float rad = max(w.z, 26.0);
        if (dist > rad * 2.1) return;
        float normD = dist / rad;
        float bloom = exp(-normD * normD * 2.1) * amp;
        totalHeight += bloom * 0.48;
        totalSlope -= dir * (bloom * 0.32 * min(normD, 1.0));
        totalGlow += bloom * 1.15;
        totalEnergy += bloom * 0.35;
    } else if (styleMode < 2.5) {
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

    float slopeLen = length(totalSlope);
    float2 softSlope = slopeLen > 0.001
        ? (totalSlope / slopeLen) * (slopeLen / (1.0 + slopeLen * 0.75))
        : float2(0.0);
    float2 refractOffset = -softSlope * 18.0;

    float2 baseCoord = clamp(fragCoord + refractOffset, float2(1.0), maxCoord);
    half4 gSample = content.eval(baseCoord);
    float3 rgb;

    float dispMag = clamp(totalEnergy / (1.0 + totalEnergy * 0.65), 0.0, 1.0);
    if (allowDispersion > 0.5 && dispMag > 0.01 && slopeLen > 0.01) {
        float2 dispDir = softSlope / max(length(softSlope), 0.001);
        float dispPx = min(dispMag * 2.4, 3.6);
        float2 rCoord = clamp(baseCoord - dispDir * dispPx, float2(1.0), maxCoord);
        float2 bCoord = clamp(baseCoord + dispDir * dispPx, float2(1.0), maxCoord);
        rgb = float3(content.eval(rCoord).r, gSample.g, content.eval(bCoord).b);
    } else {
        rgb = float3(gSample.rgb);
    }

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
    private var lastWidth = -1f
    private var lastHeight = -1f
    private var lastStyleMode = -1f
    private var lastIntensity = -1f
    private var lastIsDark: Boolean? = null
    private var lastTintR = -1f
    private var lastTintG = -1f
    private var lastTintB = -1f
    private var lastBandWidth = -1f
    private var lastAllowDispersion: Boolean? = null
    private val lastWaves = Array(6) { FloatArray(4) }
    private var cachedEffect: RenderEffect? = null

    fun buildRenderEffect(
        size: Size,
        waves: Array<FloatArray>,
        styleMode: Float,
        intensity: Float,
        isDark: Boolean,
        tintColor: Color,
        bandWidthPx: Float,
        allowDispersion: Boolean = true,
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

        val clampedInt = intensity.coerceIn(0.2f, 1.0f)
        val clampedBand = bandWidthPx.coerceIn(8f, 44f)

        var sameWaves = cachedEffect != null
        if (sameWaves) {
            for (i in 0 until 6) {
                val cur = waves[i]
                val prev = lastWaves[i]
                if (abs(cur[0] - prev[0]) > 0.3f ||
                    abs(cur[1] - prev[1]) > 0.3f ||
                    abs(cur[2] - prev[2]) > 0.3f ||
                    abs(cur[3] - prev[3]) > 0.003f
                ) {
                    sameWaves = false
                    break
                }
            }
        }
        if (sameWaves &&
            abs(lastWidth - size.width) < 0.5f &&
            abs(lastHeight - size.height) < 0.5f &&
            abs(lastStyleMode - styleMode) < 0.01f &&
            abs(lastIntensity - clampedInt) < 0.01f &&
            lastIsDark == isDark &&
            abs(lastTintR - tintColor.red) < 0.01f &&
            abs(lastTintG - tintColor.green) < 0.01f &&
            abs(lastTintB - tintColor.blue) < 0.01f &&
            abs(lastBandWidth - clampedBand) < 0.3f &&
            lastAllowDispersion == allowDispersion
        ) {
            return cachedEffect
        }

        shader.setFloatUniform("resolution", size.width, size.height)
        shader.setFloatUniform("wave0", waves[0][0], waves[0][1], waves[0][2], waves[0][3])
        shader.setFloatUniform("wave1", waves[1][0], waves[1][1], waves[1][2], waves[1][3])
        shader.setFloatUniform("wave2", waves[2][0], waves[2][1], waves[2][2], waves[2][3])
        shader.setFloatUniform("wave3", waves[3][0], waves[3][1], waves[3][2], waves[3][3])
        shader.setFloatUniform("wave4", waves[4][0], waves[4][1], waves[4][2], waves[4][3])
        shader.setFloatUniform("wave5", waves[5][0], waves[5][1], waves[5][2], waves[5][3])
        shader.setFloatUniform("styleMode", styleMode)
        shader.setFloatUniform("intensity", clampedInt)
        shader.setFloatUniform("isDark", if (isDark) 1f else 0f)
        shader.setFloatUniform("tintColor", tintColor.red, tintColor.green, tintColor.blue)
        shader.setFloatUniform("bandWidth", clampedBand)
        shader.setFloatUniform("allowDispersion", if (allowDispersion) 1f else 0f)

        for (i in 0 until 6) {
            waves[i].copyInto(lastWaves[i])
        }
        lastWidth = size.width
        lastHeight = size.height
        lastStyleMode = styleMode
        lastIntensity = clampedInt
        lastIsDark = isDark
        lastTintR = tintColor.red
        lastTintG = tintColor.green
        lastTintB = tintColor.blue
        lastBandWidth = clampedBand
        lastAllowDispersion = allowDispersion
        return RenderEffect.createRuntimeShaderEffect(shader, "content").also { cachedEffect = it }
    }
}
