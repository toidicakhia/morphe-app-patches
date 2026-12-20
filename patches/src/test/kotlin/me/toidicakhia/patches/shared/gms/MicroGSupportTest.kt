package me.toidicakhia.patches.shared.gms

import org.w3c.dom.Document
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MicroGSupportTest {
    private fun parseXml(xml: String): Document =
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.byteInputStream())

    @Test
    fun `vendor group ID validation accepts MicroG vendors and rejects Google`() {
        assertTrue(isValidVendorGroupId("app.revanced"))
        assertTrue(isValidVendorGroupId("com.mgoogle"))
        assertTrue(isValidVendorGroupId("org.microg"))
        assertTrue(isValidVendorGroupId("  org.microg  "))
        assertFalse(isValidVendorGroupId("com.google"))
        assertFalse(isValidVendorGroupId("com.google.android.gms"))
        assertFalse(isValidVendorGroupId("orgmicrog"))
        assertFalse(isValidVendorGroupId(""))
        assertFalse(isValidVendorGroupId(null))
    }

    @Test
    fun `SHA-1 hex validation accepts 40-char hex and rejects malformed inputs`() {
        val sample = "0227113ec27989fcf07860430d8d7fb2adb5e150"
        assertTrue(CERT_SHA1_HEX.matches(sample))
        assertTrue(isValidSha1Hex(sample))
        assertTrue(isValidSha1Hex("  ${sample.uppercase()}  "))
        assertFalse(isValidSha1Hex(sample.take(16)))
        assertFalse(isValidSha1Hex("ZZ" + sample.drop(2)))
        assertFalse(isValidSha1Hex("short"))
        assertFalse(isValidSha1Hex(""))
        assertFalse(isValidSha1Hex(null))
    }

    @Test
    fun `manifest edits rewrite permissions, add queries without duplicates, and set spoof metadata`() {
        val sampleSha1 = "a2fc9db5a6a9fe2e3694a33cf32aaa9941fd5a1d"
        val manifest = parseXml(
            """<manifest xmlns:android="http://schemas.android.com/apk/res/android">
                <uses-permission android:name="com.google.android.c2dm.permission.RECEIVE"/>
                <uses-permission android:name="com.google.android.gms.permission.AD_ID"/>
                <queries>
                    <package android:name="org.microg.gms"/>
                </queries>
                <application>
                    <receiver android:permission="com.google.android.c2dm.permission.SEND"/>
                </application>
            </manifest>""".trimIndent(),
        )
        val permReplacements = GmsConstants.PERMISSIONS.associateWith { it.replaceFirst("com.google", "org.microg") }
        applyMicroGManifestEdits(
            manifest,
            "org.microg",
            permReplacements,
            "com.example.app",
            sampleSha1,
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
        assertTrue("app.revanced.android.gms" in pkgNames)
        assertTrue("com.mgoogle.android.gms" in pkgNames)
        // Pre-existing query package must not be duplicated.
        assertEquals(1, pkgNames.count { it == "org.microg.gms" })

        val meta = (0 until manifest.getElementsByTagName("meta-data").length)
            .map { manifest.getElementsByTagName("meta-data").item(it) as Element }
            .associate { it.getAttribute("android:name") to it.getAttribute("android:value") }
        assertEquals("com.example.app", meta["org.microg.android.gms.SPOOFED_PACKAGE_NAME"])
        assertEquals(sampleSha1, meta["org.microg.android.gms.SPOOFED_PACKAGE_SIGNATURE"])
        assertEquals("org.microg.android.gms", meta["org.microg.MICROG_PACKAGE_NAME"])
    }

    @Test
    fun `GMS name sets cover upstream GmsCore actions and permissions`() {
        assertTrue("com.google.android.gms.credential.manager.service.firstparty.START" in GmsConstants.ACTIONS)
        assertTrue("com.google.android.gms.fido.credentialstore.internal_service.START" in GmsConstants.ACTIONS)
        assertTrue("com.google.android.gms.auth.proximity.START" in GmsConstants.ACTIONS)
        assertTrue("com.google.android.gms.cast.service.BIND_CAST_DEVICE_CONTROLLER_SERVICE" in GmsConstants.ACTIONS)
        assertTrue("com.google.android.gms.permission.CAR_SPEED" in GmsConstants.PERMISSIONS)
        assertTrue("com.google.android.gms.permission.CAR_VENDOR_EXTENSION" in GmsConstants.PERMISSIONS)
        assertTrue("com.google.android.c2dm.intent.REGISTRATION" in GmsConstants.ACTIONS)
        assertTrue("com.google.android.gms.auth.account.workaccount.START" in GmsConstants.ACTIONS)
        assertTrue("com.google.android.gms.auth.api.signin.permission.REVOCATION_NOTIFICATION" in GmsConstants.PERMISSIONS)

        val permReplacements = GmsConstants.PERMISSIONS.associateWith { it.replaceFirst("com.google", "app.revanced") }
        val replacements = microGExactStringReplacements("app.revanced", permReplacements)
        assertEquals(
            "app.revanced.android.gms.credential.manager.service.firstparty.START",
            replacements["com.google.android.gms.credential.manager.service.firstparty.START"],
        )
    }

    @Test
    fun `exact replacements rewrite the Google ID credential type to the vendor prefix`() {
        val permReplacements = GmsConstants.PERMISSIONS.associateWith { it.replaceFirst("com.google", "app.revanced") }
        val replacements = microGExactStringReplacements("app.revanced", permReplacements)

        assertEquals(
            "app.revanced.android.libraries.identity.googleid.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL",
            replacements["com.google.android.libraries.identity.googleid.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL"],
        )
        assertEquals(
            "org.microg.android.libraries.identity.googleid.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL",
            microGExactStringReplacements("org.microg", permReplacements)["com.google.android.libraries.identity.googleid.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL"],
        )
        assertNull(replacements["com.google.android.libraries.identity.googleid.BUNDLE_KEY_SERVER_CLIENT_ID"])
        assertNull(replacements["com.google.android.libraries.identity.googleid.siwg.BUNDLE_KEY_SERVER_CLIENT_ID"])
        assertNull(replacements["com.google.android.libraries.identity.googleid.TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL"])
    }

    @Test
    fun `rewriteGmsString handles exact, content authority, and unrelated URIs`() {
        val vendor = "app.revanced"
        val exact = mapOf(
            "com.google" to vendor,
            "com.google.android.gms" to "$vendor.android.gms",
            "com.google.android.gms.auth.api.signin.service.START" to
                "$vendor.android.gms.auth.api.signin.service.START",
        )
        val auths = GmsConstants.AUTHORITIES.associateWith { it.replaceFirst("com.google", vendor) }

        assertEquals("$vendor.android.gms", rewriteGmsString("com.google.android.gms", exact, auths))
        assertEquals(
            "$vendor.android.gms.auth.api.signin.service.START",
            rewriteGmsString("com.google.android.gms.auth.api.signin.service.START", exact, auths),
        )
        assertEquals(
            "content://app.revanced.android.gms.phenotype/foo?x=1",
            rewriteGmsString("content://com.google.android.gms.phenotype/foo?x=1", exact, auths),
        )
        assertNull(rewriteGmsString("content://com.example/bar", exact, auths))
        assertNull(rewriteGmsString("content://app.revanced.android.gms.phenotype/foo", exact, auths))
        assertNull(rewriteGmsString("com.example.app", exact, auths))
    }

    @Test
    fun `resource session reset clears pending vendor and spoof fields`() {
        try {
            MicroGResourceSession.pending = "org.microg" to emptyMap()
            MicroGResourceSession.spoofedPackageName = "com.example.app"
            MicroGResourceSession.spoofedSignatureSha1 = "0227113ec27989fcf07860430d8d7fb2adb5e150"
            MicroGResourceSession.reset()
            assertNull(MicroGResourceSession.pending)
            assertEquals("", MicroGResourceSession.spoofedPackageName)
            assertEquals("", MicroGResourceSession.spoofedSignatureSha1)
        } finally {
            MicroGResourceSession.reset()
        }
    }
}
