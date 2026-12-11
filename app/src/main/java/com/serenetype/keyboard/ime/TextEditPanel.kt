package com.serenetype.keyboard.ime

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.editAllLabel
import com.serenetype.keyboard.data.editCopyLabel
import com.serenetype.keyboard.data.editCutLabel
import com.serenetype.keyboard.data.editEndLabel
import com.serenetype.keyboard.data.editHomeLabel
import com.serenetype.keyboard.data.editPasteLabel
import com.serenetype.keyboard.data.editSelectLabel
import com.serenetype.keyboard.data.editWordLeftLabel
import com.serenetype.keyboard.data.editWordRightLabel
import com.serenetype.keyboard.theme.KeyboardPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class TextEditCommand {
    UP, DOWN, LEFT, RIGHT,
    WORD_LEFT, WORD_RIGHT,
    HOME, END,
    SELECT_ALL, COPY, CUT, PASTE, UNDO, REDO, BACKSPACE
}

@Composable
internal fun TextEditPanel(
    config: KeyboardConfig,
    palette: KeyboardPalette,
    onCommand: (TextEditCommand, Boolean) -> Unit,
    onBackToLetters: () -> Unit
) {
    val s = LocalAppStrings.current
    var selectMode by remember { mutableStateOf(false) }
    val rowCount = if (config.showNumberRow) 5 else 4
    val totalHeight = (config.keyHeightDp * rowCount + config.verticalGapDp * (rowCount - 1)).dp
    val gap = config.horizontalGapDp.dp
    val vGap = config.verticalGapDp.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(totalHeight)
            .padding(horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(vGap)
    ) {
        // Row 1: Select toggle + Word Left/Right + Home/End
        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            EditToggleButton(
                label = s.editSelectLabel(),
                active = selectMode,
                palette = palette,
                modifier = Modifier.weight(1.2f).fillMaxHeight(),
                onClick = { selectMode = !selectMode }
            )
            EditTextButton(s.editWordLeftLabel(), palette, Modifier.weight(1f).fillMaxHeight(), repeatable = true) {
                onCommand(TextEditCommand.WORD_LEFT, selectMode)
            }
            EditTextButton(s.editWordRightLabel(), palette, Modifier.weight(1f).fillMaxHeight(), repeatable = true) {
                onCommand(TextEditCommand.WORD_RIGHT, selectMode)
            }
            EditTextButton(s.editHomeLabel(), palette, Modifier.weight(0.85f).fillMaxHeight()) {
                onCommand(TextEditCommand.HOME, selectMode)
            }
            EditTextButton(s.editEndLabel(), palette, Modifier.weight(0.85f).fillMaxHeight()) {
                onCommand(TextEditCommand.END, selectMode)
            }
        }

        // Rows 2-3: D-Pad + Clipboard/Undo actions
        Row(
            modifier = Modifier.fillMaxWidth().weight(2.1f),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            // Left: Select All / Copy / Cut / Paste
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(vGap)
            ) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    EditTextButton(s.editAllLabel(), palette, Modifier.weight(1f).fillMaxHeight()) {
                        onCommand(TextEditCommand.SELECT_ALL, false)
                    }
                    EditTextButton(s.editCopyLabel(), palette, Modifier.weight(1f).fillMaxHeight()) {
                        onCommand(TextEditCommand.COPY, false)
                    }
                }
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    EditTextButton(s.editCutLabel(), palette, Modifier.weight(1f).fillMaxHeight()) {
                        onCommand(TextEditCommand.CUT, false)
                    }
                    EditTextButton(s.editPasteLabel(), palette, Modifier.weight(1f).fillMaxHeight()) {
                        onCommand(TextEditCommand.PASTE, false)
                    }
                }
            }

            // Center: Cross D-Pad (with hold-to-repeat)
            Column(
                modifier = Modifier.weight(1.35f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(vGap)
            ) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    Spacer(Modifier.weight(1f))
                    EditIconButton(Icons.Rounded.KeyboardArrowUp, "up", palette, Modifier.weight(1f).fillMaxHeight(), repeatable = true) {
                        onCommand(TextEditCommand.UP, selectMode)
                    }
                    Spacer(Modifier.weight(1f))
                }
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    EditIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "left", palette, Modifier.weight(1f).fillMaxHeight(), repeatable = true) {
                        onCommand(TextEditCommand.LEFT, selectMode)
                    }
                    EditIconButton(Icons.Rounded.KeyboardArrowDown, "down", palette, Modifier.weight(1f).fillMaxHeight(), repeatable = true) {
                        onCommand(TextEditCommand.DOWN, selectMode)
                    }
                    EditIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "right", palette, Modifier.weight(1f).fillMaxHeight(), repeatable = true) {
                        onCommand(TextEditCommand.RIGHT, selectMode)
                    }
                }
            }

            // Right: Undo / Redo / Backspace
            Column(
                modifier = Modifier.weight(0.75f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(vGap)
            ) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    EditIconButton(Icons.AutoMirrored.Rounded.Undo, "undo", palette, Modifier.weight(1f).fillMaxHeight()) {
                        onCommand(TextEditCommand.UNDO, false)
                    }
                    EditIconButton(Icons.AutoMirrored.Rounded.Redo, "redo", palette, Modifier.weight(1f).fillMaxHeight()) {
                        onCommand(TextEditCommand.REDO, false)
                    }
                }
                EditIconButton(KeyboardIcons.Backspace, "backspace", palette, Modifier.weight(1f).fillMaxWidth(), repeatable = true) {
                    onCommand(TextEditCommand.BACKSPACE, false)
                }
            }
        }

        // Bottom row: Back to abc
        Row(
            modifier = Modifier.fillMaxWidth().weight(0.85f),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            EditToggleButton(
                label = "abc",
                active = true,
                palette = palette,
                modifier = Modifier.fillMaxSize(),
                onClick = onBackToLetters
            )
        }
    }
}

