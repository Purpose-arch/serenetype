package com.serenetype.keyboard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HttpDownloadClientTest {

    @Test
    fun verifySha256_matchesKnownDigest() {
        val tmp = File.createTempFile("serene_sha_test", ".bin")
        try {
            tmp.writeText("serenetype")
            val digest = HttpDownloadClient.computeSha256(tmp)
            assertEquals(64, digest.length)
            assertTrue(HttpDownloadClient.verifySha256(tmp, digest))
            assertTrue(HttpDownloadClient.verifySha256(tmp, digest.uppercase()))
            assertFalse(HttpDownloadClient.verifySha256(tmp, "0".repeat(64)))
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun verifySha256_blankExpectedFailsClosed() {
        val tmp = File.createTempFile("serene_sha_blank", ".bin")
        try {
            tmp.writeText("payload")
            assertFalse(HttpDownloadClient.verifySha256(tmp, ""))
            assertFalse(HttpDownloadClient.verifySha256(tmp, "   "))
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun replaceAtomically_movesFileAndCleansTemp() {
        val dir = java.nio.file.Files.createTempDirectory("serene_atomic_").toFile()
        try {
            val tmp = File(dir, "file.tmp").apply { writeText("new-content") }
            val target = File(dir, "file.bin").apply { writeText("old-content") }
            assertTrue(HttpDownloadClient.replaceAtomically(tmp, target))
            assertFalse(tmp.exists())
            assertEquals("new-content", target.readText())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test(expected = SecurityException::class)
    fun downloadToFile_requireSha256RejectsBlankDigest() {
        val dir = java.nio.file.Files.createTempDirectory("serene_req_sha_").toFile()
        try {
            HttpDownloadClient.downloadToFile(
                url = "https://example.invalid/model.bin",
                target = File(dir, "model.bin"),
                expectedSha256 = "",
                requireSha256 = true,
            )
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun bytesToHexLower_encodesBytesAccurately() {
        assertEquals("000f10ff", HttpDownloadClient.bytesToHexLower(byteArrayOf(0x00, 0x0f, 0x10, 0xff.toByte())))
    }
}
