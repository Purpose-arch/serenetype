package com.serenetype.keyboard.translate

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

enum class TranslationProviderId(
    val id: String,
    val label: String,
    val defaultUrl: String,
) {
    YANDEX(
        id = "yandex",
        label = "yandex translate",
        defaultUrl = "https://translate.yandex.net/api/v1/tr.json/translate",
    ),
    MINT(
        id = "mint",
        label = "wikimedia mint",
        defaultUrl = "https://translate.wmcloud.org/api",
    ),
    LINGVA(
        id = "lingva",
        label = "lingva",
        defaultUrl = "https://lingva.ml",
    ),
    MY_MEMORY(
        id = "mymemory",
        label = "mymemory",
        defaultUrl = "https://api.mymemory.translated.net",
    ),
    SIMPLY_TRANSLATE(
        id = "simplytranslate",
        label = "simplytranslate",
        defaultUrl = "https://simplytranslate.org",
    ),
    MOZHI(
        id = "mozhi",
        label = "mozhi",
        defaultUrl = "https://mozhi.aryak.me",
    ),
    LIBRE_TRANSLATE(
        id = "libre_translate",
        label = "libretranslate",
        defaultUrl = "https://libretranslate.com",
    );

    companion object {
        fun fromId(id: String?): TranslationProviderId =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: YANDEX
    }
}

data class TranslationLanguage(
    val code: String,
    val name: String,
) {
    companion object {
        val ALL: List<TranslationLanguage> = listOf(
            TranslationLanguage("auto", "auto"),
            TranslationLanguage("en", "english"),
            TranslationLanguage("ru", "russian"),
            TranslationLanguage("uk", "ukrainian"),
            TranslationLanguage("de", "german"),
            TranslationLanguage("fr", "french"),
            TranslationLanguage("es", "spanish"),
            TranslationLanguage("it", "italian"),
            TranslationLanguage("pt", "portuguese"),
            TranslationLanguage("pl", "polish"),
            TranslationLanguage("tr", "turkish"),
            TranslationLanguage("zh", "chinese"),
            TranslationLanguage("ja", "japanese"),
            TranslationLanguage("ko", "korean"),
        )

        val TARGETS: List<TranslationLanguage> = ALL.filter { it.code != "auto" }

        fun labelFor(code: String): String =
            ALL.firstOrNull { it.code == code }?.name ?: code
    }
}

sealed interface TranslationResult {
    data class Success(val translatedText: String, val detectedSource: String? = null) : TranslationResult
    data class Error(val message: String, val code: Int? = null) : TranslationResult
}

interface TranslationEngine {
    val providerId: TranslationProviderId
    fun translate(text: String, source: String, target: String): TranslationResult
}

object TranslationRegistry {
    private val engines: Map<TranslationProviderId, TranslationEngine> = listOf(
        YandexTranslateEngine(),
        MinTTranslateEngine(),
        LingvaTranslateEngine(),
        MyMemoryTranslateEngine(),
        SimplyTranslateEngine(),
        MozhiTranslateEngine(),
        LibreTranslateEngine(),
    ).associateBy { it.providerId }

    fun translate(
        text: String,
        providerId: String,
        sourceLang: String,
        targetLang: String,
    ): TranslationResult {
        if (com.serenetype.keyboard.BuildConfig.IS_OFFLINE_BUILD) {
            return TranslationResult.Error("offline build")
        }
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return TranslationResult.Error("empty text")
        val provider = TranslationProviderId.fromId(providerId)
        val engine = engines[provider] ?: YandexTranslateEngine()
        val src = sourceLang.trim().ifEmpty { "auto" }
        val dst = targetLang.trim().ifEmpty { "en" }
        return engine.translate(text, src, dst)
    }
}

internal object TranslationHttp {
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000

    fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun openHttps(url: String, method: String, contentType: String? = null, doOutput: Boolean = false): HttpURLConnection {
        val parsed = URL(url)
        if (!parsed.protocol.equals("https", ignoreCase = true)) {
            throw SecurityException("Refusing non-HTTPS translation request: ${parsed.protocol}")
        }
        return (parsed.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            this.doOutput = doOutput
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            if (contentType != null) setRequestProperty("Content-Type", contentType)
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "SereneType-Android")
        }
    }

    fun get(url: String): Pair<Int, String> {
        val conn = openHttps(url, method = "GET")
        return readResponse(conn)
    }

    fun postJson(url: String, payload: JSONObject): Pair<Int, String> {
        val conn = openHttps(url, method = "POST", contentType = "application/json; charset=UTF-8", doOutput = true)
        return try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }
            readResponse(conn)
        } finally {
            conn.disconnect()
        }
    }

    fun postForm(url: String, formBody: String): Pair<Int, String> {
        val conn = openHttps(url, method = "POST", contentType = "application/x-www-form-urlencoded; charset=UTF-8", doOutput = true)
        return try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(formBody)
                writer.flush()
            }
            readResponse(conn)
        } finally {
            conn.disconnect()
        }
    }

    private fun readResponse(conn: HttpURLConnection): Pair<Int, String> = try {
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.let { s ->
            BufferedReader(InputStreamReader(s, Charsets.UTF_8)).use { it.readText() }
        }.orEmpty()
        code to body
    } finally {
        conn.disconnect()
    }
}
