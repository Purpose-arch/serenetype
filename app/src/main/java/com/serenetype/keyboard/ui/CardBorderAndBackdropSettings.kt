package com.serenetype.keyboard.ui
import com.serenetype.keyboard.data.*

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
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
import com.serenetype.keyboard.data.AppStrings
import com.serenetype.keyboard.data.BottomBackdropType
import com.serenetype.keyboard.data.CardBorderMode
import com.serenetype.keyboard.data.borderGlassIntensityLabel
import com.serenetype.keyboard.data.borderGlassStretchSub
import com.serenetype.keyboard.data.borderGlassStretchTitle
import com.serenetype.keyboard.data.setBorderGlassIntensity
import com.serenetype.keyboard.data.setBorderGlassStretch
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.SettingsRepository
import com.serenetype.keyboard.data.bottomStripSectionTitle
import com.serenetype.keyboard.data.cardBackdropDimLabel
import com.serenetype.keyboard.data.cardBackdropMediaTitle
import com.serenetype.keyboard.data.cardBackdropStretchHint
import com.serenetype.keyboard.data.cardBackdropBlurLabel
import com.serenetype.keyboard.data.cardBackdropTitle
import com.serenetype.keyboard.data.keyOpacityLabel
import com.serenetype.keyboard.data.cornerRadiusHintLabel
import com.serenetype.keyboard.data.statusOffLabel
import com.serenetype.keyboard.data.topStripHeightLabel
import com.serenetype.keyboard.data.topStripSectionTitle
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private val PRESET_STRIP_COLORS = listOf(
    0xFF000000L,
    0xFF10131AL,
    0xFF1B2230L,
    0xFF281D33L,
    0xFF162720L,
    0xFF341B23L,
    0xFFEDEDEDL
)

@Composable
internal fun CardBorderSettingsSection(
    config: KeyboardConfig,
    repository: SettingsRepository
) {
    val scope = rememberCoroutineScope()
    val s = LocalAppStrings.current
    var borderWidthDraft by remember(config.cardBorderWidthDp) { mutableFloatStateOf(config.cardBorderWidthDp) }
    var expanded by remember { mutableStateOf(false) }

    val borderLabel: (CardBorderMode) -> String = { mode ->
        when (mode) {
            CardBorderMode.GLASS_RIM -> s.borderModeGlassRim
            CardBorderMode.BORDERLESS -> s.borderModeBorderless
        }
    }

    val summaryText = if (config.cardBorderMode == CardBorderMode.GLASS_RIM) {
        "${borderLabel(config.cardBorderMode)} · ${formatCleanFloat(borderWidthDraft)} dp"
    } else {
        borderLabel(config.cardBorderMode)
    }

    ExpandableGlassSection(
        title = s.cardBorder,
        summary = summaryText,
        expanded = expanded,
        onToggle = { expanded = !expanded }
    ) {
        LiquidGlassSegmentedRow(
            items = CardBorderMode.entries,
            selectedItem = config.cardBorderMode,
            labelProvider = borderLabel,
            onSelect = { mode -> scope.launch { repository.setCardBorderMode(mode) } }
        )

        if (config.cardBorderMode == CardBorderMode.GLASS_RIM) {
            SliderItem(
                title = s.borderThickness,
                valueText = "${formatCleanFloat(borderWidthDraft)} dp",
                value = borderWidthDraft,
                range = 0.5f..3.0f,
                onChange = { borderWidthDraft = it },
                onChangeFinished = { scope.launch { repository.setFloat("cardBorderWidth", borderWidthDraft) } }
            )
            ExpressiveSwitchRow(
                title = s.cardBorderAnimatedLabel(),
                checked = config.cardBorderAnimated,
                shape = SereneTokens.InnerShape,
                onCheckedChange = { animated ->
                    scope.launch { repository.setCardBorderAnimated(animated) }
                }
            )
        }

        var glassIntensityDraft by remember(config.borderGlassIntensity) { mutableFloatStateOf(config.borderGlassIntensity) }
        ExpressiveSwitchRow(
            title = s.borderGlassStretchTitle(),
            subtitle = s.borderGlassStretchSub(),
            checked = config.borderGlassStretchEnabled,
            shape = SereneTokens.InnerShape,
            onCheckedChange = { enabled ->
                scope.launch { repository.setBorderGlassStretch(enabled) }
            }
        )

        if (config.borderGlassStretchEnabled) {
            SliderItem(
                title = s.borderGlassIntensityLabel(),
                valueText = "${(glassIntensityDraft * 100f).roundToInt()}%",
                value = glassIntensityDraft,
                range = 0f..1f,
                onChange = { glassIntensityDraft = it },
                onChangeFinished = { scope.launch { repository.setBorderGlassIntensity(glassIntensityDraft) } }
            )
        }
    }
}


