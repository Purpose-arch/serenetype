package com.serenetype.keyboard.ime

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.CopyPasteAnimStyle
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.TranslateDoneAnim
import com.serenetype.keyboard.data.TranslateWaitAnim
import com.serenetype.keyboard.data.translateUndoLabel
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
internal fun TranslateWaitOverlay(
    active: Boolean,
    style: TranslateWaitAnim,
    accent: Color,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    if (!active || style == TranslateWaitAnim.NONE) return
    val fadeIn = remember { Animatable(0f) }
    LaunchedEffect(active) {
        fadeIn.animateTo(1f, tween(160, easing = SereneMotion.ButterEase))
    }
    val infinite = rememberInfiniteTransition(label = "TranslateWait")
    when (style) {
        TranslateWaitAnim.SHIMMER -> {
            val phase by infinite.animateFloat(
                initialValue = -0.6f,
                targetValue = 1.6f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1050, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "TranslateShimmerPhase",
            )
            Canvas(modifier = modifier.fillMaxSize().clip(shape).graphicsLayer { alpha = fadeIn.value }) {
                val band = size.width * 0.55f
                val cx = size.width * phase
                val brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, accent.copy(alpha = 0.28f), Color.White.copy(alpha = 0.34f), accent.copy(alpha = 0.22f), Color.Transparent),
                    start = Offset(cx - band, 0f),
                    end = Offset(cx + band, size.height),
                )
                drawRect(brush = brush)
            }
        }
        TranslateWaitAnim.ORBITAL_RING -> {
            val angle by infinite.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(900, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "TranslateOrbitAngle",
            )
            Canvas(modifier = modifier.size(24.dp).graphicsLayer { alpha = fadeIn.value }) {
                val stroke = 2.dp.toPx()
                val inset = stroke
                val d = size.minDimension - inset * 2f
                drawArc(
                    color = accent.copy(alpha = 0.85f),
                    startAngle = angle,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(d, d),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }
        TranslateWaitAnim.NONE -> Unit
    }
}

