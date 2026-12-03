package com.serenetype.keyboard.data

import android.content.Context
import android.content.res.Configuration
import android.annotation.SuppressLint
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

internal object AppLocaleManager {
    const val SYSTEM_CODE = "system"
    const val FALLBACK_CODE = "en"

    /**
     * Dynamically mirrors the typing languages registered in KeyboardLayouts
     * so adding a new typing language automatically exposes it as an app language option.
     */
    fun supportedCodes(): List<String> = KeyboardLayouts.languages.keys.toList()

    fun resolveCode(selected: String): String {
        val supported = KeyboardLayouts.languages.keys
        if (selected != SYSTEM_CODE && selected in supported) return selected
        val sys = Locale.getDefault().language.lowercase()
        return if (sys in supported) sys else FALLBACK_CODE
    }

    fun localizedContext(base: Context, resolvedCode: String): Context {
        val locale = Locale(resolvedCode)
        val config = Configuration(base.resources.configuration).apply {
            setLocale(locale)
        }
        return base.createConfigurationContext(config)
    }

    fun displayNameFor(code: String, strings: AppStrings): String {
        if (code == SYSTEM_CODE) return strings.langSystem
        return KeyboardLayouts.languages[code]?.displayName ?: code
    }
}

@Immutable
internal data class AppStrings(
    val langSystem: String,
    val appLanguageTitle: String,
    val appLanguageSummaryPrefix: String,
    val sizeAndSpacing: String,
    val keyRadius: String,
    val funcRadius: String,
    val topBarRadius: String,
    val cardCorners: String,
    val horizontalGap: String,
    val verticalGap: String,
    val keyTextSize: String,
    val stripsAndBorderTitle: String,
    val cardBorder: String,
    val borderThickness: String,
    val topStripToggle: String,
    val topStripToggleSub: String,
    val sharedStripHeight: String,
    val bottomStripHeight: String,
    val bottomBackground: String,
    val topBackground: String,
    val recommendedSizeHint: String,
    val choosePhoto: String,
    val chooseVideoOrGif: String,
    val clearMedia: String,
    val hexColorLabel: String,
    val applyHex: String,
    val backdropModeDefault: String,
    val backdropModeColor: String,
    val backdropModePhoto: String,
    val backdropModeVideo: String,
    val borderModeGlassRim: String,
    val borderModeBorderless: String,
    val keysAndTypography: String,
    val keyBorders: String,
    val keyShadows: String,
    val keyPopup: String,
    val keyHints: String,
    val keyFont: String,
    val spacebarLabel: String,
    val emojiFontSection: String,
    val smoothVideoLoop: String
) {
    companion object {
        val EN = AppStrings(
            langSystem = "system",
            appLanguageTitle = "app language",
            appLanguageSummaryPrefix = "active",
            sizeAndSpacing = "size & spacing",
            keyRadius = "key radius",
            funcRadius = "func radius",
            topBarRadius = "top bar radius",
            cardCorners = "card corners",
            horizontalGap = "horizontal gap",
            verticalGap = "vertical gap",
            keyTextSize = "key text size",
            stripsAndBorderTitle = "top/bottom strips & card border",
            cardBorder = "card border",
            borderThickness = "border thickness",
            topStripToggle = "top strip",
            topStripToggleSub = "independent backdrop above keyboard card",
            sharedStripHeight = "top & bottom strip height",
            bottomStripHeight = "bottom strip height",
            bottomBackground = "bottom strip background",
            topBackground = "top strip background",
            recommendedSizeHint = "recommended size: %d × %d px",
            choosePhoto = "choose photo",
            chooseVideoOrGif = "choose video / gif",
            clearMedia = "clear",
            hexColorLabel = "hex color",
            applyHex = "apply",
            backdropModeDefault = "Default",
            backdropModeColor = "Color",
            backdropModePhoto = "Photo",
            backdropModeVideo = "Video / GIF",
            borderModeGlassRim = "Glass Rim",
            borderModeBorderless = "Borderless",
            keysAndTypography = "keys & typography",
            keyBorders = "key borders",
            keyShadows = "key shadows",
            keyPopup = "key popup",
            keyHints = "key hints",
            keyFont = "key font",
            spacebarLabel = "spacebar label",
            emojiFontSection = "emoji font",
            smoothVideoLoop = "smooth video loop (crossfade)"
        )

        val RU = AppStrings(
            langSystem = "системный",
            appLanguageTitle = "язык приложения",
            appLanguageSummaryPrefix = "выбран",
            sizeAndSpacing = "размеры и отступы",
            keyRadius = "скругление клавиш",
            funcRadius = "скругление функц. клавиш",
            topBarRadius = "скругление верхней панели",
            cardCorners = "углы карточки",
            horizontalGap = "горизонтальный зазор",
            verticalGap = "вертикальный зазор",
            keyTextSize = "размер шрифта клавиш",
            stripsAndBorderTitle = "верхняя/нижняя ленты и рамка",
            cardBorder = "граница карточки",
            borderThickness = "толщина границы",
            topStripToggle = "верхняя лента",
            topStripToggleSub = "отдельный фон над карточкой клавиатуры",
            sharedStripHeight = "высота верхней и нижней лент",
            bottomStripHeight = "высота нижней ленты",
            bottomBackground = "фон нижней ленты",
            topBackground = "фон верхней ленты",
            recommendedSizeHint = "рекомендуемый размер: %d × %d px",
            choosePhoto = "выбрать фото",
            chooseVideoOrGif = "выбрать видео / gif",
            clearMedia = "сбросить",
            hexColorLabel = "hex-цвет",
            applyHex = "применить",
            backdropModeDefault = "Обычный",
            backdropModeColor = "Цвет",
            backdropModePhoto = "Фото",
            backdropModeVideo = "Видео / GIF",
            borderModeGlassRim = "Glass Rim",
            borderModeBorderless = "Без рамки",
            keysAndTypography = "клавиши и шрифты",
            keyBorders = "рамки клавиш",
            keyShadows = "тени клавиш",
            keyPopup = "всплывающие клавиши",
            keyHints = "подсказки на клавишах",
            keyFont = "шрифт клавиш",
            spacebarLabel = "подпись на пробеле",
            emojiFontSection = "шрифт эмодзи",
            smoothVideoLoop = "плавный переход видео"
        )

        val UK = AppStrings(
            langSystem = "системна",
            appLanguageTitle = "мова застосунку",
            appLanguageSummaryPrefix = "обрано",
            sizeAndSpacing = "розміри та відступи",
            keyRadius = "заокруглення клавіш",
            funcRadius = "заокруглення функц. клавіш",
            topBarRadius = "заокруглення верхньої панелі",
            cardCorners = "кути картки",
            horizontalGap = "горизонтальний проміжок",
            verticalGap = "вертикальний проміжок",
            keyTextSize = "розмір шрифту клавіш",
            stripsAndBorderTitle = "верхня/нижня стрічки та рамка",
            cardBorder = "межа картки",
            borderThickness = "товщина межі",
            topStripToggle = "верхня стрічка",
            topStripToggleSub = "окремий фон над карткою клавіатури",
            sharedStripHeight = "висота верхньої та нижньої стрічок",
            bottomStripHeight = "висота нижньої стрічки",
            bottomBackground = "фон нижньої стрічки",
            topBackground = "фон верхньої стрічки",
            recommendedSizeHint = "рекомендований розмір: %d × %d px",
            choosePhoto = "обрати фото",
            chooseVideoOrGif = "обрати відео / gif",
            clearMedia = "скинути",
            hexColorLabel = "hex-колір",
            applyHex = "застосувати",
            backdropModeDefault = "Звичайний",
            backdropModeColor = "Колір",
            backdropModePhoto = "Фото",
            backdropModeVideo = "Відео / GIF",
            borderModeGlassRim = "Glass Rim",
            borderModeBorderless = "Без рамки",
            keysAndTypography = "клавіші та шрифти",
            keyBorders = "рамки клавіш",
            keyShadows = "тіні клавіш",
            keyPopup = "спливаючі клавіші",
            keyHints = "підказки на клавішах",
            keyFont = "шрифт клавіш",
            spacebarLabel = "підпис на пробілі",
            emojiFontSection = "шрифт емодзі",
            smoothVideoLoop = "плавний перехід відео"
        )

        private val byCode: Map<String, AppStrings> = mapOf(
            "en" to EN,
            "ru" to RU,
            "uk" to UK
        )

        fun forCode(resolvedCode: String): AppStrings = byCode[resolvedCode] ?: EN
    }
}

internal val LocalAppStrings = staticCompositionLocalOf { AppStrings.EN }

@SuppressLint("StaticFieldLeak")
internal val LocalLocalizedContext = staticCompositionLocalOf<Context?> { null }

@Composable
internal fun appStringRes(@StringRes id: Int, vararg formatArgs: Any): String {
    val ctx = LocalLocalizedContext.current ?: LocalContext.current
    return remember(ctx, id, formatArgs.contentHashCode()) {
        if (formatArgs.isEmpty()) ctx.getString(id) else ctx.getString(id, *formatArgs)
    }
}
