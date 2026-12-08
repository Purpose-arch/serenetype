package com.serenetype.keyboard.plugins

import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

object PluginVerifier {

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
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun verifySha256(file: File, expectedHex: String): Boolean {
        if (expectedHex.isBlank()) return true
        return computeSha256(file).equals(expectedHex.trim(), ignoreCase = true)
    }

    /**
     * Extracts a ZIP archive safely into [targetDir], rejecting any Zip-Slip path traversal entries.
     */
    fun extractZipSafely(zipFile: File, targetDir: File): List<File> {
        if (!targetDir.exists()) targetDir.mkdirs()
        val canonicalTarget = targetDir.canonicalFile
        val extracted = ArrayList<File>()
        val buffer = ByteArray(16 * 1024)

        ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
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
                    FileOutputStream(canonicalOut).use { out ->
                        while (true) {
                            val count = zis.read(buffer)
                            if (count <= 0) break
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
