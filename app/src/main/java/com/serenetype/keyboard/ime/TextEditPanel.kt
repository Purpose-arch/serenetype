package com.serenetype.keyboard.ime

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.theme.KeyboardPalette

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
                label = "Select",
                active = selectMode,
                palette = palette,
                modifier = Modifier.weight(1.2f).fillMaxHeight(),
                onClick = { selectMode = !selectMode }
            )
            EditTextButton("Word ←", palette, Modifier.weight(1f).fillMaxHeight()) {
                onCommand(TextEditCommand.WORD_LEFT, selectMode)
            }
            EditTextButton("Word →", palette, Modifier.weight(1f).fillMaxHeight()) {
                onCommand(TextEditCommand.WORD_RIGHT, selectMode)
            }
            EditTextButton("Home", palette, Modifier.weight(0.85f).fillMaxHeight()) {
                onCommand(TextEditCommand.HOME, selectMode)
            }
            EditTextButton("End", palette, Modifier.weight(0.85f).fillMaxHeight()) {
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
                    EditTextButton("All", palette, Modifier.weight(1f).fillMaxHeight()) {
                        onCommand(TextEditCommand.SELECT_ALL, false)
                    }
                    EditTextButton("Copy", palette, Modifier.weight(1f).fillMaxHeight()) {
                        onCommand(TextEditCommand.COPY, false)
                    }
                }
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    EditTextButton("Cut", palette, Modifier.weight(1f).fillMaxHeight()) {
                        onCommand(TextEditCommand.CUT, false)
                    }
                    EditTextButton("Paste", palette, Modifier.weight(1f).fillMaxHeight()) {
                        onCommand(TextEditCommand.PASTE, false)
                    }
                }
            }

            // Center: Cross D-Pad
            Column(
                modifier = Modifier.weight(1.35f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(vGap)
            ) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    Spacer(Modifier.weight(1f))
                    EditIconButton(Icons.Rounded.KeyboardArrowUp, "Up", palette, Modifier.weight(1f).fillMaxHeight()) {
                        onCommand(TextEditCommand.UP, selectMode)
                    }
                    Spacer(Modifier.weight(1f))
                }
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    EditIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Left", palette, Modifier.weight(1f).fillMaxHeight()) {
                        onCommand(TextEditCommand.LEFT, selectMode)
                    }
                    EditIconButton(Icons.Rounded.KeyboardArrowDown, "Down", palette, Modifier.weight(1f).fillMaxHeight()) {
                        onCommand(TextEditCommand.DOWN, selectMode)
                    }
                    EditIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Right", palette, Modifier.weight(1f).fillMaxHeight()) {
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
                    EditIconButton(Icons.AutoMirrored.Rounded.Undo, "Undo", palette, Modifier.weight(1f).fillMaxHeight()) {
                        onCommand(TextEditCommand.UNDO, false)
                    }
                    EditIconButton(Icons.AutoMirrored.Rounded.Redo, "Redo", palette, Modifier.weight(1f).fillMaxHeight()) {
                        onCommand(TextEditCommand.REDO, false)
                    }
                }
                EditIconButton(KeyboardIcons.Backspace, "Backspace", palette, Modifier.weight(1f).fillMaxWidth()) {
                    onCommand(TextEditCommand.BACKSPACE, false)
                }
            }
        }

        // Bottom row: Back to ABC
        Row(
            modifier = Modifier.fillMaxWidth().weight(0.85f),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            EditToggleButton(
                label = "ABC",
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
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(palette.keyBackground)
            .border(0.75.dp, palette.keyBorder, shape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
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
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(palette.funcKeyBackground)
            .border(0.75.dp, palette.keyBorder, shape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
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