@Composable
internal fun TranslateDoneOverlay(
    doneState: TranslateUiState.Done?,
    errorTick: Int,
    style: TranslateDoneAnim,
    palette: KeyboardPalette,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    val sweep = remember { Animatable(-0.5f) }
    val flash = remember { Animatable(0f) }
    val reveal = remember { Animatable(0f) }
    val strokeTrim = remember { Animatable(0f) }
    val errorFlash = remember { Animatable(0f) }

    LaunchedEffect(doneState?.tick) {
        if (doneState != null && style != TranslateDoneAnim.NONE) {
            sweep.snapTo(-0.5f)
            flash.snapTo(0.85f)
            reveal.snapTo(0f)
            strokeTrim.snapTo(0f)
            coroutineScope {
                launch { sweep.animateTo(1.5f, tween(420, easing = SereneMotion.ButterEase)) }
                launch { flash.animateTo(0f, tween(460, easing = FastOutSlowInEasing)) }
                launch { reveal.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 420f)) }
                if (style == TranslateDoneAnim.INK_RESOLVE) {
                    launch { strokeTrim.animateTo(1f, tween(260, easing = SereneMotion.ButterEase)) }
                }
            }
        } else {
            coroutineScope {
                launch { reveal.animateTo(0f, tween(180, easing = SereneMotion.ButterEase)) }
                launch { strokeTrim.animateTo(0f, tween(160, easing = SereneMotion.ButterEase)) }
                launch { flash.animateTo(0f, tween(140)) }
            }
        }
    }

    LaunchedEffect(errorTick) {
        if (errorTick > 0) {
            errorFlash.snapTo(0.6f)
            errorFlash.animateTo(0f, tween(340, easing = FastOutSlowInEasing))
        }
    }

    val accent = palette.accent

    // Sweep / flash surface layer
    if (style != TranslateDoneAnim.NONE && (flash.value > 0.01f || errorFlash.value > 0.01f)) {
        Canvas(modifier = modifier.fillMaxSize().clip(shape)) {
            if (flash.value > 0.01f && (style == TranslateDoneAnim.GLASS_SWEEP || style == TranslateDoneAnim.PRISM_WAVE || style == TranslateDoneAnim.CAPSULE_UNDO)) {
                val band = size.width * 0.65f
                val cx = size.width * sweep.value
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            accent.copy(alpha = 0.34f * flash.value),
                            Color.White.copy(alpha = 0.42f * flash.value),
                            accent.copy(alpha = 0.20f * flash.value),
                            Color.Transparent,
                        ),
                        start = Offset(cx - band, 0f),
                        end = Offset(cx + band, size.height),
                    )
                )
            }
            if (errorFlash.value > 0.01f) {
                drawRect(color = Color(0xFFFF453A).copy(alpha = 0.22f * errorFlash.value))
            }
        }
    }

    // Foreground result indicator
    val rev = reveal.value
    if (doneState != null && rev > 0.02f) {
        when (style) {
            TranslateDoneAnim.GLASS_SWEEP, TranslateDoneAnim.PRISM_WAVE -> {
                val langText = if (doneState.reverted) "↺" else doneState.targetLang.lowercase(Locale.ROOT)
                Box(
                    modifier = modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = rev
                            scaleX = 0.84f + 0.16f * rev
                            scaleY = 0.84f + 0.16f * rev
                            translationY = (1f - rev) * 4f
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = langText,
                        color = accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp,
                        maxLines = 1,
                    )
                }
            }
            TranslateDoneAnim.INK_RESOLVE -> {
                val src = remember { Path() }
                val dst = remember { Path() }
                val pm = remember { PathMeasure() }
                Canvas(
                    modifier = modifier
                        .size(20.dp)
                        .graphicsLayer {
                            alpha = rev
                            scaleX = 0.86f + 0.14f * rev
                            scaleY = 0.86f + 0.14f * rev
                        },
                ) {
                    val w = size.width
                    val h = size.height
                    val stroke = (size.minDimension / 24f) * 2.5f
                    src.rewind()
                    src.moveTo(w * 0.20f, h * 0.56f)
                    src.lineTo(w * 0.42f, h * 0.76f)
                    src.lineTo(w * 0.82f, h * 0.28f)
                    dst.rewind()
                    pm.setPath(src, false)
                    pm.getSegment(0f, pm.length * strokeTrim.value, dst, true)
                    drawPath(
                        path = dst,
                        color = accent,
                        style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }
            TranslateDoneAnim.CAPSULE_UNDO -> {
                val s = LocalAppStrings.current
                Row(
                    modifier = modifier
                        .padding(horizontal = 4.dp)
                        .graphicsLayer {
                            alpha = rev
                            scaleX = 0.86f + 0.14f * rev
                            scaleY = 0.86f + 0.14f * rev
                        },
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = s.translateUndoLabel(),
                        tint = accent,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = if (doneState.reverted) "↺" else doneState.targetLang.lowercase(Locale.ROOT),
                        color = accent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp,
                        maxLines = 1,
                    )
                }
            }
            TranslateDoneAnim.GLYPH_MORPH -> {
                val trim = strokeTrim.value.coerceIn(0f, 1f).takeIf { it > 0f } ?: rev
                Canvas(
                    modifier = modifier
                        .size(20.dp)
                        .graphicsLayer { alpha = rev; scaleX = 0.88f + 0.12f * rev; scaleY = 0.88f + 0.12f * rev },
                ) {
                    val w = size.width
                    val h = size.height
                    val stroke = 2.dp.toPx()
                    listOf(0.28f, 0.52f, 0.74f).forEachIndexed { idx, yf ->
                        val local = ((trim * 1.4f) - idx * 0.18f).coerceIn(0f, 1f)
                        val startX = w * (0.18f + (1f - local) * 0.10f)
                        val endX = w * (0.82f - idx * 0.10f)
                        drawLine(
                            color = accent.copy(alpha = 0.90f * local),
                            start = Offset(startX, h * yf),
                            end = Offset(startX + (endX - startX) * local, h * yf),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }
            TranslateDoneAnim.SCAN_BEAM -> {
                Canvas(
                    modifier = modifier
                        .fillMaxSize()
                        .clip(shape)
                        .graphicsLayer { alpha = (1f - ((sweep.value + 0.5f) * 0.5f).coerceIn(0f, 1f) * 0.35f) * rev },
                ) {
                    val beamX = size.width * sweep.value
                    val beamW = 2.dp.toPx()
                    drawRect(
                        color = accent.copy(alpha = 0.85f),
                        topLeft = Offset(beamX - beamW / 2f, 0f),
                        size = Size(beamW, size.height),
                    )
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, accent.copy(alpha = 0.25f), Color.Transparent),
                            startX = beamX - 16.dp.toPx(),
                            endX = beamX + 16.dp.toPx(),
                        ),
                    )
                }
            }
            TranslateDoneAnim.NONE -> Unit
        }
    }
}

/**
 * Full-panel radial wave emitted from the translate button when [TranslateDoneAnim.PRISM_WAVE] finishes.
 */
