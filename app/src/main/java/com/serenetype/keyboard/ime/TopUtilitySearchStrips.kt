package com.serenetype.keyboard.ime

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.clipEmptyLabel
import com.serenetype.keyboard.data.clipSearchHint
import com.serenetype.keyboard.data.topBarCloseSearchDesc
import com.serenetype.keyboard.data.topBarDismissDesc
import com.serenetype.keyboard.data.topBarPastePasswordLabel
import com.serenetype.keyboard.data.topBarSearchLabel
import com.serenetype.keyboard.data.topBarSensitiveDesc
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.SereneMotion

@Composable
internal fun OneTimeSensitivePasteChip(
    palette: KeyboardPalette,
    showBorder: Boolean,
    onPaste: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    animEnabled: Boolean = true,
) {
    val chipInteraction = remember { MutableInteractionSource() }
    val chipPressed by chipInteraction.collectIsPressedAsState()
    val chipScale by animateFloatAsState(
        targetValue = if (chipPressed) 0.97f else 1f,
        animationSpec = if (animEnabled) SereneMotion.PressSpring else tween(0),
        label = "SensitiveChipScale"
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .graphicsLayer { scaleX = chipScale; scaleY = chipScale }
            .sereneGlassSurface(
                shape = CircleShape,
                backgroundColor = palette.funcKeyBackground,
                palette = palette,
                showBorder = showBorder,
                isPressed = chipPressed
            )
            .clickable(interactionSource = chipInteraction, indication = null, onClick = onPaste)
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = LocalAppStrings.current.topBarSensitiveDesc(),
            tint = palette.accent,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = LocalAppStrings.current.topBarPastePasswordLabel(),
            color = palette.keyText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
            maxLines = 1
        )
        val closeInteraction = remember { MutableInteractionSource() }
        val closePressed by closeInteraction.collectIsPressedAsState()
        val closeScale by animateFloatAsState(
            targetValue = if (closePressed) 0.88f else 1f,
            animationSpec = if (animEnabled) SereneMotion.PressSpring else tween(0),
            label = "SensitiveCloseScale"
        )
        Box(
            modifier = Modifier
                .size(28.dp)
                .graphicsLayer { scaleX = closeScale; scaleY = closeScale }
                .clickable(interactionSource = closeInteraction, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(palette.keyBackground.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = LocalAppStrings.current.topBarDismissDesc(),
                    tint = palette.secondaryText,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun EmojiSearchBarStrip(
    query: String,
    results: List<String>,
    emojiFontFamily: FontFamily,
    palette: KeyboardPalette,
    showBorder: Boolean,
    onSelectEmoji: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    animEnabled: Boolean = true,
) {
    val baseStyle = LocalTextStyle.current
    val emojiStyle = remember(emojiFontFamily, baseStyle) {
        baseStyle.copy(fontFamily = emojiFontFamily)
    }
    val listState = rememberLazyListState()
    LaunchedEffect(query) {
        listState.scrollToItem(0)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .sereneGlassSurface(
                    shape = CircleShape,
                    backgroundColor = palette.funcKeyBackground,
                    palette = palette,
                    showBorder = showBorder
                )
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = LocalAppStrings.current.topBarSearchLabel(),
                tint = palette.topActionHighlight,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = if (query.isEmpty()) "${LocalAppStrings.current.topBarSearchLabel()}..." else query,
                color = if (query.isEmpty()) palette.secondaryText else palette.keyText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }

        val uniqueResults = remember(results) { results.distinct() }
        LazyRow(
            state = listState,
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(uniqueResults, key = { it }, contentType = { "emoji_chip" }) { emoji ->
                val interaction = remember { MutableInteractionSource() }
                val chipPressed by interaction.collectIsPressedAsState()
                val chipScale by animateFloatAsState(
                    targetValue = if (chipPressed) 0.86f else 1f,
                    animationSpec = if (animEnabled) SereneMotion.PressSpring else tween(0),
                    label = "EmojiSearchChipScale"
                )
                Box(
                    modifier = Modifier
                        .animateItem()
                        .size(34.dp)
                        .graphicsLayer { scaleX = chipScale; scaleY = chipScale }
                        .sereneGlassSurface(
                            shape = CircleShape,
                            backgroundColor = palette.keyBackground,
                            palette = palette,
                            showBorder = showBorder,
                            isPressed = chipPressed
                        )
                        .clickable(interactionSource = interaction, indication = null) { onSelectEmoji(emoji) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = emoji,
                        fontSize = 20.sp,
                        style = emojiStyle
                    )
                }
            }
        }

        val closeInteraction = remember { MutableInteractionSource() }
        val closePressed by closeInteraction.collectIsPressedAsState()
        val closeScale by animateFloatAsState(
            targetValue = if (closePressed) 0.88f else 1f,
            animationSpec = if (animEnabled) SereneMotion.PressSpring else tween(0),
            label = "EmojiCloseScale"
        )
        Box(
            modifier = Modifier
                .size(32.dp)
                .graphicsLayer { scaleX = closeScale; scaleY = closeScale }
                .sereneGlassSurface(
                    shape = CircleShape,
                    backgroundColor = palette.funcKeyBackground,
                    palette = palette,
                    showBorder = showBorder,
                    isPressed = closePressed
                )
                .clickable(interactionSource = closeInteraction, indication = null, onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = LocalAppStrings.current.topBarCloseSearchDesc(),
                tint = palette.keyText,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ClipboardSearchBarStrip(
    query: String,
    results: List<String>,
    palette: KeyboardPalette,
    showBorder: Boolean,
    onSelectClip: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    animEnabled: Boolean = true,
) {
    val s = LocalAppStrings.current
    val listState = rememberLazyListState()
    LaunchedEffect(query) {
        listState.scrollToItem(0)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .sereneGlassSurface(
                    shape = CircleShape,
                    backgroundColor = palette.funcKeyBackground,
                    palette = palette,
                    showBorder = showBorder
                )
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = s.topBarSearchLabel(),
                tint = palette.topActionHighlight,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = if (query.isEmpty()) s.clipSearchHint() else query,
                color = if (query.isEmpty()) palette.secondaryText else palette.keyText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }

        LazyRow(
            state = listState,
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (results.isEmpty()) {
                item(key = "empty_clip_search") {
                    Text(
                        text = s.clipEmptyLabel(pinned = false),
                        color = palette.secondaryText,
                        fontSize = 12.sp,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
            } else {
                val uniqueResults = remember(results) { results.distinct().take(24) }
                items(uniqueResults, key = { it }, contentType = { "clip_chip" }) { clip ->
                    val interaction = remember { MutableInteractionSource() }
                    val chipPressed by interaction.collectIsPressedAsState()
                    val chipScale by animateFloatAsState(
                        targetValue = if (chipPressed) 0.94f else 1f,
                        animationSpec = if (animEnabled) SereneMotion.PressSpring else tween(0),
                        label = "ClipSearchChipScale"
                    )
                    Box(
                        modifier = Modifier
                            .animateItem()
                            .height(32.dp)
                            .widthIn(max = 170.dp)
                            .graphicsLayer { scaleX = chipScale; scaleY = chipScale }
                            .sereneGlassSurface(
                                shape = CircleShape,
                                backgroundColor = palette.keyBackground,
                                palette = palette,
                                showBorder = showBorder,
                                isPressed = chipPressed
                            )
                            .clickable(interactionSource = interaction, indication = null) { onSelectClip(clip) }
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = clip.replace('\n', ' ').trim(),
                            color = palette.keyText,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        val closeInteraction = remember { MutableInteractionSource() }
        val closePressed by closeInteraction.collectIsPressedAsState()
        val closeScale by animateFloatAsState(
            targetValue = if (closePressed) 0.88f else 1f,
            animationSpec = if (animEnabled) SereneMotion.PressSpring else tween(0),
            label = "ClipCloseScale"
        )
        Box(
            modifier = Modifier
                .size(32.dp)
                .graphicsLayer { scaleX = closeScale; scaleY = closeScale }
                .sereneGlassSurface(
                    shape = CircleShape,
                    backgroundColor = palette.funcKeyBackground,
                    palette = palette,
                    showBorder = showBorder,
                    isPressed = closePressed
                )
                .clickable(interactionSource = closeInteraction, indication = null, onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = s.topBarCloseSearchDesc(),
                tint = palette.keyText,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
