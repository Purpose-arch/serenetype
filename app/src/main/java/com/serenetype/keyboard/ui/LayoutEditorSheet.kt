package com.serenetype.keyboard.ui
import com.serenetype.keyboard.data.*

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import com.serenetype.keyboard.ime.KeyboardIcons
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
import com.serenetype.keyboard.data.labelFor
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.SettingsRepository
import com.serenetype.keyboard.data.TopBarButton
import com.serenetype.keyboard.theme.KeyboardPalette
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun InteractiveLayoutEditor(
    config: KeyboardConfig,
    palette: KeyboardPalette,
    repository: SettingsRepository
) {
    val scope = rememberCoroutineScope()
    val s = LocalAppStrings.current

    var keyHeight by remember(config.keyHeightDp) { mutableFloatStateOf(config.keyHeightDp) }
    var sidePad by remember(config.sidePaddingDp) { mutableFloatStateOf(config.sidePaddingDp) }
    var bottomPad by remember(config.bottomPaddingDp) { mutableFloatStateOf(config.bottomPaddingDp) }
    var symWeight by remember(config.symKeyWeight) { mutableFloatStateOf(config.symKeyWeight) }
    var spaceWeight by remember(config.spaceWeight) { mutableFloatStateOf(config.spaceWeight) }
    var enterWeight by remember(config.enterWeight) { mutableFloatStateOf(config.enterWeight) }
    var punctWeight by remember(config.punctWeight) { mutableFloatStateOf(config.punctWeight) }
    var order by remember(config.bottomRowOrder) { mutableStateOf(config.bottomRowOrder) }
    var topButtons by remember(config.topBarButtons) { mutableStateOf(config.topBarButtons) }
    var dimensionsExpanded by remember { mutableStateOf(false) }
    var bottomSideCustomizeExpanded by remember { mutableStateOf(false) }

    var bsBarHeight by remember(config.bottomSideBarHeightDp) { mutableFloatStateOf(config.bottomSideBarHeightDp) }
    var bsTopGap by remember(config.bottomSideTopGapDp) { mutableFloatStateOf(config.bottomSideTopGapDp) }
    var bsBottomPad by remember(config.bottomSideBottomPaddingDp) { mutableFloatStateOf(config.bottomSideBottomPaddingDp) }
    var bsSidePad by remember(config.bottomSideHorizontalPaddingDp) { mutableFloatStateOf(config.bottomSideHorizontalPaddingDp) }
    var bsBtnWidth by remember(config.bottomSideButtonWidthDp) { mutableFloatStateOf(config.bottomSideButtonWidthDp) }
    var bsBtnHeight by remember(config.bottomSideButtonHeightDp) { mutableFloatStateOf(config.bottomSideButtonHeightDp) }
    var bsIconSize by remember(config.bottomSideIconSizeDp) { mutableFloatStateOf(config.bottomSideIconSizeDp) }
    var bsCornerRadius by remember(config.bottomSideCornerRadiusDp) { mutableFloatStateOf(config.bottomSideCornerRadiusDp) }
    var bsOpacity by remember(config.bottomSideOpacity) { mutableFloatStateOf(config.bottomSideOpacity) }
    var bsPressScale by remember(config.bottomSidePressScale) { mutableFloatStateOf(config.bottomSidePressScale) }

    val curSymW by rememberUpdatedState(symWeight)
    val curSpaceW by rememberUpdatedState(spaceWeight)
    val curEnterW by rememberUpdatedState(enterWeight)
    val curPunctW by rememberUpdatedState(punctWeight)

    fun bottomWeight(id: String): Float = when (id) {
        "123" -> curSymW
        "SPACE" -> curSpaceW
        "ENTER" -> curEnterW
        "COMMA", "PERIOD", "GLOBE", "EMOJI" -> curPunctW.coerceAtLeast(0.95f)
        else -> 1.0f
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    s.interactiveLayout,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                IconButton(onClick = { scope.launch { repository.resetIosDefaults() } }) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = s.actionReset)
                }
            }
            Text(
                s.holdDragBottomHint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(SereneTokens.OuterShape)
                    .background(palette.trayBackground)
                    .border(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), SereneTokens.OuterShape)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = sidePad.coerceAtLeast(6f).dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(config.verticalGapDp.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(config.horizontalGapDp.dp)
                    ) {
                        listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p").forEach { k ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(keyHeight.dp)
                                    .clip(RoundedCornerShape(config.cornerRadiusDp.dp))
                                    .background(palette.keyBackground),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(k, color = palette.keyText, fontSize = 16.sp, maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    HorizontalReorderRow(
                        items = order,
                        itemWeight = { bottomWeight(it) },
                        itemHeight = keyHeight.dp,
                        spacing = config.horizontalGapDp.dp,
                        onCommitOrder = { newOrder ->
                            order = newOrder
                            scope.launch { repository.setBottomRowOrder(newOrder) }
                        }
                    ) { btnId, isDraggingThis ->
                        val contentTint = if (btnId == "ENTER" || isDraggingThis) palette.accentText else palette.keyText
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(config.funcCornerRadiusDp.dp))
                                .background(if (btnId == "ENTER" || isDraggingThis) palette.accent else palette.funcKeyBackground)
                                .border(
                                    0.7.dp,
                                    if (isDraggingThis) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.55f)
                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                    RoundedCornerShape(config.funcCornerRadiusDp.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            when (btnId) {
                                "GLOBE" -> Icon(
                                    imageVector = KeyboardIcons.globeIcon(),
                                    contentDescription = s.keyLabelLanguage,
                                    tint = contentTint,
                                    modifier = Modifier.size(17.dp)
                                )
                                "EMOJI" -> Icon(
                                    imageVector = KeyboardIcons.emojiIcon(),
                                    contentDescription = s.keyLabelEmoji,
                                    tint = contentTint,
                                    modifier = Modifier.size(17.dp)
                                )
                                "ENTER" -> Icon(
                                    imageVector = KeyboardIcons.returnIcon(),
                                    contentDescription = s.keyLabelEnter,
                                    tint = contentTint,
                                    modifier = Modifier.size(17.dp)
                                )
                                else -> {
                                    val label = when (btnId) {
                                        "123" -> "123"
                                        "COMMA" -> ","
                                        "PERIOD" -> "."
                                        "SPACE" -> if (config.showSpacebarLabel) "space" else "—"
                                        else -> btnId
                                    }
                                    Text(
                                        text = label,
                                        color = contentTint,
                                        fontSize = if (btnId == "COMMA" || btnId == "PERIOD") 16.sp else 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom keys toggles (comma, period, emoji, language)
            Surface(
                shape = SereneTokens.OuterShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(s.bottomKeys, fontWeight = FontWeight.Medium)
                    val optionalKeys = listOf(
                        "COMMA" to s.keyLabelComma,
                        "PERIOD" to s.keyLabelPeriod,
                        "EMOJI" to s.keyLabelEmoji,
                        "GLOBE" to s.keyLabelLanguage
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        optionalKeys.forEachIndexed { idx, (id, title) ->
                            val enabled = id in order
                            Surface(
                                onClick = { scope.launch { repository.toggleBottomKey(id) } },
                                shape = expressiveShape(idx, optionalKeys.size, SereneTokens.RadiusInner),
                                color = MaterialTheme.colorScheme.surfaceContainer
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (enabled) MaterialTheme.colorScheme.secondaryContainer
                                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            val badgeTint = if (enabled) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                            when (id) {
                                                "EMOJI" -> Icon(KeyboardIcons.emojiIcon(), contentDescription = null, tint = badgeTint, modifier = Modifier.size(17.dp))
                                                "GLOBE" -> Icon(KeyboardIcons.globeIcon(), contentDescription = null, tint = badgeTint, modifier = Modifier.size(17.dp))
                                                "COMMA" -> Text(",", color = badgeTint, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                                                else -> Text(".", color = badgeTint, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                        Text(
                                            text = title,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontWeight = if (enabled) FontWeight.Medium else FontWeight.Normal,
                                            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    LiquidGlassCheckbox(
                                        checked = enabled,
                                        onCheckedChange = { scope.launch { repository.toggleBottomKey(id) } }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(
            shape = SereneTokens.OuterShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.animateContentSize(spring())
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.topBar, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f).padding(end = 8.dp))
                    LiquidGlassSwitch(
                        checked = config.showTopBar,
                        onCheckedChange = { scope.launch { repository.setBool("showTopBar", it) } }
                    )
                }

                if (config.showTopBar) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val presets = listOf(
                            "3 · minimal" to listOf("EMOJI", "CLIPBOARD", "TEXT_EDIT"),
                            "5 · classic" to listOf("EMOJI", "CLIPBOARD", "SELECT_ALL", "COPY", "PASTE"),
                            "6 · +translate" to listOf("EMOJI", "CLIPBOARD", "TRANSLATE", "SELECT_ALL", "COPY", "PASTE"),
                        )
                        presets.forEach { (label, ids) ->
                            val selected = topButtons == ids
                            Surface(
                                onClick = {
                                    topButtons = ids
                                    scope.launch { repository.setTopBarButtons(ids) }
                                },
                                shape = CircleShape,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(modifier = Modifier.padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                    if (topButtons.size >= 6) {
                        val uiLang = remember(config.appLanguage) { AppLocaleManager.resolveCode(config.appLanguage) }
                        val tip = when (uiLang) {
                            "ru" -> "совет: 6+ кнопок смотрятся тесно — лишнее удобно перенести в удержание enter"
                            "uk" -> "порада: 6+ кнопок виглядають тісно — зайве зручно перенести в утримання enter"
                            else -> "tip: 6+ buttons look dense — move extra actions into hold enter"
                        }
                        Text(
                            text = tip,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (topButtons.isNotEmpty()) {
                        Text(
                            s.holdDragReorder,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(SereneTokens.InnerShape)
                                .background(palette.trayBackground)
                                .border(
                                    0.8.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                    SereneTokens.InnerShape
                                )
                                .padding(6.dp)
                        ) {
                            HorizontalReorderRow(
                                items = topButtons,
                                itemWeight = { 1f },
                                itemHeight = 38.dp,
                                spacing = 6.dp,
                                onCommitOrder = { newOrder ->
                                    topButtons = newOrder
                                    scope.launch { repository.setTopBarButtons(newOrder) }
                                }
                            ) { btnId, isDraggingThis ->
                                val info = TopBarButton.entries.find { it.id == btnId }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(SereneTokens.SmallShape)
                                        .background(if (isDraggingThis) palette.accent else palette.funcKeyBackground)
                                        .then(
                                            if (isDraggingThis) {
                                                Modifier.border(
                                                    1.dp,
                                                    androidx.compose.ui.graphics.Color.White.copy(alpha = 0.45f),
                                                    SereneTokens.SmallShape
                                                )
                                            } else Modifier
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = KeyboardIcons.topBarIcon(btnId),
                                        contentDescription = info?.let { s.labelFor(it) } ?: btnId,
                                        tint = if (isDraggingThis) palette.accentText else palette.keyText,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        TopBarButton.entries.forEachIndexed { idx, btn ->
                            val enabled = btn.id in topButtons
                            Surface(
                                onClick = { scope.launch { repository.toggleTopBarButton(btn.id) } },
                                shape = expressiveShape(idx, TopBarButton.entries.size, SereneTokens.RadiusInner),
                                color = MaterialTheme.colorScheme.surfaceContainer
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (enabled) MaterialTheme.colorScheme.secondaryContainer
                                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = KeyboardIcons.topBarIcon(btn.id),
                                                contentDescription = null,
                                                tint = if (enabled) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                        Text(
                                            text = s.labelFor(btn),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontWeight = if (enabled) FontWeight.Medium else FontWeight.Normal,
                                            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    LiquidGlassCheckbox(
                                        checked = enabled,
                                        onCheckedChange = { scope.launch { repository.toggleTopBarButton(btn.id) } }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        EnterQuickActionsEditorCard(config = config, repository = repository)

        Surface(
            shape = SereneTokens.OuterShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.animateContentSize(spring())
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = s.bottomSideButtonsTitle(),
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    LiquidGlassSwitch(
                        checked = config.bottomSideButtonsEnabled,
                        onCheckedChange = { scope.launch { repository.setBottomSideButtonsEnabled(it) } }
                    )
                }

                if (config.bottomSideButtonsEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LayoutBottomSideButtonPickerTile(
                            label = s.bottomLeftButtonLabel(),
                            selected = config.bottomLeftButtonAction,
                            labelProvider = { s.labelFor(it) },
                            onSelect = { action -> scope.launch { repository.setBottomSideButtonAction(isLeft = true, action = action) } },
                            modifier = Modifier.weight(1f)
                        )
                        LayoutBottomSideButtonPickerTile(
                            label = s.bottomRightButtonLabel(),
                            selected = config.bottomRightButtonAction,
                            labelProvider = { s.labelFor(it) },
                            onSelect = { action -> scope.launch { repository.setBottomSideButtonAction(isLeft = false, action = action) } },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    ExpandableGlassSection(
                        title = s.bottomSideCustomizeLabel(),
                        summary = "${bsBarHeight.toInt()} dp · ${bsBtnWidth.toInt()}×${bsBtnHeight.toInt()} dp · ${(bsPressScale * 100).toInt()}%",
                        expanded = bottomSideCustomizeExpanded,
                        onToggle = { bottomSideCustomizeExpanded = !bottomSideCustomizeExpanded }
                    ) {
                        LabeledSlider(
                            title = s.bottomSideBarHeightLabel(),
                            valueText = "${bsBarHeight.toInt()} dp",
                            value = bsBarHeight,
                            range = 26f..64f,
                            onChange = { bsBarHeight = it },
                            onChangeFinished = { scope.launch { repository.setBottomSideFloat("barHeight", bsBarHeight) } }
                        )
                        LabeledSlider(
                            title = s.bottomSideTopGapLabel(),
                            valueText = "${bsTopGap.toInt()} dp",
                            value = bsTopGap,
                            range = 0f..24f,
                            onChange = { bsTopGap = it },
                            onChangeFinished = { scope.launch { repository.setBottomSideFloat("topGap", bsTopGap) } }
                        )
                        LabeledSlider(
                            title = s.bottomSideBottomPadLabel(),
                            valueText = "${bsBottomPad.toInt()} dp",
                            value = bsBottomPad,
                            range = 0f..48f,
                            onChange = { bsBottomPad = it },
                            onChangeFinished = { scope.launch { repository.setBottomSideFloat("bottomPad", bsBottomPad) } }
                        )
                        LabeledSlider(
                            title = s.bottomSideSidePadLabel(),
                            valueText = "${bsSidePad.toInt()} dp",
                            value = bsSidePad,
                            range = 0f..32f,
                            onChange = { bsSidePad = it },
                            onChangeFinished = { scope.launch { repository.setBottomSideFloat("horizontalPad", bsSidePad) } }
                        )
                        LabeledSlider(
                            title = s.bottomSideBtnWidthLabel(),
                            valueText = "${bsBtnWidth.toInt()} dp",
                            value = bsBtnWidth,
                            range = 28f..68f,
                            onChange = { bsBtnWidth = it },
                            onChangeFinished = { scope.launch { repository.setBottomSideFloat("btnWidth", bsBtnWidth) } }
                        )
                        LabeledSlider(
                            title = s.bottomSideBtnHeightLabel(),
                            valueText = "${bsBtnHeight.toInt()} dp",
                            value = bsBtnHeight,
                            range = 24f..52f,
                            onChange = { bsBtnHeight = it },
                            onChangeFinished = { scope.launch { repository.setBottomSideFloat("btnHeight", bsBtnHeight) } }
                        )
                        LabeledSlider(
                            title = s.bottomSideIconSizeLabel(),
                            valueText = "${bsIconSize.toInt()} dp",
                            value = bsIconSize,
                            range = 14f..28f,
                            onChange = { bsIconSize = it },
                            onChangeFinished = { scope.launch { repository.setBottomSideFloat("iconSize", bsIconSize) } }
                        )
                        LabeledSlider(
                            title = s.bottomSideCornerRadiusLabel(),
                            valueText = "${bsCornerRadius.toInt()} dp",
                            value = bsCornerRadius,
                            range = 4f..28f,
                            onChange = { bsCornerRadius = it },
                            onChangeFinished = { scope.launch { repository.setBottomSideFloat("cornerRadius", bsCornerRadius) } }
                        )
                        LabeledSlider(
                            title = s.bottomSideOpacityLabel(),
                            valueText = "${(bsOpacity * 100).toInt()}%",
                            value = bsOpacity,
                            range = 0.15f..1.0f,
                            onChange = { bsOpacity = it },
                            onChangeFinished = { scope.launch { repository.setBottomSideFloat("opacity", bsOpacity) } }
                        )
                        LabeledSlider(
                            title = s.bottomSidePressScaleLabel(),
                            valueText = "${String.format(Locale.US, "%.2f", bsPressScale)}x",
                            value = bsPressScale,
                            range = 0.78f..1.12f,
                            onChange = { bsPressScale = it },
                            onChangeFinished = { scope.launch { repository.setBottomSideFloat("pressScale", bsPressScale) } }
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            ExpressiveSwitchRow(
                                title = s.bottomSidePressGlowLabel(),
                                checked = config.bottomSidePressGlowEnabled,
                                shape = expressiveShape(0, 2, SereneTokens.RadiusInner),
                                onCheckedChange = { scope.launch { repository.setBottomSideBool("pressGlow", it) } }
                            )
                            ExpressiveSwitchRow(
                                title = s.bottomSideFollowPadLabel(),
                                subtitle = s.bottomSideFollowPadSub(),
                                checked = config.bottomSideFollowBottomPad,
                                shape = expressiveShape(1, 2, SereneTokens.RadiusInner),
                                onCheckedChange = { scope.launch { repository.setBottomSideBool("followBottomPad", it) } }
                            )
                        }
                    }
                }
            }
        }

        ExpandableGlassSection(
            title = s.dimensions,
            summary = "${keyHeight.toInt()} dp · ${s.spaceWidth} ${String.format(Locale.US, "%.1f", spaceWeight)}x · ${s.bottomPadding} ${bottomPad.toInt()} dp",
            expanded = dimensionsExpanded,
            onToggle = { dimensionsExpanded = !dimensionsExpanded }
        ) {
            LabeledSlider(
                title = s.keyHeight,
                valueText = "${keyHeight.toInt()} dp",
                value = keyHeight,
                range = 36f..62f,
                onChange = { keyHeight = it },
                onChangeFinished = { scope.launch { repository.setFloat("keyHeight", keyHeight) } }
            )
            LabeledSlider(
                title = s.sidePadding,
                valueText = "${sidePad.toInt()} dp",
                value = sidePad,
                range = 0f..24f,
                onChange = { sidePad = it },
                onChangeFinished = { scope.launch { repository.setFloat("sidePad", sidePad) } }
            )
            LabeledSlider(
                title = s.bottomPadding,
                valueText = "${bottomPad.toInt()} dp",
                value = bottomPad,
                range = 2f..102f,
                onChange = { bottomPad = it },
                onChangeFinished = { scope.launch { repository.setFloat("bottomPad", bottomPad) } }
            )
            LabeledSlider(
                title = s.spaceWidth,
                valueText = "${String.format(Locale.US, "%.1f", spaceWeight)}x",
                value = spaceWeight,
                range = 2.4f..6.5f,
                onChange = { spaceWeight = it },
                onChangeFinished = { scope.launch { repository.setFloat("spaceWeight", spaceWeight) } }
            )
            LabeledSlider(
                title = s.commaAndPeriodWidth,
                valueText = "${String.format(Locale.US, "%.1f", punctWeight)}x",
                value = punctWeight,
                range = 0.6f..1.5f,
                onChange = { punctWeight = it },
                onChangeFinished = { scope.launch { repository.setFloat("punctWeight", punctWeight) } }
            )
            LabeledSlider(
                title = s.enterWidth,
                valueText = "${String.format(Locale.US, "%.1f", enterWeight)}x",
                value = enterWeight,
                range = 1.1f..2.6f,
                onChange = { enterWeight = it },
                onChangeFinished = { scope.launch { repository.setFloat("enterWeight", enterWeight) } }
            )
            LabeledSlider(
                title = s.sym123Width,
                valueText = "${String.format(Locale.US, "%.1f", symWeight)}x",
                value = symWeight,
                range = 0.9f..2.2f,
                onChange = { symWeight = it },
                onChangeFinished = { scope.launch { repository.setFloat("symWeight", symWeight) } }
            )
        }
    }
}
