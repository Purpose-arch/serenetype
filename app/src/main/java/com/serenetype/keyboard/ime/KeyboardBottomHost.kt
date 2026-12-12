package com.serenetype.keyboard.ime

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.data.BottomSideButtonAction
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.voice.VoiceEngineState

internal fun dispatchKeyboardTopAction(
    actId: String,
    layer: KeyboardLayer,
    isEmojiSearchActive: Boolean,
    isClipboardSearchActive: Boolean,
    onSetEmojiSearch: (Boolean, String) -> Unit,
    onSetClipboardSearch: (Boolean, String) -> Unit,
    onSwitchLayer: (KeyboardLayer) -> Unit,
    onTriggerVoiceInput: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleOneHanded: () -> Unit,
    onTopAction: (String) -> Unit,
    onHaptic: () -> Unit,
    onLightHaptic: () -> Unit,
) {
    when (actId) {
        "EMOJI" -> {
            onHaptic()
            onSetEmojiSearch(false, "")
            onSetClipboardSearch(false, "")
            onSwitchLayer(if (layer == KeyboardLayer.EMOJI) KeyboardLayer.LETTERS else KeyboardLayer.EMOJI)
        }
        "CLIPBOARD" -> {
            onHaptic()
            onSetEmojiSearch(false, "")
            onSetClipboardSearch(false, "")
            onSwitchLayer(if (layer == KeyboardLayer.CLIPBOARD) KeyboardLayer.LETTERS else KeyboardLayer.CLIPBOARD)
        }
        "TEXT_EDIT" -> {
            onHaptic()
            onSetEmojiSearch(false, "")
            onSetClipboardSearch(false, "")
            onSwitchLayer(if (layer == KeyboardLayer.TEXT_EDIT) KeyboardLayer.LETTERS else KeyboardLayer.TEXT_EDIT)
        }
        "NUMPAD" -> {
            onHaptic()
            onSetEmojiSearch(false, "")
            onSetClipboardSearch(false, "")
            onSwitchLayer(if (layer == KeyboardLayer.NUMPAD) KeyboardLayer.LETTERS else KeyboardLayer.NUMPAD)
        }
        "VOICE" -> {
            onLightHaptic()
            onTriggerVoiceInput()
        }
        "SETTINGS" -> {
            onHaptic()
            onOpenSettings()
        }
        "ONE_HANDED" -> {
            onHaptic()
            onToggleOneHanded()
        }
        else -> onTopAction(actId)
    }
}

@Composable
internal fun KeyboardBottomHost(
    showBottomStrip: Boolean,
    isFloating: Boolean,
    isFloatingDraggingLocal: Boolean,
    dragOffsetYDp: Float,
    floatingBottomRestDp: Float,
    effectiveConfig: KeyboardConfig,
    livePalette: KeyboardPalette,
    effectiveBottomDp: Dp,
    voiceEngineState: VoiceEngineState,
    layer: KeyboardLayer,
    onSetEmojiSearch: (Boolean, String) -> Unit,
    onSetClipboardSearch: (Boolean, String) -> Unit,
    onSwitchLayer: (KeyboardLayer) -> Unit,
    onCycleLanguage: (Int) -> Unit,
    onTriggerVoiceInput: () -> Unit,
    onTopAction: (String) -> Unit,
    onHideKeyboard: () -> Unit,
    onOpenSettings: () -> Unit,
    onHaptic: () -> Unit,
    onLightHaptic: () -> Unit,
) {
    if (showBottomStrip) {
        BottomSideButtonsBar(
            config = effectiveConfig,
            palette = livePalette,
            heightDp = effectiveBottomDp,
            voiceEngineState = voiceEngineState,
            onAction = { action ->
                when (action) {
                    BottomSideButtonAction.EMOJI -> {
                        onHaptic()
                        onSetEmojiSearch(false, "")
                        onSetClipboardSearch(false, "")
                        onSwitchLayer(if (layer == KeyboardLayer.EMOJI) KeyboardLayer.LETTERS else KeyboardLayer.EMOJI)
                    }
                    BottomSideButtonAction.LANGUAGE -> onCycleLanguage(1)
                    BottomSideButtonAction.VOICE -> {
                        onLightHaptic()
                        onTriggerVoiceInput()
                    }
                    BottomSideButtonAction.CLIPBOARD -> {
                        onHaptic()
                        onSetEmojiSearch(false, "")
                        onSetClipboardSearch(false, "")
                        onSwitchLayer(if (layer == KeyboardLayer.CLIPBOARD) KeyboardLayer.LETTERS else KeyboardLayer.CLIPBOARD)
                    }
                    BottomSideButtonAction.SEARCH_PASTE -> {
                        onHaptic()
                        onTopAction("PASTE")
                    }
                    BottomSideButtonAction.HIDE_KEYBOARD -> {
                        onHaptic()
                        onHideKeyboard()
                    }
                    BottomSideButtonAction.SETTINGS -> {
                        onHaptic()
                        onOpenSettings()
                    }
                    BottomSideButtonAction.OFF -> Unit
                }
            }
        )
    } else if (isFloating) {
        FloatingDockOverlay(
            visible = isFloatingDraggingLocal,
            inDock = dragOffsetYDp <= FLOATING_DOCK_SNAP_THRESHOLD_DP,
            heightDp = floatingBottomRestDp.dp,
            palette = livePalette,
        )
    }
}
