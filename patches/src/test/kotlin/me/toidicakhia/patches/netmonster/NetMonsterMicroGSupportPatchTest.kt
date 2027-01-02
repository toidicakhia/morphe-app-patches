package me.toidicakhia.patches.netmonster

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.*
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.*
import me.toidicakhia.patches.shared.Constants.NETMONSTER_COMPATIBILITY
import me.toidicakhia.patches.shared.gms.CERT_SHA1_HEX
import me.toidicakhia.patches.shared.gms.GmsConstants
import me.toidicakhia.patches.shared.gms.applyMicroGManifestEdits
import me.toidicakhia.patches.shared.gms.isValidSha1Hex
import me.toidicakhia.patches.shared.gms.microGResourcePatch
import org.w3c.dom.Document
import org.w3c.dom.Element

class NetMonsterMicroGSupportPatchTest {
    @Test
    fun `patch metadata targets NetMonster, is opt-in, and declares dependencies`() {
        assertEquals("MicroG-RE support", netMonsterMicroGSupportPatch.name)
        assertFalse(netMonsterMicroGSupportPatch.default)
        assertNotNull(netMonsterMicroGSupportPatch.description)
        val compat = assertNotNull(netMonsterMicroGSupportPatch.compatibility)
        assertTrue(NETMONSTER_COMPATIBILITY in compat)
        assertTrue(compat.all { it.packageName == "cz.mroczis.netmonster" })
        assertTrue(netMonsterBypassPairIpPatch in netMonsterMicroGSupportPatch.dependencies)
        assertTrue(microGResourcePatch in netMonsterMicroGSupportPatch.dependencies)
    }

