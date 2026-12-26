package com.serenetype.keyboard.ime

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.TextureView
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.cos

/**
 * Standard / Offline flavor video backdrop powered by Media3 ExoPlayer:
 * - Preserves and upgrades the dual-layer optical cross-dissolve loop
 *   (Slot 0 underneath at alpha = 1f, Slot 1 above dissolving 0f <-> 1f
 *   on a VSync-locked cosine curve via postOnAnimation).
 * - Uses frame-accurate ExoPlayer seeking and tiny local-loop buffers.
 * - Falls back cleanly to single-player REPEAT_MODE_ONE when smoothLoop or
 *   dual decoder is disabled by render policy.
 */
@Composable
internal fun CenterCroppedVideoView(
    path: String,
    smoothLoop: Boolean,
    allowDualDecoder: Boolean = true,
    sampleIntervalMs: Long = 240L,
    onLightSample: ((BackdropLightSample) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            ExoPlayerVideoBackdropContainer(ctx).apply {
                setLightSampleListener(onLightSample)
                setSampleIntervalMs(sampleIntervalMs)
                setAllowDualDecoder(allowDualDecoder)
                setSmoothLoopEnabled(smoothLoop)
                setVideoPath(path)
            }
        },
        update = { view ->
            view.setLightSampleListener(onLightSample)
            view.setSampleIntervalMs(sampleIntervalMs)
            view.setAllowDualDecoder(allowDualDecoder)
            view.setSmoothLoopEnabled(smoothLoop)
            view.setVideoPath(path)
        },
        onRelease = { view ->
            view.dispose()
        },
    )
}

@OptIn(UnstableApi::class)
private class ExoPlayerVideoBackdropContainer(context: Context) : FrameLayout(context) {
    private class Slot(val index: Int, val view: TextureView) {
        var player: ExoPlayer? = null
        var firstFrameRendered: Boolean = false
        var listener: Player.Listener? = null
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var posterJob: Job? = null
    private var currentPath: String = ""
    private var activeIndex: Int = 0
    private var smoothLoopEnabled: Boolean = true
    private var allowDualDecoder: Boolean = true
    private var sampleIntervalMs: Long = 240L
    private var isMorphing: Boolean = false
    private var morphToken: Int = 0
    private var videoW: Int = 0
    private var videoH: Int = 0
    private var morphFrameRunnable: Runnable? = null
    private var lightSampleListener: ((BackdropLightSample) -> Unit)? = null
    private var sampleBitmap: Bitmap? = null
    private val samplePixels = IntArray(48)
    private var lastSampleR: Int = -999
    private var lastSampleG: Int = -999
    private var lastSampleB: Int = -999

    private val slots = Array(2) { idx ->
        Slot(
            index = idx,
            view = TextureView(context).apply {
                isOpaque = false
                alpha = if (idx == 0) 1f else 0f
                addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                    applyVideoCenterCropTransform(this, width, height, videoW, videoH)
                }
            },
        )
    }

