package com.serenetype.keyboard.ui

import com.serenetype.keyboard.data.SHARED_WHITESPACE_REGEX

import java.util.Locale
import com.serenetype.keyboard.data.*

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.serenetype.keyboard.data.AppStrings
import com.serenetype.keyboard.data.bottomStripSectionTitle
import com.serenetype.keyboard.data.voiceSectionTitle
import com.serenetype.keyboard.data.cardBackdropTitle
import com.serenetype.keyboard.data.keyOpacityLabel
import com.serenetype.keyboard.data.glideTrailAppearanceTitle
import com.serenetype.keyboard.data.borderGlassStretchTitle
import com.serenetype.keyboard.data.formFactorTitle
import com.serenetype.keyboard.data.introReplayTitle
import com.serenetype.keyboard.data.oneHandedModeTitle
import com.serenetype.keyboard.data.searchBlacklistTitle
import com.serenetype.keyboard.data.searchDictionariesTitle
import com.serenetype.keyboard.data.stylePresetsTitle
import com.serenetype.keyboard.data.syncConcentricLabel
import com.serenetype.keyboard.data.themeBrightnessTitle
import com.serenetype.keyboard.data.topStripSectionTitle
import com.serenetype.keyboard.data.visualDetailsTitle
import com.serenetype.keyboard.data.winterSnowTitle
import com.serenetype.keyboard.data.snowfallTitle
import com.serenetype.keyboard.data.keyTapEffectsTitle
import com.serenetype.keyboard.data.keyTapEffectBackdropTitle

internal data class SettingsSearchItem(
    val id: String,
    val title: String,
    val route: SettingsRoute,
    val icon: ImageVector,
    val keywords: String,
)

internal data class SettingsSearchMatch(
    val item: SettingsSearchItem,
    val routeTitle: String,
    val score: Int,
)

