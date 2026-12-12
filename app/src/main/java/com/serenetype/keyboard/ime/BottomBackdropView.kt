package com.serenetype.keyboard.ime

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.graphics.RenderEffect
import android.graphics.Shader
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
import android.view.animation.LinearInterpolator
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

@Immutable
internal data class BackdropLightSample(
    val tint: Color,
    val luminance: Float,
    val isActive: Boolean
) {
    companion object {
        val Empty = BackdropLightSample(Color.Transparent, 0.5f, false)
    }
}

private fun sampleBitmapAverage(bmp: Bitmap): BackdropLightSample {
    val w = bmp.width.coerceAtLeast(1)
    val h = bmp.height.coerceAtLeast(1)
    val stepX = (w / 8).coerceAtLeast(1)
    val stepY = (h / 6).coerceAtLeast(1)
    var rSum = 0L
    var gSum = 0L
    var bSum = 0L
    var count = 0L
    val yStart = (h / 6).coerceAtLeast(0)
    val yEnd = ((h * 5) / 6).coerceAtLeast(yStart + 1)
    var y = yStart + stepY / 2
    while (y < yEnd) {
        var x = stepX / 2
        while (x < w) {
            val px = bmp.getPixel(x, y)
            rSum += (px shr 16) and 0xFF
            gSum += (px shr 8) and 0xFF
            bSum += px and 0xFF
            count++
            x += stepX
        }
        y += stepY
    }
    if (count == 0L) return BackdropLightSample.Empty
    val c = Color(
        red = (rSum / count).toInt().coerceIn(0, 255),
        green = (gSum / count).toInt().coerceIn(0, 255),
        blue = (bSum / count).toInt().coerceIn(0, 255)
    )
    return BackdropLightSample(tint = c, luminance = c.luminance(), isActive = true)
}

