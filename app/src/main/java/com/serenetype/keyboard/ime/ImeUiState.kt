package com.serenetype.keyboard.ime

import androidx.compose.runtime.Immutable

@Immutable
internal data class ServiceImeUiState(
    val showVoiceNoModelPrompt: Boolean = false,
    val instantActiveLanguage: String? = null,
    val currentCandidates: List<String> = emptyList(),
    val isIncognitoActive: Boolean = false,
    val forceNumpad: Boolean = false,
    val isHardwareKeyboardConnected: Boolean = false,
    val isImeWindowVisible: Boolean = true,
    val inlineAutofillChips: List<InlineAutofillChip> = emptyList(),
)
