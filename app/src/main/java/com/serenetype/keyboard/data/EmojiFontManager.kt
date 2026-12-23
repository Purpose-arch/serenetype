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
import java.io.File

object EmojiFontManager {
    private data class FontSource(val url: String, val expectedSha256: String = "")

    private const val PINNED_EMOJI_TAG = "macos-26-20260722-484daf4e"
    private const val PINNED_EMOJI_SHA256 = "e37c7af6265ac4a0af6d57bc65e86109a776d9966e8343334557f63da482516f"

    private val FONT_SOURCES = listOf(
        FontSource(
            url = "https://github.com/samuelngs/apple-emoji-ttf/releases/download/$PINNED_EMOJI_TAG/AppleColorEmoji-Linux.ttf",
            expectedSha256 = PINNED_EMOJI_SHA256
        )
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

    suspend fun downloadAppleEmojiFont(
        context: Context,
        onProgress: (Float?) -> Unit = {}
    ): Boolean = withContext(Dispatchers.IO) {
        if (BuildConfig.IS_OFFLINE_BUILD || BuildConfig.IS_FOSS_BUILD) return@withContext false
        val appCtx = context.applicationContext
        val target = fontFile(appCtx)
        return@withContext mutex.withLock {
            for (source in FONT_SOURCES) {
                val ok = runCatching {
                    val downloaded = HttpDownloadClient.downloadToFile(
                        url = source.url,
                        target = target,
                        minBytes = MIN_VALID_BYTES,
                        expectedSha256 = source.expectedSha256,
                        readTimeoutMs = 120_000,
                        bufferSize = 64 * 1024,
                        onProgress = onProgress,
                    )
                    if (!downloaded) return@runCatching false
                    val loadedFont = FontFamily(Font(target))
                    cachedAppleFont = loadedFont
                    _fontFamilyFlow.value = loadedFont
                    initialized = true
                    withContext(Dispatchers.Main) { onProgress(1f) }
                    true
                }.getOrElse { t ->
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
