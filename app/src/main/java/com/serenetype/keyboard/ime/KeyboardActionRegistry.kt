package com.serenetype.keyboard.ime

import androidx.compose.runtime.Immutable

/**
 * Unified registry of metadata and animation capabilities for keyboard utility actions
 * shared by `TopUtilityBar`, `BottomSideIconButton`, `EnterQuickActionsOverlay`, and `TextEditPanel`.
 */
@Immutable
internal data class KeyboardActionSpec(
    val id: String,
    val supportsTranslateFeedback: Boolean = false,
    val supportsCopyGhost: Boolean = false,
    val supportsPastePour: Boolean = false,
    val supportsClipboardVacuum: Boolean = false,
    val supportsConfirm: Boolean = false,
    val supportsPulse: Boolean = false,
    val isIncognitoSafe: Boolean = true,
)

internal object KeyboardActionRegistry {
    val DEFAULT_ENTER_QUICK_ACTIONS: List<String> = listOf(
        "TRANSLATE",
        "CLIPBOARD",
        "COPY",
        "PASTE",
        "SELECT_ALL",
        "TEXT_EDIT",
    )

    private val specs: Map<String, KeyboardActionSpec> = listOf(
        KeyboardActionSpec(id = "TRANSLATE", supportsTranslateFeedback = true),
        KeyboardActionSpec(id = "COPY", supportsCopyGhost = true, supportsConfirm = true),
        KeyboardActionSpec(id = "CUT", supportsCopyGhost = true, supportsConfirm = true),
        KeyboardActionSpec(id = "PASTE", supportsPastePour = true, supportsConfirm = true),
        KeyboardActionSpec(id = "CLIPBOARD", supportsClipboardVacuum = true, isIncognitoSafe = true),
        KeyboardActionSpec(id = "UNDO", supportsPulse = true),
        KeyboardActionSpec(id = "REDO", supportsPulse = true),
        KeyboardActionSpec(id = "SELECT_ALL", supportsPulse = true),
        KeyboardActionSpec(id = "EMOJI"),
        KeyboardActionSpec(id = "TEXT_EDIT"),
        KeyboardActionSpec(id = "SETTINGS"),
        KeyboardActionSpec(id = "VOICE"),
        KeyboardActionSpec(id = "ONE_HANDED"),
        KeyboardActionSpec(id = "FLOATING"),
        KeyboardActionSpec(id = "SPLIT"),
        KeyboardActionSpec(id = "HIDE"),
        KeyboardActionSpec(id = "LANGUAGE"),
        KeyboardActionSpec(id = "NUM_ROW"),
        KeyboardActionSpec(id = "OFF"),
    ).associateBy { it.id }

    fun specFor(actionId: String): KeyboardActionSpec =
        specs[actionId] ?: KeyboardActionSpec(id = actionId)

    fun isIncognitoSafe(actionId: String): Boolean = specFor(actionId).isIncognitoSafe
}