internal fun buildSettingsSearchIndex(
    s: AppStrings,
    backupTitle: String,
): List<SettingsSearchItem> = listOf(
    // Themes
    SettingsSearchItem("theme_brightness", s.themeBrightnessTitle(), SettingsRoute.THEMES, Icons.Rounded.Palette, "theme dark light auto oled material you ios classic glass тема яркость темная светлая"),
    SettingsSearchItem("custom_themes", s.customThemes, SettingsRoute.THEMES, Icons.Rounded.Palette, "custom palette color accent background editor кастомные темы цвета палитра редактор"),
    SettingsSearchItem("add_theme", s.addTheme, SettingsRoute.THEMES, Icons.Rounded.Palette, "new create theme palette добавить создать тему"),

    // Appearance
    SettingsSearchItem("style_presets", s.stylePresetsTitle(), SettingsRoute.APPEARANCE, Icons.Rounded.Tune, "preset minimal glass classic compact стиль пресеты стекло минимал классика компакт"),
    SettingsSearchItem("form_factor", s.formFactorTitle(), SettingsRoute.APPEARANCE, Icons.Rounded.Tune, "form factor split floating one handed режим форм-фактор"),
    SettingsSearchItem("one_handed", s.oneHandedModeTitle(), SettingsRoute.APPEARANCE, Icons.Rounded.Tune, "one hand left right одна рука лево право однією рукою"),
    SettingsSearchItem("split_kb", s.splitKeyboardTitle, SettingsRoute.APPEARANCE, Icons.Rounded.Tune, "split tablet landscape разделенная клавиатура розділена"),
    SettingsSearchItem("floating_kb", s.floatingModeTitle, SettingsRoute.APPEARANCE, Icons.Rounded.Tune, "floating mode window drag dock плавающая режим вікно"),
    SettingsSearchItem("floating_width", s.floatingWidthLabel, SettingsRoute.APPEARANCE, Icons.Rounded.Tune, "floating width size ширина плавающей"),
    SettingsSearchItem("size_spacing", s.sizeAndSpacing, SettingsRoute.APPEARANCE, Icons.Rounded.Tune, "size height padding spacing radius размер высота отступы радиус"),
    SettingsSearchItem("sync_concentric", s.syncConcentricLabel(), SettingsRoute.APPEARANCE, Icons.Rounded.Tune, "concentric corner sync radius концентрическое скругление синхронизация"),
    SettingsSearchItem("key_radius", s.keyRadius, SettingsRoute.APPEARANCE, Icons.Rounded.Tune, "key corner radius roundness радиус клавиш скругление"),
    SettingsSearchItem("func_radius", s.funcRadius, SettingsRoute.APPEARANCE, Icons.Rounded.Tune, "functional key corner radius функциональные клавиши"),
    SettingsSearchItem("topbar_radius", s.topBarRadius, SettingsRoute.APPEARANCE, Icons.Rounded.Tune, "top bar radius шапка верхняя панель"),
    SettingsSearchItem("card_corners", s.cardCorners, SettingsRoute.APPEARANCE, Icons.Rounded.Tune, "card outer corner radius карточка клавиатуры углы"),
    SettingsSearchItem("h_gap", s.horizontalGap, SettingsRoute.APPEARANCE, Icons.Rounded.Tune, "horizontal gap spacing интервал отступ горизонтальный"),
    SettingsSearchItem("v_gap", s.verticalGap, SettingsRoute.APPEARANCE, Icons.Rounded.Tune, "vertical gap spacing интервал отступ вертикальный"),
    SettingsSearchItem("key_text_size", s.keyTextSize, SettingsRoute.APPEARANCE, Icons.Rounded.Tune, "font text size sp шрифт размер текста букв"),
    SettingsSearchItem("visual_details", s.visualDetailsTitle(), SettingsRoute.APPEARANCE, Icons.Rounded.Tune, "visual details border shadow rim popup детали обводка тень"),
    SettingsSearchItem("glass_rim", s.glassSpecularRim, SettingsRoute.APPEARANCE, Icons.Rounded.Tune, "liquid glass specular rim border блик грань стекло обводка"),
    SettingsSearchItem("key_shadows", s.keyShadows, SettingsRoute.APPEARANCE, Icons.Rounded.Tune, "shadow elevation тени клавиш"),
    SettingsSearchItem("key_borders", s.keyBorders, SettingsRoute.APPEARANCE, Icons.Rounded.Tune, "border outline контур рамка клавиш"),
    SettingsSearchItem("key_popup", s.keyPopup, SettingsRoute.APPEARANCE, Icons.Rounded.Tune, "popup key preview всплытие клавиши превью"),
    SettingsSearchItem("hw_keyboard", s.showOnHardwareKeyboard, SettingsRoute.APPEARANCE, Icons.Rounded.Tune, "hardware physical keyboard bluetooth физическая клавиатура"),
    SettingsSearchItem("app_lang", s.appLanguageTitle, SettingsRoute.APPEARANCE, Icons.Rounded.Tune, "app language ui english russian ukrainian язык интерфейса русский украинский мова"),
    SettingsSearchItem("apple_emoji", s.appleColorEmoji, SettingsRoute.APPEARANCE, Icons.Rounded.Tune, "apple ios color emoji font шрифт эмодзи смайлы"),

    // Layout & Backdrops
    SettingsSearchItem("layout_editor", s.interactiveLayout, SettingsRoute.LAYOUT, Icons.Rounded.OpenWith, "layout drag reorder keys раскладка порядок клавиш редактор"),
    SettingsSearchItem("bottom_keys", s.bottomKeys, SettingsRoute.LAYOUT, Icons.Rounded.OpenWith, "bottom row comma period emoji globe нижний ряд запятая точка глобус"),
    SettingsSearchItem("top_bar", s.topBar, SettingsRoute.LAYOUT, Icons.Rounded.OpenWith, "top utility bar clipboard undo redo верхняя панель кнопки буфер"),
    SettingsSearchItem("bottom_side_buttons", s.bottomSideButtonsTitle(), SettingsRoute.LAYOUT, Icons.Rounded.OpenWith, "bottom side buttons mic voice emoji hide keyboard нижние кнопки микрофон эмодзи голос"),
    SettingsSearchItem("symbols_editor", s.symbolsSection, SettingsRoute.LAYOUT, Icons.Rounded.OpenWith, "symbols 123 quick popup alt chars символы редактор знаки"),
    SettingsSearchItem("voice_input", s.voiceSectionTitle(), SettingsRoute.TYPING, Icons.Rounded.AutoAwesome, "voice dictation whisper futo mic голос диктовка микрофон модель"),
    SettingsSearchItem("border_glass_stretch", s.borderGlassStretchTitle(), SettingsRoute.APPEARANCE, Icons.Rounded.AutoAwesome, "real liquid glass transparent keys opacity blur macos clear tinted прозрачные клавиши прозрачность размытие живые обои"),
    SettingsSearchItem("key_opacity", s.keyOpacityLabel(), SettingsRoute.APPEARANCE, Icons.Rounded.Tune, "key transparency opacity alpha glass прозрачность клавиш стекло"),
    SettingsSearchItem("card_backdrop", s.cardBackdropTitle(), SettingsRoute.APPEARANCE, Icons.Rounded.Tune, "keyboard wallpaper live background photo image video gif color dim обои клавиатуры живые обои фон фото видео гиф"),
    SettingsSearchItem("glide_trail", s.glideTrailAppearanceTitle(), SettingsRoute.APPEARANCE, Icons.Rounded.Gesture, "glide trail swipe particles emoji symbols line след свайпа частицы эмодзи символы линия"),
    SettingsSearchItem("key_tap_effects", s.keyTapEffectsTitle(), SettingsRoute.APPEARANCE, Icons.Rounded.AutoAwesome, "key tap effects ripple glow liquid sparks color gradient backdrop video fade duration время затухания длительность ефекти натискання колір градієнт час згасання"),
    SettingsSearchItem("key_tap_backdrop", s.keyTapEffectBackdropTitle(), SettingsRoute.APPEARANCE, Icons.Rounded.AutoAwesome, "tap background video photo reaction ripple реакция заднего фона видео фото волна"),
    SettingsSearchItem("winter_snow", s.winterSnowTitle(), SettingsRoute.APPEARANCE, Icons.Rounded.AutoAwesome, "falling particles winter snow sakura sparks stars wind speed падающие частицы снег сакура искры звёзды ветер скорость новорічний сніг"),
    SettingsSearchItem("snowfall", s.snowfallTitle(), SettingsRoute.APPEARANCE, Icons.Rounded.AutoAwesome, "falling particles background foreground layer direction speed падающие частицы передний задний план направление скорость"),
    SettingsSearchItem("render_quality", s.renderQualityTitle(), SettingsRoute.APPEARANCE, Icons.Rounded.Tune, "render quality battery eco balanced high auto shader performance качество графики заряд батарея энергосбережение эко"),
    SettingsSearchItem("bottom_strip", s.bottomStripSectionTitle(), SettingsRoute.APPEARANCE, Icons.Rounded.OpenWith, "bottom strip backdrop wallpaper photo image video gif color нижняя область фон фото видео гиф цвет"),
    SettingsSearchItem("top_strip", s.topStripSectionTitle(), SettingsRoute.APPEARANCE, Icons.Rounded.OpenWith, "top strip backdrop wallpaper photo image video gif color верхняя область фон фото видео гиф цвет"),

    // Animations
    SettingsSearchItem("anim_preset", s.animPresetTitle, SettingsRoute.ANIMATIONS, Icons.Rounded.AutoAwesome, "animation preset off balanced fluid custom анимация пресет плавность"),
    SettingsSearchItem("anim_sym_enter", s.animSymEnter, SettingsRoute.ANIMATIONS, Icons.Rounded.AutoAwesome, "symbol layer enter wave анимация вход символы"),
    SettingsSearchItem("anim_sym_return", s.animSymReturn, SettingsRoute.ANIMATIONS, Icons.Rounded.AutoAwesome, "symbol layer return wave возврат буквы"),
    SettingsSearchItem("anim_sym_switch", s.animSymSwitch, SettingsRoute.ANIMATIONS, Icons.Rounded.AutoAwesome, "symbol switch animation переключение слоев"),
    SettingsSearchItem("anim_emoji", s.animEmojiPanel, SettingsRoute.ANIMATIONS, Icons.Rounded.AutoAwesome, "emoji panel animation scroll эмодзи панель анимация"),
    SettingsSearchItem("anim_clip", s.animClipPanel, SettingsRoute.ANIMATIONS, Icons.Rounded.AutoAwesome, "clipboard panel animation буфер обмена панель анимация"),
    SettingsSearchItem("anim_clip_del", s.animClipDelete, SettingsRoute.ANIMATIONS, Icons.Rounded.AutoAwesome, "clipboard delete swipe animation удаление свайп"),
    SettingsSearchItem("anim_popup", s.animQuickPopup, SettingsRoute.ANIMATIONS, Icons.Rounded.AutoAwesome, "quick popup animation 123 всплывающее окно"),

    // Typing
    SettingsSearchItem("typing_langs", s.typingLanguages, SettingsRoute.TYPING, Icons.Rounded.Language, "input languages english russian ukrainian qwerty йцукен языки ввода раскладки"),
    SettingsSearchItem("neural_t9", s.neuralT9Title, SettingsRoute.TYPING, Icons.Rounded.AutoAwesome, "neural t9 local model ai context download нейросеть т9 контекст скачать"),
    SettingsSearchItem("autocorrect", s.t9Autocorrect, SettingsRoute.TYPING, Icons.Rounded.Language, "autocorrect t9 spelling check автоисправление автозамена т9 орфография"),
    SettingsSearchItem("glide_typing", s.glideTyping, SettingsRoute.TYPING, Icons.Rounded.Gesture, "glide swipe typing continuous input свайп непрерывный ввод"),
    SettingsSearchItem("autocorrect_str", s.autocorrectStrength, SettingsRoute.TYPING, Icons.Rounded.Language, "autocorrect strength light balanced aggressive сила автозамены"),
    SettingsSearchItem("auto_caps", s.autoCaps, SettingsRoute.TYPING, Icons.Rounded.Language, "auto capitalization shift заглавные автокапитализация"),
    SettingsSearchItem("double_space", s.doubleSpacePeriod, SettingsRoute.TYPING, Icons.Rounded.Language, "double space period dot двойной пробел точка"),
    SettingsSearchItem("smart_punct", s.smartPunctuation, SettingsRoute.TYPING, Icons.Rounded.Language, "smart punctuation quotes dashes умная пунктуация"),
    SettingsSearchItem("smart_tap", s.smartTapZones, SettingsRoute.TYPING, Icons.Rounded.Language, "smart tap zones touch bias sacred core умные зоны нажатия точность"),
    SettingsSearchItem("suggestions_bar", s.suggestionsBar, SettingsRoute.TYPING, Icons.Rounded.Language, "suggestions candidate bar inline separate подсказки панель слов"),
    SettingsSearchItem("quick_123_delay", s.quick123PopupDelay, SettingsRoute.TYPING, Icons.Rounded.Language, "123 delay ms long press задержка символов"),
    SettingsSearchItem("alt_char_delay", s.altCharDelay, SettingsRoute.TYPING, Icons.Rounded.Language, "alt character long press delay ms задержка альт символов"),
    SettingsSearchItem("text_expander", s.textExpander, SettingsRoute.TYPING, Icons.Rounded.Language, "text expander snippets shortcuts автозамена сниппеты сокращения"),
    SettingsSearchItem("incognito", s.incognitoMode, SettingsRoute.TYPING, Icons.Rounded.Language, "incognito privacy private password инкогнито приватность пароли"),
    SettingsSearchItem("blacklist", s.searchBlacklistTitle(), SettingsRoute.TYPING, Icons.Rounded.Language, "blacklist reject word dictionary черный список слов чорний"),
    SettingsSearchItem("user_dictionary", s.userDictTitle(), SettingsRoute.TYPING, Icons.Rounded.Language, "personal dictionary learned words touch calibration reset личный словарь выученные слова калибровка сброс особистий словник"),
    SettingsSearchItem("dictionaries", s.searchDictionariesTitle(), SettingsRoute.TYPING, Icons.Rounded.Language, "dictionary download extended user words словарь загрузка личный"),
    SettingsSearchItem("instant_commit", s.instantKeyCommit, SettingsRoute.TYPING, Icons.Rounded.Language, "instant key commit down мгновенный ввод нажатие"),
    SettingsSearchItem("spacebar_label", s.spacebarLabel, SettingsRoute.TYPING, Icons.Rounded.Language, "spacebar language label пробел подпись языка"),
    SettingsSearchItem("swipe_space_lang", s.swipeSpaceLang, SettingsRoute.TYPING, Icons.Rounded.Language, "swipe spacebar switch language свайп пробел язык"),
    SettingsSearchItem("swipe_back_del", s.swipeBackspaceDelete, SettingsRoute.TYPING, Icons.Rounded.Language, "swipe backspace delete word свайп удаление слова"),
    SettingsSearchItem("swipe_down_hide", s.swipeDownHide, SettingsRoute.TYPING, Icons.Rounded.Language, "swipe down hide dismiss keyboard свайп вниз скрыть"),
    SettingsSearchItem("otp_chip", s.otpPasteChip, SettingsRoute.TYPING, Icons.Rounded.Language, "otp sensitive one time password paste chip одноразовый код пароль буфер"),
    SettingsSearchItem("number_row", s.numberRow, SettingsRoute.TYPING, Icons.Rounded.Language, "number row digits 12345 ряд цифр цифровой"),
    SettingsSearchItem("haptics", s.hapticsTitle, SettingsRoute.TYPING, Icons.Rounded.Language, "haptic vibration feedback отклик вибрация вибро"),
    SettingsSearchItem("space_hold", s.spacebarLongPressTitle, SettingsRoute.TYPING, Icons.Rounded.Language, "spacebar long press cursor scrub удержание пробела курсор"),
    SettingsSearchItem("haptic_str", s.hapticStrength, SettingsRoute.TYPING, Icons.Rounded.Language, "haptic strength light medium crisp сила отклика вибрации"),

    // Plugins
    SettingsSearchItem("plugins_glide", "glide typing swipe plugin", SettingsRoute.PLUGINS, Icons.Rounded.Extension, "glide swipe typing gesture plugin свайп жесты плагин"),
    SettingsSearchItem("plugins_langs", "language packs plugins", SettingsRoute.PLUGINS, Icons.Rounded.Extension, "language packs download slavic cjk indic плагины языки паки"),

    // About
    SettingsSearchItem("backup", backupTitle, SettingsRoute.ABOUT, Icons.Rounded.Info, "backup export import json settings restore резервная копия экспорт импорт бекап"),
    SettingsSearchItem("intro_replay", s.introReplayTitle(), SettingsRoute.ABOUT, Icons.Rounded.Info, "intro tutorial onboarding guide replay обучение повтор интро гайд"),
    SettingsSearchItem("github", s.openGithub, SettingsRoute.ABOUT, Icons.Rounded.Info, "github source code license version исходный код версия гитхаб"),
)


