package com.serenetype.keyboard.translate

import org.json.JSONObject
import java.util.UUID

class YandexTranslateEngine : TranslationEngine {
    override val providerId: TranslationProviderId = TranslationProviderId.YANDEX

    override fun translate(text: String, source: String, target: String): TranslationResult {
        val ucid = UUID.randomUUID().toString().replace("-", "")
        val src = source.trim()
        val langPair = if (src.isBlank() || src == "auto") target.trim() else "$src-${target.trim()}"
        val url = "${providerId.defaultUrl}?srv=android&ucid=$ucid&lang=${TranslationHttp.encode(langPair)}"
        val formBody = "text=${TranslationHttp.encode(text)}"
        return runCatching {
            val (code, body) = TranslationHttp.postForm(url, formBody)
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                return@runCatching TranslationResult.Error(msg.ifEmpty { "http $code" }, code)
            }
            val json = JSONObject(body)
            val apiCode = json.optInt("code", code)
            if (apiCode !in 200..299) {
                return@runCatching TranslationResult.Error(
                    json.optString("message").ifEmpty { "yandex code $apiCode" },
                    apiCode,
                )
            }
            val texts = json.optJSONArray("text")
                ?: return@runCatching TranslationResult.Error("empty translation", code)
            val translated = buildString {
                for (i in 0 until texts.length()) {
                    if (i > 0) append('\n')
                    append(texts.optString(i))
                }
            }
            if (translated.isEmpty()) {
                TranslationResult.Error("empty translation", code)
            } else {
                val detected = json.optString("lang").substringBefore('-', "").ifBlank { null }
                TranslationResult.Success(translated, detected)
            }
        }.getOrElse { TranslationResult.Error(it.message ?: "yandex error") }
    }
}

class MinTTranslateEngine : TranslationEngine {
    override val providerId: TranslationProviderId = TranslationProviderId.MINT

    override fun translate(text: String, source: String, target: String): TranslationResult {
        val src = if (source.isBlank() || source == "auto") "en" else source
        val payload = JSONObject().put("text", text)
        val url = "${providerId.defaultUrl}/translate/$src/$target"
        return runCatching {
            val (code, body) = TranslationHttp.postJson(url, payload)
            if (code !in 200..299) return@runCatching TranslationResult.Error("http $code", code)
            val json = JSONObject(body)
            val translated = json.optString("translation").ifEmpty { json.optString("translatedText") }
            if (translated.isEmpty()) TranslationResult.Error("empty translation", code)
            else TranslationResult.Success(translated)
        }.getOrElse { TranslationResult.Error(it.message ?: "mint error") }
    }
}

class LingvaTranslateEngine : TranslationEngine {
    override val providerId: TranslationProviderId = TranslationProviderId.LINGVA

    override fun translate(text: String, source: String, target: String): TranslationResult {
        val src = source.ifBlank { "auto" }
        val encodedText = TranslationHttp.encode(text)
        val url = "${providerId.defaultUrl}/api/v1/$src/$target/$encodedText"
        return runCatching {
            val (code, body) = TranslationHttp.get(url)
            if (code !in 200..299) return@runCatching TranslationResult.Error("http $code", code)
            val json = JSONObject(body)
            val translated = json.optString("translation")
            if (translated.isEmpty()) {
                TranslationResult.Error("empty translation", code)
            } else {
                val detected = json.optJSONObject("info")?.optString("detectedSource")?.ifBlank { null }
                TranslationResult.Success(translated, detected)
            }
        }.getOrElse { TranslationResult.Error(it.message ?: "lingva error") }
    }
}

class MyMemoryTranslateEngine : TranslationEngine {
    override val providerId: TranslationProviderId = TranslationProviderId.MY_MEMORY