@Composable
internal fun BackdropLayer(
    backdropType: BottomBackdropType,
    colorArgb: Long,
    path: String,
    palette: KeyboardPalette,
    smoothVideoLoop: Boolean = true,
    onLightSample: ((BackdropLightSample) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clippedModifier = modifier.clipToBounds()
    val latestOnSample by rememberUpdatedState(onLightSample)
    when (backdropType) {
        BottomBackdropType.NONE -> {
            LaunchedEffect(backdropType) { latestOnSample?.invoke(BackdropLightSample.Empty) }
            Box(modifier = clippedModifier.background(palette.trayBackground))
        }
        BottomBackdropType.COLOR -> {
            val c = Color(colorArgb)
            LaunchedEffect(colorArgb) {
                latestOnSample?.invoke(BackdropLightSample(tint = c, luminance = c.luminance(), isActive = true))
            }
            Box(modifier = clippedModifier.background(c))
        }
        BottomBackdropType.IMAGE -> {
            val targetWidthPx = context.resources.displayMetrics.widthPixels.coerceAtLeast(720)
            val decoded by produceState<Pair<Bitmap, BackdropLightSample>?>(initialValue = null, path, targetWidthPx) {
                value = if (path.isNotBlank()) {
                    withContext(Dispatchers.IO) {
                        val bmp = decodeSampledBitmap(path, targetWidthPx) ?: return@withContext null
                        bmp to sampleBitmapAverage(bmp)
                    }
                } else null
            }
            LaunchedEffect(decoded) {
                latestOnSample?.invoke(decoded?.second ?: BackdropLightSample.Empty)
            }
            Box(modifier = clippedModifier.background(palette.trayBackground)) {
                val bmp = decoded?.first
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
            val isGif = remember(path) { path.endsWith(".gif", ignoreCase = true) }
            val cachedPoster = remember(path) { if (fileExists && !isGif) VideoFrameCache.get(path) else null }
            val posterBitmap by produceState(initialValue = cachedPoster, path, fileExists, isGif) {
                if (fileExists && !isGif && value == null) {
                    value = withContext(Dispatchers.IO) { extractVideoFirstFrame(path) }
                }
            }
            LaunchedEffect(fileExists, path) {
                if (!fileExists) latestOnSample?.invoke(BackdropLightSample.Empty)
            }
            Box(modifier = clippedModifier.background(palette.trayBackground)) {
                if (fileExists) {
                    if (isGif) {
                        CenterCroppedGifView(path = path, onLightSample = onLightSample, modifier = Modifier.fillMaxSize())
                    } else {
                        posterBitmap?.let { poster ->
                            Image(
                                bitmap = poster.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        CenterCroppedVideoView(
                            path = path,
                            smoothLoop = smoothVideoLoop,
                            onLightSample = onLightSample,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

private object VideoFrameCache {
    private val cache = object : LruCache<String, Bitmap>(4) {}
    private val introCache = object : LruCache<String, List<Bitmap>>(2) {}
    fun get(path: String): Bitmap? = cache.get(path)?.takeIf { !it.isRecycled }
    fun put(path: String, bmp: Bitmap) { cache.put(path, bmp) }
    fun getIntro(path: String): List<Bitmap>? =
        introCache.get(path)?.takeIf { list -> list.isNotEmpty() && list.all { !it.isRecycled } }
    fun putIntro(path: String, frames: List<Bitmap>) {
        if (frames.isNotEmpty()) introCache.put(path, frames)
    }
}

private fun extractVideoIntroFrames(path: String): List<Bitmap> {
    VideoFrameCache.getIntro(path)?.let { return it }
    val retriever = MediaMetadataRetriever()
    val result = mutableListOf<Bitmap>()
    runCatching {
        retriever.setDataSource(path)
        val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull()?.coerceAtLeast(100L) ?: 1000L
        val stepMs = (durMs / 10L).coerceIn(45L, 70L)
        val maxDim = 540
        for (i in 0 until 6) {
            val tUs = (i * stepMs).coerceAtMost((durMs - 30L).coerceAtLeast(0L)) * 1000L
            val opt = if (i == 0) MediaMetadataRetriever.OPTION_CLOSEST_SYNC else MediaMetadataRetriever.OPTION_CLOSEST
            val frame = retriever.getFrameAtTime(tUs, opt) ?: continue
            val w = frame.width.coerceAtLeast(1)
            val h = frame.height.coerceAtLeast(1)
            val scaled = if (w > maxDim || h > maxDim) {
                val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
                Bitmap.createScaledBitmap(frame, (w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1), true)
                    .also { if (it !== frame) frame.recycle() }
            } else frame
            result.add(scaled)
        }
        VideoFrameCache.putIntro(path, result)
    }
    runCatching { retriever.release() }
    return result
}

private fun extractVideoFirstFrame(path: String): Bitmap? {
    VideoFrameCache.get(path)?.let { return it }
    val retriever = MediaMetadataRetriever()
    return runCatching {
        retriever.setDataSource(path)
        val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: retriever.frameAtTime
        if (frame != null) {
            val maxDim = 960
            val w = frame.width.coerceAtLeast(1)
            val h = frame.height.coerceAtLeast(1)
            val scaled = if (w > maxDim || h > maxDim) {
                val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
                Bitmap.createScaledBitmap(frame, (w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1), true)
                    .also { if (it !== frame) frame.recycle() }
            } else frame
            VideoFrameCache.put(path, scaled)
            scaled
        } else null
    }.getOrNull().also {
        runCatching { retriever.release() }
    }
}

private fun decodeSampledBitmap(path: String, reqWidth: Int): Bitmap? = runCatching {
    val file = File(path)
    if (!file.exists()) return null
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val source = ImageDecoder.createSource(file)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val srcW = info.size.width.coerceAtLeast(1)
            if (srcW > reqWidth) {
                val scale = reqWidth.toFloat() / srcW.toFloat()
                decoder.setTargetSize(reqWidth, (info.size.height * scale).toInt().coerceAtLeast(1))
            }
        }
    } else {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        var sample = 1
        while (opts.outWidth / sample > reqWidth * 2) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
    }
}.getOrNull()

@Composable
private fun CenterCroppedGifView(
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

@Composable
private fun CenterCroppedVideoView(
    path: String,
    smoothLoop: Boolean,
    onLightSample: ((BackdropLightSample) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            SmoothLoopingVideoContainer(ctx).apply {
                setLightSampleListener(onLightSample)
                setSmoothLoopEnabled(smoothLoop)
                setVideoPath(path)
            }
        },
        update = { view ->
            view.setLightSampleListener(onLightSample)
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
    private val posterView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        alpha = 0f
    }
    private val mainHandler = Handler(Looper.getMainLooper())
    private val morphInterpolator = LinearInterpolator()
    private var currentPath: String = ""
    private var activeIndex: Int = 0
    private var isPreRolling: Boolean = false
    private var isMorphing: Boolean = false
    private var smoothLoopEnabled: Boolean = true
    private var singlePlayerFallback: Boolean = false
    private var videoW: Int = 0
    private var videoH: Int = 0
    private var preRollPollRunnable: Runnable? = null
    private var morphAnimator: ValueAnimator? = null
    private var posterMorphPhase: Int = 0 // 0=idle, 1=morphing to poster, 2=seeking, 3=morphing from poster
    private var introFrames: List<Bitmap> = emptyList()
    private var lightSampleListener: ((BackdropLightSample) -> Unit)? = null
    private var sampleBitmap: Bitmap? = null
    private val samplePixels = IntArray(48)
    private var lastSampleR: Int = -999
    private var lastSampleG: Int = -999
    private var lastSampleB: Int = -999
    private val sampleRunnable = object : Runnable {
        override fun run() {
            val listener = lightSampleListener
            if (listener != null && isAttachedToWindow && visibility == VISIBLE) {
                sampleActiveFrame(listener)
                mainHandler.postDelayed(this, 240L)
            }
        }
    }

    fun setLightSampleListener(listener: ((BackdropLightSample) -> Unit)?) {
        val hadListener = lightSampleListener != null
        lightSampleListener = listener
        if (listener != null && !hadListener && isAttachedToWindow && visibility == VISIBLE) {
            lastSampleR = -999
            mainHandler.removeCallbacks(sampleRunnable)
            mainHandler.postDelayed(sampleRunnable, 80L)
        } else if (listener == null) {
            mainHandler.removeCallbacks(sampleRunnable)
        }
    }

    private fun sampleActiveFrame(listener: (BackdropLightSample) -> Unit) {
        if (!isAttachedToWindow) return
        val tv = slots[activeIndex].view
        if (!tv.isAvailable || tv.width <= 0 || tv.height <= 0) return
        val bmp = sampleBitmap ?: Bitmap.createBitmap(8, 6, Bitmap.Config.ARGB_8888).also { sampleBitmap = it }
        val captured = runCatching { tv.getBitmap(bmp) }.getOrNull() ?: return
        captured.getPixels(samplePixels, 0, 8, 0, 0, 8, 6)
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        for (px in samplePixels) {
            rSum += (px shr 16) and 0xFF
            gSum += (px shr 8) and 0xFF
            bSum += px and 0xFF
        }
        val r = (rSum / 48L).toInt().coerceIn(0, 255)
        val g = (gSum / 48L).toInt().coerceIn(0, 255)
        val b = (bSum / 48L).toInt().coerceIn(0, 255)
        if (lastSampleR >= 0 &&
            kotlin.math.abs(r - lastSampleR) + kotlin.math.abs(g - lastSampleG) + kotlin.math.abs(b - lastSampleB) < 10
        ) {
            return
        }
        lastSampleR = r
        lastSampleG = g
        lastSampleB = b
        val c = Color(red = r, green = g, blue = b)
        listener(BackdropLightSample(tint = c, luminance = c.luminance(), isActive = true))
    }

    private val pollRunnable = object : Runnable {
        override fun run() {
            val nextDelay = checkMorphTrigger()
            if (nextDelay > 0L && isAttachedToWindow && visibility == VISIBLE) {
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
        addView(
            posterView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        )
        slots[0].view.alpha = 1f
        slots[1].view.alpha = 0f
        posterView.alpha = 0f
    }

    fun setSmoothLoopEnabled(enabled: Boolean) {
        if (smoothLoopEnabled == enabled) return
        smoothLoopEnabled = enabled
        if (!enabled) {
            enableStandardSingleLoop()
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
        isMorphing = false
        posterMorphPhase = 0
        singlePlayerFallback = false
        slots[0].view.alpha = 1f
        slots[1].view.alpha = 0f
        resetViewMorphState(slots[0].view)
        resetViewMorphState(slots[1].view)
        resetViewMorphState(posterView)
        posterView.alpha = 0f
        loadPosterAsync(path)
        slots.forEach { it.prepareIfSurfaceReady() }
    }

    private fun loadPosterAsync(path: String) {
        if (path.isBlank()) return
        val cached = VideoFrameCache.get(path)
        val cachedIntro = VideoFrameCache.getIntro(path)
        if (cached != null) {
            posterView.setImageBitmap(cached)
        }
        if (cachedIntro != null) {
            introFrames = cachedIntro
            if (cached == null) posterView.setImageBitmap(cachedIntro.first())
            return
        }
        introFrames = emptyList()
        Thread {
            val bmp = cached ?: extractVideoFirstFrame(path)
            val intro = extractVideoIntroFrames(path)
            if (currentPath == path) {
                mainHandler.post {
                    if (currentPath == path) {
                        introFrames = intro
                        val first = bmp ?: intro.firstOrNull()
                        if (first != null) posterView.setImageBitmap(first)
                    }
                }
            }
        }.start()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startPolling()
    }

    override fun onDetachedFromWindow() {
        stopPolling()
        cancelPreRollAndMorph()
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE) {
            val active = slots[activeIndex]
            if (active.prepared) {
                active.player?.runCatching { if (!isPlaying) start() }
            } else if (active.player == null) {
                active.prepareIfSurfaceReady()
            }
            val standby = slots[1 - activeIndex]
            if (smoothLoopEnabled && !singlePlayerFallback && standby.player == null) {
                standby.prepareIfSurfaceReady()
            }
            startPolling()
        } else {
            stopPolling()
            cancelPreRollAndMorph()
            slots.forEach { slot ->
                slot.player?.runCatching { if (isPlaying) pause() }
            }
            slots[1].view.alpha = if (activeIndex == 1) 1f else 0f
            posterView.alpha = 0f
        }
    }

    private fun startPolling() {
        mainHandler.removeCallbacks(pollRunnable)
        if (isAttachedToWindow && visibility == VISIBLE && smoothLoopEnabled) {
            mainHandler.postDelayed(pollRunnable, 24L)
        }
        if (lightSampleListener != null && isAttachedToWindow && visibility == VISIBLE) {
            mainHandler.removeCallbacks(sampleRunnable)
            mainHandler.postDelayed(sampleRunnable, 80L)
        }
    }

    private fun stopPolling() {
        mainHandler.removeCallbacks(pollRunnable)
        mainHandler.removeCallbacks(sampleRunnable)
    }

    private fun cancelPreRollAndMorph() {
        preRollPollRunnable?.let { mainHandler.removeCallbacks(it) }
        preRollPollRunnable = null
        morphAnimator?.cancel()
        morphAnimator = null
        isPreRolling = false
        isMorphing = false
        posterMorphPhase = 0
        resetViewMorphState(slots[0].view)
        resetViewMorphState(slots[1].view)
        resetViewMorphState(posterView)
    }

    private fun applyViewBlur(v: View, blurPx: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (blurPx >= 1.0f) {
                v.setRenderEffect(RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP))
            } else {
                v.setRenderEffect(null)
            }
        }
    }

    private fun resetViewMorphState(v: View) {
        v.scaleX = 1f
        v.scaleY = 1f
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            v.setRenderEffect(null)
        }
    }

    private fun checkMorphTrigger(): Long {
        if (!smoothLoopEnabled || isPreRolling || isMorphing || posterMorphPhase != 0 || visibility != VISIBLE) return -1L
        val active = slots[activeIndex]
        val mp = active.player ?: return -1L
        if (!active.prepared) return 80L

        val duration = runCatching { mp.duration }.getOrDefault(0)
        if (duration <= 0) return 40L
        val pos = runCatching { mp.currentPosition }.getOrDefault(0)
        val morphMs = if (duration < 2500) {
            (duration * 0.22f).toLong().coerceIn(220L, 480L)
        } else {
            (duration * 0.22f).toLong().coerceIn(420L, 780L)
        }
        val preRollBudgetMs = if (duration < 1800) 140L else 200L
        val safetyTailMs = if (duration < 1800) 140L else 260L
        val triggerPos = (duration - morphMs - preRollBudgetMs - safetyTailMs).coerceAtLeast((duration * 0.15f).toLong())

        if (pos >= triggerPos) {
            val standbyIndex = 1 - activeIndex
            val standby = slots[standbyIndex]
            if (!singlePlayerFallback && standby.prepared) {
                if (standby.seekReady) {
                    startPreRollThenMorph(activeIndex, standbyIndex, morphMs)
                    return -1L
                }
                if ((duration - pos) <= morphMs + 120L) {
                    startPosterMorphBridge(activeIndex, morphMs)
                    return -1L
                }
                // Give standby a brief moment to finish seekTo(0) instead of starting mid-seek
                return 24L
            } else {
                startPosterMorphBridge(activeIndex, morphMs)
                return -1L
            }
        }
        return (triggerPos - pos - 24L).coerceIn(16L, 280L)
    }

    private fun startPreRollThenMorph(fromIdx: Int, toIdx: Int, morphMs: Long) {
        if (isPreRolling || isMorphing) return
        val toSlot = slots[toIdx]
        val toPlayer = toSlot.player ?: return
        if (!toSlot.prepared) return

        isPreRolling = true
        toSlot.pendingPauseAfterSeek = false
        toSlot.renderingStarted = false
        toSlot.framesAfterStart = 0
        // Keep both TextureViews non-clipped by HWUI during pre-roll so SurfaceTexture updates immediately
        slots[1].view.alpha = if (toIdx == 1) 0.004f else 0.996f
        runCatching {
            if (!toPlayer.isPlaying) {
                toPlayer.start()
            }
        }.onFailure {
            isPreRolling = false
            singlePlayerFallback = true
            startPosterMorphBridge(fromIdx, morphMs)
            return
        }

        val startWaitMs = SystemClock.uptimeMillis()
        val fromPlayer = slots[fromIdx].player
        preRollPollRunnable?.let { mainHandler.removeCallbacks(it) }
        val waitTask = object : Runnable {
            override fun run() {
                if (!isPreRolling || visibility != VISIBLE) {
                    preRollPollRunnable = null
                    return
                }
                val elapsed = SystemClock.uptimeMillis() - startWaitMs
                val fromRemaining = fromPlayer?.let {
                    runCatching { it.duration - it.currentPosition }.getOrDefault(9999)
                } ?: 9999
                val toPos = runCatching { toPlayer.currentPosition }.getOrDefault(0)
                val readyToBlend = (toSlot.renderingStarted || toSlot.framesAfterStart >= 3) && toPos > 15
                if (readyToBlend || elapsed >= 320L || fromRemaining <= 200) {
                    preRollPollRunnable = null
                    beginOpticalMorph(fromIdx, toIdx, morphMs)
                } else {
                    mainHandler.postDelayed(this, 16L)
                }
            }
        }
        preRollPollRunnable = waitTask
        mainHandler.postDelayed(waitTask, 16L)
    }

    private fun beginOpticalMorph(fromIdx: Int, toIdx: Int, morphMs: Long) {
        if (isMorphing || visibility != VISIBLE) {
            isPreRolling = false
            return
        }
        isPreRolling = false
        isMorphing = true

        val fromView = slots[fromIdx].view
        val toView = slots[toIdx].view
        val topView = slots[1].view
        slots[0].view.alpha = 1f
        topView.alpha = if (toIdx == 1) 0f else 1f

        morphAnimator?.cancel()
        morphAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = morphMs
            interpolator = morphInterpolator
            addUpdateListener { anim ->
                val p = (anim.animatedValue as Float).coerceIn(0f, 1f)
                val t = (0.5f - 0.5f * kotlin.math.cos(p * Math.PI)).toFloat().coerceIn(0f, 1f)
                topView.alpha = if (toIdx == 1) t else (1f - t)
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                    isMorphing = false
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (!cancelled && isMorphing) {
                        finishOpticalMorph(fromIdx, toIdx)
                    }
                }
            })
            start()
        }
    }

    private fun finishOpticalMorph(fromIdx: Int, toIdx: Int) {
        val fromSlot = slots[fromIdx]
        val toSlot = slots[toIdx]
        toSlot.player?.runCatching {
            if (visibility == VISIBLE && !isPlaying) start()
        }
        resetViewMorphState(slots[0].view)
        resetViewMorphState(slots[1].view)
        slots[1].view.alpha = if (toIdx == 1) 1f else 0f
        fromSlot.seekReady = false
        fromSlot.renderingStarted = false
        fromSlot.framesAfterStart = 0
        fromSlot.pendingPauseAfterSeek = true
        fromSlot.player?.runCatching {
            // Android NuPlayer executes seekTo(0) reliably when Started, then pauses in onSeekComplete
            if (!isPlaying) start()
            seekTo(0L, MediaPlayer.SEEK_PREVIOUS_SYNC)
        }
        mainHandler.postDelayed({
            if (fromSlot.prepared && !fromSlot.seekReady) {
                fromSlot.seekReady = true
                if (fromSlot.pendingPauseAfterSeek && fromIdx != activeIndex) {
                    fromSlot.pendingPauseAfterSeek = false
                    fromSlot.player?.runCatching { if (isPlaying) pause() }
                }
            }
        }, 280L)
        activeIndex = toIdx
        isMorphing = false
        startPolling()
    }

    /**
     * Morph-bridge fallback using the cached first-frame poster when a device cannot decode
     * two concurrent streams or standby hasn't finished seeking. Never snaps/jerks.
     */
    private fun startPosterMorphBridge(idx: Int, morphMs: Long) {
        if (posterMorphPhase != 0 || posterView.drawable == null) {
            // If no poster drawable yet, still perform gentle seek
            slots[idx].player?.runCatching {
                seekTo(0L, MediaPlayer.SEEK_PREVIOUS_SYNC)
                if (visibility == VISIBLE && !isPlaying) start()
            }
            startPolling()
            return
        }
        posterMorphPhase = 1
        val videoView = slots[idx].view
        val halfMorph = (morphMs / 2L).coerceIn(140L, 420L)

        morphAnimator?.cancel()
        morphAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = halfMorph
            interpolator = morphInterpolator
            addUpdateListener { anim ->
                val p = (anim.animatedValue as Float).coerceIn(0f, 1f)
                val t = (0.5f - 0.5f * kotlin.math.cos(p * Math.PI)).toFloat().coerceIn(0f, 1f)
                val frames = introFrames
                if (frames.size > 1) {
                    val fIdx = (p * (frames.size - 1)).toInt().coerceIn(0, frames.lastIndex)
                    val bmp = frames[fIdx]
                    if (!bmp.isRecycled) posterView.setImageBitmap(bmp)
                }
                videoView.scaleX = 1f
                videoView.scaleY = 1f
                posterView.scaleX = 1f
                posterView.scaleY = 1f
                posterView.alpha = t
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                    posterMorphPhase = 0
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (cancelled || posterMorphPhase != 1) return
                    posterMorphPhase = 2
                    val slot = slots[idx]
                    slot.framesAfterStart = 0
                    slot.player?.runCatching {
                        seekTo(0L, MediaPlayer.SEEK_PREVIOUS_SYNC)
                        if (visibility == VISIBLE && !isPlaying) start()
                    }
                    val waitStart = SystemClock.uptimeMillis()
                    val waitFrame = object : Runnable {
                        override fun run() {
                            if (posterMorphPhase != 2 || visibility != VISIBLE) return
                            if (slot.framesAfterStart >= 1 || SystemClock.uptimeMillis() - waitStart >= 90L) {
                                revealVideoFromPoster(idx, halfMorph)
                            } else {
                                mainHandler.postDelayed(this, 12L)
                            }
                        }
                    }
                    mainHandler.postDelayed(waitFrame, 12L)
                }
            })
            start()
        }
    }

    private fun revealVideoFromPoster(idx: Int, halfMorph: Long) {
        posterMorphPhase = 3
        val videoView = slots[idx].view
        morphAnimator?.cancel()
        morphAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = halfMorph
            interpolator = morphInterpolator
            addUpdateListener { anim ->
                val p = (anim.animatedValue as Float).coerceIn(0f, 1f)
                val t = (0.5f - 0.5f * kotlin.math.cos(p * Math.PI)).toFloat().coerceIn(0f, 1f)
                videoView.scaleX = 1f
                videoView.scaleY = 1f
                posterView.alpha = 1f - t
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    resetViewMorphState(videoView)
                    resetViewMorphState(posterView)
                    posterView.alpha = 0f
                    posterMorphPhase = 0
                    startPolling()
                }
            })
            start()
        }
    }

    private fun enableStandardSingleLoop() {
        singlePlayerFallback = true
        cancelPreRollAndMorph()
        stopPolling()
        val standbyIdx = 1 - activeIndex
        slots[standbyIdx].release()
        slots[1].view.alpha = if (activeIndex == 1) 1f else 0f
        posterView.alpha = 0f
        slots[activeIndex].player?.runCatching {
            isLooping = true
            if (visibility == VISIBLE && !isPlaying) start()
        }
    }

    fun releasePlayers() {
        stopPolling()
        cancelPreRollAndMorph()
        sampleBitmap?.let { if (!it.isRecycled) it.recycle() }
        sampleBitmap = null
        lastSampleR = -999
        slots.forEach { slot ->
            slot.release()
        }
    }

    private inner class VideoSlot(val index: Int) {
        var player: MediaPlayer? = null
        var surface: Surface? = null
        var prepared: Boolean = false
        var seekReady: Boolean = false
        var pendingPauseAfterSeek: Boolean = false
        var renderingStarted: Boolean = false
        var framesAfterStart: Int = 0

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

                override fun onSurfaceTextureUpdated(st: SurfaceTexture) {
                    framesAfterStart++
                }
            }
        }

        fun prepareIfSurfaceReady() {
            val s = surface ?: return
            if (currentPath.isBlank() || !File(currentPath).exists()) return
            if (index != activeIndex && (!smoothLoopEnabled || singlePlayerFallback)) return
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
                    setOnInfoListener { _, what, _ ->
                        if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                            renderingStarted = true
                        }
                        false
                    }
                    setOnSeekCompleteListener { mp ->
                        seekReady = true
                        if (pendingPauseAfterSeek) {
                            pendingPauseAfterSeek = false
                            if (index != activeIndex) {
                                runCatching { if (mp.isPlaying) mp.pause() }
                            }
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
                            seekReady = true
                            if (!smoothLoopEnabled) {
                                p.isLooping = true
                            }
                            if (visibility == VISIBLE && isAttachedToWindow) {
                                p.start()
                                startPolling()
                            }
                        } else {
                            // Newly prepared MediaPlayer starts at 0ms; mark seekReady immediately
                            seekReady = true
                        }
                    }
                    setOnCompletionListener {
                        if (smoothLoopEnabled && index == activeIndex && !isMorphing && !isPreRolling && posterMorphPhase == 0) {
                            val d = runCatching { duration }.getOrDefault(1000).coerceAtLeast(220)
                            val morphMs = (d * 0.36f).toLong().coerceIn(220L, 680L)
                            val standby = slots[1 - index]
                            if (!singlePlayerFallback && standby.prepared && standby.seekReady) {
                                startPreRollThenMorph(index, 1 - index, morphMs)
                            } else {
                                startPosterMorphBridge(index, morphMs)
                            }
                        }
                    }
                    setOnErrorListener { _, _, _ ->
                        if (index != activeIndex) {
                            singlePlayerFallback = true
                            slots[index].release()
                        }
                        true
                    }
                    prepareAsync()
                }
                player = mp
            }.onFailure {
                if (index != activeIndex) {
                    singlePlayerFallback = true
                }
            }
        }

        fun release() {
            prepared = false
            seekReady = false
            pendingPauseAfterSeek = false
            renderingStarted = false
            framesAfterStart = 0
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
