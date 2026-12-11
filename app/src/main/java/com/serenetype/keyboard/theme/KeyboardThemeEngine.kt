package com.serenetype.keyboard.theme

import android.content.Context
import android.os.Build
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.ThemeBrightnessMode
import com.serenetype.keyboard.data.ThemeMode
import kotlin.math.max
import kotlin.math.min

@Immutable
data class KeyboardPalette(
    val trayBackground: Color,
    val topBarBackground: Color,
    val keyBackground: Color,
    val keyPressedBackground: Color,
    val funcKeyBackground: Color,
    val funcKeyPressedBackground: Color,
    val keyText: Color,
    val secondaryText: Color,
    val keyShadow: Color,
    val keyBorder: Color,
    val accent: Color,
    val accentText: Color,
    val popupBackground: Color,
    val popupText: Color,
    val divider: Color,
    val topSpecularHighlight: Color = Color.Transparent,
    val enterBackground: Color = accent,
    val enterText: Color = accentText,
    val glassRimTop: Color = Color.Transparent,
    val glassRimBottom: Color = Color.Transparent,
    val keyInnerHighlight: Color = Color.Transparent,
    val glassIridescentTint: Color = Color.Transparent,
    val glassBottomCaustic: Color = Color.Transparent,
)

object KeyboardThemeEngine {

    fun resolveIsDark(config: KeyboardConfig, isSystemDark: Boolean): Boolean = when (config.themeBrightnessMode) {
        ThemeBrightnessMode.AUTO -> isSystemDark
        ThemeBrightnessMode.LIGHT -> false
        ThemeBrightnessMode.DARK -> true
    }

    fun resolve(
        context: Context,
        config: KeyboardConfig,
        isSystemDark: Boolean,
        backdropTint: Color = Color.Transparent,
        backdropLuminance: Float = 0.5f,
        hasBackdropSample: Boolean = false,
        preResolvedBase: KeyboardPalette? = null,
    ): KeyboardPalette {
        val effectiveDark = resolveIsDark(config, isSystemDark)
        val base = preResolvedBase ?: when (config.themeMode) {
            ThemeMode.IOS_CLASSIC -> iosClassic(effectiveDark)
            ThemeMode.IOS_26_GLASS -> ios26Glass(effectiveDark)
            ThemeMode.GRAPHITE_SCREENSHOT -> graphiteScreenshot()
            ThemeMode.MATERIAL_YOU -> materialYou(context, effectiveDark)
            ThemeMode.OLED_PURE -> oledPure()
            ThemeMode.CUSTOM -> customTheme(config, effectiveDark)
        }

        val isDark = effectiveDark ||
            config.themeMode == ThemeMode.GRAPHITE_SCREENSHOT ||
            config.themeMode == ThemeMode.OLED_PURE ||
            base.trayBackground.luminance() < 0.4f

        val defaultSpecular = if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.65f)
        val appliedSpecular = if (config.glassSpecularRim) {
            if (base.topSpecularHighlight != Color.Transparent) base.topSpecularHighlight else defaultSpecular
        } else {
            Color.Transparent
        }
        val appliedKeyBorder = if (config.glassSpecularRim && base.keyBorder == Color.Transparent) {
            if (isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.62f)
        } else {
            base.keyBorder
        }
        val rimTop = if (config.glassSpecularRim) {
            if (isDark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.78f)
        } else if (appliedKeyBorder != Color.Transparent) {
            appliedKeyBorder
        } else {
            Color.Transparent
        }
        val rimBottom = if (config.glassSpecularRim) {
            if (isDark) Color.White.copy(alpha = 0.04f) else Color.Black.copy(alpha = 0.08f)
        } else if (appliedKeyBorder != Color.Transparent) {
            appliedKeyBorder
        } else {
            Color.Transparent
        }
        val innerHighlight = if (config.glassSpecularRim) {
            if (isDark) Color.White.copy(alpha = 0.045f) else Color.White.copy(alpha = 0.28f)
        } else {
            Color.Transparent
        }

        var resolved = base.copy(
            keyBorder = appliedKeyBorder,
            topSpecularHighlight = appliedSpecular,
            glassRimTop = rimTop,
            glassRimBottom = rimBottom,
            keyInnerHighlight = innerHighlight
        )

