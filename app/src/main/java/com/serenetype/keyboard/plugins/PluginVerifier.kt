package com.serenetype.keyboard.plugins

import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipInputStream

object PluginVerifier {

    private const val MAX_ZIP_ENTRIES = 256
    private const val MAX_ENTRY_BYTES = 100L * 1024L * 1024L
    private const val MAX_TOTAL_BYTES = 250L * 1024L * 1024L
    private val HEX_CHARS = "0123456789abcdef".toCharArray()

    internal fun bytesToHexLower(bytes: ByteArray): String {
        val out = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = HEX_CHARS[v ushr 4]
            out[i * 2 + 1] = HEX_CHARS[v and 0x0F]
        }
        return String(out)
    }

    fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        BufferedInputStream(FileInputStream(file), buffer.size).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return bytesToHexLower(digest.digest())
    }

    fun verifySha256(file: File, expectedHex: String): Boolean {
        val expected = expectedHex.trim().lowercase(Locale.ROOT)
        if (expected.isEmpty()) return false
        val actual = computeSha256(file)
        return MessageDigest.isEqual(
            actual.toByteArray(Charsets.US_ASCII),
            expected.toByteArray(Charsets.US_ASCII),
        )
    }

    /**
     * Extracts a ZIP archive safely into [targetDir], rejecting any Zip-Slip path traversal
     * entries and bounding total entries and extracted byte counts against Zip-Bombs.
     */
    fun extractZipSafely(zipFile: File, targetDir: File): List<File> {
        if (!targetDir.exists()) targetDir.mkdirs()
        val canonicalTarget = targetDir.canonicalFile
        val extracted = ArrayList<File>()
        val buffer = ByteArray(16 * 1024)
        var entryCount = 0
        var totalExtractedBytes = 0L

        ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                entryCount++
                if (entryCount > MAX_ZIP_ENTRIES) {
                    throw SecurityException("ZIP archive exceeds maximum entry count ($MAX_ZIP_ENTRIES)")
                }
                val outFile = File(canonicalTarget, entry.name)
                val canonicalOut = outFile.canonicalFile
                val targetPrefix = canonicalTarget.path + File.separator
                if (canonicalOut.path != canonicalTarget.path && !canonicalOut.path.startsWith(targetPrefix)) {
                    throw SecurityException("Blocked unsafe zip entry: ${entry.name}")
                }
                if (entry.isDirectory) {
                    canonicalOut.mkdirs()
                } else {
                    canonicalOut.parentFile?.mkdirs()
                    var entryBytes = 0L
                    FileOutputStream(canonicalOut).use { out ->
                        while (true) {
                            val count = zis.read(buffer)
                            if (count <= 0) break
                            entryBytes += count
                            totalExtractedBytes += count
                            if (entryBytes > MAX_ENTRY_BYTES) {
                                throw SecurityException("ZIP entry exceeds size limit: ${entry.name}")
                            }
                            if (totalExtractedBytes > MAX_TOTAL_BYTES) {
                                throw SecurityException("ZIP archive exceeds total extracted size limit")
                            }
                            out.write(buffer, 0, count)
                        }
                    }
                    extracted.add(canonicalOut)
                }
                zis.closeEntry()
            }
        }
        return extracted
    }
}
