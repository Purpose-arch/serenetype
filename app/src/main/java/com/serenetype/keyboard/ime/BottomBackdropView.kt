package com.serenetype.keyboard.ime

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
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
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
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
    BackdropLayer(
        backdropType = config.bottomBackdropType,
        colorArgb = config.bottomBackdropColorArgb,
        path = config.bottomBackdropPath,
        palette = palette,
        smoothVideoLoop = config.smoothVideoLoop,
        modifier = modifier
    )
}

@Composable
internal fun BackdropLayer(
    backdropType: BottomBackdropType,
    colorArgb: Long,
    path: String,
    palette: KeyboardPalette,
    smoothVideoLoop: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clippedModifier = modifier.clipToBounds()
    when (backdropType) {
        BottomBackdropType.NONE -> {
            Box(modifier = clippedModifier.background(palette.trayBackground))
        }
        BottomBackdropType.COLOR -> {
            Box(modifier = clippedModifier.background(Color(colorArgb)))
        }
        BottomBackdropType.IMAGE -> {
            val targetWidthPx = context.resources.displayMetrics.widthPixels.coerceAtLeast(720)
            val bitmap by produceState<Bitmap?>(initialValue = null, path, targetWidthPx) {
                value = if (path.isNotBlank()) {
                    withContext(Dispatchers.IO) {
                        decodeSampledBitmap(path, targetWidthPx)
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
            val fileExists = remember(path) { path.isNotBlank() && File(path).exists() }
            Box(modifier = clippedModifier.background(palette.trayBackground)) {
                if (fileExists) {
                    if (path.endsWith(".gif", ignoreCase = true)) {
                        CenterCroppedGifView(path = path, modifier = Modifier.fillMaxSize())
                    } else {
                        CenterCroppedVideoView(path = path, smoothLoop = smoothVideoLoop, modifier = Modifier.fillMaxSize())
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
        if (isAttachedToWindow && visibility == VISIBLE) {
            postInvalidateOnAnimation()
        }
    }
}

@Composable
private fun CenterCroppedVideoView(
    path: String,
    smoothLoop: Boolean,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            SmoothLoopingVideoContainer(ctx).apply {
                setSmoothLoopEnabled(smoothLoop)
                setVideoPath(path)
            }
        },
        update = { view ->
            view.setSmoothLoopEnabled(smoothLoop)
            view.setVideoPath(path)
        },
        onRelease = { view ->
            view.releasePlayers()
        }
    )
}

/**
 * Dual-TextureView optical cross-dissolve loop:
 * - Slot 0 stays at alpha = 1f underneath; Slot 1 sits above and animates alpha 0f <-> 1f
 *   so Z-order never changes and FrameLayout never relayouts.
 * - Standby player starts pre-rolling ~180ms before the dissolve begins so its decoder is
 *   already outputting live frames before alpha starts changing.
 */
private class SmoothLoopingVideoContainer(context: Context) : FrameLayout(context) {
    private val slots = Array(2) { idx -> VideoSlot(idx) }
    private val mainHandler = Handler(Looper.getMainLooper())
    private val fadeInterpolator = AccelerateDecelerateInterpolator()
    private var currentPath: String = ""
    private var activeIndex: Int = 0
    private var isPreRolling: Boolean = false
    private var isCrossfading: Boolean = false
    private var smoothLoopEnabled: Boolean = true
    private var singlePlayerFallback: Boolean = false
    private var videoW: Int = 0
    private var videoH: Int = 0
    private var pendingFadeRunnable: Runnable? = null

    private val pollRunnable = object : Runnable {
        override fun run() {
            val nextDelay = checkCrossfadeTrigger()
            if (nextDelay > 0L && isAttachedToWindow && visibility == VISIBLE && !singlePlayerFallback) {
                mainHandler.postDelayed(this, nextDelay)
            }
        }
    }

    init {
        slots.forEach { slot ->
            addView(
                slot.view,
                LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
            )
        }
        slots[0].view.alpha = 1f
        slots[1].view.alpha = 0f
    }

    fun setSmoothLoopEnabled(enabled: Boolean) {
        if (smoothLoopEnabled == enabled) return
        smoothLoopEnabled = enabled
        if (!enabled) {
            enableSinglePlayerFallback()
        } else if (currentPath.isNotBlank()) {
            val savedPath = currentPath
            currentPath = ""
            setVideoPath(savedPath)
        }
    }

    fun setVideoPath(path: String) {
        if (currentPath == path && slots[activeIndex].player != null) return
        currentPath = path
        releasePlayers()
        activeIndex = 0
        isPreRolling = false
        isCrossfading = false
        singlePlayerFallback = !smoothLoopEnabled
        slots[0].view.alpha = 1f
        slots[1].view.alpha = 0f
        slots.forEach { it.prepareIfSurfaceReady() }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startPolling()
    }

    override fun onDetachedFromWindow() {
        stopPolling()
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE) {
            val active = slots[activeIndex]
            if (active.prepared) {
                active.player?.runCatching { if (!isPlaying) start() }
            }
            startPolling()
        } else {
            stopPolling()
            cancelPendingFade()
            slots[1].view.animate().cancel()
            slots.forEach { slot ->
                slot.player?.runCatching { if (isPlaying) pause() }
            }
            isPreRolling = false
            isCrossfading = false
            slots[1].view.alpha = if (activeIndex == 1) 1f else 0f
        }
    }

    private fun startPolling() {
        mainHandler.removeCallbacks(pollRunnable)
        if (isAttachedToWindow && visibility == VISIBLE && !singlePlayerFallback) {
            mainHandler.postDelayed(pollRunnable, 32L)
        }
    }

    private fun stopPolling() {
        mainHandler.removeCallbacks(pollRunnable)
    }

    private fun cancelPendingFade() {
        pendingFadeRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingFadeRunnable = null
    }

    private fun checkCrossfadeTrigger(): Long {
        if (isPreRolling || isCrossfading || singlePlayerFallback || visibility != VISIBLE) return -1L
        val active = slots[activeIndex]
        val standbyIndex = 1 - activeIndex
        val standby = slots[standbyIndex]
        val mp = active.player ?: return -1L
        if (!active.prepared || !standby.prepared) return 120L

        val duration = runCatching { mp.duration }.getOrDefault(0)
        if (duration <= 900) {
            enableSinglePlayerFallback()
            return -1L
        }
        val pos = runCatching { mp.currentPosition }.getOrDefault(0)
        val fadeMs = (duration * 0.34f).toLong().coerceIn(550L, 900L)
        val preRollLeadMs = 180L
        val triggerPos = (duration - fadeMs - preRollLeadMs).coerceAtLeast((duration * 0.25f).toLong())
        if (pos >= triggerPos) {
            startPreRollThenCrossfade(activeIndex, standbyIndex, fadeMs, preRollLeadMs)
            return -1L
        }
        return (triggerPos - pos - 24L).coerceIn(32L, 400L)
    }

    private fun startPreRollThenCrossfade(fromIdx: Int, toIdx: Int, fadeMs: Long, preRollLeadMs: Long) {
        if (isPreRolling || isCrossfading) return
        val toSlot = slots[toIdx]
        val toPlayer = toSlot.player ?: return
        if (!toSlot.prepared) return

        isPreRolling = true
        runCatching {
            if (!toPlayer.isPlaying) {
                toPlayer.start()
            }
        }.onFailure {
            isPreRolling = false
            enableSinglePlayerFallback()
            return
        }

        cancelPendingFade()
        val fadeTask = Runnable {
            pendingFadeRunnable = null
            beginAlphaDissolve(fromIdx, toIdx, fadeMs)
        }
        pendingFadeRunnable = fadeTask
        mainHandler.postDelayed(fadeTask, preRollLeadMs)
    }

    private fun beginAlphaDissolve(fromIdx: Int, toIdx: Int, fadeMs: Long) {
        if (isCrossfading || visibility != VISIBLE) {
            isPreRolling = false
            return
        }
        isPreRolling = false
        isCrossfading = true

        val targetAlpha = if (toIdx == 1) 1f else 0f
        slots[1].view.animate().cancel()
        slots[1].view.animate()
            .alpha(targetAlpha)
            .setDuration(fadeMs)
            .setInterpolator(fadeInterpolator)
            .setListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    finishCrossfade(fromIdx, toIdx)
                }

                override fun onAnimationCancel(animation: Animator) {
                    isCrossfading = false
                }
            })
            .start()
    }

    private fun finishCrossfade(fromIdx: Int, toIdx: Int) {
        val fromSlot = slots[fromIdx]
        fromSlot.player?.runCatching {
            if (isPlaying) pause()
            seekTo(0L, MediaPlayer.SEEK_PREVIOUS_SYNC)
        }
        slots[1].view.alpha = if (toIdx == 1) 1f else 0f
        activeIndex = toIdx
        isCrossfading = false
        startPolling()
    }

    private fun enableSinglePlayerFallback() {
        if (singlePlayerFallback) return
        singlePlayerFallback = true
        isPreRolling = false
        isCrossfading = false
        cancelPendingFade()
        stopPolling()
        val standbyIdx = 1 - activeIndex
        slots[standbyIdx].release()
        slots[1].view.animate().cancel()
        slots[1].view.alpha = if (activeIndex == 1) 1f else 0f
        slots[activeIndex].player?.runCatching {
            isLooping = true
            if (visibility == VISIBLE && !isPlaying) start()
        }
    }

    fun releasePlayers() {
        stopPolling()
        cancelPendingFade()
        isPreRolling = false
        isCrossfading = false
        slots[1].view.animate().cancel()
        slots.forEach { slot ->
            slot.release()
        }
    }

    private inner class VideoSlot(val index: Int) {
        var player: MediaPlayer? = null
        var surface: Surface? = null
        var prepared: Boolean = false

        val view = TextureView(context).apply {
            isOpaque = false
            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                    surface = Surface(st)
                    prepareIfSurfaceReady()
                }

                override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
                    applyCenterCropTransform(this@apply, w, h)
                }

                override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                    release()
                    surface?.release()
                    surface = null
                    return true
                }

                override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
            }
        }

        fun prepareIfSurfaceReady() {
            val s = surface ?: return
            if (currentPath.isBlank() || !File(currentPath).exists()) return
            if (index != activeIndex && singlePlayerFallback) return
            release()
            runCatching {
                val mp = MediaPlayer().apply {
                    setDataSource(currentPath)
                    setSurface(s)
                    isLooping = false
                    setVolume(0f, 0f)
                    setOnVideoSizeChangedListener { _, vw, vh ->
                        if (vw > 0 && vh > 0) {
                            videoW = vw
                            videoH = vh
                            applyCenterCropTransform(view, view.width, view.height)
                        }
                    }
                    setOnPreparedListener { p ->
                        prepared = true
                        if (p.videoWidth > 0 && p.videoHeight > 0) {
                            videoW = p.videoWidth
                            videoH = p.videoHeight
                        }
                        applyCenterCropTransform(view, view.width, view.height)
                        if (index == activeIndex) {
                            val dur = runCatching { p.duration }.getOrDefault(0)
                            if (dur <= 900 || singlePlayerFallback) {
                                singlePlayerFallback = true
                                p.isLooping = true
                            }
                            if (visibility == VISIBLE) {
                                p.start()
                                startPolling()
                            }
                        } else {
                            p.seekTo(0L, MediaPlayer.SEEK_PREVIOUS_SYNC)
                        }
                    }
                    setOnCompletionListener {
                        if (!singlePlayerFallback && index == activeIndex && !isCrossfading && !isPreRolling) {
                            val standby = slots[1 - index]
                            if (standby.prepared) {
                                startPreRollThenCrossfade(index, 1 - index, 550L, 120L)
                            } else {
                                runCatching {
                                    seekTo(0L, MediaPlayer.SEEK_PREVIOUS_SYNC)
                                    if (visibility == VISIBLE) start()
                                }
                            }
                        }
                    }
                    setOnErrorListener { _, _, _ ->
                        if (index != activeIndex) {
                            enableSinglePlayerFallback()
                        }
                        true
                    }
                    prepareAsync()
                }
                player = mp
            }.onFailure {
                if (index != activeIndex) {
                    enableSinglePlayerFallback()
                }
            }
        }

        fun release() {
            prepared = false
            player?.runCatching {
                if (isPlaying) stop()
                release()
            }
            player = null
        }
    }

    private fun applyCenterCropTransform(tv: TextureView, viewW: Int, viewH: Int) {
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
        tv.setTransform(matrix)
    }
}