        val opacity = config.keyOpacity.coerceIn(0.12f, 1.0f)
        if (config.realLiquidGlassEnabled) {
            val hasMediaBg = config.cardBackdropType != com.serenetype.keyboard.data.BottomBackdropType.NONE
            val glassAlpha = if (opacity < 0.99f) opacity else 0.34f
            val funcAlpha = (glassAlpha + 0.12f).coerceAtMost(0.92f)
            val pressedAlpha = (glassAlpha + 0.24f).coerceAtMost(0.96f)
            val glassTone = if (hasBackdropSample) backdropTint else resolved.keyBackground
            val effectiveBgLum = if (hasBackdropSample) backdropLuminance else resolved.trayBackground.luminance()
            val glassIsDark = effectiveBgLum < 0.46f
            val frostedNeutral = if (glassIsDark) Color(0xFF1B1E26) else Color(0xFFF6F8FC)
            val keyBase = if (hasBackdropSample) {
                lerp(frostedNeutral, glassTone, 0.34f)
            } else {
                resolved.keyBackground
            }
            val funcBase = if (hasBackdropSample) {
                lerp(if (glassIsDark) Color(0xFF232732) else Color(0xFFE9EDF5), glassTone, 0.36f)
            } else {
                resolved.funcKeyBackground
            }
            val effectiveKeySurface = if (hasBackdropSample) lerp(glassTone, keyBase, glassAlpha) else resolved.keyBackground
            val adaptiveText = if (hasBackdropSample) {
                val targetText = if (glassIsDark) Color.White else Color(0xFF111318)
                ensureReadableContrast(targetText, effectiveKeySurface, minRatio = 5.2f)
            } else {
                resolved.keyText
            }
            val adaptiveRimTop = if (hasBackdropSample) {
                lerp(Color.White, glassTone, 0.18f).copy(alpha = if (glassIsDark) 0.54f else 0.88f)
            } else {
                Color.White.copy(alpha = if (isDark) 0.44f else 0.84f)
            }
            val adaptiveRimBot = if (hasBackdropSample) {
                lerp(if (glassIsDark) Color.White else Color.Black, glassTone, 0.28f).copy(alpha = 0.18f)
            } else {
                resolved.glassRimBottom
            }
            val adaptiveInner = if (hasBackdropSample) {
                lerp(Color.White, glassTone, 0.14f).copy(alpha = if (glassIsDark) 0.24f else 0.46f)
            } else {
                Color.White.copy(alpha = if (isDark) 0.18f else 0.40f)
            }
            val iridescentTint = if (hasBackdropSample) {
                lerp(Color.White, glassTone, 0.14f).copy(alpha = if (glassIsDark) 0.24f else 0.52f)
            } else {
                Color.White.copy(alpha = if (glassIsDark) 0.22f else 0.48f)
            }
            val bottomCaustic = if (hasBackdropSample) {
                lerp(Color.White, glassTone, 0.22f).copy(alpha = if (glassIsDark) 0.11f else 0.22f)
            } else {
                Color.White.copy(alpha = if (glassIsDark) 0.10f else 0.20f)
            }

            val enterAlpha = (funcAlpha + 0.16f).coerceIn(0.46f, 0.80f)
            val enterBase = if (hasBackdropSample) {
                lerp(resolved.accent, glassTone, 0.20f)
            } else {
                resolved.accent
            }
            val effectiveEnterBg = if (hasBackdropSample) {
                lerp(glassTone, enterBase, enterAlpha)
            } else {
                lerp(resolved.trayBackground, enterBase, enterAlpha)
            }
            val adaptiveEnterText = ensureReadableContrast(resolved.accentText, effectiveEnterBg, minRatio = 4.5f)

            val adaptiveShadow = if (hasMediaBg) {
                Color.Black.copy(alpha = if (glassIsDark) 0.20f else 0.11f)
            } else {
                resolved.keyShadow
            }
            resolved = resolved.copy(
                keyShadow = adaptiveShadow,
                trayBackground = if (hasMediaBg) Color.Transparent else resolved.trayBackground.copy(alpha = 0.72f),
                topBarBackground = funcBase.copy(alpha = (funcAlpha * 0.9f).coerceIn(0.16f, 0.90f)),
                keyBackground = keyBase.copy(alpha = glassAlpha),
                keyPressedBackground = lerp(keyBase, Color.White, if (glassIsDark) 0.22f else 0.35f).copy(alpha = pressedAlpha),
                funcKeyBackground = funcBase.copy(alpha = funcAlpha),
                funcKeyPressedBackground = lerp(funcBase, Color.White, if (glassIsDark) 0.20f else 0.30f).copy(alpha = pressedAlpha),
                keyText = adaptiveText,
                secondaryText = adaptiveText.copy(alpha = 0.72f),
                keyBorder = adaptiveRimTop.copy(alpha = adaptiveRimTop.alpha * 0.78f),
                topSpecularHighlight = adaptiveRimTop,
                enterBackground = enterBase.copy(alpha = enterAlpha),
                enterText = adaptiveEnterText,
                glassRimTop = adaptiveRimTop,
                glassRimBottom = adaptiveRimBot,
                keyInnerHighlight = adaptiveInner,
                glassIridescentTint = iridescentTint,
                glassBottomCaustic = bottomCaustic,
            )
        } else if (opacity < 0.99f) {
            resolved = resolved.copy(
                keyBackground = resolved.keyBackground.copy(alpha = resolved.keyBackground.alpha * opacity),
                keyPressedBackground = resolved.keyPressedBackground.copy(alpha = (resolved.keyPressedBackground.alpha * (opacity + 0.14f)).coerceAtMost(1f)),
                funcKeyBackground = resolved.funcKeyBackground.copy(alpha = resolved.funcKeyBackground.alpha * (opacity + 0.06f).coerceAtMost(1f)),
                funcKeyPressedBackground = resolved.funcKeyPressedBackground.copy(alpha = (resolved.funcKeyPressedBackground.alpha * (opacity + 0.18f)).coerceAtMost(1f)),
                enterBackground = resolved.enterBackground.copy(alpha = (resolved.enterBackground.alpha * (opacity + 0.16f)).coerceAtMost(1f)),
                topBarBackground = resolved.topBarBackground.copy(alpha = resolved.topBarBackground.alpha * opacity)
            )
        }
        return resolved
    }

    fun contrastRatio(fg: Color, bg: Color): Float {
        val l1 = fg.luminance() + 0.05f
        val l2 = bg.luminance() + 0.05f
        return max(l1, l2) / min(l1, l2)
    }

    fun ensureReadableContrast(fg: Color, bg: Color, minRatio: Float = 4.5f): Color {
        if (contrastRatio(fg, bg) >= minRatio) return fg
        val target = if (bg.luminance() > 0.45f) Color.Black else Color.White
        var factor = 0.25f
        while (factor <= 1.0f) {
            val candidate = lerp(fg, target, factor)
            if (contrastRatio(candidate, bg) >= minRatio) return candidate
            factor += 0.15f
        }
        return target
    }

    private fun iosClassic(dark: Boolean): KeyboardPalette {
        return if (!dark) {
            KeyboardPalette(
                trayBackground = Color(0xFFD1D3D9),
                topBarBackground = Color(0xFFD1D3D9),
                keyBackground = Color(0xFFFFFFFF),
                keyPressedBackground = Color(0xFFE5E7EB),
                funcKeyBackground = Color(0xFFACB3BF),
                funcKeyPressedBackground = Color(0xFFFFFFFF),
                keyText = Color(0xFF000000),
                secondaryText = Color(0xFF3C3C43).copy(alpha = 0.72f),
                keyShadow = Color(0xFF898A8D),
                keyBorder = Color.Transparent,
                accent = Color(0xFF007AFF),
                accentText = Color.White,
                popupBackground = Color(0xFFFFFFFF),
                popupText = Color(0xFF000000),
                divider = Color(0xFF000000).copy(alpha = 0.06f)
            )
        } else {
            KeyboardPalette(
                trayBackground = Color(0xFF1C1C1E),
                topBarBackground = Color(0xFF1C1C1E),
                keyBackground = Color(0xFF565659),
                keyPressedBackground = Color(0xFF76767A),
                funcKeyBackground = Color(0xFF343437),
                funcKeyPressedBackground = Color(0xFF565659),
                keyText = Color(0xFFFFFFFF),
                secondaryText = Color(0xFFEBEBF5).copy(alpha = 0.65f),
                keyShadow = Color(0xFF0A0A0C),
                keyBorder = Color.Transparent,
                accent = Color(0xFF0A84FF),
                accentText = Color.White,
                popupBackground = Color(0xFF666669),
                popupText = Color(0xFFFFFFFF),
                divider = Color(0xFFFFFFFF).copy(alpha = 0.06f)
            )
        }
    }

    private fun ios26Glass(dark: Boolean): KeyboardPalette {
        return if (dark) {
            KeyboardPalette(
                trayBackground = Color(0xFF18191D),
                topBarBackground = Color(0xFF18191D),
                keyBackground = Color(0xFF3C3D41),
                keyPressedBackground = Color(0xFF56575C),
                funcKeyBackground = Color(0xFF343539),
                funcKeyPressedBackground = Color(0xFF4C4D52),
                keyText = Color(0xFFFFFFFF),
                secondaryText = Color(0xFFEBEBF5).copy(alpha = 0.62f),
                keyShadow = Color.Black.copy(alpha = 0.44f),
                keyBorder = Color.White.copy(alpha = 0.12f),
                accent = Color(0xFF007AFF),
                accentText = Color.White,
                popupBackground = Color(0xFF38393D),
                popupText = Color(0xFFFFFFFF),
                divider = Color.White.copy(alpha = 0.08f),
                topSpecularHighlight = Color.White.copy(alpha = 0.16f)
            )
        } else {
            KeyboardPalette(
                trayBackground = Color(0xFFE4E6EC),
                topBarBackground = Color(0xFFE4E6EC),
                keyBackground = Color(0xFFFFFFFF),
                keyPressedBackground = Color(0xFFDCDFE7),
                funcKeyBackground = Color(0xFFC5C9D3),
                funcKeyPressedBackground = Color(0xFFFFFFFF),
                keyText = Color(0xFF000000),
                secondaryText = Color(0xFF3C3C43).copy(alpha = 0.68f),
                keyShadow = Color(0xFF7B7D82).copy(alpha = 0.45f),
                keyBorder = Color.White.copy(alpha = 0.65f),
                accent = Color(0xFF007AFF),
                accentText = Color.White,
                popupBackground = Color(0xFFFFFFFF),
                popupText = Color(0xFF000000),
                divider = Color.Black.copy(alpha = 0.08f),
                topSpecularHighlight = Color.White.copy(alpha = 0.70f)
            )
        }
    }

    private fun graphiteScreenshot(): KeyboardPalette {
        return KeyboardPalette(
            trayBackground = Color(0xFF1C1C1E),
            topBarBackground = Color(0xFF18191E),
            keyBackground = Color(0xFF3A3A3A),
            keyPressedBackground = Color(0xFF525255),
            funcKeyBackground = Color(0xFF2C2C2E),
            funcKeyPressedBackground = Color(0xFF454548),
            keyText = Color(0xFFFFFFFF),
            secondaryText = Color(0xFFD1D1D6),
            keyShadow = Color(0xFF0A0A0C),
            keyBorder = Color.Transparent,
            accent = Color(0xFF0A84FF),
            accentText = Color.White,
            popupBackground = Color(0xFF48484A),
            popupText = Color(0xFFFFFFFF),
            divider = Color(0xFFFFFFFF).copy(alpha = 0.06f)
        )
    }

    private fun materialYou(context: Context, dark: Boolean): KeyboardPalette {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val scheme = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            val keyBg = scheme.surfaceContainerHigh
            val safeKeyText = ensureReadableContrast(scheme.onSurface, keyBg, minRatio = 4.5f)
            val safeSecText = ensureReadableContrast(scheme.onSurfaceVariant, keyBg, minRatio = 3.2f)
            KeyboardPalette(
                trayBackground = scheme.surfaceContainerLowest,
                topBarBackground = scheme.surfaceContainerLowest,
                keyBackground = keyBg,
                keyPressedBackground = scheme.surfaceContainerHighest,
                funcKeyBackground = scheme.secondaryContainer,
                funcKeyPressedBackground = scheme.primaryContainer,
                keyText = safeKeyText,
                secondaryText = safeSecText,
                keyShadow = Color.Black.copy(alpha = if (dark) 0.44f else 0.24f),
                keyBorder = scheme.outlineVariant.copy(alpha = 0.25f),
                accent = scheme.primary,
                accentText = ensureReadableContrast(scheme.onPrimary, scheme.primary, minRatio = 4.5f),
                popupBackground = scheme.primaryContainer,
                popupText = ensureReadableContrast(scheme.onPrimaryContainer, scheme.primaryContainer, minRatio = 4.5f),
                divider = scheme.outlineVariant.copy(alpha = 0.30f)
            )
        } else {
            iosClassic(dark)
        }
    }

    private fun oledPure(): KeyboardPalette {
        return KeyboardPalette(
            trayBackground = Color(0xFF000000),
            topBarBackground = Color(0xFF000000),
            keyBackground = Color(0xFF141416),
            keyPressedBackground = Color(0xFF27272B),
            funcKeyBackground = Color(0xFF0D0D0F),
            funcKeyPressedBackground = Color(0xFF1F1F23),
            keyText = Color(0xFFF4F4F5),
            secondaryText = Color(0xFFA1A1AA),
            keyShadow = Color(0xFF27272A).copy(alpha = 0.78f),
            keyBorder = Color(0xFF27272A),
            accent = Color(0xFF0A84FF),
            accentText = Color.White,
            popupBackground = Color(0xFF27272A),
            popupText = Color.White,
            divider = Color(0xFF27272A)
        )
    }

    private fun customTheme(config: KeyboardConfig, dark: Boolean): KeyboardPalette {
        val spec = config.customThemes.find { it.id == config.activeCustomThemeId }
            ?: config.customThemes.firstOrNull()
            ?: return graphiteScreenshot()

        val tray = parseHexColor(spec.trayColorHex, if (dark) Color(0xFF18181B) else Color(0xFFE5E7EB))
        val key = parseHexColor(spec.keyColorHex, if (dark) Color(0xFF27272A) else Color.White)
        val func = parseHexColor(spec.funcKeyColorHex, if (dark) Color(0xFF3F3F46) else Color(0xFFD1D5DB))
        val rawText = parseHexColor(spec.textColorHex, if (dark) Color.White else Color.Black)
        val safeText = ensureReadableContrast(rawText, key, minRatio = 4.5f)
        val accent = parseHexColor(spec.accentColorHex, Color(0xFF0A84FF))
        val accentText = if (accent.luminance() > 0.55f) Color.Black else Color.White

        return KeyboardPalette(
            trayBackground = tray,
            topBarBackground = tray,
            keyBackground = key,
            keyPressedBackground = lerp(key, if (key.luminance() > 0.5f) Color.Black else Color.White, 0.15f),
            funcKeyBackground = func,
            funcKeyPressedBackground = lerp(func, if (func.luminance() > 0.5f) Color.Black else Color.White, 0.15f),
            keyText = safeText,
            secondaryText = safeText.copy(alpha = 0.68f),
            keyShadow = Color.Black.copy(alpha = 0.38f),
            keyBorder = safeText.copy(alpha = 0.12f),
            accent = accent,
            accentText = accentText,
            popupBackground = key,
            popupText = safeText,
            divider = safeText.copy(alpha = 0.08f)
        )
    }

    fun isValidHexColor(hex: String): Boolean {
        val clean = hex.trim().removePrefix("#")
        return (clean.length == 6 || clean.length == 8) && clean.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
    }

    fun parseHexColor(hex: String, fallback: Color): Color {
        return runCatching {
            val clean = hex.trim().removePrefix("#")
            val parsed = clean.toLong(16)
            when (clean.length) {
                6 -> Color(0xFF000000 or parsed)
                8 -> Color(parsed)
                else -> fallback
            }
        }.getOrDefault(fallback)
    }
}
