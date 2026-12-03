package com.serenetype.keyboard.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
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
