package com.serenetype.keyboard.ime

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.theme.SereneMotion
import kotlin.math.PI
import kotlin.math.sin

@Composable
internal fun IosDictationWaveform(
    rms: Float,
    accentColor: Color,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    height: Dp = 28.dp,
    compact: Boolean = true,
) {
    val smoothRms by animateFloatAsState(
        targetValue = if (isActive) rms.coerceIn(0.06f, 1f) else 0.03f,
        animationSpec = SereneMotion.PressSpring,
        label = "IosWaveformRms"
    )
    val phaseState = if (isActive) {
        val infiniteTransition = rememberInfiniteTransition(label = "IosWavePhase")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "WavePhase"
        )
    } else {
        null
    }

    val density = androidx.compose.ui.platform.LocalDensity.current
    val strokeMain = remember(compact, density) {
        Stroke(
            width = with(density) { (if (compact) 2.2.dp else 2.8.dp).toPx() },
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
    }
    val strokeSoft = remember(compact, density) {
        Stroke(
            width = with(density) { (if (compact) 1.5.dp else 2.0.dp).toPx() },
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
    }
    val path1 = remember { Path() }
    val path2 = remember { Path() }
    val path3 = remember { Path() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val w = size.width
        val h = size.height
        if (w <= 2f || h <= 2f) return@Canvas

        val phase = phaseState?.value ?: 0f
        val cy = h * 0.5f
        val maxAmp = (h * (if (compact) 0.40f else 0.36f)) * smoothRms
        val steps = if (compact) 48 else 72

        fun buildSineWave(target: Path, freq: Float, phaseShift: Float, ampScale: Float) {
            target.rewind()
            for (i in 0..steps) {
                val t = i.toFloat() / steps.toFloat()
                val x = t * w
                // Taper smoothly at left/right edges like Apple Dictation
                val envelope = sin(t * PI).toFloat()
                val env = envelope * envelope
                val y = cy + sin((t * freq * 2.0 * PI + phase + phaseShift)).toFloat() * maxAmp * ampScale * env
                if (i == 0) target.moveTo(x, y) else target.lineTo(x, y)
            }
        }

        buildSineWave(path1, freq = 2.6f, phaseShift = 0f, ampScale = 1.0f)
        buildSineWave(path2, freq = 3.4f, phaseShift = 1.35f, ampScale = 0.68f)
        buildSineWave(path3, freq = 1.8f, phaseShift = 2.7f, ampScale = 0.45f)

        drawPath(path3, color = accentColor.copy(alpha = 0.28f), style = strokeSoft)
        drawPath(path2, color = accentColor.copy(alpha = 0.52f), style = strokeSoft)
        drawPath(path1, color = accentColor.copy(alpha = 0.94f), style = strokeMain)

        if (smoothRms < 0.08f) {
            drawLine(
                color = accentColor.copy(alpha = 0.35f),
                start = Offset(w * 0.1f, cy),
                end = Offset(w * 0.9f, cy),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}
