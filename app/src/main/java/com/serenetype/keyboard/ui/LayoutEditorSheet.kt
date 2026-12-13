package com.serenetype.keyboard.ui
import com.serenetype.keyboard.data.*

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.RestartAlt
import com.serenetype.keyboard.ime.KeyboardIcons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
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

    val currentOrder by rememberUpdatedState(order)
    val currentTop by rememberUpdatedState(topButtons)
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(SereneTokens.InnerShape)
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                    ) {
                        optionalKeys.forEachIndexed { idx, (id, title) ->
                            val enabled = id in order
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { scope.launch { repository.toggleBottomKey(id) } }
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
                            if (idx < optionalKeys.lastIndex) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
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
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )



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
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(SereneTokens.InnerShape)
                            .background(MaterialTheme.colorScheme.surfaceContainer),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        TopBarButton.entries.forEachIndexed { idx, btn ->
                            val enabled = btn.id in topButtons
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { scope.launch { repository.toggleTopBarButton(btn.id) } }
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
                            if (idx < TopBarButton.entries.lastIndex) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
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
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )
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



private val CURATED_BOTTOM_SIDE_ACTIONS = listOf(
    BottomSideButtonAction.EMOJI,
    BottomSideButtonAction.VOICE,
    BottomSideButtonAction.LANGUAGE,
    BottomSideButtonAction.CLIPBOARD,
    BottomSideButtonAction.TEXT_EDIT,
    BottomSideButtonAction.ONE_HANDED,
    BottomSideButtonAction.HIDE_KEYBOARD,
    BottomSideButtonAction.SETTINGS,
    BottomSideButtonAction.OFF,
)

@Composable
private fun LayoutBottomSideButtonPickerTile(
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
                TextButton(onClick = { showPicker = false }) {
                    Text(s.actionCancel)
                }
            }
        )
    }
}