@Composable
private fun EditTextButton(
    label: String,
    palette: KeyboardPalette,
    modifier: Modifier,
    repeatable: Boolean = false,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    val latestOnClick by rememberUpdatedState(onClick)
    val scope = rememberCoroutineScope()
    var isPressed by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        targetValue = if (isPressed) palette.keyPressedBackground else palette.keyBackground,
        animationSpec = tween(70),
        label = "EditTextBtnBg"
    )
    val inputModifier = if (repeatable) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                isPressed = true
                latestOnClick()
                val repeatJob = scope.launch {
                    delay(360L)
                    while (true) {
                        latestOnClick()
                        delay(52L)
                    }
                }
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) break
                        val pos = change.position
                        if (pos.x !in -16f..(size.width + 16f) || pos.y !in -16f..(size.height + 16f)) break
                    }
                } finally {
                    repeatJob.cancel()
                    isPressed = false
                }
            }
        }
    } else {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = { latestOnClick() }
        )
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(0.75.dp, palette.keyBorder, shape)
            .then(inputModifier),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = palette.keyText,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun EditIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    palette: KeyboardPalette,
    modifier: Modifier,
    repeatable: Boolean = false,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    val latestOnClick by rememberUpdatedState(onClick)
    val scope = rememberCoroutineScope()
    var isPressed by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        targetValue = if (isPressed) palette.funcKeyPressedBackground else palette.funcKeyBackground,
        animationSpec = tween(70),
        label = "EditIconBtnBg"
    )
    val inputModifier = if (repeatable) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                isPressed = true
                latestOnClick()
                val repeatJob = scope.launch {
                    delay(360L)
                    while (true) {
                        latestOnClick()
                        delay(52L)
                    }
                }
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) break
                        val pos = change.position
                        if (pos.x !in -16f..(size.width + 16f) || pos.y !in -16f..(size.height + 16f)) break
                    }
                } finally {
                    repeatJob.cancel()
                    isPressed = false
                }
            }
        }
    } else {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = { latestOnClick() }
        )
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(0.75.dp, palette.keyBorder, shape)
            .then(inputModifier),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = desc,
            tint = palette.keyText,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun EditToggleButton(
    label: String,
    active: Boolean,
    palette: KeyboardPalette,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    val bg by animateColorAsState(
        targetValue = if (active) palette.accent else palette.funcKeyBackground,
        animationSpec = tween(120),
        label = "EditToggleBg"
    )
    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(0.75.dp, palette.keyBorder, shape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (active) palette.accentText else palette.keyText,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}
