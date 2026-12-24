package com.serenetype.keyboard.voice

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.Immutable
import com.serenetype.keyboard.BuildConfig
import com.serenetype.keyboard.data.HttpDownloadClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection

@Immutable
data class VoiceModelSpec(
    val id: String,
    val displayName: String,
    val filename: String,
    val sizeMb: Int,
    val ramHint: String,
    val directUrl: String,
    val sha256: String = ""
)

@Immutable
data class InstalledVoiceModel(
    val id: String,
    val displayName: String,
    val file: File,
    val sizeBytes: Long
)

object VoiceModelManager {

    private const val MODELS_DIR = "voice_models"
    private const val MIN_MODEL_BYTES = 1_000_000L
    private val UNSAFE_FILENAME_REGEX = Regex("[^a-zA-Z0-9._-]")

    private val GGML_MAGIC_PREFIXES = setOf(
        0x67676d6c, // "ggml" BE
        0x6c6d6767, // "lmgg" LE ("ggml" bytes)
        0x67676a74, // "ggjt" BE
        0x746a6767, // "tjgg" LE ("ggjt" bytes)
        0x67676d66, // "ggmf" BE
        0x666d6767, // "fmgg" LE ("ggmf" bytes)
        0x67676c61, // "ggla" BE
        0x616c6767, // "algg" LE ("ggla" bytes)
        0x47475546, // "GGUF" BE
        0x46554747  // "FUGG" LE ("GGUF" bytes)
    )

    val catalog: List<VoiceModelSpec> = listOf(
        VoiceModelSpec(
            id = "base-q5_1",
            displayName = "base-q5_1",
            filename = "ggml-base-q5_1.bin",
            sizeMb = 57,
            ramHint = "256 mb ram",
            directUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base-q5_1.bin"
        ),
        VoiceModelSpec(
            id = "small-q5_1",
            displayName = "small-q5_1",
            filename = "ggml-small-q5_1.bin",
            sizeMb = 190,
            ramHint = "512 mb ram",
            directUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small-q5_1.bin"
        ),
        VoiceModelSpec(
            id = "large-v3-turbo-q5_0",
            displayName = "large-v3-turbo-q5_0",
            filename = "ggml-large-v3-turbo-q5_0.bin",
            sizeMb = 547,
            ramHint = "1.2 gb ram",
            directUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-large-v3-turbo-q5_0.bin"
        )
    )

    fun modelsDir(context: Context): File {
        return File(context.applicationContext.filesDir, MODELS_DIR).apply { mkdirs() }
    }

    fun listInstalledModels(context: Context): List<InstalledVoiceModel> {
        val dir = modelsDir(context)
        val files = dir.listFiles() ?: return emptyList()
        return files
            .filter { it.isFile && it.name.endsWith(".bin", ignoreCase = true) && it.length() >= MIN_MODEL_BYTES }
            .sortedBy { it.name }
            .map { file ->
                val spec = catalog.find { it.filename.equals(file.name, ignoreCase = true) }
                InstalledVoiceModel(
                    id = file.name,
                    displayName = spec?.displayName ?: file.name.removeSuffix(".bin"),
                    file = file,
                    sizeBytes = file.length()
                )
            }
    }

    fun resolveActiveModelFile(context: Context, activeModelId: String): File? {
        val installed = listInstalledModels(context)
        if (installed.isEmpty()) return null
        return installed.find { it.id == activeModelId }?.file ?: installed.first().file
    }

    fun deleteModel(context: Context, modelId: String): Boolean {
        val target = File(modelsDir(context), modelId)
        return target.exists() && target.delete()
    }

    fun validateGgmlMagic(headerBytes: ByteArray): Boolean {
        if (headerBytes.size < 4) return false
        val magic = ((headerBytes[0].toInt() and 0xFF) shl 24) or
            ((headerBytes[1].toInt() and 0xFF) shl 16) or
            ((headerBytes[2].toInt() and 0xFF) shl 8) or
            (headerBytes[3].toInt() and 0xFF)
        return magic in GGML_MAGIC_PREFIXES
    }

    fun validateGgmlStream(stream: InputStream, expectedSizeBytes: Long): Boolean {
        if (expectedSizeBytes in 0 until MIN_MODEL_BYTES) return false
        val header = ByteArray(4)
        var read = 0
        while (read < 4) {
            val n = stream.read(header, read, 4 - read)
            if (n <= 0) break
            read += n
        }
        return read == 4 && validateGgmlMagic(header)
    }