    @Test
    fun `patch availability follows MicroG conventions`() {
        val availability = assertNotNull(netMonsterMicroGSupportPatch.availability)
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
    fun `options expose defaults and enforce validators`() {
        @Suppress("UNCHECKED_CAST")
        val vendorOpt = assertNotNull(netMonsterMicroGSupportPatch.options["gmsCoreVendorGroupId"]) as Option<String>
        assertEquals("app.morphe", vendorOpt.default)
        try {
            vendorOpt.value = "org.microg"
            assertEquals("org.microg", vendorOpt.value)
            assertFailsWith<OptionException.ValueValidationException> {
                vendorOpt.value = "not valid package!"
            }
            assertFailsWith<OptionException.ValueValidationException> {
                vendorOpt.value = "com.google"
            }
            assertFailsWith<OptionException.ValueValidationException> {
                vendorOpt.value = "com.google.fork"
            }
        } finally {
            vendorOpt.reset()
        }

        @Suppress("UNCHECKED_CAST")
        val sha1Opt = assertNotNull(netMonsterMicroGSupportPatch.options["spoofedSignatureSha1"]) as Option<String>
        assertEquals(NETMONSTER_ORIGINAL_CERT_SHA1, sha1Opt.default)
        assertEquals(40, sha1Opt.default!!.length)
        assertTrue(CERT_SHA1_HEX.matches(NETMONSTER_ORIGINAL_CERT_SHA1))
        assertEquals(NETMONSTER_ORIGINAL_CERT_SHA1.lowercase(), NETMONSTER_ORIGINAL_CERT_SHA1)
        try {
            sha1Opt.value = NETMONSTER_ORIGINAL_CERT_SHA1.uppercase()
            assertEquals(NETMONSTER_ORIGINAL_CERT_SHA1.uppercase(), sha1Opt.value)
            assertFailsWith<OptionException.ValueValidationException> {
                sha1Opt.value = NETMONSTER_ORIGINAL_CERT_SHA1.take(16)
            }
            assertFailsWith<OptionException.ValueValidationException> {
                sha1Opt.value = "ZZ" + NETMONSTER_ORIGINAL_CERT_SHA1.drop(2)
            }
            assertFailsWith<OptionException.ValueValidationException> {
                sha1Opt.value = ""
            }
        } finally {
            sha1Opt.reset()
        }
        assertTrue(isValidSha1Hex(NETMONSTER_ORIGINAL_CERT_SHA1))
        assertFalse(isValidSha1Hex("bad-sha1"))
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> Fingerprint.internalGetter(name: String): T =
        javaClass.getMethod(name).invoke(this) as T

    @Test
    fun `GMS fingerprints pin the obfuscated NetMonster 5 5 0 helpers`() {
        assertEquals("Lasko;", NetMonsterPlayServicesAvailableFingerprint.internalGetter<String?>("getDefiningClass\$morphe_patcher"))
        assertEquals("jtmfsm", NetMonsterPlayServicesAvailableFingerprint.internalGetter<String?>("getName\$morphe_patcher"))
        assertEquals(
            listOf("Landroid/content/Context;", "I"),
            NetMonsterPlayServicesAvailableFingerprint.internalGetter<List<String>?>("getParameters\$morphe_patcher"),
        )
        assertEquals("I", NetMonsterPlayServicesAvailableFingerprint.internalGetter<String?>("getReturnType\$morphe_patcher"))

        assertEquals("Lgusrzhoxu;", NetMonsterSignatureVerifierFingerprint.internalGetter<String?>("getDefiningClass\$morphe_patcher"))
        assertEquals("onjfe", NetMonsterSignatureVerifierFingerprint.internalGetter<String?>("getName\$morphe_patcher"))
        assertEquals(
            listOf("Landroid/content/pm/PackageInfo;", "Z"),
            NetMonsterSignatureVerifierFingerprint.internalGetter<List<String>?>("getParameters\$morphe_patcher"),
        )
        assertEquals("Z", NetMonsterSignatureVerifierFingerprint.internalGetter<String?>("getReturnType\$morphe_patcher"))
    }

    private fun parseXml(xml: String): Document =
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.byteInputStream())

    @Test
    fun `manifest edits rewrite GMS permissions, add queries and spoof package and signature`() {
        val manifest = parseXml(
            """<manifest xmlns:android="http://schemas.android.com/apk/res/android">
                <uses-permission android:name="com.google.android.gms.permission.AD_ID"/>
                <application>
                    <receiver android:permission="com.google.android.c2dm.permission.SEND"/>
                </application>
            </manifest>
            """.trimIndent(),
        )
        val permReplacements = GmsConstants.PERMISSIONS.associateWith { it.replaceFirst("com.google", "app.morphe") }
        applyMicroGManifestEdits(
            manifest,
            "app.morphe",
            permReplacements,
            "cz.mroczis.netmonster",
            NETMONSTER_ORIGINAL_CERT_SHA1,
        )

        val perms = (0 until manifest.getElementsByTagName("uses-permission").length)
            .map { (manifest.getElementsByTagName("uses-permission").item(it) as Element).getAttribute("android:name") }
        assertTrue("app.morphe.android.gms.permission.AD_ID" in perms)
        assertTrue("org.microg.gms.permission.FAKE_PACKAGE_SIGNATURE" in perms)

        val receiver = manifest.getElementsByTagName("receiver").item(0) as Element
        assertEquals("app.morphe.android.c2dm.permission.SEND", receiver.getAttribute("android:permission"))

        val pkgNames = (0 until manifest.getElementsByTagName("package").length)
            .map { (manifest.getElementsByTagName("package").item(it) as Element).getAttribute("android:name") }
        assertTrue("app.morphe.android.gms" in pkgNames)
        assertTrue("app.revanced.android.gms" in pkgNames)

        val meta = (0 until manifest.getElementsByTagName("meta-data").length)
            .map { manifest.getElementsByTagName("meta-data").item(it) as Element }
            .associate { it.getAttribute("android:name") to it.getAttribute("android:value") }
        assertEquals("cz.mroczis.netmonster", meta["app.morphe.android.gms.SPOOFED_PACKAGE_NAME"])
        assertEquals(NETMONSTER_ORIGINAL_CERT_SHA1, meta["app.morphe.android.gms.SPOOFED_PACKAGE_SIGNATURE"])
        assertEquals("app.morphe.android.gms", meta["app.morphe.MICROG_PACKAGE_NAME"])
    }
}
