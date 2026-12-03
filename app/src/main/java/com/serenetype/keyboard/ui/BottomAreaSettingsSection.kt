package com.serenetype.keyboard.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.data.BottomBackdropType
import com.serenetype.keyboard.data.CardBorderMode
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private val PRESET_BOTTOM_COLORS = listOf(
    0xFF000000L,
    0xFF10131AL,
    0xFF1B2230L,
    0xFF281D33L,
    0xFF162720L,
    0xFF341B23L,
    0xFFEDEDEDL
)

@Composable
internal fun BottomAreaSettingsSection(
    context: Context,
    config: KeyboardConfig,
    topCornerDraft: Float,
    repository: SettingsRepository
) {
    val scope = rememberCoroutineScope()
    var borderWidthDraft by remember(config.cardBorderWidthDp) { mutableFloatStateOf(config.cardBorderWidthDp) }
    var bottomPadDraft by remember(config.bottomPaddingDp) { mutableFloatStateOf(config.bottomPaddingDp) }
    var hexInput by remember(config.bottomBackdropColorArgb) {
        mutableStateOf(String.format("#%06X", (config.bottomBackdropColorArgb and 0xFFFFFFL)))
    }
    var expanded by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val path = copyUriToBackdropFile(context, uri, "jpg")
                if (path != null) {
                    repository.setBottomBackdrop(BottomBackdropType.IMAGE, path = path)
                }
            }
        }
    }

    val videoOrGifPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
                val ext = if (mime.contains("gif")) "gif" else "mp4"
                val path = copyUriToBackdropFile(context, uri, ext)
                if (path != null) {
                    repository.setBottomBackdrop(BottomBackdropType.VIDEO, path = path)
                }
            }
        }
    }

    val dm = context.resources.displayMetrics
    val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().value
    val effectiveStripDp = maxOf(bottomPadDraft, navBottomDp + 6f)
    val totalHeightDp = effectiveStripDp + topCornerDraft.coerceAtLeast(0f)
    val recWidthPx = dm.widthPixels
    val recHeightPx = (totalHeightDp * dm.density).roundToInt().coerceAtLeast(1)

    ExpandableGlassSection(
        title = "bottom area & card border",
        summary = "${config.cardBorderMode.label} · ${config.bottomBackdropType.label} · ${recWidthPx}×${recHeightPx} px",
        expanded = expanded,
        onToggle = { expanded = !expanded }
    ) {
        Text("card border", fontWeight = FontWeight.Medium)
        LiquidGlassSegmentedRow(
            items = CardBorderMode.entries,
            selectedItem = config.cardBorderMode,
            labelProvider = { it.label },
            onSelect = { mode -> scope.launch { repository.setCardBorderMode(mode) } }
        )

        if (config.cardBorderMode == CardBorderMode.GLASS_RIM) {
            SliderItem(
                title = "border thickness",
                valueText = "${formatCleanFloat(borderWidthDraft)} dp",
                value = borderWidthDraft,
                range = 0.5f..3.0f,
                onChange = { borderWidthDraft = it },
                onChangeFinished = { scope.launch { repository.setFloat("cardBorderWidth", borderWidthDraft) } }
            )
        }

        SliderItem(
            title = "bottom area height",
            valueText = "${bottomPadDraft.roundToInt()} dp",
            value = bottomPadDraft,
            range = 2f..96f,
            onChange = { bottomPadDraft = it },
            onChangeFinished = { scope.launch { repository.setFloat("bottomPad", bottomPadDraft) } }
        )

        Spacer(modifier = Modifier.height(4.dp))
        Text("bottom background", fontWeight = FontWeight.Medium)
        LiquidGlassSegmentedRow(
            items = BottomBackdropType.entries,
            selectedItem = config.bottomBackdropType,
            labelProvider = { it.label },
            onSelect = { type -> scope.launch { repository.setBottomBackdrop(type) } }
        )

        when (config.bottomBackdropType) {
            BottomBackdropType.COLOR -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PRESET_BOTTOM_COLORS.forEach { argb ->
                        val selected = config.bottomBackdropColorArgb == argb
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    width = if (selected) 2.2.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = CircleShape
                                )
                                .clickable {
                                    scope.launch { repository.setBottomBackdrop(BottomBackdropType.COLOR, colorArgb = argb) }
                                }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { hexInput = it.take(7) },
                        singleLine = true,
                        label = { Text("HEX (#RRGGBB)") },
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            val clean = hexInput.trim().removePrefix("#")
                            val parsed = clean.toLongOrNull(16)
                            if (clean.length == 6 && parsed != null) {
                                val argb = 0xFF000000L or parsed
                                scope.launch { repository.setBottomBackdrop(BottomBackdropType.COLOR, colorArgb = argb) }
                            }
                        }
                    ) {
                        Text("apply")
                    }
                }
            }
            BottomBackdropType.IMAGE -> {
                Button(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (config.bottomBackdropPath.isNotBlank()) "change photo from gallery" else "choose photo from gallery")
                }
            }
            BottomBackdropType.VIDEO -> {
                Button(
                    onClick = {
                        videoOrGifPicker.launch(arrayOf("video/*", "image/gif"))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (config.bottomBackdropPath.isNotBlank()) "change video or gif" else "choose video or gif")
                }
            }
            BottomBackdropType.NONE -> Unit
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "recommended size: $recWidthPx × $recHeightPx px",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${effectiveStripDp.roundToInt()} dp bottom + ${topCornerDraft.roundToInt()} dp corner radius · any other size is center-cropped automatically",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private suspend fun copyUriToBackdropFile(context: Context, uri: Uri, ext: String): String? = withContext(Dispatchers.IO) {
    runCatching {
        context.filesDir.listFiles { f -> f.name.startsWith("bottom_backdrop_media_") }?.forEach { it.delete() }
        val outFile = File(context.filesDir, "bottom_backdrop_media_${System.currentTimeMillis()}.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            outFile.outputStream().use { output ->
                input.copyTo(output, 64 * 1024)
            }
        } ?: return@withContext null
        if (outFile.exists() && outFile.length() > 0L) outFile.absolutePath else null
    }.getOrNull()
}