@Composable
internal fun CardBackdropSettingsSection(
    context: Context,
    config: KeyboardConfig,
    repository: SettingsRepository
) {
    val scope = rememberCoroutineScope()
    val s = LocalAppStrings.current
    var expanded by remember { mutableStateOf(false) }
    var dimDraft by remember(config.cardBackdropDimAlpha) { mutableFloatStateOf(config.cardBackdropDimAlpha) }
    var blurDraft by remember(config.cardBackdropBlurDp) { mutableFloatStateOf(config.cardBackdropBlurDp) }
    var opacityDraft by remember(config.keyOpacity) { mutableFloatStateOf(config.keyOpacity) }


    val backdropLabel: (BottomBackdropType) -> String = { type ->
        when (type) {
            BottomBackdropType.NONE -> s.backdropModeDefault
            BottomBackdropType.COLOR -> s.backdropModeColor
            BottomBackdropType.IMAGE -> s.backdropModePhoto
            BottomBackdropType.VIDEO -> s.backdropModeVideo
        }
    }

    val summaryText = if (config.cardBackdropType == BottomBackdropType.NONE) {
        backdropLabel(BottomBackdropType.NONE)
    } else {
        "${backdropLabel(config.cardBackdropType)} · ${(dimDraft * 100f).roundToInt()}%"
    }

    ExpandableGlassSection(
        title = s.cardBackdropTitle(),
        summary = summaryText,
        expanded = expanded,
        onToggle = { expanded = !expanded }
    ) {
        StripBackdropEditor(
            context = context,
            title = s.cardBackdropMediaTitle(),
            filePrefix = "card_backdrop_media_",
            backdropType = config.cardBackdropType,
            colorArgb = config.cardBackdropColorArgb,
            mediaPath = config.cardBackdropPath,
            strings = s,
            backdropLabel = backdropLabel,
            onTypeChange = { type -> scope.launch { repository.setCardBackdrop(type) } },
            onColorChange = { argb -> scope.launch { repository.setCardBackdrop(BottomBackdropType.COLOR, colorArgb = argb) } },
            onMediaPicked = { type, path -> scope.launch { repository.setCardBackdrop(type, path = path) } },
            onClearMedia = {
                deletePrefixedMedia(context, "card_backdrop_media_")
                scope.launch { repository.setCardBackdrop(BottomBackdropType.NONE, path = "") }
            }
        )

        SliderItem(
            title = s.keyOpacityLabel(),
            valueText = "${(opacityDraft * 100f).roundToInt()}%",
            value = opacityDraft,
            range = 0.12f..1.0f,
            onChange = { opacityDraft = it },
            onChangeFinished = { scope.launch { repository.setKeyOpacity(opacityDraft) } }
        )

        if (config.cardBackdropType != BottomBackdropType.NONE) {
            SliderItem(
                title = s.cardBackdropDimLabel(),
                valueText = "${(dimDraft * 100f).roundToInt()}%",
                value = dimDraft,
                range = 0f..0.80f,
                onChange = { dimDraft = it },
                onChangeFinished = { scope.launch { repository.setCardBackdropDimAlpha(dimDraft) } }
            )

            SliderItem(
                title = s.cardBackdropBlurLabel(),
                valueText = "${blurDraft.roundToInt()} dp",
                value = blurDraft,
                range = 0f..20f,
                onChange = { blurDraft = it },
                onChangeFinished = { scope.launch { repository.setCardBackdropBlurDp(blurDraft) } }
            )
        }

        if (config.cardBackdropType == BottomBackdropType.VIDEO) {
            ExpressiveSwitchRow(
                title = s.smoothVideoLoop,
                checked = config.smoothVideoLoop,
                shape = SereneTokens.InnerShape,
                onCheckedChange = { enabled ->
                    scope.launch { repository.setSmoothVideoLoop(enabled) }
                }
            )
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            shape = SereneTokens.InnerShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Text(
                text = s.cardBackdropStretchHint(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

