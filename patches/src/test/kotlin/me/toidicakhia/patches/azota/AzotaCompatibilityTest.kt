package me.toidicakhia.patches.azota

import app.morphe.patcher.patch.ApkFileType
import me.toidicakhia.patches.shared.Constants
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class AzotaCompatibilityTest {
    @Test
    fun `AZOTA_COMPATIBILITY matches verified Azota Student 9_7_2 XAPK metadata`() {
        val compat = Constants.AZOTA_COMPATIBILITY

        assertEquals("Azota Student", compat.name)
        assertEquals("azt.azt", compat.packageName)
        assertEquals(ApkFileType.XAPK, compat.apkFileType)
        assertEquals(0x2361AE, compat.appIconColor)
        assertEquals(
            setOf("5b2c91bbb6d1fa90f754c834cfa35a3baa03ac720100bdcfa18bb44c999034da"),
            compat.signatures,
        )

        val target = compat.targets.single()
        assertEquals("9.7.2", target.version)
        assertEquals(27, target.minSdk)
        assertEquals("Requires Android 8.1+.", target.description)
        assertFalse(target.isExperimental)

        val versionCodes = assertNotNull(target.versionCodes)
        assertTrue(versionCodes.values.contains(124))
    }

    @Test
    fun `AzotaConstants stays aligned with Constants AZOTA_COMPATIBILITY`() {
        val compat = Constants.AZOTA_COMPATIBILITY
        assertSame(compat, AzotaConstants.COMPATIBILITY)
        assertEquals(compat.packageName, AzotaConstants.PACKAGE_NAME)
        assertEquals(compat.appIconColor, AzotaConstants.APP_ICON_COLOR)
        assertEquals(setOf(AzotaConstants.SIGNING_CERT_SHA256), compat.signatures)
        assertEquals(64, AzotaConstants.SIGNING_CERT_SHA256.length)
        assertEquals(64, AzotaConstants.BASE_APK_SHA256.length)
        assertEquals(compat.targets.single().version, AzotaConstants.VERSION_NAME)
        assertEquals(compat.targets.single().minSdk, AzotaConstants.MIN_SDK)
        assertTrue(compat.targets.single().versionCodes.orEmpty().values.contains(AzotaConstants.VERSION_CODE))
    }
}
