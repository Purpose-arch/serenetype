package com.serenetype.keyboard.ui
import com.serenetype.keyboard.data.*

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.data.CustomThemeSpec
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.KeyboardThemeEngine
import com.serenetype.keyboard.theme.SereneMotion
import java.util.Locale
import java.util.UUID
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeEditorDialog(
    initial: CustomThemeSpec?,
    config: KeyboardConfig,
    onDismiss: () -> Unit,
    onSave: (CustomThemeSpec) -> Unit
) {
    val s = LocalAppStrings.current
    var name by remember(initial?.id) { mutableStateOf(initial?.name ?: s.themeNewTitle) }
    var trayHex by remember(initial?.id) { mutableStateOf(initial?.trayColorHex ?: "#18181B") }
    var keyHex by remember(initial?.id) { mutableStateOf(initial?.keyColorHex ?: "#2C2C2E") }
    var funcHex by remember(initial?.id) { mutableStateOf(initial?.funcKeyColorHex ?: "#3A3A3C") }
    var textHex by remember(initial?.id) { mutableStateOf(initial?.textColorHex ?: "#FFFFFF") }
    var accentHex by remember(initial?.id) { mutableStateOf(initial?.accentColorHex ?: "#0A84FF") }
    var topActionHex by remember(initial?.id) { mutableStateOf(initial?.topActionColorHex?.takeIf { it.isNotBlank() } ?: "#5E5CE6") }
    val topActionLabel = when (s.actionCancel) {
        "отмена" -> "кнопки сверху"
        "скасувати" -> "кнопки зверху"
        else -> "top actions"
    }

    // Active color wheel target: pair(roleLabel, currentHex)
    var pickerTarget by remember { mutableStateOf<String?>(null) }

    val allHexValid = KeyboardThemeEngine.isValidHexColor(trayHex) &&
        KeyboardThemeEngine.isValidHexColor(keyHex) &&
        KeyboardThemeEngine.isValidHexColor(funcHex) &&
        KeyboardThemeEngine.isValidHexColor(textHex) &&
        KeyboardThemeEngine.isValidHexColor(accentHex) &&
        KeyboardThemeEngine.isValidHexColor(topActionHex)

    val previewPalette = remember(trayHex, keyHex, funcHex, textHex, accentHex, topActionHex) {
        val tray = KeyboardThemeEngine.parseHexColor(trayHex, Color(0xFF18181B))
        val key = KeyboardThemeEngine.parseHexColor(keyHex, Color(0xFF2C2C2E))
        val func = KeyboardThemeEngine.parseHexColor(funcHex, Color(0xFF3A3A3C))
        val text = KeyboardThemeEngine.parseHexColor(textHex, Color.White)
        val accent = KeyboardThemeEngine.parseHexColor(accentHex, Color(0xFF0A84FF))
        val accentText = if (accent.luminance() > 0.55f) Color.Black else Color.White
        val topAction = KeyboardThemeEngine.parseHexColor(topActionHex, Color(0xFF5E5CE6))
        val topActionText = if (topAction.luminance() > 0.55f) Color.Black else Color.White
        KeyboardPalette(
            trayBackground = tray,
            topBarBackground = tray,
            keyBackground = key,
            keyPressedBackground = key.copy(alpha = 0.78f),
            funcKeyBackground = func,
            funcKeyPressedBackground = func.copy(alpha = 0.78f),
            keyText = text,
            secondaryText = text.copy(alpha = 0.65f),
            keyShadow = Color.Black.copy(alpha = 0.25f),
            keyBorder = text.copy(alpha = 0.12f),
            accent = accent,
            accentText = accentText,
            topActionHighlight = topAction,
            topActionHighlightText = topActionText,
            popupBackground = key,
            popupText = text,
            divider = text.copy(alpha = 0.08f)
        )
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { GlassSheetDragHandle() },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = SereneTokens.RadiusOuter, topEnd = SereneTokens.RadiusOuter),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (initial == null) s.themeNewTitle else s.themeEditTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            KeyboardMiniPreview(
                config = config,
                palette = previewPalette
            )

            GlassTextField(
                value = name,
                onValueChange = { name = it },
                label = s.themeNameLabel,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            ColorFieldRow(s.themeTray, trayHex, onChange = { trayHex = it }, onOpenWheel = { pickerTarget = s.themeTray })
            ColorFieldRow(s.themeKeys, keyHex, onChange = { keyHex = it }, onOpenWheel = { pickerTarget = s.themeKeys })
            ColorFieldRow(s.themeFuncKeys, funcHex, onChange = { funcHex = it }, onOpenWheel = { pickerTarget = s.themeFuncKeys })
            ColorFieldRow(s.themeText, textHex, onChange = { textHex = it }, onOpenWheel = { pickerTarget = s.themeText })
            ColorFieldRow(s.themeAccent, accentHex, onChange = { accentHex = it }, onOpenWheel = { pickerTarget = s.themeAccent })
            ColorFieldRow(topActionLabel, topActionHex, onChange = { topActionHex = it }, onOpenWheel = { pickerTarget = topActionLabel })

            LiquidGlassPillButton(
                text = s.actionSave,
                enabled = allHexValid,
                onClick = {
                    onSave(
                        CustomThemeSpec(
                            id = initial?.id ?: "custom_${UUID.randomUUID()}",
                            name = name.ifBlank { "custom" },
                            trayColorHex = normalizeHex(trayHex),
                            keyColorHex = normalizeHex(keyHex),
                            funcKeyColorHex = normalizeHex(funcHex),
                            textColorHex = normalizeHex(textHex),
                            accentColorHex = normalizeHex(accentHex),
                            topActionColorHex = normalizeHex(topActionHex)
                        )
                    )
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = SereneTokens.InnerShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            )
        }
    }

    pickerTarget?.let { role ->
        val currentHex = when (role) {
            s.themeTray -> trayHex
            s.themeKeys -> keyHex
            s.themeFuncKeys -> funcHex
            s.themeText -> textHex
            topActionLabel -> topActionHex
            else -> accentHex
        }
        ColorWheelPickerDialog(
            title = role,
            initialColor = KeyboardThemeEngine.parseHexColor(currentHex, Color(0xFF0A84FF)),
            onDismiss = { pickerTarget = null },
            onConfirm = { newHex ->
                when (role) {
                    s.themeTray -> trayHex = newHex
                    s.themeKeys -> keyHex = newHex
                    s.themeFuncKeys -> funcHex = newHex
                    s.themeText -> textHex = newHex
                    topActionLabel -> topActionHex = newHex
                    else -> accentHex = newHex
                }
                pickerTarget = null
            }
        )
    }
}

