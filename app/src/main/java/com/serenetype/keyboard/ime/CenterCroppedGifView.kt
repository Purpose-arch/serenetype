package com.serenetype.keyboard.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.ImageView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
internal fun CenterCroppedGifView(
    path: String,
    onLightSample: ((BackdropLightSample) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val latestOnSample by rememberUpdatedState(onLightSample)
    var decodedDrawable by remember(path) { mutableStateOf<Drawable?>(null) }
    var decodedMovie by remember(path) { mutableStateOf<Any?>(null) }

    LaunchedEffect(path) {
        if (path.isBlank()) {
            decodedDrawable = null
            decodedMovie = null
            return@LaunchedEffect
        }
        withContext(Dispatchers.IO) {
            if (latestOnSample != null) {
                val bmp = decodeSampledBitmap(path, 128)
                val sample = if (bmp != null) {
                    try {
                        sampleBitmapAverage(bmp)
                    } finally {
                        bmp.recycle()
                    }
                } else {
                    BackdropLightSample.Empty
                }
                withContext(Dispatchers.Main.immediate) {
                    latestOnSample?.invoke(sample)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val drawable = runCatching {
                    val source = ImageDecoder.createSource(File(path))
                    ImageDecoder.decodeDrawable(source)
                }.getOrNull()
                withContext(Dispatchers.Main.immediate) {
                    decodedDrawable = drawable
                }
            } else {
                @Suppress("DEPRECATION")
                val movie = runCatching { android.graphics.Movie.decodeFile(path) }.getOrNull()
                withContext(Dispatchers.Main.immediate) {
                    decodedMovie = movie
                }
            }
        }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        AndroidView(
            modifier = modifier,
            factory = { ctx ->
                ImageView(ctx).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }
            },
            update = { view ->
                val next = decodedDrawable
                if (view.drawable !== next) {
                    (view.drawable as? AnimatedImageDrawable)?.stop()
                    view.setImageDrawable(next)
                    (next as? AnimatedImageDrawable)?.start()
                }
            },
            onRelease = { view ->
                (view.drawable as? AnimatedImageDrawable)?.stop()
                view.setImageDrawable(null)
            }
        )
    } else {
        AndroidView(
            modifier = modifier,
            factory = { ctx -> LegacyGifView(ctx) },
            update = { view -> view.setMovie(path, decodedMovie) }
        )
    }
}

@Suppress("DEPRECATION")
private class LegacyGifView(context: Context) : View(context) {
    private var movie: android.graphics.Movie? = null
    private var startTimeMs: Long = 0L
    private var currentPath: String = ""

    fun setMovie(path: String, nextMovie: Any?) {
        val typed = nextMovie as? android.graphics.Movie
        if (currentPath == path && movie === typed) return
        currentPath = path
        movie = typed
        startTimeMs = 0L
        invalidate()
    }

    override fun onDetachedFromWindow() {
        movie = null
        startTimeMs = 0L
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val m = movie ?: return
        val mw = m.width().coerceAtLeast(1)
        val mh = m.height().coerceAtLeast(1)
        val now = SystemClock.uptimeMillis()
        if (startTimeMs == 0L) startTimeMs = now
        val dur = m.duration().coerceAtLeast(1000)
        m.setTime(((now - startTimeMs) % dur).toInt())

        val scale = maxOf(width.toFloat() / mw, height.toFloat() / mh)
        val dx = (width - mw * scale) * 0.5f
        val dy = (height - mh * scale) * 0.5f
        canvas.save()
        canvas.translate(dx, dy)
        canvas.scale(scale, scale)
        m.draw(canvas, 0f, 0f)
        canvas.restore()
        if (isAttachedToWindow && visibility == VISIBLE) {
            postInvalidateOnAnimation()
        }
    }
}
