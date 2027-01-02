package me.toidicakhia.patches.iqchess

import app.morphe.patcher.patch.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import me.toidicakhia.patches.shared.Constants.IQCHESS_COMPATIBILITY
import me.toidicakhia.patches.shared.gms.CERT_SHA1_HEX
import me.toidicakhia.patches.shared.gms.isValidSha1Hex
import me.toidicakhia.patches.shared.gms.microGResourcePatch

class IqChessMicroGPatchTest {
    @Test
    fun `patch metadata targets IQChess, is opt-in, and declares dependencies`() {
        assertEquals("MicroG-RE support", iqChessMicroGSupportPatch.name)
        assertFalse(iqChessMicroGSupportPatch.default)
        val description = assertNotNull(iqChessMicroGSupportPatch.description)
        assertTrue(description.contains("MicroG"))
        assertTrue(description.contains("Firebase Cloud Messaging"))

        val compat = assertNotNull(iqChessMicroGSupportPatch.compatibility)
        assertTrue(IQCHESS_COMPATIBILITY in compat)
        assertTrue(compat.all { it.packageName == "org.iqchess.iqchess" })

        assertTrue(iqChessBypassPairIpPatch in iqChessMicroGSupportPatch.dependencies)
        assertTrue(microGResourcePatch in iqChessMicroGSupportPatch.dependencies)
    }

    @Test
    fun `patch availability follows MicroG conventions`() {
        val availability = assertNotNull(iqChessMicroGSupportPatch.availability)
        assertEquals(
            PatchAvailability.UNAVAILABLE,
            availability.resolve(InstallerType.MOUNT, ApkArchitecture.ARM64_V8A),
        )
        assertEquals(
            PatchAvailability.DISABLED,
            availability.resolve(InstallerType.STANDARD, ApkArchitecture.ARM64_V8A),
        )
        assertEquals(
            PatchAvailability.DISABLED,
            availability.resolve(InstallerType.SHIZUKU, ApkArchitecture.ARM64_V8A),
        )
    }

    @Test
    fun `options expose defaults and enforce vendor group ID and SHA-1 validators`() {
        @Suppress("UNCHECKED_CAST")
        val vendorOpt = assertNotNull(iqChessMicroGSupportPatch.options["gmsCoreVendorGroupId"]) as Option<String>
        assertEquals("app.morphe", vendorOpt.default)
        assertEquals("app.morphe", vendorOpt.values?.get("Morphe MicroG 8 (app.morphe)"))
        try {
            vendorOpt.value = "org.microg"
            assertEquals("org.microg", vendorOpt.value)
            vendorOpt.value = "app.revanced.android.gms"
            assertEquals("app.revanced.android.gms", vendorOpt.value)
            assertFailsWith<OptionException.ValueValidationException> { vendorOpt.value = "not valid package!" }
            assertFailsWith<OptionException.ValueValidationException> { vendorOpt.value = "com.google" }
            assertFailsWith<OptionException.ValueValidationException> { vendorOpt.value = "com.google.android.gms" }
            assertFailsWith<OptionException.ValueValidationException> { vendorOpt.value = "" }
        } finally {
            vendorOpt.reset()
        }

        @Suppress("UNCHECKED_CAST")
        val sha1Opt = assertNotNull(iqChessMicroGSupportPatch.options["spoofedSignatureSha1"]) as Option<String>
        assertEquals(IQCHESS_ORIGINAL_CERT_SHA1, sha1Opt.default)
        assertEquals("d309e880ed90a1a07b76a80b7e9d7dec8f5f42f7", sha1Opt.default)
        try {
            sha1Opt.value = IQCHESS_ORIGINAL_CERT_SHA1.uppercase()
            assertEquals(IQCHESS_ORIGINAL_CERT_SHA1.uppercase(), sha1Opt.value)
            assertFailsWith<OptionException.ValueValidationException> {
                sha1Opt.value = IQCHESS_ORIGINAL_CERT_SHA1.take(16)
            }
            assertFailsWith<OptionException.ValueValidationException> {
                sha1Opt.value = "ZZ" + IQCHESS_ORIGINAL_CERT_SHA1.drop(2)
            }
            assertFailsWith<OptionException.ValueValidationException> { sha1Opt.value = "" }
        } finally {
            sha1Opt.reset()
        }
    }

    @Test
    fun `original cert SHA-1 is the IQChess base APK signing certificate`() {
        assertEquals(40, IQCHESS_ORIGINAL_CERT_SHA1.length)
        assertEquals(IQCHESS_ORIGINAL_CERT_SHA1.lowercase(), IQCHESS_ORIGINAL_CERT_SHA1)
        assertTrue(CERT_SHA1_HEX.matches(IQCHESS_ORIGINAL_CERT_SHA1))
        assertTrue(isValidSha1Hex(IQCHESS_ORIGINAL_CERT_SHA1))
        assertFalse(isValidSha1Hex("bad-sha1"))
    }
}
