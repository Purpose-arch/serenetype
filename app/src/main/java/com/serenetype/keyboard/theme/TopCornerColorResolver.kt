package com.serenetype.keyboard.theme

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.util.TypedValue
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Resolves the background color of the target app's window edge right above the keyboard
 * for contexts where transparent IME top corners cannot show underlying app content
 * (e.g. adjustResize, fullscreen/extract mode, or opaque system windows).
 *
 * Note: Android's IME sandbox does not permit reading arbitrary screen pixels from other apps
 * without MediaProjection; resolving the target package's window/background theme attribute
 * (with Material You / system dark-light fallback) provides a zero-permission match.
 */
object TopCornerColorResolver {

    private val edgeColorCache = HashMap<Long, Color>()

    private val OPAQUE_CORNER_PACKAGES = setOf(
        "com.android.settings",
        "com.google.android.dialer",
        "com.android.dialer",
        "com.google.android.calculator",
        "com.android.calculator2",
        "com.termux",
        "com.android.vending",
    )

    fun shouldFillTopCorners(
        context: Context,
        editorPackageName: String?,
        isFullscreenMode: Boolean,
        isFloatingMode: Boolean,
        topStripEnabled: Boolean,
    ): Boolean {
        if (isFloatingMode || topStripEnabled) return false
        if (isFullscreenMode) return true
        if (editorPackageName == context.packageName) return true
        if (editorPackageName != null && editorPackageName in OPAQUE_CORNER_PACKAGES) return true
        return false
    }

    fun resolveAppEdgeColor(
        context: Context,
        editorPackageName: String?,
        isSystemDark: Boolean,
    ): Color {
        val cacheKey = ((editorPackageName?.hashCode() ?: 0).toLong() shl 1) or (if (isSystemDark) 1L else 0L)
        edgeColorCache[cacheKey]?.let { return it }
        val result = if (!editorPackageName.isNullOrBlank()) {
            resolvePackageWindowBg(context, editorPackageName, isSystemDark)
        } else {
            null
        } ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val scheme = if (isSystemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            scheme.background
        } else {
            if (isSystemDark) Color(0xFF121212) else Color(0xFFFFFFFF)
        }
        if (edgeColorCache.size > 64) edgeColorCache.clear()
        edgeColorCache[cacheKey] = result
        return result
    }

    private fun resolvePackageWindowBg(
        context: Context,
        packageName: String,
        isSystemDark: Boolean,
    ): Color? = runCatching {
        val pkgCtx = context.createPackageContext(packageName, Context.CONTEXT_RESTRICTED)
        val nightFlag = if (isSystemDark) {
            Configuration.UI_MODE_NIGHT_YES
        } else {
            Configuration.UI_MODE_NIGHT_NO
        }
        val cfg = Configuration(pkgCtx.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or nightFlag
        }
        val themedCtx = pkgCtx.createConfigurationContext(cfg)
        val appInfo = context.packageManager.getApplicationInfo(packageName, 0)
        if (appInfo.theme != 0) {
            themedCtx.setTheme(appInfo.theme)
        }
        val tv = TypedValue()
        val theme = themedCtx.theme
        if (theme.resolveAttribute(android.R.attr.windowBackground, tv, true) && tv.type in TypedValue.TYPE_FIRST_COLOR_INT..TypedValue.TYPE_LAST_COLOR_INT) {
            return@runCatching Color(tv.data)
        }
        if (theme.resolveAttribute(android.R.attr.colorBackground, tv, true) && tv.type in TypedValue.TYPE_FIRST_COLOR_INT..TypedValue.TYPE_LAST_COLOR_INT) {
            return@runCatching Color(tv.data)
        }
        null
    }.getOrNull()
}