internal fun searchSettings(
    query: String,
    items: List<SettingsSearchItem>,
    routeTitles: Map<SettingsRoute, String>,
): List<SettingsSearchMatch> {
    val norm = query.trim().lowercase(Locale.ROOT)
    if (norm.isEmpty()) return emptyList()
    val tokens = norm.split(SHARED_WHITESPACE_REGEX).filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return emptyList()

    val results = ArrayList<SettingsSearchMatch>()
    for (item in items) {
        val titleLower = item.title.lowercase(Locale.ROOT)
        val routeTitle = routeTitles[item.route].orEmpty()
        val routeLower = routeTitle.lowercase(Locale.ROOT)
        val kwLower = item.keywords.lowercase(Locale.ROOT)
        val combined = "$titleLower $routeLower $kwLower"

        if (!tokens.all { it in combined }) continue

        var score = 0
        if (titleLower.startsWith(norm)) score += 120
        if (titleLower.contains(norm)) score += 80
        for (t in tokens) {
            when {
                titleLower.startsWith(t) -> score += 40
                titleLower.contains(" $t") -> score += 32
                titleLower.contains(t) -> score += 24
                routeLower.contains(t) -> score += 14
                kwLower.contains(" $t") || kwLower.startsWith(t) -> score += 12
                else -> score += 6
            }
        }
        results.add(SettingsSearchMatch(item = item, routeTitle = routeTitle, score = score))
    }
    return results.sortedWith(compareByDescending<SettingsSearchMatch> { it.score }.thenBy { it.item.title })
}

internal fun highlightQueryMatch(
    text: String,
    query: String,
    highlightColor: Color,
): AnnotatedString {
    val tokens = query.trim().lowercase(Locale.ROOT).split(SHARED_WHITESPACE_REGEX).filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return AnnotatedString(text)
    val lower = text.lowercase(Locale.ROOT)
    return buildAnnotatedString {
        append(text)
        for (t in tokens) {
            var start = 0
            while (start < lower.length) {
                val idx = lower.indexOf(t, startIndex = start)
                if (idx < 0) break
                addStyle(
                    style = SpanStyle(color = highlightColor, fontWeight = FontWeight.SemiBold),
                    start = idx,
                    end = idx + t.length,
                )
                start = idx + t.length
            }
        }
    }
}
