package com.serenetype.keyboard.ime

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.clipEditCancelBtn
import com.serenetype.keyboard.data.clipEditPasteBtn
import com.serenetype.keyboard.data.clipEditTitle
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
        val lower = s.lowercase()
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
internal fun ClipboardEditBeforePasteCard(
    config: KeyboardConfig,
    palette: KeyboardPalette,
    cardShape: RoundedCornerShape,
    showBorder: Boolean,
    editDraft: String,
    onEditDraftChange: (String) -> Unit,
    onCancel: () -> Unit,
    onPaste: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    Column(
        modifier = modifier
            .sereneGlassSurface(
                shape = cardShape,
                backgroundColor = palette.keyBackground,
                palette = palette,
                showBorder = showBorder,
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = s.clipEditTitle(),
            color = palette.secondaryText,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
        BasicTextField(
            value = editDraft,
            onValueChange = onEditDraftChange,
            textStyle = TextStyle(color = palette.keyText, fontSize = 14.sp),
            cursorBrush = SolidColor(palette.accent),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 8.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FuncKeyCap(
                modifier = Modifier.width(84.dp),
                height = 32.dp,
                radius = 16.dp,
                config = config,
                palette = palette,
                onClick = onCancel,
            ) {
                Text(
                    text = s.clipEditCancelBtn(),
                    color = palette.secondaryText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
            FuncKeyCap(
                modifier = Modifier.width(96.dp),
                height = 32.dp,
                radius = 16.dp,
                config = config,
                palette = palette,
                onClick = {
                    if (editDraft.isNotEmpty()) onPaste(editDraft)
                },
            ) {
                Text(
                    text = s.clipEditPasteBtn(),
                    color = palette.topActionHighlight,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}
