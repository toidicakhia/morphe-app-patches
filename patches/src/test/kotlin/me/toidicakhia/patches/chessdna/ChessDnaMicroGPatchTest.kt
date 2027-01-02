package me.toidicakhia.patches.chessdna

import app.morphe.patcher.patch.*
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import me.toidicakhia.patches.shared.Constants.CHESSDNA_APKS_COMPATIBILITY
import me.toidicakhia.patches.shared.Constants.CHESSDNA_COMPATIBILITY
import me.toidicakhia.patches.shared.gms.CERT_SHA1_HEX
import me.toidicakhia.patches.shared.gms.GmsConstants
import me.toidicakhia.patches.shared.gms.applyMicroGManifestEdits
import me.toidicakhia.patches.shared.gms.isValidSha1Hex
import me.toidicakhia.patches.shared.gms.microGResourcePatch
import org.w3c.dom.Document
import org.w3c.dom.Element

class ChessDnaMicroGPatchTest {
    private fun parseXml(xml: String): Document =
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.byteInputStream())

    @Test
    fun `patch metadata targets Chess DNA, is opt-in, and declares dependencies`() {
        assertEquals("MicroG-RE support", chessDnaMicroGSupportPatch.name)
        assertFalse(chessDnaMicroGSupportPatch.default)
        val description = assertNotNull(chessDnaMicroGSupportPatch.description)
        assertTrue(description.contains("MicroG"))
        assertTrue(description.contains("Firebase Cloud Messaging"))
        assertTrue(description.contains("OneSignal"))

        val compat = assertNotNull(chessDnaMicroGSupportPatch.compatibility)
        assertTrue(CHESSDNA_COMPATIBILITY in compat)
        assertTrue(CHESSDNA_APKS_COMPATIBILITY in compat)
        assertTrue(compat.all { it.packageName == "com.base69a04516fd2be6e9fdd5fbde.app" })

        assertTrue(chessDnaBypassPairIpPatch in chessDnaMicroGSupportPatch.dependencies)
        assertTrue(microGResourcePatch in chessDnaMicroGSupportPatch.dependencies)
    }

    @Test
    fun `patch availability follows MicroG conventions`() {
        val availability = assertNotNull(chessDnaMicroGSupportPatch.availability)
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
        val vendorOpt = assertNotNull(chessDnaMicroGSupportPatch.options["gmsCoreVendorGroupId"]) as Option<String>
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
        val sha1Opt = assertNotNull(chessDnaMicroGSupportPatch.options["spoofedSignatureSha1"]) as Option<String>
        assertEquals(CHESSDNA_ORIGINAL_CERT_SHA1, sha1Opt.default)
        assertEquals("cdd999a1d79881befa291038ee23892c7378aab8", sha1Opt.default)
        try {
            sha1Opt.value = CHESSDNA_ORIGINAL_CERT_SHA1.uppercase()
            assertEquals(CHESSDNA_ORIGINAL_CERT_SHA1.uppercase(), sha1Opt.value)
            assertFailsWith<OptionException.ValueValidationException> {
                sha1Opt.value = CHESSDNA_ORIGINAL_CERT_SHA1.take(16)
            }
            assertFailsWith<OptionException.ValueValidationException> {
                sha1Opt.value = "ZZ" + CHESSDNA_ORIGINAL_CERT_SHA1.drop(2)
            }
            assertFailsWith<OptionException.ValueValidationException> { sha1Opt.value = "" }
        } finally {
            sha1Opt.reset()
        }
    }

    @Test
    fun `original cert SHA-1 is the Chess DNA base APK signing certificate`() {
        assertEquals(40, CHESSDNA_ORIGINAL_CERT_SHA1.length)
        assertEquals(CHESSDNA_ORIGINAL_CERT_SHA1.lowercase(), CHESSDNA_ORIGINAL_CERT_SHA1)
        assertTrue(CERT_SHA1_HEX.matches(CHESSDNA_ORIGINAL_CERT_SHA1))
        assertTrue(isValidSha1Hex(CHESSDNA_ORIGINAL_CERT_SHA1))
        assertFalse(isValidSha1Hex("bad-sha1"))
    }

    @Test
    fun `manifest edits rewrite c2dm permissions, add queries and spoof package and signature`() {
        val manifest = parseXml(
            """<manifest xmlns:android="http://schemas.android.com/apk/res/android">
                <uses-permission android:name="com.google.android.c2dm.permission.RECEIVE"/>
                <uses-permission android:name="com.google.android.gms.permission.AD_ID"/>
                <application>
                    <receiver android:permission="com.google.android.c2dm.permission.SEND"/>
                </application>
            </manifest>
            """.trimIndent(),
        )
        val permReplacements = GmsConstants.PERMISSIONS.associateWith { it.replaceFirst("com.google", "org.microg") }
        applyMicroGManifestEdits(
            manifest,
            "org.microg",
            permReplacements,
            "com.base69a04516fd2be6e9fdd5fbde.app",
            CHESSDNA_ORIGINAL_CERT_SHA1,
        )

        val perms = (0 until manifest.getElementsByTagName("uses-permission").length)
            .map { (manifest.getElementsByTagName("uses-permission").item(it) as Element).getAttribute("android:name") }
        assertTrue("org.microg.android.c2dm.permission.RECEIVE" in perms)
        assertTrue("org.microg.android.gms.permission.AD_ID" in perms)
        assertTrue("org.microg.gms.permission.FAKE_PACKAGE_SIGNATURE" in perms)

        val receiver = manifest.getElementsByTagName("receiver").item(0) as Element
        assertEquals("org.microg.android.c2dm.permission.SEND", receiver.getAttribute("android:permission"))

        val pkgNames = (0 until manifest.getElementsByTagName("package").length)
            .map { (manifest.getElementsByTagName("package").item(it) as Element).getAttribute("android:name") }
        assertTrue("org.microg.android.gms" in pkgNames)
        assertTrue("app.morphe.android.gms" in pkgNames)

        val meta = (0 until manifest.getElementsByTagName("meta-data").length)
            .map { manifest.getElementsByTagName("meta-data").item(it) as Element }
            .associate { it.getAttribute("android:name") to it.getAttribute("android:value") }
        assertEquals("com.base69a04516fd2be6e9fdd5fbde.app", meta["org.microg.android.gms.SPOOFED_PACKAGE_NAME"])
        assertEquals(CHESSDNA_ORIGINAL_CERT_SHA1, meta["org.microg.android.gms.SPOOFED_PACKAGE_SIGNATURE"])
        assertEquals("org.microg.android.gms", meta["org.microg.MICROG_PACKAGE_NAME"])
    }
}
