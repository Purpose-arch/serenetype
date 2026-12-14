package com.serenetype.keyboard.data

import android.content.Context
import com.serenetype.keyboard.BuildConfig
import android.graphics.Paint
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.core.graphics.PaintCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object EmojiFontManager {
    private val FONT_URLS = listOf(
        "https://github.com/Keinta15/Magisk-iOS-Emoji/raw/main/system/fonts/NotoColorEmoji.ttf",
        "https://github.com/dtingley11/KernelSU-iOS-Emoji/raw/main/system/fonts/NotoColorEmoji.ttf",
        "https://github.com/samuelngs/apple-emoji-ttf/releases/latest/download/AppleColorEmoji-Linux.ttf"
    )
    private const val FONT_FILENAME = "AppleColorEmoji.ttf"
    private const val MIN_VALID_BYTES = 1_000_000L

    private val mutex = Mutex()
    private val _fontFamilyFlow = MutableStateFlow<FontFamily>(FontFamily.Default)
    val fontFamilyFlow: StateFlow<FontFamily> = _fontFamilyFlow.asStateFlow()

    @Volatile
    private var initialized = false
    private var cachedAppleFont: FontFamily? = null

    @Volatile
    private var cachedSystemFilteredCategories: List<EmojiCategory>? = null

    suspend fun getFilteredCategories(usingSystemFont: Boolean): List<EmojiCategory> {
        if (!usingSystemFont) return KeyboardLayouts.emojiCategories
        cachedSystemFilteredCategories?.let { return it }
        return withContext(Dispatchers.Default) {
            cachedSystemFilteredCategories?.let { return@withContext it }
            val paint = Paint()
            val filtered = KeyboardLayouts.emojiCategories.map { cat ->
                cat.copy(emojis = cat.emojis.filter { e -> e.isNotEmpty() && PaintCompat.hasGlyph(paint, e) })
            }
            cachedSystemFilteredCategories = filtered
            filtered
        }
    }

    private fun fontFile(context: Context): File {
        val dir = File(context.applicationContext.filesDir, "fonts").apply { mkdirs() }
        return File(dir, FONT_FILENAME)
    }

    fun isDownloaded(context: Context): Boolean {
        if (BuildConfig.IS_FOSS_BUILD) return false
        if (BuildConfig.HAS_BUNDLED_APPLE_EMOJI) return true
        val f = fontFile(context)
        if (f.exists() && f.length() >= MIN_VALID_BYTES) return true
        return runCatching {
            context.applicationContext.assets.list("fonts")?.contains(FONT_FILENAME) == true
        }.getOrDefault(false)
    }

    suspend fun ensureLoaded(context: Context, enabled: Boolean = true) = withContext(Dispatchers.IO) {
        if (!enabled) {
            _fontFamilyFlow.value = FontFamily.Default
            initialized = true
            return@withContext
        }
        if (initialized && _fontFamilyFlow.value != FontFamily.Default) return@withContext
        mutex.withLock {
            val appCtx = context.applicationContext
            val localFile = fontFile(appCtx)
            val loaded = cachedAppleFont ?: runCatching {
                when {
                    localFile.exists() && localFile.length() >= MIN_VALID_BYTES -> {
                        FontFamily(Font(localFile))
                    }
                    appCtx.assets.list("fonts")?.contains(FONT_FILENAME) == true -> {
                        FontFamily(Font(path = "fonts/$FONT_FILENAME", assetManager = appCtx.assets))
                    }
                    else -> FontFamily.Default
                }
            }.getOrDefault(FontFamily.Default).also {
                if (it != FontFamily.Default) cachedAppleFont = it
            }
            _fontFamilyFlow.value = loaded
            initialized = true
        }
    }

    suspend fun setEnabled(context: Context, enabled: Boolean) = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (!enabled) {
                _fontFamilyFlow.value = FontFamily.Default
            } else {
                val appCtx = context.applicationContext
                val localFile = fontFile(appCtx)
                val loaded = cachedAppleFont ?: runCatching {
                    when {
                        localFile.exists() && localFile.length() >= MIN_VALID_BYTES -> {
                            FontFamily(Font(localFile))
                        }
                        appCtx.assets.list("fonts")?.contains(FONT_FILENAME) == true -> {
                            FontFamily(Font(path = "fonts/$FONT_FILENAME", assetManager = appCtx.assets))
                        }
                        else -> FontFamily.Default
                    }
                }.getOrDefault(FontFamily.Default).also {
                    if (it != FontFamily.Default) cachedAppleFont = it
                }
                _fontFamilyFlow.value = loaded
            }
            initialized = true
        }
    }

    private fun openWithRedirects(initialUrl: String): HttpURLConnection {
        var current = initialUrl
        for (hop in 0 until 8) {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 120_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "SereneType-Android/${BuildConfig.VERSION_NAME}")
                setRequestProperty("Accept", "*/*")
            }
            val code = try {
                conn.connect()
                conn.responseCode
            } catch (t: Throwable) {
                conn.disconnect()
                throw t
            }
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) throw IllegalStateException("Empty redirect")
                current = URL(URL(current), loc).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects")
    }

    suspend fun downloadAppleEmojiFont(
        context: Context,
        onProgress: (Float?) -> Unit = {}
    ): Boolean = withContext(Dispatchers.IO) {
        if (BuildConfig.IS_OFFLINE_BUILD || BuildConfig.IS_FOSS_BUILD) return@withContext false
        val appCtx = context.applicationContext
        val target = fontFile(appCtx)
        val tmp = File(target.parentFile, "$FONT_FILENAME.tmp")
        return@withContext mutex.withLock {
            for (fontUrl in FONT_URLS) {
                val ok = runCatching {
                    val conn = openWithRedirects(fontUrl)
                    try {
                        if (conn.responseCode !in 200..299) {
                            return@runCatching false
                        }
                        val totalBytes = conn.contentLengthLong
                        var downloaded = 0L
                        var lastReport = 0L
                        withContext(Dispatchers.Main) {
                            onProgress(if (totalBytes > 0L) 0f else null)
                        }
                        BufferedInputStream(conn.inputStream, 64 * 1024).use { input ->
                            BufferedOutputStream(tmp.outputStream(), 64 * 1024).use { output ->
                                val buf = ByteArray(64 * 1024)
                                while (true) {
                                    val read = input.read(buf)
                                    if (read < 0) break
                                    output.write(buf, 0, read)
                                    downloaded += read
                                    if (totalBytes > 0L && downloaded - lastReport >= 256 * 1024L) {
                                        lastReport = downloaded
                                        val p = (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                        withContext(Dispatchers.Main) { onProgress(p) }
                                    }
                                }
                            }
                        }
                    } finally {
                        conn.disconnect()
                    }

                    if (!tmp.exists() || tmp.length() < MIN_VALID_BYTES) {
                        tmp.delete()
                        return@runCatching false
                    }
                    if (target.exists()) target.delete()
                    if (!tmp.renameTo(target)) {
                        tmp.delete()
                        return@runCatching false
                    }
                    val loadedFont = FontFamily(Font(target))
                    cachedAppleFont = loadedFont
                    _fontFamilyFlow.value = loadedFont
                    initialized = true
                    withContext(Dispatchers.Main) { onProgress(1f) }
                    true
                }.getOrElse { t ->
                    tmp.delete()
                    if (t is CancellationException) throw t
                    false
                }
                if (ok) return@withLock true
            }
            false
        }
    }

    suspend fun deleteAppleEmojiFont(context: Context) = withContext(Dispatchers.IO) {
        if (BuildConfig.IS_OFFLINE_BUILD || BuildConfig.IS_FOSS_BUILD) return@withContext
        mutex.withLock {
            val target = fontFile(context.applicationContext)
            if (target.exists()) target.delete()
            cachedAppleFont = null
            _fontFamilyFlow.value = FontFamily.Default
            initialized = true
        }
    }
}
