package com.serenetype.keyboard.plugins

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PluginVerifierTest {

    @Test
    fun `verifySha256 validates matching and rejects mismatched digests`() {
        val tmp = Files.createTempFile("plugin-test", ".bin").toFile()
        try {
            tmp.writeText("serenetype-plugin-payload")
            val sha = PluginVerifier.computeSha256(tmp)
            assertEquals(64, sha.length)
            assertTrue(PluginVerifier.verifySha256(tmp, sha))
            assertFalse(PluginVerifier.verifySha256(tmp, "0".repeat(64)))
        } finally {
            tmp.delete()
        }
    }

    @Test(expected = SecurityException::class)
    fun `extractZipSafely blocks zip slip traversal`() {
        val tmpDir = Files.createTempDirectory("plugin-extract").toFile()
        val zipFile = File(tmpDir, "evil.zip")
        val target = File(tmpDir, "target")
        try {
            ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                zos.putNextEntry(ZipEntry("../../escaped.txt"))
                zos.write("pwn".toByteArray())
                zos.closeEntry()
            }
            PluginVerifier.extractZipSafely(zipFile, target)
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun `extractZipSafely extracts valid entries cleanly`() {
        val tmpDir = Files.createTempDirectory("plugin-ok").toFile()
        val zipFile = File(tmpDir, "ok.zip")
        val target = File(tmpDir, "target")
        try {
            ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                zos.putNextEntry(ZipEntry("dict/pl_base.sdict"))
                zos.write("dict-bytes".toByteArray())
                zos.closeEntry()
            }
            val files = PluginVerifier.extractZipSafely(zipFile, target)
            assertEquals(1, files.size)
            assertEquals("dict-bytes", File(target, "dict/pl_base.sdict").readText())
        } finally {
            tmpDir.deleteRecursively()
        }
    }
}
