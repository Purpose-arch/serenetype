package com.serenetype.keyboard.ime

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Online flavor video backdrop: uses the lightweight platform MediaPlayer
 * dual-slot cross-dissolve container to keep the online APK around ~3 MB
 * without bundling Media3 / ExoPlayer.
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
        },
    )
}