    override fun translate(text: String, source: String, target: String): TranslationResult {
        if (text.toByteArray(Charsets.UTF_8).size > 500) {
            return TranslationResult.Error("text exceeds mymemory 500-byte limit")
        }
        val src = if (source.isBlank() || source == "auto") "en" else source
        val q = TranslationHttp.encode(text)
        val pair = TranslationHttp.encode("$src|$target")
        val url = "${providerId.defaultUrl}/get?q=$q&langpair=$pair"
        return runCatching {
            val (code, body) = TranslationHttp.get(url)
            if (code !in 200..299) return@runCatching TranslationResult.Error("http $code", code)
            val json = JSONObject(body)
            val status = json.optInt("responseStatus", code)
            val translated = json.optJSONObject("responseData")?.optString("translatedText").orEmpty()
            if (status !in 200..299 || translated.isEmpty()) {
                TranslationResult.Error("mymemory status $status", status)
            } else {
                TranslationResult.Success(translated)
            }
        }.getOrElse { TranslationResult.Error(it.message ?: "mymemory error") }
    }
}

class SimplyTranslateEngine : TranslationEngine {
    override val providerId: TranslationProviderId = TranslationProviderId.SIMPLY_TRANSLATE

    override fun translate(text: String, source: String, target: String): TranslationResult {
        val src = source.ifBlank { "auto" }
        val q = TranslationHttp.encode(text)
        val url = "${providerId.defaultUrl}/api/translate/?engine=google&from=$src&to=$target&text=$q"
        return runCatching {
            val (code, body) = TranslationHttp.get(url)
            if (code !in 200..299) return@runCatching TranslationResult.Error("http $code", code)
            val json = JSONObject(body)
            val translated = json.optString("translated_text").ifEmpty { json.optString("translated-text") }
            if (translated.isEmpty()) {
                TranslationResult.Error("empty translation", code)
            } else {
                TranslationResult.Success(translated, json.optString("source_language").ifBlank { null })
            }
        }.getOrElse { TranslationResult.Error(it.message ?: "simplytranslate error") }
    }
}

class MozhiTranslateEngine : TranslationEngine {
    override val providerId: TranslationProviderId = TranslationProviderId.MOZHI

    override fun translate(text: String, source: String, target: String): TranslationResult {
        val src = source.ifBlank { "auto" }
        val q = TranslationHttp.encode(text)
        val url = "${providerId.defaultUrl}/api/translate?engine=google&from=$src&to=$target&text=$q"
        return runCatching {
            val (code, body) = TranslationHttp.get(url)
            if (code !in 200..299) return@runCatching TranslationResult.Error("http $code", code)
            val json = JSONObject(body)
            val translated = json.optString("translated-text").ifEmpty { json.optString("translated_text") }
            if (translated.isEmpty()) {
                TranslationResult.Error("empty translation", code)
            } else {
                TranslationResult.Success(translated, json.optString("detected").ifBlank { null })
            }
        }.getOrElse { TranslationResult.Error(it.message ?: "mozhi error") }
    }
}

class LibreTranslateEngine : TranslationEngine {
    override val providerId: TranslationProviderId = TranslationProviderId.LIBRE_TRANSLATE

    override fun translate(text: String, source: String, target: String): TranslationResult {
        val payload = JSONObject()
            .put("q", text)
            .put("source", source.ifBlank { "auto" })
            .put("target", target)
            .put("format", "text")
        val url = "${providerId.defaultUrl}/translate"
        return runCatching {
            val (code, body) = TranslationHttp.postJson(url, payload)
            if (code !in 200..299) return@runCatching TranslationResult.Error("http $code", code)
            val json = JSONObject(body)
            val translated = json.optString("translatedText")
            if (translated.isEmpty()) {
                TranslationResult.Error("empty translation", code)
            } else {
                val detected = json.optJSONObject("detectedLanguage")?.optString("language")?.ifBlank { null }
                TranslationResult.Success(translated, detected)
            }
        }.getOrElse { TranslationResult.Error(it.message ?: "libretranslate error") }
    }
}
