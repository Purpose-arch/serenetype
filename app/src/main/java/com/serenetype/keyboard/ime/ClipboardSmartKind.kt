package com.serenetype.keyboard.ime

import java.util.Locale

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.clipEditCancelBtn
import com.serenetype.keyboard.data.clipEditPasteBtn
import com.serenetype.keyboard.data.clipEditTitle
import com.serenetype.keyboard.data.clipStatsShort
import com.serenetype.keyboard.nlp.TextTransformTools
import com.serenetype.keyboard.theme.KeyboardPalette

enum class ClipKind {
    URL,
    EMAIL,
    PHONE,
    OTP,
    TEXT,
}

fun classifyClipKind(raw: String): ClipKind {
    val s = raw.trim()
    if (s.isEmpty() || s.length > 512) return ClipKind.TEXT

    // OTP: 4-8 digits, or 3+3 / 4+4 grouped digits like 123-456 or 123 456
    if (s.length in 4..8 && s.all { it in '0'..'9' }) {
        return ClipKind.OTP
    }
    if (s.length == 7 && (s[3] == '-' || s[3] == ' ') &&
        s.substring(0, 3).all { it in '0'..'9' } &&
        s.substring(4, 7).all { it in '0'..'9' }
    ) {
        return ClipKind.OTP
    }

    val hasWhitespace = s.any { it.isWhitespace() }
    if (!hasWhitespace) {
        val lower = s.lowercase(Locale.ROOT)
        if ((lower.startsWith("https://") || lower.startsWith("http://") || lower.startsWith("www.")) &&
            lower.contains('.') &&
            s.length >= 6
        ) {
            return ClipKind.URL
        }
        val atIdx = s.indexOf('@')
        if (atIdx > 0 && atIdx == s.lastIndexOf('@') && atIdx < s.length - 3) {
            val domain = s.substring(atIdx + 1)
            val dotIdx = domain.indexOf('.')
            if (dotIdx > 0 && dotIdx < domain.length - 1 && !domain.contains("..")) {
                return ClipKind.EMAIL
            }
        }
    }

    if (s.length in 7..20 && (s[0] == '+' || s[0] == '(' || s[0] in '0'..'9')) {
        var digits = 0
        var validPhone = true
        for (ch in s) {
            when {
                ch in '0'..'9' -> digits++
                ch == '+' || ch == '-' || ch == '(' || ch == ')' || ch == ' ' -> Unit
                else -> {
                    validPhone = false
                    break
                }
            }
        }
        if (validPhone && digits in 7..15) {
            return ClipKind.PHONE
        }
    }

    return ClipKind.TEXT
}

