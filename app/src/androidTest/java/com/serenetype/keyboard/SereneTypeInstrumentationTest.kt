package com.serenetype.keyboard

import android.Manifest
import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.serenetype.keyboard.nlp.BinaryDict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class SereneTypeInstrumentationTest {

    @Test
    fun packageIdMatchesFlavor() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        if (BuildConfig.IS_OFFLINE_BUILD) {
            assertTrue("offline flavor must end with .offline", ctx.packageName.endsWith(".offline"))
            assertTrue("offline flavor must bundle emoji font", BuildConfig.HAS_BUNDLED_APPLE_EMOJI)
        } else {
            assertFalse("standard flavor must not end with .offline", ctx.packageName.endsWith(".offline"))
            assertFalse("standard flavor must not bundle emoji font", BuildConfig.HAS_BUNDLED_APPLE_EMOJI)
        }
    }

    @Test
    fun internetPermissionMatchesFlavor() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val pm = ctx.packageManager
        val pkgInfo = pm.getPackageInfo(ctx.packageName, PackageManager.GET_PERMISSIONS)
        val hasInternet = pkgInfo.requestedPermissions?.contains(Manifest.permission.INTERNET) == true
        if (BuildConfig.IS_OFFLINE_BUILD) {
            assertFalse("offline flavor must strip INTERNET permission", hasInternet)
        } else {
            assertTrue("standard flavor should declare INTERNET permission", hasInternet)
        }
    }

    @Test
    fun deviceProtectedStorageIsAccessible() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val deCtx = ctx.createDeviceProtectedStorageContext()
        assertNotNull(deCtx)
        assertTrue(deCtx.filesDir.exists() || deCtx.filesDir.mkdirs())
    }

    @Test
    fun binaryDictBuildMmapAndLookup() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val dictFile = File(ctx.cacheDir, "instrumentation_test.sdict")
        try {
            val built = BinaryDict.buildFromWordFreqs(
                mapOf("hello" to 1000, "world" to 900, "привет" to 850),
                dictFile,
            )
            assertTrue("BinaryDict build failed", built)
            val dict = BinaryDict.open(dictFile)
            assertNotNull("BinaryDict open failed", dict)
            assertTrue(dict!!.isKnown("hello"))
            assertTrue(dict.isKnown("привет"))
            assertEquals(900, dict.getWordFrequency("world"))
            assertFalse(dict.isKnown("nonexistentwordxyz"))
        } finally {
            dictFile.delete()
        }
    }
}
