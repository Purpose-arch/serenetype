package com.serenetype.keyboard.ime

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Movie
import android.graphics.SurfaceTexture
import android.graphics.drawable.AnimatedImageDrawable
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.util.LruCache
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.serenetype.keyboard.data.BottomBackdropType
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.theme.KeyboardPalette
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
    LaunchedEffect(path) {
        if (latestOnSample != null && path.isNotBlank()) {
            val sample = withContext(Dispatchers.IO) {
                decodeSampledBitmap(path, 128)?.let { sampleBitmapAverage(it) } ?: BackdropLightSample.Empty
            }
            latestOnSample?.invoke(sample)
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
                if (view.tag != path) {
                    view.tag = path
                    runCatching {
                        val source = ImageDecoder.createSource(File(path))
                        val drawable = ImageDecoder.decodeDrawable(source)
                        view.setImageDrawable(drawable)
                        (drawable as? AnimatedImageDrawable)?.start()
                    }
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
            update = { view -> view.setGifPath(path) }
        )
    }
}

@Suppress("DEPRECATION")
private class LegacyGifView(context: Context) : View(context) {
    private var movie: Movie? = null
    private var startTimeMs: Long = 0L
    private var currentPath: String = ""

    fun setGifPath(path: String) {
        if (currentPath == path) return
        currentPath = path
        movie = runCatching { Movie.decodeFile(path) }.getOrNull()
        startTimeMs = 0L
        invalidate()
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