@Composable
private fun ColorFieldRow(
    label: String,
    hex: String,
    onChange: (String) -> Unit,
    onOpenWheel: () -> Unit
) {
    val s = LocalAppStrings.current
    val isValid = KeyboardThemeEngine.isValidHexColor(hex)
    val parsed = KeyboardThemeEngine.parseHexColor(hex, Color.Gray)
    val animatedSwatch by animateColorAsState(parsed, SereneMotion.ColorTween, label = "ThemeRowSwatch")
    val iconTint = if (parsed.luminance() > 0.55f) Color.Black.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.90f)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(animatedSwatch)
                    .border(1.2.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    .clickable(onClick = onOpenWheel),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Colorize,
                    contentDescription = String.format(Locale.ROOT, s.themePickColor, label),
                    tint = iconTint,
                    modifier = Modifier.size(16.dp)
                )
            }
            GlassTextField(
                value = hex,
                onValueChange = onChange,
                isError = !isValid,
                singleLine = true,
                modifier = Modifier.width(126.dp),
                textStyle = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
internal fun ColorWheelPickerDialog(
    title: String,
    initialColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val str = LocalAppStrings.current
    val initHsv = remember(initialColor) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initialColor.toArgb(), it) }
    }
    var hue by remember(initialColor) { mutableFloatStateOf(initHsv[0]) }
    var sat by remember(initialColor) { mutableFloatStateOf(initHsv[1]) }
    var value by remember(initialColor) { mutableFloatStateOf(initHsv[2]) }
    var hexText by remember(initialColor) { mutableStateOf(colorToHex(initialColor)) }

    val selectedColor = remember(hue, sat, value) {
        Color.hsv(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f))
    }
    val pureHueSatColor = remember(hue, sat) {
        Color.hsv(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), 1f)
    }
    val hexValid = KeyboardThemeEngine.isValidHexColor(hexText)

    fun syncHexFromHsv(h: Float, s: Float, v: Float) {
        val c = Color.hsv(h.coerceIn(0f, 360f), s.coerceIn(0f, 1f), v.coerceIn(0f, 1f))
        hexText = colorToHex(c)
    }

    val wheelColors = remember {
        listOf(
            Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red
        )
    }

    GlassDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(selectedColor)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                )
                Text(title, fontWeight = FontWeight.SemiBold)
            }
        },
        content = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Circular Hue + Saturation Wheel
                Box(
                    modifier = Modifier.size(216.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    down.consume()

                                    fun updateFromOffset(pos: Offset) {
                                        val cx = size.width / 2f
                                        val cy = size.height / 2f
                                        val r = (minOf(size.width, size.height) / 2f).coerceAtLeast(1f)
                                        val dx = pos.x - cx
                                        val dy = pos.y - cy
                                        val dist = hypot(dx, dy).coerceAtMost(r)
                                        val angleDeg = ((atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat() + 360f) % 360f
                                        hue = angleDeg
                                        sat = (dist / r).coerceIn(0f, 1f)
                                        syncHexFromHsv(hue, sat, value)
                                    }

                                    updateFromOffset(down.position)
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) break
                                        change.consume()
                                        updateFromOffset(change.position)
                                    }
                                }
                            }
                    ) {
                        val radius = size.minDimension / 2f
                        val center = Offset(size.width / 2f, size.height / 2f)

                        drawCircle(
                            brush = Brush.sweepGradient(wheelColors, center = center),
                            radius = radius,
                            center = center
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White, Color.Transparent),
                                center = center,
                                radius = radius
                            ),
                            radius = radius,
                            center = center
                        )
                        if (value < 1f) {
                            drawCircle(
                                color = Color.Black.copy(alpha = (1f - value).coerceIn(0f, 0.92f)),
                                radius = radius,
                                center = center
                            )
                        }
                        drawCircle(
                            color = Color.White.copy(alpha = 0.25f),
                            radius = radius,
                            center = center,
                            style = Stroke(width = 1.5.dp.toPx())
                        )

                        val rad = (hue * PI / 180.0).toFloat()
                        val thumbDist = sat * radius
                        val thumbPos = Offset(
                            center.x + cos(rad) * thumbDist,
                            center.y + sin(rad) * thumbDist
                        )
                        drawCircle(
                            color = selectedColor,
                            radius = 9.dp.toPx(),
                            center = thumbPos
                        )
                        drawCircle(
                            color = if (selectedColor.luminance() > 0.55f) Color.Black else Color.White,
                            radius = 9.dp.toPx(),
                            center = thumbPos,
                            style = Stroke(width = 2.2.dp.toPx())
                        )
                    }
                }

                // Brightness bar (Black -> Color -> White saturation control)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        str.themeBrightness,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                            .clip(CircleShape)
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    down.consume()

                                    fun updateVal(x: Float) {
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        value = (x / w).coerceIn(0f, 1f)
                                        syncHexFromHsv(hue, sat, value)
                                    }

                                    updateVal(down.position.x)
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) break
                                        change.consume()
                                        updateVal(change.position.x)
                                    }
                                }
                            }
                    ) {
                        val cr = CornerRadius(size.height / 2f, size.height / 2f)
                        drawRoundRect(
                            brush = Brush.horizontalGradient(listOf(Color.Black, pureHueSatColor)),
                            cornerRadius = cr
                        )
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.25f),
                            cornerRadius = cr,
                            style = Stroke(width = 1.dp.toPx())
                        )
                        val thumbX = (value * size.width).coerceIn(size.height / 2f, size.width - size.height / 2f)
                        drawCircle(
                            color = selectedColor,
                            radius = size.height * 0.42f,
                            center = Offset(thumbX, size.height / 2f)
                        )
                        drawCircle(
                            color = Color.White,
                            radius = size.height * 0.42f,
                            center = Offset(thumbX, size.height / 2f),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }

                GlassTextField(
                    value = hexText,
                    onValueChange = { raw ->
                        hexText = raw
                        if (KeyboardThemeEngine.isValidHexColor(raw)) {
                            val parsed = KeyboardThemeEngine.parseHexColor(raw, selectedColor)
                            val hsv = FloatArray(3)
                            android.graphics.Color.colorToHSV(parsed.toArgb(), hsv)
                            if (hsv[1] > 0.001f) hue = hsv[0]
                            sat = hsv[1]
                            value = hsv[2]
                        }
                    },
                    label = "hex",
                    isError = !hexValid,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            LiquidGlassPillButton(
                text = str.actionApply,
                enabled = hexValid,
                onClick = {
                    val clean = hexText.trim().removePrefix("#")
                    val out = if (clean.length == 8) {
                        "#${clean.uppercase(Locale.US)}"
                    } else {
                        colorToHex(KeyboardThemeEngine.parseHexColor(hexText, selectedColor))
                    }
                    onConfirm(out)
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
        dismissButton = {
            LiquidGlassPillButton(
                text = str.actionCancel,
                onClick = onDismiss,
            )
        }
    )
}

private fun normalizeHex(raw: String): String {
    val clean = raw.trim().removePrefix("#").uppercase(Locale.US)
    return "#$clean"
}

private fun colorToHex(color: Color): String {
    val rgb = color.toArgb() and 0xFFFFFF
    return String.format(Locale.US, "#%06X", rgb)
}
