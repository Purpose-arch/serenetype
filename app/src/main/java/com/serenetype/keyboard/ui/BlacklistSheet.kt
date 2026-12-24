package com.serenetype.keyboard.ui

import java.util.Locale
import com.serenetype.keyboard.data.*

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.theme.SereneMotion

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun BlacklistSheet(
    words: Set<String>,
    onDismiss: () -> Unit,
    onAddWord: (String) -> Unit,
    onRemoveWord: (String) -> Unit,
    onClearAll: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val s = LocalAppStrings.current
    var input by remember { mutableStateOf("") }
    val sortedWords = remember(words) { words.sorted() }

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
                    Text(s.wordBlacklistCount.replace(" (%d)", "").trim(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        s.blacklistSubtitle,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (sortedWords.isNotEmpty()) {
                    LiquidGlassPillButton(
                        text = s.actionClearAll,
                        onClick = onClearAll,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassTextField(
                    value = input,
                    onValueChange = { raw -> input = raw.filter { !it.isWhitespace() } },
                    placeholder = s.blacklistWordLabel,
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    enabled = input.trim().isNotEmpty(),
                    onClick = {
                        val cleaned = input.trim().lowercase(Locale.ROOT)
                        if (cleaned.isNotEmpty()) {
                            onAddWord(cleaned)
                            input = ""
                        }
                    },
                    shape = SereneTokens.InnerShape
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = s.actionAdd, modifier = Modifier.size(18.dp))
                }
            }

            AnimatedContent(
                targetState = sortedWords.isEmpty(),
                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(110)) },
                label = "BlacklistEmptyTransition"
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
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(s.blacklistEmpty, fontWeight = FontWeight.Medium)
                            Text(
                                "add typos or unwanted words to hide them from t9",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(SereneMotion.AppleResize),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        sortedWords.forEach { w ->
                            InputChip(
                                selected = false,
                                onClick = { onRemoveWord(w) },
                                label = { Text(w) },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { onRemoveWord(w) },
                                        modifier = Modifier.size(18.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = s.actionRemove,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                },
                                shape = SereneTokens.InnerShape
                            )
                        }
                    }
                }
            }
        }
    }
}
