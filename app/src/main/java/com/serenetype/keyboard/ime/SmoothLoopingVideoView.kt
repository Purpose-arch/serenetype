package com.serenetype.keyboard.ime

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.TextureView
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Dual-TextureView optical cross-dissolve loop:
 * - Slot 0 stays at alpha = 1f underneath; Slot 1 sits above and animates alpha 0f <-> 1f
 *   so Z-order never changes and FrameLayout never relayouts.
 * - Uses VSync-locked postOnAnimation + SystemClock.uptimeMillis() so Developer Options
 *   "Animator duration scale = 0x" never breaks the crossfade.
 * - Standby player is pre-warmed immediately after prepareAsync() and pre-rolled early
 *   before the dissolve begins, with a seek-verified tail-snapshot fallback if needed.
 */
internal class SmoothLoopingVideoContainer(context: Context) : FrameLayout(context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var posterJob: Job? = null
    private var currentPath: String = ""
    private var activeIndex: Int = 0
    private var isPreRolling: Boolean = false
    private var isMorphing: Boolean = false
    private var smoothLoopEnabled: Boolean = true
    private var allowDualDecoder: Boolean = true
    private var sampleIntervalMs: Long = 240L
    private var singlePlayerFallback: Boolean = false
    private var videoW: Int = 0
    private var videoH: Int = 0
    private var preRollPollRunnable: Runnable? = null
    private var seekFallbackRunnable: Runnable? = null
    private var posterWaitRunnable: Runnable? = null
    private var morphFrameRunnable: Runnable? = null
    private var morphActiveToken: Int = 0
    private var posterMorphPhase: Int = 0 // 0=idle, 2=seeking behind poster, 3=morphing from poster
    private var tailSnapshotBitmap: Bitmap? = null
    private var lightSampleListener: ((BackdropLightSample) -> Unit)? = null
    private var sampleBitmap: Bitmap? = null
    private val samplePixels = IntArray(48)
    private var lastSampleR: Int = -999
    private var lastSampleG: Int = -999
    private var lastSampleB: Int = -999

    private val slots: Array<VideoBackdropSlot> = Array(2) { idx ->
        VideoBackdropSlot(
            context = context,
            index = idx,
            mainHandler = mainHandler,
            currentPathProvider = { currentPath },
            isActiveSlot = { it == activeIndex },
            shouldPrepareStandby = { smoothLoopEnabled && allowDualDecoder && !singlePlayerFallback },
            isSmoothLoopEnabled = { smoothLoopEnabled && allowDualDecoder },
            isMorphBusy = { isPreRolling || isMorphing || posterMorphPhase != 0 },
            isVisibleAndAttached = { visibility == VISIBLE && isAttachedToWindow },
            onVideoSizeChanged = { vw, vh ->
                videoW = vw
                videoH = vh
            },
            applyCenterCrop = ::applyCenterCropTransform,
            onActivePrepared = { p ->
                p.start()
                startPolling()
            },
            onCompletionTrigger = { slot ->
                val d = runCatching { slot.player?.duration ?: 1000 }.getOrDefault(1000).coerceAtLeast(220)
                val morphMs = (d * 0.36f).toLong().coerceIn(220L, 680L)
                val standby = slots[1 - slot.index]
                if (!singlePlayerFallback && standby.prepared && standby.seekReady) {
                    startPreRollThenMorph(slot.index, 1 - slot.index, morphMs, 180L)
                } else {
                    startPosterMorphBridge(slot.index, morphMs)
                }
            },
            onStandbyError = { slot ->
                singlePlayerFallback = true
                slot.release()
            }
        )
    }

    private val posterView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        alpha = 0f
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

    fun setSampleIntervalMs(intervalMs: Long) {
        sampleIntervalMs = intervalMs.coerceAtLeast(160L)
    }

    fun setAllowDualDecoder(allow: Boolean) {
        if (allowDualDecoder == allow) return
        allowDualDecoder = allow
        if (!allow) {
            enableStandardSingleLoop()
        } else if (smoothLoopEnabled && currentPath.isNotBlank()) {
            val savedPath = currentPath
            currentPath = ""
            setVideoPath(savedPath)
        }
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
            addView(slot.view, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        }
        addView(posterView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        slots[0].view.alpha = 1f
        slots[1].view.alpha = 0f
        posterView.alpha = 0f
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
        val bmp = sampleBitmap ?: Bitmap.createBitmap(8, 6, Bitmap.Config.ARGB_8888).also { sampleBitmap = it }
        val (r, g, b) = sampleTextureAverageColor(slots[activeIndex].view, bmp, samplePixels) ?: return
        if (lastSampleR >= 0 &&
            kotlin.math.abs(r - lastSampleR) + kotlin.math.abs(g - lastSampleG) + kotlin.math.abs(b - lastSampleB) < 10
        ) return
        lastSampleR = r; lastSampleG = g; lastSampleB = b
        val c = Color(red = r, green = g, blue = b)
        listener(BackdropLightSample(tint = c, luminance = c.luminance(), isActive = true))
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
        if (cached != null) {
            posterView.setImageBitmap(cached)
            return
        }
        posterJob?.cancel()
        posterJob = ioScope.launch {
            val bmp = extractVideoFirstFrame(path)
            if (currentPath == path && bmp != null) {
                withContext(Dispatchers.Main) {
                    if (currentPath == path) {
                        posterView.setImageBitmap(bmp)
                    }
                }
            }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val active = slots[activeIndex]
        if (visibility == VISIBLE && active.prepared) {
            active.player?.runCatching { if (!isPlaying) start() }
        }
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
            if (smoothLoopEnabled && !singlePlayerFallback) {
                if (standby.player == null) {
                    standby.prepareIfSurfaceReady()
                } else if (standby.prepared) {
                    val pos = standby.player?.let { runCatching { it.currentPosition }.getOrDefault(0) } ?: 0
                    if (pos > 40 || !standby.seekReady) resetStandbyToStart(standby)
                }
            }
            startPolling()
        } else {
            stopPolling()
            cancelPreRollAndMorph()
            slots.forEach { slot -> slot.player?.runCatching { if (isPlaying) pause() } }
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
        morphActiveToken++
        preRollPollRunnable?.let { mainHandler.removeCallbacks(it) }
        preRollPollRunnable = null
        seekFallbackRunnable?.let { mainHandler.removeCallbacks(it) }
        seekFallbackRunnable = null
        posterWaitRunnable?.let { mainHandler.removeCallbacks(it) }
        posterWaitRunnable = null
        morphFrameRunnable?.let { removeCallbacks(it) }
        morphFrameRunnable = null
        isPreRolling = false
        isMorphing = false
        posterMorphPhase = 0
        resetViewMorphState(slots[0].view)
        resetViewMorphState(slots[1].view)
        resetViewMorphState(posterView)
    }

    private fun resetViewMorphState(v: View) = resetVideoViewMorphState(v)

    private fun resetStandbyToStart(slot: VideoBackdropSlot) {
        if (!slot.prepared || slot.index == activeIndex) return
        slot.seekReady = false
        slot.framesAfterStart = 0
        slot.pendingPauseAfterSeek = true
        slot.player?.runCatching {
            if (!isPlaying) start()
            seekTo(0L, MediaPlayer.SEEK_PREVIOUS_SYNC)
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
            (duration * 0.28f).toLong().coerceIn(180L, 520L)
        } else {
            (duration * 0.24f).toLong().coerceIn(460L, 820L)
        }
        val preRollBudgetMs = (duration * 0.18f).toLong().coerceIn(120L, 340L)
        val safetyTailMs = (duration * 0.12f).toLong().coerceIn(90L, 220L)
        val triggerPos = (duration - morphMs - preRollBudgetMs - safetyTailMs).coerceAtLeast((duration * 0.10f).toLong())

        if (pos >= triggerPos) {
            val standbyIndex = 1 - activeIndex
            val standby = slots[standbyIndex]
            if (!singlePlayerFallback && standby.prepared) {
                if (standby.seekReady) {
                    startPreRollThenMorph(activeIndex, standbyIndex, morphMs, preRollBudgetMs)
                    return -1L
                }
                if ((duration - pos) <= morphMs + 140L) {
                    startPosterMorphBridge(activeIndex, morphMs)
                    return -1L
                }
                return 20L
            } else {
                startPosterMorphBridge(activeIndex, morphMs)
                return -1L
            }
        }
        return (triggerPos - pos - 24L).coerceIn(16L, 240L)
    }

    private fun startPreRollThenMorph(fromIdx: Int, toIdx: Int, morphMs: Long, preRollBudgetMs: Long) {
        if (isPreRolling || isMorphing) return
        val toSlot = slots[toIdx]
        val toPlayer = toSlot.player ?: return
        if (!toSlot.prepared) return

        isPreRolling = true
        toSlot.pendingPauseAfterSeek = false
        toSlot.renderingStarted = false
        toSlot.framesAfterStart = 0
        slots[1].view.alpha = if (toIdx == 1) 0.004f else 0.996f
        runCatching {
            if (!toPlayer.isPlaying) toPlayer.start()
        }.onFailure {
            isPreRolling = false
            startPosterMorphBridge(fromIdx, morphMs)
            return
        }

        val startWaitMs = SystemClock.uptimeMillis()
        val maxWaitMs = (preRollBudgetMs + 160L).coerceIn(260L, 520L)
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
                val readyToBlend = (toSlot.framesAfterStart >= 1 && toPos > 0) || toSlot.renderingStarted || toPos > 30
                if (readyToBlend) {
                    preRollPollRunnable = null
                    beginOpticalMorph(fromIdx, toIdx, morphMs)
                } else if (elapsed >= maxWaitMs || (fromPlayer?.isPlaying == true && fromRemaining <= 120)) {
                    preRollPollRunnable = null
                    isPreRolling = false
                    resetStandbyToStart(toSlot)
                    slots[1].view.alpha = if (fromIdx == 1) 1f else 0f
                    startPosterMorphBridge(fromIdx, morphMs)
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

        val topView = slots[1].view
        slots[0].view.alpha = 1f
        topView.alpha = if (toIdx == 1) 0f else 1f

        morphFrameRunnable?.let { removeCallbacks(it) }
        val token = ++morphActiveToken
        val startMs = SystemClock.uptimeMillis()
        val durationMs = morphMs.coerceAtLeast(180L)

        val frameLoop = object : Runnable {
            override fun run() {
                if (token != morphActiveToken || !isMorphing || visibility != VISIBLE) return
                val elapsed = SystemClock.uptimeMillis() - startMs
                val p = (elapsed.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                val t = (0.5f - 0.5f * kotlin.math.cos(p * Math.PI)).toFloat().coerceIn(0f, 1f)
                topView.alpha = if (toIdx == 1) t else (1f - t)
                if (p < 1f) {
                    postOnAnimation(this)
                } else {
                    morphFrameRunnable = null
                    finishOpticalMorph(fromIdx, toIdx)
                }
            }
        }
        morphFrameRunnable = frameLoop
        postOnAnimation(frameLoop)
    }

    private fun finishOpticalMorph(fromIdx: Int, toIdx: Int) {
        val fromSlot = slots[fromIdx]
        val toSlot = slots[toIdx]
        toSlot.player?.runCatching { if (visibility == VISIBLE && !isPlaying) start() }
        resetViewMorphState(slots[0].view)
        resetViewMorphState(slots[1].view)
        slots[1].view.alpha = if (toIdx == 1) 1f else 0f
        activeIndex = toIdx
        isMorphing = false

        fromSlot.seekReady = false
        fromSlot.renderingStarted = false
        fromSlot.framesAfterStart = 0
        fromSlot.pendingPauseAfterSeek = true
        fromSlot.player?.runCatching {
            if (!isPlaying) start()
            seekTo(0L, MediaPlayer.SEEK_PREVIOUS_SYNC)
        }
        seekFallbackRunnable?.let { mainHandler.removeCallbacks(it) }
        val fallback = Runnable {
            seekFallbackRunnable = null
            if (fromSlot.prepared && !fromSlot.seekReady && fromIdx != activeIndex) {
                fromSlot.seekReady = true
                if (fromSlot.pendingPauseAfterSeek) {
                    fromSlot.pendingPauseAfterSeek = false
                    fromSlot.player?.runCatching { if (isPlaying) pause() }
                }
            }
        }
        seekFallbackRunnable = fallback
        mainHandler.postDelayed(fallback, 900L)
        startPolling()
    }

    private fun captureTailBitmap(tv: TextureView): Bitmap? {
        return captureTextureTailBitmap(tv, tailSnapshotBitmap)?.also { tailSnapshotBitmap = it }
    }

    private fun startPosterMorphBridge(idx: Int, morphMs: Long) {
        if (posterMorphPhase != 0) return
        val slot = slots[idx]
        val tailBmp = captureTailBitmap(slot.view)
        if (tailBmp == null && posterView.drawable == null) {
            slot.player?.runCatching {
                seekTo(0L, MediaPlayer.SEEK_PREVIOUS_SYNC)
                if (visibility == VISIBLE && !isPlaying) start()
            }
            startPolling()
            return
        }
        if (tailBmp != null) posterView.setImageBitmap(tailBmp)
        posterView.alpha = 1f
        posterMorphPhase = 2
        slot.seekReady = false
        slot.framesAfterStart = 0
        slot.renderingStarted = false
        slot.pendingPauseAfterSeek = false
        slot.player?.runCatching {
            if (!isPlaying) start()
            seekTo(0L, MediaPlayer.SEEK_PREVIOUS_SYNC)
        }
        val dissolveMs = morphMs.coerceIn(420L, 820L)
        val waitStart = SystemClock.uptimeMillis()
        posterWaitRunnable?.let { mainHandler.removeCallbacks(it) }
        val waitFrame = object : Runnable {
            override fun run() {
                if (posterMorphPhase != 2 || visibility != VISIBLE) {
                    posterWaitRunnable = null
                    return
                }
                val ready = slot.seekReady && slot.framesAfterStart >= 1
                if (ready || SystemClock.uptimeMillis() - waitStart >= 480L) {
                    posterWaitRunnable = null
                    revealVideoFromPoster(idx, dissolveMs)
                } else {
                    mainHandler.postDelayed(this, 16L)
                }
            }
        }
        posterWaitRunnable = waitFrame
        mainHandler.postDelayed(waitFrame, 16L)
    }

    private fun revealVideoFromPoster(idx: Int, dissolveMs: Long) {
        posterMorphPhase = 3
        val videoView = slots[idx].view
        morphFrameRunnable?.let { removeCallbacks(it) }
        val token = ++morphActiveToken
        val startMs = SystemClock.uptimeMillis()
        val durationMs = dissolveMs.coerceAtLeast(220L)

        val frameLoop = object : Runnable {
            override fun run() {
                if (token != morphActiveToken || posterMorphPhase != 3 || visibility != VISIBLE) {
                    posterView.alpha = 0f
                    posterMorphPhase = 0
                    return
                }
                val elapsed = SystemClock.uptimeMillis() - startMs
                val p = (elapsed.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                val t = (0.5f - 0.5f * kotlin.math.cos(p * Math.PI)).toFloat().coerceIn(0f, 1f)
                posterView.alpha = 1f - t
                if (p < 1f) {
                    postOnAnimation(this)
                } else {
                    morphFrameRunnable = null
                    resetViewMorphState(videoView)
                    resetViewMorphState(posterView)
                    posterView.alpha = 0f
                    posterMorphPhase = 0
                    startPolling()
                }
            }
        }
        morphFrameRunnable = frameLoop
        postOnAnimation(frameLoop)
    }

    private fun enableStandardSingleLoop() {
        singlePlayerFallback = true
        cancelPreRollAndMorph()
        stopPolling()
        slots[1 - activeIndex].release()
        slots[1].view.alpha = if (activeIndex == 1) 1f else 0f
        posterView.alpha = 0f
        slots[activeIndex].player?.runCatching {
            isLooping = true
            if (visibility == VISIBLE && !isPlaying) start()
        }
    }

    fun releasePlayers() {
        posterJob?.cancel()
        posterJob = null
        stopPolling()
        cancelPreRollAndMorph()
        posterView.setImageDrawable(null)
        sampleBitmap?.let { if (!it.isRecycled) it.recycle() }
        sampleBitmap = null
        tailSnapshotBitmap?.let { if (!it.isRecycled) it.recycle() }
        tailSnapshotBitmap = null
        lastSampleR = -999
        slots.forEach { it.release() }
    }

    fun dispose() {
        releasePlayers()
        ioScope.cancel()
    }

    private fun applyCenterCropTransform(tv: TextureView, viewW: Int, viewH: Int) {
        applyVideoCenterCropTransform(tv, viewW, viewH, videoW, videoH)
    }
}
