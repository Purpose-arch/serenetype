package com.serenetype.keyboard.plugins

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PluginCatalogTest {

    @Test
    fun catalogEntriesHaveUniqueIdsAndValidHttpsUrls() {
        val all = PluginCatalog.all
        assertTrue(all.isNotEmpty())
        assertEquals(all.size, all.map { it.id }.toSet().size)
        for (entry in all) {
            assertTrue("Blank id", entry.id.isNotBlank())
            assertTrue("Version must be positive for ${entry.id}", entry.version > 0)
            if (entry.downloadUrl.isNotBlank()) {
                assertTrue(
                    "Plugin URL must use HTTPS for ${entry.id}: ${entry.downloadUrl}",
                    entry.downloadUrl.startsWith("https://")
                )
            }
        }
    }
}
