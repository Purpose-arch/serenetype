package com.serenetype.keyboard.ime

import android.content.Context
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.os.Handler
import android.view.Surface
import android.view.TextureView
import java.io.File

internal class VideoBackdropSlot(
    context: Context,
    val index: Int,
    private val mainHandler: Handler,
    private val currentPathProvider: () -> String,
    private val isActiveSlot: (Int) -> Boolean,
    private val shouldPrepareStandby: () -> Boolean,
    private val isSmoothLoopEnabled: () -> Boolean,
    private val isMorphBusy: () -> Boolean,
    private val isVisibleAndAttached: () -> Boolean,
    private val onVideoSizeChanged: (vw: Int, vh: Int) -> Unit,
    private val applyCenterCrop: (TextureView, Int, Int) -> Unit,
    private val onActivePrepared: (MediaPlayer) -> Unit,
    private val onCompletionTrigger: (VideoBackdropSlot) -> Unit,
    private val onStandbyError: (VideoBackdropSlot) -> Unit
) {
    var player: MediaPlayer? = null
    var surface: Surface? = null
    var prepared: Boolean = false
    var seekReady: Boolean = false
    var pendingPauseAfterSeek: Boolean = false
    var renderingStarted: Boolean = false
    var framesAfterStart: Int = 0
    var preWarming: Boolean = false
    private var preWarmFallbackRunnable: Runnable? = null

    val view: TextureView = TextureView(context).apply {
        isOpaque = false
        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                surface = Surface(st)
                prepareIfSurfaceReady()
            }

            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
                applyCenterCrop(this@apply, w, h)
            }

            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                release()
                surface?.release()
                surface = null
                return true
            }

            override fun onSurfaceTextureUpdated(st: SurfaceTexture) {
                if (player?.isPlaying == true) {
                    framesAfterStart++
                }
                if (preWarming && framesAfterStart >= 1 && !isActiveSlot(index)) {
                    preWarming = false
                    val mp = player ?: return
                    seekReady = false
                    pendingPauseAfterSeek = true
                    mp.runCatching { seekTo(0L, MediaPlayer.SEEK_PREVIOUS_SYNC) }
                }
            }
        }
    }

    fun prepareIfSurfaceReady() {
        val s = surface ?: return
        val path = currentPathProvider()
        if (path.isBlank() || !File(path).exists()) return
        if (!isActiveSlot(index) && !shouldPrepareStandby()) return
        release()
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(path)
                setSurface(s)
                isLooping = false
                setVolume(0f, 0f)
                setOnVideoSizeChangedListener { _, vw, vh ->
                    if (vw > 0 && vh > 0) {
                        onVideoSizeChanged(vw, vh)
                        applyCenterCrop(view, view.width, view.height)
                    }
                }
                setOnInfoListener { _, what, _ ->
                    if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                        renderingStarted = true
                    }
                    false
                }
                setOnSeekCompleteListener { p ->
                    seekReady = true
                    framesAfterStart = 0
                    if (pendingPauseAfterSeek) {
                        pendingPauseAfterSeek = false
                        if (!isActiveSlot(index)) {
                            runCatching { if (p.isPlaying) p.pause() }
                        }
                        if (index == 1 && isActiveSlot(0) && !isMorphBusy()) {
                            view.alpha = 0f
                        }
                    }
                }
                setOnPreparedListener { p ->
                    prepared = true
                    if (p.videoWidth > 0 && p.videoHeight > 0) {
                        onVideoSizeChanged(p.videoWidth, p.videoHeight)
                    }
                    applyCenterCrop(view, view.width, view.height)
                    if (isActiveSlot(index)) {
                        seekReady = true
                        if (!isSmoothLoopEnabled()) {
                            p.isLooping = true
                        }
                        if (isVisibleAndAttached()) {
                            onActivePrepared(p)
                        }
                    } else {
                        seekReady = false
                        preWarming = true
                        framesAfterStart = 0
                        if (index == 1) view.alpha = 0.004f
                        runCatching { p.start() }
                        preWarmFallbackRunnable?.let { mainHandler.removeCallbacks(it) }
                        val fallback = Runnable {
                            preWarmFallbackRunnable = null
                            if (preWarming && prepared && !isActiveSlot(index)) {
                                preWarming = false
                                pendingPauseAfterSeek = true
                                runCatching { p.seekTo(0L, MediaPlayer.SEEK_PREVIOUS_SYNC) }
                            }
                        }
                        preWarmFallbackRunnable = fallback
                        mainHandler.postDelayed(fallback, 320L)
                    }
                }
                setOnCompletionListener {
                    if (isSmoothLoopEnabled() && isActiveSlot(index) && !isMorphBusy()) {
                        onCompletionTrigger(this@VideoBackdropSlot)
                    }
                }
                setOnErrorListener { _, _, _ ->
                    if (!isActiveSlot(index)) {
                        onStandbyError(this@VideoBackdropSlot)
                    }
                    true
                }
                prepareAsync()
            }
            player = mp
        }.onFailure {
            if (!isActiveSlot(index)) {
                onStandbyError(this)
            }
        }
    }

    fun release() {
        preWarmFallbackRunnable?.let { mainHandler.removeCallbacks(it) }
        preWarmFallbackRunnable = null
        prepared = false
        seekReady = false
        pendingPauseAfterSeek = false
        renderingStarted = false
        framesAfterStart = 0
        preWarming = false
        player?.runCatching {
            if (isPlaying) stop()
            release()
        }
        player = null
    }
}

internal fun resetVideoViewMorphState(v: android.view.View) {
    v.scaleX = 1f
    v.scaleY = 1f
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
        v.setRenderEffect(null)
    }
}

@androidx.compose.runtime.Composable
internal fun CenterCroppedVideoView(
    path: String,
    smoothLoop: Boolean,
    allowDualDecoder: Boolean = true,
    sampleIntervalMs: Long = 240L,
    onLightSample: ((BackdropLightSample) -> Unit)? = null,
    modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier
) {
    androidx.compose.ui.viewinterop.AndroidView(
        modifier = modifier,
        factory = { ctx ->
            SmoothLoopingVideoContainer(ctx).apply {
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
        }
    )
}
