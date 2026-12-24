package com.serenetype.keyboard.ui
import com.serenetype.keyboard.data.*

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.TextSnippet
import com.serenetype.keyboard.theme.SereneMotion

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextExpanderSheet(
    snippets: List<TextSnippet>,
    onDismiss: () -> Unit,
    onSaveSnippet: (TextSnippet) -> Unit,
    onDeleteSnippet: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val s = LocalAppStrings.current
    var editing by remember { mutableStateOf<TextSnippet?>(null) }
    var showForm by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { GlassSheetDragHandle() },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = SereneTokens.RadiusOuter, topEnd = SereneTokens.RadiusOuter)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(s.textExpander, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(s.expanderSubtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FilledTonalIconButton(
                    onClick = {
                        editing = null
                        showForm = true
                    }
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = s.actionAdd)
                }
            }

            AnimatedContent(
                targetState = snippets.isEmpty(),
                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(110)) },
                label = "SnippetEmptyTransition"
            ) { isEmpty ->
            if (isEmpty) {
                Surface(
                    shape = SereneTokens.InnerShape,
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(s.expanderEmpty, fontWeight = FontWeight.Medium)
                        Text(
                            "add a trigger like \"omw\" → \"on my way\"",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilledTonalIconButton(
                            onClick = {
                                editing = null
                                showForm = true
                            }
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = s.expanderAddSnippet)
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.animateContentSize(SereneMotion.AppleResize),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    snippets.forEachIndexed { idx, item ->
                        Surface(
                            shape = expressiveShape(idx, snippets.size, SereneTokens.RadiusInner),
                            color = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        editing = item
                                        showForm = true
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(item.trigger, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                                        Box(
                                            modifier = Modifier
                                                .clip(SereneTokens.SmallShape)
                                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = if (item.requireSpace) s.expanderOnSpace else s.expanderInstant,
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        text = item.expansion,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row {
                                    IconButton(onClick = {
                                        editing = item
                                        showForm = true
                                    }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = s.actionEdit, modifier = Modifier.size(19.dp))
                                    }
                                    IconButton(onClick = { onDeleteSnippet(item.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = s.actionDelete, modifier = Modifier.size(19.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }

    if (showForm) {
        var trigger by remember(editing) { mutableStateOf(editing?.trigger ?: "") }
        var expansion by remember(editing) { mutableStateOf(editing?.expansion ?: "") }
        var requireSpace by remember(editing) { mutableStateOf(editing?.requireSpace ?: false) }

        GlassDialog(
            onDismissRequest = { showForm = false },
            title = { Text(if (editing == null) s.expanderNewSnippet else s.expanderEditSnippet, fontWeight = FontWeight.SemiBold) },
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassTextField(
                        value = trigger,
                        onValueChange = { trigger = it.filter { ch -> !ch.isWhitespace() } },
                        label = s.expanderTriggerLabel,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    GlassTextField(
                        value = expansion,
                        onValueChange = { expansion = it },
                        label = s.expanderExpansionLabel,
                        singleLine = false,
                        minLines = 2,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { requireSpace = !requireSpace }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.expanderRequireSpace, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text(
                                text = if (requireSpace) s.expanderAfterSpaceSub else s.expanderImmediateSub,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LiquidGlassSwitch(checked = requireSpace, onCheckedChange = { requireSpace = it })
                    }
                }
            },
            dismissButton = {
                LiquidGlassPillButton(
                    text = s.actionCancel,
                    onClick = { showForm = false },
                )
            },
            confirmButton = {
                LiquidGlassPillButton(
                    text = s.actionSave,
                    enabled = trigger.isNotBlank() && expansion.isNotBlank(),
                    onClick = {
                        onSaveSnippet(
                            TextSnippet(
                                id = editing?.id ?: "snip_${System.currentTimeMillis()}",
                                trigger = trigger.trim(),
                                expansion = expansion,
                                requireSpace = requireSpace
                            )
                        )
                        showForm = false
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = SereneTokens.SmallShape,
                )
            }
        )
    }
}