@Composable
internal fun TopBarPrismWaveOverlay(
    progress: Float,
    originFractionX: Float,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    if (progress <= 0f || progress >= 1f) return
    Canvas(modifier = modifier.fillMaxSize()) {
        val origin = Offset(size.width * originFractionX.coerceIn(0f, 1f), size.height * 0.5f)
        val maxR = size.width * 1.15f
        val r = maxR * progress
        val alpha = (1f - progress) * 0.34f
        val brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to Color.Transparent,
                0.65f to accent.copy(alpha = alpha * 0.35f),
                0.88f to Color.White.copy(alpha = alpha * 0.85f),
                1.0f to Color.Transparent,
            ),
            center = origin,
            radius = r.coerceAtLeast(1f),
        )
        drawRect(brush = brush)
    }
}

/**
 * Copy ghost-card flight / Vacuum pulse on Clipboard / Paste liquid pour overlay.
 */
@Composable
internal fun CopyGhostOverlay(
    tick: Int,
    style: CopyPasteAnimStyle,
    accent: Color,
    targetDeltaX: Float,
    modifier: Modifier = Modifier,
) {
    if (style != CopyPasteAnimStyle.LIQUID_GLASS) return
    val p = remember { Animatable(0f) }
    LaunchedEffect(tick) {
        if (tick > 0) {
            p.snapTo(0f)
            p.animateTo(1f, tween(300, easing = SereneMotion.ButterEase))
        }
    }
    val v = p.value
    if (v <= 0f || v >= 1f) return
    Canvas(modifier = modifier.fillMaxSize()) {
        val cardW = 14.dp.toPx() * (1f - 0.55f * v)
        val cardH = 16.dp.toPx() * (1f - 0.55f * v)
        val cx = size.width * 0.5f + targetDeltaX * v
        val cy = size.height * 0.5f - (14.dp.toPx() * kotlin.math.sin(v * Math.PI).toFloat())
        val a = (1f - v) * 0.85f
        drawRoundRect(
            color = accent.copy(alpha = 0.22f * a),
            topLeft = Offset(cx - cardW / 2f, cy - cardH / 2f),
            size = Size(cardW, cardH),
            cornerRadius = CornerRadius(3.5.dp.toPx()),
        )
        drawRoundRect(
            color = accent.copy(alpha = a),
            topLeft = Offset(cx - cardW / 2f, cy - cardH / 2f),
            size = Size(cardW, cardH),
            cornerRadius = CornerRadius(3.5.dp.toPx()),
            style = Stroke(width = 1.4.dp.toPx()),
        )
    }
}

@Composable
internal fun ClipboardVacuumPulseOverlay(
    tick: Int,
    style: CopyPasteAnimStyle,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    if (style != CopyPasteAnimStyle.LIQUID_GLASS) return
    val p = remember { Animatable(0f) }
    LaunchedEffect(tick) {
        if (tick > 0) {
            p.snapTo(0f)
            p.animateTo(1f, tween(280, easing = SereneMotion.ButterEase))
        }
    }
    val v = p.value
    if (v <= 0f || v >= 1f) return
    Canvas(modifier = modifier.fillMaxSize()) {
        // Ring contracts INWARD (1.55x -> 0.55x) as if text was pulled into the glass icon.
        val r = (size.minDimension * 0.5f) * (1.35f - 0.85f * v)
        val a = kotlin.math.sin(v * Math.PI).toFloat() * 0.8f
        drawCircle(
            color = accent.copy(alpha = a),
            radius = r,
            center = Offset(size.width * 0.5f, size.height * 0.5f),
            style = Stroke(width = 1.6.dp.toPx()),
        )
    }
}

@Composable
internal fun PasteLiquidPourOverlay(
    tick: Int,
    style: CopyPasteAnimStyle,
    accent: Color,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    if (style != CopyPasteAnimStyle.LIQUID_GLASS) return
    val p = remember { Animatable(0f) }
    LaunchedEffect(tick) {
        if (tick > 0) {
            p.snapTo(0f)
            p.animateTo(1f, tween(260, easing = SereneMotion.ButterEase))
        }
    }
    val v = p.value
    if (v <= 0f || v >= 1f) return
    Canvas(modifier = modifier.fillMaxSize().clip(shape)) {
        val dropTop = -size.height * 0.35f + size.height * 1.15f * v
        val dropH = size.height * 0.85f
        val a = kotlin.math.sin(v * Math.PI).toFloat() * 0.42f
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, accent.copy(alpha = a), Color.White.copy(alpha = a * 0.6f), Color.Transparent),
                startY = dropTop,
                endY = dropTop + dropH,
            )
        )
    }
}
