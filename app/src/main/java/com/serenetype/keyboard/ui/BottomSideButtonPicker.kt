package com.serenetype.keyboard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.BottomSideButtonAction
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.ime.KeyboardIcons

private val CURATED_BOTTOM_SIDE_ACTIONS = listOf(
    BottomSideButtonAction.EMOJI,
    BottomSideButtonAction.VOICE,
    BottomSideButtonAction.TRANSLATE,
    BottomSideButtonAction.LANGUAGE,
    BottomSideButtonAction.CLIPBOARD,
    BottomSideButtonAction.TEXT_EDIT,
    BottomSideButtonAction.ONE_HANDED,
    BottomSideButtonAction.HIDE_KEYBOARD,
    BottomSideButtonAction.SETTINGS,
    BottomSideButtonAction.OFF,
)

@Composable
internal fun LayoutBottomSideButtonPickerTile(
    label: String,
    selected: BottomSideButtonAction,
    labelProvider: (BottomSideButtonAction) -> String,
    onSelect: (BottomSideButtonAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPicker by remember { mutableStateOf(false) }
    val selectedIcon = KeyboardIcons.bottomSideIcon(selected)
    val isActive = selected != BottomSideButtonAction.OFF
    Surface(
        onClick = { showPicker = true },
        shape = SereneTokens.InnerShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        if (isActive) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                contentAlignment = Alignment.Center
            ) {
                val tint = if (isActive) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                if (selectedIcon != null) {
                    Icon(selectedIcon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                } else {
                    Text("—", color = tint, fontWeight = FontWeight.Medium)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                AutoShrinkSingleLineText(
                    text = labelProvider(selected),
                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxFontSize = 13.sp,
                    minFontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }

    if (showPicker) {
        val s = LocalAppStrings.current
        GlassDialog(
            onDismissRequest = { showPicker = false },
            title = { Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) },
            content = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    CURATED_BOTTOM_SIDE_ACTIONS.forEachIndexed { idx, action ->
                        val isSel = action == selected
                        val icon = KeyboardIcons.bottomSideIcon(action)
                        val rowShape = expressiveShape(idx, CURATED_BOTTOM_SIDE_ACTIONS.size)
                        Surface(
                            onClick = {
                                showPicker = false
                                onSelect(action)
                            },
                            shape = rowShape,
                            color = if (isSel) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (isSel) Modifier.border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), rowShape)
                                    else Modifier
                                ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSel) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                            else MaterialTheme.colorScheme.surfaceContainer
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val tint = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    if (icon != null) {
                                        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
                                    } else {
                                        Text("—", color = tint, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                                Text(
                                    text = labelProvider(action),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSel) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (isSel) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                LiquidGlassPillButton(
                    text = s.actionCancel,
                    onClick = { showPicker = false },
                    compact = true,
                )
            }
        )
    }
}
