package com.serenetype.keyboard.ime

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.serenetype.keyboard.theme.LocalRenderQualityPolicy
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
            var decoded by remember(path, targetWidthPx) {
                mutableStateOf<Pair<Bitmap, BackdropLightSample>?>(null)
            }
            LaunchedEffect(path, targetWidthPx) {
                decoded = if (path.isNotBlank()) {
                    withContext(Dispatchers.IO) {
                        val bmp = decodeSampledBitmap(path, targetWidthPx) ?: return@withContext null
                        bmp to sampleBitmapAverage(bmp)
                    }
                } else {
                    null
                }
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
            var posterBitmap by remember(path, fileExists, isGif) {
                mutableStateOf(cachedPoster)
            }
            LaunchedEffect(path, fileExists, isGif) {
                if (fileExists && !isGif && posterBitmap == null) {
                    posterBitmap = withContext(Dispatchers.IO) { extractVideoFirstFrame(path) }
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
                        val renderPolicy = LocalRenderQualityPolicy.current
                        CenterCroppedVideoView(
                            path = path,
                            smoothLoop = smoothVideoLoop,
                            allowDualDecoder = renderPolicy.allowDualVideoDecoder,
                            sampleIntervalMs = renderPolicy.backdropSampleIntervalMs,
                            onLightSample = onLightSample,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

