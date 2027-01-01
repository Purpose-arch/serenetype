package com.serenetype.keyboard.nlp

import android.text.InputType
import android.view.inputmethod.EditorInfo
import com.serenetype.keyboard.data.AutocorrectMode
import java.util.Locale

/**
 * Adjusts effective autocorrect aggressiveness based on the target app and editor input type.
 * Never turns autocorrect ON if the user disabled it, and softens aggressive rewrites in
 * terminals, code editors, browsers, and search/filter fields.
 */
object AppAutocorrectProfile {

    private val LENIENT_PACKAGE_HINTS = listOf(
        "termux", "terminal", "console", "ssh", "juicessh", "connectbot",
        "code", "acode", "spck", "droidedit", "quickedit", "vim", "emacs",
        "github", "gitlab", "chrome", "firefox", "brave", "opera", "edge",
        "yandex.browser", "browser", "search", "googlequicksearchbox",
    )

    private val CASUAL_CHAT_HINTS = listOf(
        "telegram", "whatsapp", "viber", "signal", "discord", "slack",
        "vkontakte", "vk.", "instagram", "twitter", "x.com", "threads",
        "messaging", "sms", "mms", "chats",
    )

    fun resolveEffectiveMode(
        configuredMode: AutocorrectMode,
        editorInfo: EditorInfo?,
    ): AutocorrectMode {
        if (configuredMode == AutocorrectMode.LIGHT) return AutocorrectMode.LIGHT
        if (editorInfo == null) return configuredMode

        val variation = editorInfo.inputType and InputType.TYPE_MASK_VARIATION
        if (variation == InputType.TYPE_TEXT_VARIATION_FILTER ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT && isLenientPackage(editorInfo.packageName)
        ) {
            return AutocorrectMode.LIGHT
        }

        val pkg = editorInfo.packageName?.lowercase(Locale.ROOT).orEmpty()
        if (isLenientPackage(pkg)) {
            return AutocorrectMode.LIGHT
        }
        if (variation == InputType.TYPE_TEXT_VARIATION_SHORT_MESSAGE ||
            CASUAL_CHAT_HINTS.any { it in pkg }
        ) {
            return configuredMode
        }
        return configuredMode
    }

    private fun isLenientPackage(pkgRaw: String?): Boolean {
        if (pkgRaw.isNullOrBlank()) return false
        val pkg = pkgRaw.lowercase(Locale.ROOT)
        return LENIENT_PACKAGE_HINTS.any { it in pkg }
    }
}
