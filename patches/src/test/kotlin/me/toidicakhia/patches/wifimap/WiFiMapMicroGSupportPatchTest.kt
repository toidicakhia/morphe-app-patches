package me.toidicakhia.patches.wifimap

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class WiFiMapMicroGSupportPatchTest {
    @Test
    fun `patch metadata targets WiFi Map and is off by default`() {
        assertEquals("MicroG-RE support", wiFiMapMicroGSupportPatch.name)
        assertTrue(!wiFiMapMicroGSupportPatch.default)
        assertNotNull(wiFiMapMicroGSupportPatch.description)
        val packages = wiFiMapMicroGSupportPatch.compatibility.orEmpty().map { it.packageName }.toSet()
        assertEquals(setOf("io.wifimap.wifimap"), packages)
    }

    @Test
    fun `original certificate sha1 is lowercase 40 hex`() {
        assertEquals(40, WIFIMAP_ORIGINAL_CERT_SHA1.length)
        assertTrue(WIFIMAP_ORIGINAL_CERT_SHA1.matches(Regex("^[0-9a-f]{40}$")))
    }
}
