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
import java.util.concurrent.ConcurrentHashMap

internal object AppLocaleManager {
    const val SYSTEM_CODE = "system"
    const val FALLBACK_CODE = "en"

    private val APP_LANGUAGES = listOf("en", "ru", "uk")
    private val APP_LANGUAGE_SET = APP_LANGUAGES.toSet()
    private val localizedContextCache = ConcurrentHashMap<String, Context>()

    fun supportedCodes(): List<String> = APP_LANGUAGES

    fun resolveCode(selected: String): String {
        if (selected != SYSTEM_CODE && selected in APP_LANGUAGE_SET) return selected
        val sys = Locale.getDefault().language.lowercase(Locale.ROOT)
        return if (sys in APP_LANGUAGE_SET) sys else FALLBACK_CODE
    }

    fun localizedContext(base: Context, resolvedCode: String): Context {
        val appBase = base.applicationContext ?: base
        val cacheKey = "${appBase.hashCode()}:$resolvedCode"
        return localizedContextCache.getOrPut(cacheKey) {
            val locale = Locale.forLanguageTag(resolvedCode)
            val config = Configuration(appBase.resources.configuration).apply {
                setLocale(locale)
            }
            appBase.createConfigurationContext(config)
        }
    }

    fun displayNameFor(code: String, strings: AppStrings): String {
        if (code == SYSTEM_CODE) return strings.langSystem
        return strings.languageDisplayName(code)
    }
}

internal val LocalAppStrings = staticCompositionLocalOf { AppStrings.EN }

// Holds an application-scoped configuration Context created via AppLocaleManager.localizedContext.
@SuppressLint("StaticFieldLeak")
internal val LocalLocalizedContext = staticCompositionLocalOf<Context?> { null }

@Composable
internal fun appStringRes(@StringRes id: Int, vararg formatArgs: Any): String {
    val ctx = LocalLocalizedContext.current ?: LocalContext.current
    return remember(ctx, id, *formatArgs) {
        if (formatArgs.isEmpty()) ctx.getString(id) else ctx.getString(id, *formatArgs)
    }
}
