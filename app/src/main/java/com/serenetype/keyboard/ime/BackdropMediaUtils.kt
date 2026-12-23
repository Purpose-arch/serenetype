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

internal fun sampleBitmapAverage(bmp: Bitmap): BackdropLightSample {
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

internal object VideoFrameCache {
    private val cache = object : LruCache<String, Bitmap>(8 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.allocationByteCount / 1024).coerceAtLeast(1)
    }
    private val introCache = object : LruCache<String, List<Bitmap>>(12 * 1024) {
        override fun sizeOf(key: String, value: List<Bitmap>): Int =
            value.sumOf { (it.allocationByteCount / 1024).coerceAtLeast(1) }.coerceAtLeast(1)
    }
    fun get(path: String): Bitmap? = cache.get(path)?.takeIf { !it.isRecycled }
    fun put(path: String, bmp: Bitmap) { cache.put(path, bmp) }
    fun getIntro(path: String): List<Bitmap>? =
        introCache.get(path)?.takeIf { list -> list.isNotEmpty() && list.all { !it.isRecycled } }
    fun putIntro(path: String, frames: List<Bitmap>) {
        if (frames.isNotEmpty()) introCache.put(path, frames)
    }
}

internal fun extractVideoIntroFrames(
    path: String,
    isCancelled: () -> Boolean = { false }
): List<Bitmap> {
    VideoFrameCache.getIntro(path)?.let { return it }
    val retriever = MediaMetadataRetriever()
    val result = mutableListOf<Bitmap>()
    var cancelled = false
    runCatching {
        retriever.setDataSource(path)
        val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull()?.coerceAtLeast(100L) ?: 1000L
        val stepMs = (durMs / 10L).coerceIn(45L, 70L)
        val maxDim = 540
        val useSyncSeek = durMs >= 3000L
        for (i in 0 until 6) {
            if (isCancelled()) {
                cancelled = true
                break
            }
            val tUs = (i * stepMs).coerceAtMost((durMs - 30L).coerceAtLeast(0L)) * 1000L
            val opt = if (i == 0 || useSyncSeek) MediaMetadataRetriever.OPTION_CLOSEST_SYNC else MediaMetadataRetriever.OPTION_CLOSEST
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
        if (!cancelled) {
            VideoFrameCache.putIntro(path, result)
        } else {
            result.forEach { if (!it.isRecycled) it.recycle() }
            result.clear()
        }
    }
    runCatching { retriever.release() }
    return result
}

internal fun extractVideoFirstFrame(path: String): Bitmap? {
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

internal fun decodeSampledBitmap(path: String, reqWidth: Int): Bitmap? = runCatching {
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


internal fun applyVideoCenterCropTransform(tv: TextureView, viewW: Int, viewH: Int, videoW: Int, videoH: Int) {
    if (viewW <= 0 || viewH <= 0 || videoW <= 0 || videoH <= 0) return
    val scale = maxOf(viewW.toFloat() / videoW.toFloat(), viewH.toFloat() / videoH.toFloat())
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

internal fun captureTextureTailBitmap(tv: TextureView, reuse: Bitmap?): Bitmap? {
    if (!tv.isAvailable || tv.width <= 4 || tv.height <= 4) return null
    val maxW = 720
    val scale = if (tv.width > maxW) maxW.toFloat() / tv.width.toFloat() else 1f
    val targetW = (tv.width * scale).toInt().coerceAtLeast(16)
    val targetH = (tv.height * scale).toInt().coerceAtLeast(16)
    val bmp = if (reuse != null && !reuse.isRecycled && reuse.width == targetW && reuse.height == targetH) {
        reuse
    } else {
        reuse?.let { if (!it.isRecycled) it.recycle() }
        Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
    }
    return runCatching { tv.getBitmap(bmp) }.getOrNull()
}

internal fun sampleTextureAverageColor(tv: TextureView, reuse: Bitmap?, pixels: IntArray): Triple<Int, Int, Int>? {
    if (!tv.isAvailable || tv.width <= 0 || tv.height <= 0) return null
    val bmp = reuse ?: Bitmap.createBitmap(8, 6, Bitmap.Config.ARGB_8888)
    val captured = runCatching { tv.getBitmap(bmp) }.getOrNull() ?: return null
    captured.getPixels(pixels, 0, 8, 0, 0, 8, 6)
    var rSum = 0L
    var gSum = 0L
    var bSum = 0L
    for (px in pixels) {
        rSum += (px shr 16) and 0xFF
        gSum += (px shr 8) and 0xFF
        bSum += px and 0xFF
    }
    return Triple(
        (rSum / 48L).toInt().coerceIn(0, 255),
        (gSum / 48L).toInt().coerceIn(0, 255),
        (bSum / 48L).toInt().coerceIn(0, 255)
    )
}