    suspend fun importFromUri(
        context: Context,
        uri: Uri,
        onProgress: (Float) -> Unit = {}
    ): Result<InstalledVoiceModel> = withContext(Dispatchers.IO) {
        runCatching {
            val appCtx = context.applicationContext
            val resolver = appCtx.contentResolver
            var displayName = "imported-whisper.bin"
            var totalBytes = -1L
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = c.getString(nameIdx) ?: displayName
                    if (sizeIdx >= 0 && !c.isNull(sizeIdx)) totalBytes = c.getLong(sizeIdx)
                }
            }
            val safeName = displayName
                .replace(UNSAFE_FILENAME_REGEX, "_")
                .let { if (it.endsWith(".bin", ignoreCase = true)) it else "$it.bin" }

            val ctx = kotlinx.coroutines.currentCoroutineContext()
            val maxImportBytes = 2L * 1024L * 1024L * 1024L
            val dest = File(modelsDir(appCtx), safeName)
            val tmp = File(modelsDir(appCtx), "$safeName.tmp")
            var copied = 0L
            resolver.openInputStream(uri)?.use { input ->
                val header = ByteArray(4)
                var headerRead = 0
                while (headerRead < 4) {
                    val n = input.read(header, headerRead, 4 - headerRead)
                    if (n <= 0) break
                    headerRead += n
                }
                require(
                    headerRead == 4 &&
                        validateGgmlMagic(header) &&
                        (totalBytes < 0 || totalBytes >= MIN_MODEL_BYTES)
                ) { "Invalid GGML Whisper model file" }
                FileOutputStream(tmp).use { output ->
                    output.write(header, 0, headerRead)
                    copied = headerRead.toLong()
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        ctx.ensureActive()
                        val n = input.read(buf)
                        if (n <= 0) break
                        copied += n
                        if (copied > maxImportBytes) {
                            tmp.delete()
                            error("Model file exceeds maximum allowed size")
                        }
                        output.write(buf, 0, n)
                        if (totalBytes > 0) {
                            onProgress((copied.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                    output.flush()
                }
            } ?: error("Unable to read selected file")

            if (copied < MIN_MODEL_BYTES) {
                tmp.delete()
                error("File is too small to be a Whisper GGML model")
            }
            check(HttpDownloadClient.replaceAtomically(tmp, dest)) { "Failed to finalize model file" }
            onProgress(1f)
            InstalledVoiceModel(
                id = dest.name,
                displayName = catalog.find { it.filename.equals(dest.name, ignoreCase = true) }?.displayName
                    ?: dest.name.removeSuffix(".bin"),
                file = dest,
                sizeBytes = dest.length()
            )
        }.onFailure { t ->
            if (t is CancellationException) throw t
        }
    }

    suspend fun downloadModel(
        context: Context,
        spec: VoiceModelSpec,
        onProgress: (Float) -> Unit = {},
        isCancelled: () -> Boolean = { false }
    ): Result<InstalledVoiceModel> = withContext(Dispatchers.IO) {
        runCatching {
            require(!BuildConfig.IS_OFFLINE_BUILD) { "Direct download is disabled in offline builds" }
            val appCtx = context.applicationContext
            val dest = File(modelsDir(appCtx), spec.filename)
            val tmp = File(modelsDir(appCtx), "${spec.filename}.part")
            val existingBytes = if (tmp.exists()) tmp.length() else 0L

            val conn = HttpDownloadClient.openWithRedirects(
                initialUrl = spec.directUrl,
                connectTimeoutMs = 15_000,
                readTimeoutMs = 30_000,
                rangeStartBytes = existingBytes,
            )
            try {
                val code = conn.responseCode
                if (code == 416) {
                    tmp.delete()
                    error("HTTP 416 Range Not Satisfiable — stale partial download cleared")
                }
                require(code in 200..299) { "Unexpected HTTP status $code" }
                val append = code == HttpURLConnection.HTTP_PARTIAL
                val contentLength = conn.contentLengthLong.let { len ->
                    if (len > 0 && append) len + existingBytes else len
                }
                var downloaded = if (append) existingBytes else 0L
                conn.inputStream.use { input ->
                    FileOutputStream(tmp, append).use { output ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            if (isCancelled()) throw CancellationException("Download cancelled")
                            val n = input.read(buf)
                            if (n <= 0) break
                            output.write(buf, 0, n)
                            downloaded += n
                            if (contentLength > 0) {
                                onProgress((downloaded.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                        output.flush()
                    }
                }
            } finally {
                conn.disconnect()
            }

            tmp.inputStream().use { ins ->
                require(validateGgmlStream(ins, tmp.length())) { "Downloaded file failed GGML header validation" }
            }
            if (spec.sha256.isNotBlank()) {
                require(HttpDownloadClient.verifySha256(tmp, spec.sha256)) { "SHA-256 verification failed" }
            }
            check(HttpDownloadClient.replaceAtomically(tmp, dest)) { "Failed to finalize model file" }
            onProgress(1f)
            InstalledVoiceModel(
                id = dest.name,
                displayName = spec.displayName,
                file = dest,
                sizeBytes = dest.length()
            )
        }.onFailure { t ->
            if (t is CancellationException) throw t
        }
    }
}
