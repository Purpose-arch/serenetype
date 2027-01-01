package com.serenetype.keyboard.ime

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.clipToolLayout
import com.serenetype.keyboard.data.clipToolSentence
import com.serenetype.keyboard.data.clipToolTranslit
import com.serenetype.keyboard.nlp.TextTransformTools
import com.serenetype.keyboard.theme.KeyboardPalette

private data class ClipboardTransformChip(
    val id: String,
    val label: String,
    val transform: (String) -> String?,
)

@Composable
internal fun ClipboardTextToolsStrip(
    text: String,
    palette: KeyboardPalette,
    showBorder: Boolean,
    isActive: Boolean,
    animEnabled: Boolean,
    onApply: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    val chips = remember(s) {
        listOf(
            ClipboardTransformChip("layout", s.clipToolLayout()) { TextTransformTools.swapLayout(it) },
            ClipboardTransformChip("sentence", s.clipToolSentence()) { TextTransformTools.toSentenceCase(it) },
            ClipboardTransformChip("upper", "AA") { TextTransformTools.toUpper(it) },
            ClipboardTransformChip("lower", "aa") { TextTransformTools.toLower(it) },
            ClipboardTransformChip("translit", s.clipToolTranslit()) { TextTransformTools.transliterateToLatin(it) },
            ClipboardTransformChip("json", "json") { TextTransformTools.prettyJsonOrNull(it) },
            ClipboardTransformChip("b64e", "b64+") { TextTransformTools.encodeBase64(it) },
            ClipboardTransformChip("b64d", "b64-") { TextTransformTools.decodeBase64OrNull(it) },
            ClipboardTransformChip("urle", "url+") { TextTransformTools.urlEncode(it) },
            ClipboardTransformChip("urld", "url-") { TextTransformTools.urlDecodeOrNull(it) },
        )
    }

    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 1.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(chips, key = { it.id }) { chip ->
            val enabled = text.isNotEmpty()
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            Box(
                modifier = Modifier
                    .height(26.dp)
                    .sereneTactileCapsule(
                        enabled = isActive && enabled,
                        shape = CircleShape,
                        pressScale = if (animEnabled) 1.05f else 1f,
                        glowAlpha = if (animEnabled) 0.16f else 0f,
                    )
                    .clip(CircleShape)
                    .background(
                        if (pressed) palette.accent.copy(alpha = 0.22f)
                        else palette.keyBackground.copy(alpha = 0.78f),
                    )
                    .then(
                        if (showBorder) {
                            Modifier.border(0.6.dp, palette.divider.copy(alpha = 0.70f), CircleShape)
                        } else {
                            Modifier
                        },
                    )
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        enabled = isActive && enabled,
                        onClick = {
                            val transformed = chip.transform(text)
                            if (transformed != null && transformed != text) {
                                onApply(transformed)
                            }
                        },
                    )
                    .padding(horizontal = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = chip.label,
                    color = if (enabled) palette.keyText.copy(alpha = 0.90f) else palette.secondaryText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}
