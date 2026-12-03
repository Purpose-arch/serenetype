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
import android.media.MediaPlayer
import android.os.Build
import android.os.SystemClock
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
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
internal fun BottomBackdropLayer(
    config: KeyboardConfig,
    palette: KeyboardPalette,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clippedModifier = modifier.clipToBounds()
    when (config.bottomBackdropType) {
        BottomBackdropType.NONE -> {
            Box(modifier = clippedModifier.background(palette.trayBackground))
        }
        BottomBackdropType.COLOR -> {
            Box(modifier = clippedModifier.background(Color(config.bottomBackdropColorArgb)))
        }
        BottomBackdropType.IMAGE -> {
            val targetWidthPx = context.resources.displayMetrics.widthPixels.coerceAtLeast(720)
            val bitmap by produceState<Bitmap?>(initialValue = null, config.bottomBackdropPath, targetWidthPx) {
                value = if (config.bottomBackdropPath.isNotBlank()) {
                    withContext(Dispatchers.IO) {
                        decodeSampledBitmap(config.bottomBackdropPath, targetWidthPx)
                    }
                } else null
            }
            Box(modifier = clippedModifier.background(palette.trayBackground)) {
                val bmp = bitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        BottomBackdropType.VIDEO -> {
            val path = config.bottomBackdropPath
            val fileExists = path.isNotBlank() && File(path).exists()
            Box(modifier = clippedModifier.background(palette.trayBackground)) {
                if (fileExists) {
                    if (path.endsWith(".gif", ignoreCase = true)) {
                        CenterCroppedGifView(path = path, modifier = Modifier.fillMaxSize())
                    } else {
                        CenterCroppedVideoView(path = path, modifier = Modifier.fillMaxSize())
                    }
                }
            }
        }
    }
}

private fun decodeSampledBitmap(path: String, reqWidth: Int): Bitmap? = runCatching {
    val file = File(path)
    if (!file.exists()) return null
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, opts)
    var sample = 1
    while (opts.outWidth / sample > reqWidth * 2) {
        sample *= 2
    }
    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
    BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
}.getOrNull()

@Composable
private fun CenterCroppedGifView(path: String, modifier: Modifier = Modifier) {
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
        postInvalidateOnAnimation()
    }
}

@Composable
private fun CenterCroppedVideoView(path: String, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            LoopingVideoTextureView(ctx).apply {
                setVideoPath(path)
            }
        },
        update = { view ->
            view.setVideoPath(path)
        },
        onRelease = { view ->
            view.releasePlayer()
        }
    )
}

private class LoopingVideoTextureView(context: Context) : TextureView(context) {
    private var mediaPlayer: MediaPlayer? = null
    private var currentPath: String = ""
    private var videoW: Int = 0
    private var videoH: Int = 0
    private var activeSurface: Surface? = null

    init {
        isOpaque = true
        surfaceTextureListener = object : SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                activeSurface = Surface(st)
                startPlayerIfReady()
            }

            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
                applyCenterCropTransform(w, h)
            }

            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                releasePlayer()
                activeSurface?.release()
                activeSurface = null
                return true
            }

            override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
        }
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        val mp = mediaPlayer ?: return
        runCatching {
            if (visibility == VISIBLE) {
                if (!mp.isPlaying) mp.start()
            } else {
                if (mp.isPlaying) mp.pause()
            }
        }
    }

    fun setVideoPath(path: String) {
        if (currentPath == path && mediaPlayer != null) return
        currentPath = path
        releasePlayer()
        if (isAvailable && activeSurface != null) {
            startPlayerIfReady()
        }
    }

    private fun startPlayerIfReady() {
        val surface = activeSurface ?: return
        if (currentPath.isBlank() || !File(currentPath).exists()) return
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(currentPath)
                setSurface(surface)
                isLooping = true
                setVolume(0f, 0f)
                setOnVideoSizeChangedListener { _, vw, vh ->
                    videoW = vw
                    videoH = vh
                    applyCenterCropTransform(width, height)
                }
                setOnPreparedListener { player ->
                    videoW = player.videoWidth
                    videoH = player.videoHeight
                    applyCenterCropTransform(width, height)
                    if (visibility == VISIBLE) player.start()
                }
                prepareAsync()
            }
            mediaPlayer = mp
        }
    }

    private fun applyCenterCropTransform(viewW: Int, viewH: Int) {
        if (viewW <= 0 || viewH <= 0 || videoW <= 0 || videoH <= 0) return
        val scaleX = viewW.toFloat() / videoW.toFloat()
        val scaleY = viewH.toFloat() / videoH.toFloat()
        val scale = maxOf(scaleX, scaleY)
        val scaledW = videoW * scale
        val scaledH = videoH * scale
        val tx = (viewW - scaledW) * 0.5f
        val ty = (viewH - scaledH) * 0.5f
        val matrix = Matrix().apply {
            setScale(scaledW / viewW, scaledH / viewH)
            postTranslate(tx, ty)
        }
        setTransform(matrix)
    }

    fun releasePlayer() {
        mediaPlayer?.runCatching {
            if (isPlaying) stop()
            release()
        }
        mediaPlayer = null
    }
}