@Composable
internal fun BoxScope.ClipboardSwipeRevealBackground(
    offsetX: Float,
    deleteThresholdPx: Float,
    editThresholdPx: Float,
    contentScale: Float,
    cardShape: RoundedCornerShape,
    frostedRedBrush: Brush,
    palette: KeyboardPalette,
) {
    val s = LocalAppStrings.current
    if (offsetX > 1f) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(frostedRedBrush)
                .border(0.6.dp, Color.White.copy(alpha = 0.14f), cardShape)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(
                modifier = Modifier.graphicsLayer {
                    val prog = (offsetX / deleteThresholdPx).coerceIn(0f, 1f)
                    alpha = ((prog - 0.12f) / 0.88f).coerceIn(0f, 1f)
                    scaleX = contentScale
                    scaleY = contentScale
                },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = s.actionDelete,
                    tint = Color.White.copy(alpha = 0.94f),
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = s.actionDelete,
                    color = Color.White.copy(alpha = 0.94f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    } else if (offsetX < -1f) {
        val prog = (-offsetX / editThresholdPx).coerceIn(0f, 1f)
        val editBrush = remember(palette.accent) {
            Brush.verticalGradient(
                listOf(
                    palette.accent.copy(alpha = 0.88f),
                    palette.accent.copy(alpha = 0.80f),
                ),
            )
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer { alpha = 0.68f + 0.32f * prog }
                .background(editBrush)
                .border(0.6.dp, Color.White.copy(alpha = 0.20f), cardShape)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Row(
                modifier = Modifier.graphicsLayer {
                    alpha = ((prog - 0.10f) / 0.90f).coerceIn(0f, 1f)
                    scaleX = contentScale
                    scaleY = contentScale
                },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = s.clipEditTitle(),
                    color = Color.White.copy(alpha = 0.96f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                )
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = s.clipEditTitle(),
                    tint = Color.White.copy(alpha = 0.96f),
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
internal fun ClipboardEditBarStrip(
    text: String,
    cursorIndex: Int = text.length,
    onCursorChange: (Int) -> Unit = {},
    onTextChange: (String) -> Unit = {},
    palette: KeyboardPalette,
    showBorder: Boolean,
    onCancel: () -> Unit,
    onPaste: (String) -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
    animEnabled: Boolean = true,
) {
    val s = LocalAppStrings.current
    val outerShape = remember { RoundedCornerShape(20.dp) }
    val fieldShape = remember { RoundedCornerShape(10.dp) }
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val clampedCursor = cursorIndex.coerceIn(0, text.length)
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val latestText by rememberUpdatedState(text)
    val latestTextLayout by rememberUpdatedState(textLayout)
    val latestOnCursorChange by rememberUpdatedState(onCursorChange)
    var hasSnappedInitialScroll by remember { mutableStateOf(false) }

    LaunchedEffect(clampedCursor, text.length, textLayout != null) {
        val layout = textLayout ?: return@LaunchedEffect
        val safeOff = clampedCursor.coerceIn(0, layout.layoutInput.text.length)
        val rect = layout.getCursorRect(safeOff)
        val target = (rect.top.toInt() - with(density) { 10.dp.roundToPx() }).coerceIn(0, scrollState.maxValue)
        if (!hasSnappedInitialScroll) {
            hasSnappedInitialScroll = true
            scrollState.scrollTo(target)
        } else if (scrollState.value != target) {
            scrollState.animateScrollTo(target)
        }
    }

    val cursorAlpha = remember { androidx.compose.runtime.mutableFloatStateOf(1f) }
    LaunchedEffect(isActive, clampedCursor, text.length) {
        if (!isActive) {
            cursorAlpha.floatValue = 0f
            return@LaunchedEffect
        }
        cursorAlpha.floatValue = 1f
        while (true) {
            kotlinx.coroutines.delay(530L)
            cursorAlpha.floatValue = if (cursorAlpha.floatValue > 0.5f) 0f else 1f
        }
    }

    val cursorWidthPx = with(density) { 1.8.dp.toPx() }
    val cursorRadiusPx = with(density) { 1.dp.toPx() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .sereneGlassSurface(
                shape = outerShape,
                backgroundColor = palette.funcKeyBackground,
                palette = palette,
                showBorder = showBorder,
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(palette.accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(11.dp),
                    )
                }
                Text(
                    text = s.clipEditTitle(),
                    color = palette.keyText.copy(alpha = 0.90f),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
            val textStats = remember(text) { TextTransformTools.stats(text) }
            Text(
                text = s.clipStatsShort(textStats.words, textStats.chars),
                color = palette.secondaryText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 38.dp, max = 66.dp)
                .clip(fieldShape)
                .background(palette.keyBackground.copy(alpha = 0.86f))
                .border(0.7.dp, palette.divider.copy(alpha = 0.75f), fieldShape)
                .verticalScroll(scrollState)
                .pointerInput(Unit) {
                    detectTapGestures { tapOffset ->
                        val padX = with(density) { 11.dp.toPx() }
                        val padY = with(density) { 8.dp.toPx() }
                        val layout = latestTextLayout
                        val curText = latestText
                        if (layout == null || curText.isEmpty()) {
                            latestOnCursorChange(curText.length)
                        } else {
                            val local = Offset(
                                (tapOffset.x - padX).coerceAtLeast(0f),
                                (tapOffset.y - padY).coerceAtLeast(0f),
                            )
                            val off = layout.getOffsetForPosition(local).coerceIn(0, curText.length)
                            latestOnCursorChange(off)
                        }
                    }
                }
                .padding(horizontal = 11.dp, vertical = 8.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = text,
                color = palette.keyText,
                fontSize = 13.5.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Normal,
                onTextLayout = { textLayout = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .drawWithContent {
                        drawContent()
                        val layout = textLayout
                        val cursorTop: Float
                        val cursorBottom: Float
                        val cursorLeft: Float
                        if (layout != null && text.isNotEmpty()) {
                            val safeOff = clampedCursor.coerceIn(0, layout.layoutInput.text.length)
                            val r = layout.getCursorRect(safeOff)
                            cursorLeft = r.left.coerceIn(0f, (size.width - cursorWidthPx).coerceAtLeast(0f))
                            cursorTop = r.top
                            cursorBottom = r.bottom
                        } else {
                            cursorLeft = 0f
                            cursorTop = 0f
                            cursorBottom = with(density) { 16.dp.toPx() }
                        }
                        val h = (cursorBottom - cursorTop).coerceAtLeast(with(density) { 14.dp.toPx() })
                        drawRoundRect(
                            color = palette.accent.copy(alpha = cursorAlpha.floatValue),
                            topLeft = Offset(cursorLeft, cursorTop),
                            size = Size(cursorWidthPx, h),
                            cornerRadius = CornerRadius(cursorRadiusPx, cursorRadiusPx),
                        )
                    },
            )
        }

        ClipboardTextToolsStrip(
            text = text,
            palette = palette,
            showBorder = showBorder,
            isActive = isActive,
            animEnabled = animEnabled,
            onApply = onTextChange,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val cancelInteraction = remember { MutableInteractionSource() }
            val cancelPressed by cancelInteraction.collectIsPressedAsState()
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .sereneTactileCapsule(
                        enabled = isActive,
                        shape = CircleShape,
                        pressScale = if (animEnabled) 1.055f else 1f,
                        glowAlpha = if (animEnabled) 0.20f else 0f,
                    )
                    .sereneGlassSurface(
                        shape = CircleShape,
                        backgroundColor = palette.keyBackground,
                        palette = palette,
                        showBorder = showBorder,
                        isPressed = cancelPressed,
                    )
                    .clickable(interactionSource = cancelInteraction, indication = null, onClick = onCancel),
                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = palette.secondaryText,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = s.clipEditCancelBtn(),
                    color = palette.keyText.copy(alpha = 0.88f),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.2).sp,
                    maxLines = 1,
                )
            }

            val canPaste = text.isNotEmpty()
            val pasteInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .graphicsLayer { alpha = if (canPaste) 1f else 0.42f }
                    .sereneTactileCapsule(
                        enabled = isActive && canPaste,
                        shape = CircleShape,
                        pressScale = if (animEnabled) 1.06f else 1f,
                        glowAlpha = if (animEnabled) 0.28f else 0f,
                    )
                    .clip(CircleShape)
                    .background(palette.accent)
                    .border(0.6.dp, Color.White.copy(alpha = 0.30f), CircleShape)
                    .clickable(
                        interactionSource = pasteInteraction,
                        indication = null,
                        enabled = canPaste,
                        onClick = { onPaste(text) },
                    ),
                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = palette.accentText,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = s.clipEditPasteBtn(),
                    color = palette.accentText,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.2).sp,
                    maxLines = 1,
                )
            }
        }
    }
}
