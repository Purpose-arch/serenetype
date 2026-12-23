package com.serenetype.keyboard.data

import com.serenetype.keyboard.BuildConfig
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Shared HTTP download client with strict HTTPS-only redirect handling,
 * timeouts, hop limits, SHA-256 verification, and atomic temp-file writes.
 */
object HttpDownloadClient {

    private const val DEFAULT_CONNECT_TIMEOUT_MS = 20_000
    private const val DEFAULT_READ_TIMEOUT_MS = 60_000
    private const val MAX_REDIRECT_HOPS = 8

    fun openWithRedirects(
        initialUrl: String,
        connectTimeoutMs: Int = DEFAULT_CONNECT_TIMEOUT_MS,
        readTimeoutMs: Int = DEFAULT_READ_TIMEOUT_MS,
        rangeStartBytes: Long = 0L,
        allowHttpDowngrade: Boolean = false,
    ): HttpURLConnection {
        var current = initialUrl
        val initialIsHttps = current.startsWith("https://", ignoreCase = true)
        for (hop in 0 until MAX_REDIRECT_HOPS) {
            val parsed = URL(current)
            if (initialIsHttps && !allowHttpDowngrade && !parsed.protocol.equals("https", ignoreCase = true)) {
                throw SecurityException("Refusing HTTPS-to-HTTP redirect downgrade: $current")
            }
            val conn = (parsed.openConnection() as HttpURLConnection).apply {
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "SereneType-Android/${BuildConfig.VERSION_NAME}")
                setRequestProperty("Accept", "*/*")
                if (rangeStartBytes > 0L) {
                    setRequestProperty("Range", "bytes=$rangeStartBytes-")
                }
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
                current = URL(parsed, loc).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects")
    }

    fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun verifySha256(file: File, expectedSha256: String): Boolean {
        if (expectedSha256.isBlank()) return true
        return computeSha256(file).equals(expectedSha256.trim(), ignoreCase = true)
    }

    fun replaceAtomically(tmpFile: File, targetFile: File): Boolean {
        if (targetFile.exists()) targetFile.delete()
        if (tmpFile.renameTo(targetFile)) return true
        return runCatching {
            tmpFile.copyTo(targetFile, overwrite = true)
            tmpFile.delete()
            true
        }.getOrElse {
            tmpFile.delete()
            false
        }
    }

    /**
     * Streams [url] into a `.tmp` sibling and atomically moves it to [target]
     * after verifying [minBytes] and optional [expectedSha256].
     */
    private const val DEFAULT_MAX_BYTES = 512L * 1024L * 1024L

    fun downloadToFile(
        url: String,
        target: File,
        minBytes: Long = 1L,
        expectedSha256: String = "",
        connectTimeoutMs: Int = DEFAULT_CONNECT_TIMEOUT_MS,
        readTimeoutMs: Int = DEFAULT_READ_TIMEOUT_MS,
        bufferSize: Int = 32 * 1024,
        fallbackExpectedBytes: Long = 0L,
        maxBytes: Long = DEFAULT_MAX_BYTES,
        isCancelled: () -> Boolean = { false },
        onProgress: (Float?) -> Unit = {},
    ): Boolean {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, "${target.name}.tmp")
        val conn = openWithRedirects(
            initialUrl = url,
            connectTimeoutMs = connectTimeoutMs,
            readTimeoutMs = readTimeoutMs,
        )
        return try {
            if (conn.responseCode !in 200..299) {
                return false
            }
            val contentLength = conn.contentLengthLong
            if (maxBytes > 0L && contentLength > maxBytes) {
                return false
            }
            val totalBytes = contentLength.takeIf { it > 0L } ?: fallbackExpectedBytes
            var downloaded = 0L
            var lastReport = 0L
            onProgress(if (totalBytes > 0L) 0f else null)
            BufferedInputStream(conn.inputStream, bufferSize).use { input ->
                BufferedOutputStream(FileOutputStream(tmp), bufferSize).use { output ->
                    val buf = ByteArray(bufferSize)
                    while (true) {
                        if (isCancelled()) {
                            tmp.delete()
                            return false
                        }
                        val read = input.read(buf)
                        if (read == -1) break
                        downloaded += read
                        if (maxBytes > 0L && downloaded > maxBytes) {
                            tmp.delete()
                            return false
                        }
                        output.write(buf, 0, read)
                        if (totalBytes > 0L && downloaded - lastReport >= bufferSize) {
                            lastReport = downloaded
                            onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                    output.flush()
                }
            }
            if (!tmp.exists() || tmp.length() < minBytes) {
                tmp.delete()
                return false
            }
            if (expectedSha256.isNotBlank() && !verifySha256(tmp, expectedSha256)) {
                tmp.delete()
                throw SecurityException("SHA-256 verification failed for ${target.name}")
            }
            replaceAtomically(tmp, target)
        } catch (t: Throwable) {
            tmp.delete()
            throw t
        } finally {
            conn.disconnect()
        }
    }
}