    private val posterView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        alpha = 0f
    }

    private val pollRunnable = object : Runnable {
        override fun run() {
            val nextDelay = checkMorphTrigger()
            if (nextDelay > 0L && isAttachedToWindow && visibility == VISIBLE) {
                mainHandler.postDelayed(this, nextDelay)
            }
        }
    }

    private val sampleRunnable = object : Runnable {
        override fun run() {
            val listener = lightSampleListener
            if (listener != null && isAttachedToWindow && visibility == VISIBLE) {
                sampleActiveFrame(listener)
                mainHandler.postDelayed(this, sampleIntervalMs)
            }
        }
    }

    init {
        slots.forEach { slot ->
            addView(slot.view, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        }
        addView(posterView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    fun setSampleIntervalMs(intervalMs: Long) {
        sampleIntervalMs = intervalMs.coerceAtLeast(160L)
    }

    fun setLightSampleListener(listener: ((BackdropLightSample) -> Unit)?) {
        val had = lightSampleListener != null
        lightSampleListener = listener
        if (listener != null && !had && isAttachedToWindow && visibility == VISIBLE) {
            lastSampleR = -999
            mainHandler.removeCallbacks(sampleRunnable)
            mainHandler.postDelayed(sampleRunnable, 80L)
        } else if (listener == null) {
            mainHandler.removeCallbacks(sampleRunnable)
        }
    }

    fun setAllowDualDecoder(allow: Boolean) {
        if (allowDualDecoder == allow) return
        allowDualDecoder = allow
        reconfigureLoopMode()
    }

    fun setSmoothLoopEnabled(enabled: Boolean) {
        if (smoothLoopEnabled == enabled) return
        smoothLoopEnabled = enabled
        reconfigureLoopMode()
    }

    private fun useDualCrossfade(): Boolean = smoothLoopEnabled && allowDualDecoder

    private fun reconfigureLoopMode() {
        if (currentPath.isBlank()) return
        val saved = currentPath
        currentPath = ""
        setVideoPath(saved)
    }

    fun setVideoPath(path: String) {
        if (currentPath == path && slots[activeIndex].player != null) return
        currentPath = path
        releasePlayers()
        activeIndex = 0
        slots[0].view.alpha = 1f
        slots[1].view.alpha = 0f
        posterView.alpha = 1f
        if (path.isBlank() || !File(path).exists()) {
            posterView.alpha = 0f
            return
        }
        loadPosterAsync(path)
        val mediaItem = MediaItem.fromUri(Uri.fromFile(File(path)))
        prepareSlot(slots[0], mediaItem, startImmediately = isAttachedToWindow && visibility == VISIBLE)
        if (useDualCrossfade()) {
            prepareSlot(slots[1], mediaItem, startImmediately = false)
        }
        startPolling()
    }

    private fun createLoopPlayer(): ExoPlayer {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 500,
                /* maxBufferMs = */ 2000,
                /* bufferForPlaybackMs = */ 250,
                /* bufferForPlaybackAfterRebufferMs = */ 500,
            )
            .build()
        return ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .build()
            .apply {
                volume = 0f
                videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
                setVideoTextureView(null)
            }
    }

    private fun prepareSlot(slot: Slot, mediaItem: MediaItem, startImmediately: Boolean) {
        val player = createLoopPlayer()
        slot.firstFrameRendered = false
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(size: VideoSize) {
                if (size.width > 0 && size.height > 0) {
                    videoW = size.width
                    videoH = size.height
                    applyVideoCenterCropTransform(slot.view, slot.view.width, slot.view.height, videoW, videoH)
                }
            }

            override fun onRenderedFirstFrame() {
                slot.firstFrameRendered = true
                if (slot.index == activeIndex && posterView.alpha > 0f) {
                    posterView.animate().alpha(0f).setDuration(140L).start()
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && useDualCrossfade() && slot.index == activeIndex && !isMorphing) {
                    startCrossDissolve(slot.index, 1 - slot.index, morphMsFor(player.duration))
                }
            }
        }
        slot.listener = listener
        player.addListener(listener)
        player.setVideoTextureView(slot.view)
        player.repeatMode = if (useDualCrossfade()) Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ONE
        player.setMediaItem(mediaItem)
        player.playWhenReady = startImmediately
        player.prepare()
        slot.player = player
    }

    private fun morphMsFor(durationMs: Long): Long {
        val d = durationMs.coerceAtLeast(400L)
        return if (d < 2500L) {
            (d * 0.28f).toLong().coerceIn(220L, 560L)
        } else {
            (d * 0.24f).toLong().coerceIn(480L, 840L)
        }
    }

    private fun checkMorphTrigger(): Long {
        if (!useDualCrossfade() || isMorphing || visibility != VISIBLE) return -1L
        val active = slots[activeIndex].player ?: return -1L
        if (active.playbackState != Player.STATE_READY || !active.isPlaying) return 80L
        val duration = active.duration
        if (duration <= 0L || duration == C.TIME_UNSET) return 60L
        val pos = active.currentPosition
        val morphMs = morphMsFor(duration)
        val triggerPos = (duration - morphMs - 80L).coerceAtLeast((duration * 0.15f).toLong())
        if (pos >= triggerPos) {
            startCrossDissolve(activeIndex, 1 - activeIndex, morphMs)
            return -1L
        }
        return (triggerPos - pos - 24L).coerceIn(24L, 260L)
    }

    private fun startCrossDissolve(fromIdx: Int, toIdx: Int, morphMs: Long) {
        if (isMorphing || visibility != VISIBLE) return
        val toSlot = slots[toIdx]
        val toPlayer = toSlot.player ?: return
        isMorphing = true
        val token = ++morphToken
        val topView = slots[1].view
        slots[0].view.alpha = 1f
        topView.alpha = if (toIdx == 1) 0f else 1f

        toPlayer.seekTo(0L)
        toPlayer.playWhenReady = true
        toPlayer.play()

        morphFrameRunnable?.let { removeCallbacks(it) }
        val startMs = SystemClock.uptimeMillis()
        val durationMs = morphMs.coerceAtLeast(200L)

        val frameLoop = object : Runnable {
            override fun run() {
                if (token != morphToken || !isMorphing || visibility != VISIBLE) return
                val elapsed = SystemClock.uptimeMillis() - startMs
                val p = (elapsed.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                val t = (0.5f - 0.5f * cos(p * Math.PI)).toFloat().coerceIn(0f, 1f)
                topView.alpha = if (toIdx == 1) t else (1f - t)
                if (p < 1f) {
                    postOnAnimation(this)
                } else {
                    morphFrameRunnable = null
                    finishCrossDissolve(fromIdx, toIdx)
                }
            }
        }
        morphFrameRunnable = frameLoop
        postOnAnimation(frameLoop)
    }

    private fun finishCrossDissolve(fromIdx: Int, toIdx: Int) {
        val fromPlayer = slots[fromIdx].player
        slots[1].view.alpha = if (toIdx == 1) 1f else 0f
        activeIndex = toIdx
        isMorphing = false
        fromPlayer?.apply {
            pause()
            playWhenReady = false
            seekTo(0L)
        }
        startPolling()
    }

    private fun loadPosterAsync(path: String) {
        val cached = VideoFrameCache.get(path)
        if (cached != null) {
            posterView.setImageBitmap(cached)
            return
        }
        posterJob?.cancel()
        posterJob = ioScope.launch {
            val bmp = extractVideoFirstFrame(path)
            if (currentPath == path && bmp != null) {
                withContext(Dispatchers.Main) {
                    if (currentPath == path) posterView.setImageBitmap(bmp)
                }
            }
        }
    }

    private fun sampleActiveFrame(listener: (BackdropLightSample) -> Unit) {
        if (!isAttachedToWindow) return
        val bmp = sampleBitmap ?: Bitmap.createBitmap(8, 6, Bitmap.Config.ARGB_8888).also { sampleBitmap = it }
        val (r, g, b) = sampleTextureAverageColor(slots[activeIndex].view, bmp, samplePixels) ?: return
        if (lastSampleR >= 0 && abs(r - lastSampleR) + abs(g - lastSampleG) + abs(b - lastSampleB) < 10) return
        lastSampleR = r
        lastSampleG = g
        lastSampleB = b
        val c = Color(red = r, green = g, blue = b)
        listener(BackdropLightSample(tint = c, luminance = c.luminance(), isActive = true))
    }

    private fun startPolling() {
        mainHandler.removeCallbacks(pollRunnable)
        if (isAttachedToWindow && visibility == VISIBLE && useDualCrossfade()) {
            mainHandler.postDelayed(pollRunnable, 48L)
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

    private fun cancelMorph() {
        morphToken++
        morphFrameRunnable?.let { removeCallbacks(it) }
        morphFrameRunnable = null
        isMorphing = false
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (visibility == VISIBLE) {
            slots[activeIndex].player?.play()
            startPolling()
        }
    }

    override fun onDetachedFromWindow() {
        stopPolling()
        cancelMorph()
        slots.forEach { it.player?.pause() }
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE) {
            slots[activeIndex].player?.apply {
                playWhenReady = true
                play()
            }
            startPolling()
        } else {
            stopPolling()
            cancelMorph()
            slots.forEach { it.player?.pause() }
            slots[1].view.alpha = if (activeIndex == 1) 1f else 0f
        }
    }

    private fun releasePlayers() {
        posterJob?.cancel()
        posterJob = null
        stopPolling()
        cancelMorph()
        sampleBitmap?.let { if (!it.isRecycled) it.recycle() }
        sampleBitmap = null
        lastSampleR = -999
        slots.forEach { slot ->
            slot.listener?.let { l -> slot.player?.removeListener(l) }
            slot.listener = null
            slot.player?.release()
            slot.player = null
            slot.firstFrameRendered = false
        }
    }

    fun dispose() {
        releasePlayers()
        ioScope.cancel()
    }
}
