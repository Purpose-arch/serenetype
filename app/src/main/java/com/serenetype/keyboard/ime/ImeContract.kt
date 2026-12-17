package com.serenetype.keyboard.ime

import android.view.View
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.font.FontFamily
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.theme.KeyboardPalette

@Immutable
data class InlineAutofillChip(
    val id: String,
    val view: View
)

@Immutable
internal data class ImeUiState(
    val inputSessionId: Int = 0,
    val config: KeyboardConfig = KeyboardConfig(),
    val palette: KeyboardPalette,
    val shiftState: Int = 0,
    val isIncognito: Boolean = false,
    val forceNumpad: Boolean = false,
    val oneTimeSensitiveClip: String? = null,
    val clipboardHistory: List<String> = emptyList(),
    val pinnedClips: List<String> = emptyList(),
    val candidates: List<String> = emptyList(),
    val inlineAutofillChips: List<InlineAutofillChip> = emptyList(),
    val recentEmojis: List<String> = emptyList(),
    val emojiFontFamily: FontFamily = FontFamily.Default
)

internal sealed interface ImeAction {
    data class CharInput(val ch: String, val touchX: Float? = null, val touchY: Float? = null) : ImeAction
    data class TouchSample(val ch: Char, val dx: Float, val dy: Float, val keyW: Float, val keyH: Float) : ImeAction
    @Immutable
    data class KeyGeometryUpdated(val centers: Map<Char, Pair<Float, Float>>, val avgW: Float) : ImeAction
    data class EmojiCommit(val emoji: String) : ImeAction
    data object Backspace : ImeAction
    data object DeleteWord : ImeAction
    data object SwipeDeleteStart : ImeAction
    data object SwipeDeleteStep : ImeAction
    data object SwipeRestoreStep : ImeAction
    data object Space : ImeAction
    data object Enter : ImeAction
    data class MoveCursor(val delta: Int) : ImeAction
    data object HideKeyboard : ImeAction
    data object ShiftTap : ImeAction
    data class CycleLanguage(val delta: Int) : ImeAction
    data class SelectLanguage(val lang: String) : ImeAction
    data class TopAction(val actionId: String) : ImeAction
    data object Haptic : ImeAction
    data object LightHaptic : ImeAction
    data class PasteSensitiveClip(val text: String) : ImeAction
    data object DismissSensitiveClip : ImeAction
    data class PasteClip(val text: String) : ImeAction
    data class RemoveClip(val text: String) : ImeAction
    data object ClearClips : ImeAction
    data class TogglePinClip(val text: String) : ImeAction
    data class RemovePinnedClip(val text: String) : ImeAction
    data object ClearPinnedClips : ImeAction
    data class CandidateClick(val candidate: String) : ImeAction
    data object ToggleNumberRow : ImeAction
    data class SetOneHandedMode(val mode: String) : ImeAction
}
