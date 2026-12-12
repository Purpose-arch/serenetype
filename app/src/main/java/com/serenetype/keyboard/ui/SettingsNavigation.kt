package com.serenetype.keyboard.ui

import com.serenetype.keyboard.R
import java.util.Locale
import kotlin.math.round

internal enum class SettingsRoute(val titleRes: Int) {
    HOME(R.string.route_home),
    THEMES(R.string.route_themes),
    APPEARANCE(R.string.route_appearance),
    LAYOUT(R.string.route_layout),
    ANIMATIONS(R.string.route_animations),
    TYPING(R.string.route_typing),
    PLUGINS(R.string.route_plugins),
    ABOUT(R.string.route_about),
}

internal fun formatCleanFloat(v: Float): String {
    val rounded = round(v * 10f) / 10f
    return if (rounded == rounded.toInt().toFloat()) {
        rounded.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", rounded)
    }
}
