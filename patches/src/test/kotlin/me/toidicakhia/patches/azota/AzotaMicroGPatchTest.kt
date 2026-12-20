package me.toidicakhia.patches.azota

import app.morphe.patcher.patch.ApkArchitecture
import app.morphe.patcher.patch.InstallerType
import app.morphe.patcher.patch.Option
import app.morphe.patcher.patch.OptionException
import app.morphe.patcher.patch.PatchAvailability
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod.Companion.toMutable
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OffsetInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodImplementation
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction11x
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction35c
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import me.toidicakhia.patches.shared.gms.CREDENTIAL_HIDDEN_ACTIVITY_CLASSES
import me.toidicakhia.patches.shared.gms.GmsConstants
import me.toidicakhia.patches.shared.gms.applyMicroGManifestEdits
import me.toidicakhia.patches.shared.gms.microGExactStringReplacements
import me.toidicakhia.patches.shared.gms.microGResourcePatch
import me.toidicakhia.patches.shared.gms.rewriteGmsString
import org.w3c.dom.Document
import org.w3c.dom.Element

class AzotaMicroGPatchTest {
    private fun parseXml(xml: String): Document =
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.byteInputStream())

    private fun syntheticStaticMethod(
        params: List<String>,
        returnType: String,
        registerCount: Int,
        body: List<Instruction> = listOf(ImmutableInstruction11x(Opcode.RETURN_OBJECT, 0)),
    ): MutableMethod = ImmutableMethod(
        "LTestAzotaMicroG;",
        "target",
        params.map { ImmutableMethodParameter(it, emptySet(), null) },
        returnType,
        AccessFlags.PUBLIC.value or AccessFlags.STATIC.value,
        emptySet(),
        emptySet(),
        ImmutableMethodImplementation(registerCount, body, emptyList(), emptyList()),
    ).toMutable()

    @Test
    fun `patch metadata, dependencies, and availability match MicroG-RE conventions`() {
        assertEquals("MicroG-RE support", azotaMicroGSupportPatch.name)
        assertFalse(azotaMicroGSupportPatch.default)
        assertNotNull(azotaMicroGSupportPatch.description)

        val compat = assertNotNull(azotaMicroGSupportPatch.compatibility)
            .single { it.packageName == AzotaConstants.PACKAGE_NAME }
        assertTrue(compat.targets.any { it.version == AzotaConstants.VERSION_NAME })

        assertTrue(azotaPairIpBypassPatch in azotaMicroGSupportPatch.dependencies)
        assertTrue(microGResourcePatch in azotaMicroGSupportPatch.dependencies)
        assertFalse(azotaSpoofFirebaseCertPatch in azotaMicroGSupportPatch.dependencies)

        val availability = assertNotNull(azotaMicroGSupportPatch.availability)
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
        val vendorOpt = assertNotNull(azotaMicroGSupportPatch.options["gmsCoreVendorGroupId"]) as Option<String>
        assertEquals("app.revanced", vendorOpt.default)
        try {
            vendorOpt.value = "org.microg"
            assertEquals("org.microg", vendorOpt.value)
            assertFailsWith<OptionException.ValueValidationException> { vendorOpt.value = "com.google" }
            assertFailsWith<OptionException.ValueValidationException> { vendorOpt.value = "com.google.android" }
            assertFailsWith<OptionException.ValueValidationException> { vendorOpt.value = "" }
        } finally {
            vendorOpt.reset()
        }

        @Suppress("UNCHECKED_CAST")
        val sha1Opt = assertNotNull(azotaMicroGSupportPatch.options["spoofedSignatureSha1"]) as Option<String>
        assertEquals(AzotaConstants.ORIGINAL_CERT_SHA1, sha1Opt.default)
        try {
            sha1Opt.value = AzotaConstants.ORIGINAL_CERT_SHA1.uppercase()
            assertEquals(AzotaConstants.ORIGINAL_CERT_SHA1.uppercase(), sha1Opt.value)
            assertFailsWith<OptionException.ValueValidationException> { sha1Opt.value = "4dd44e75" }
            assertFailsWith<OptionException.ValueValidationException> { sha1Opt.value = "z".repeat(40) }
        } finally {
            sha1Opt.reset()
        }
    }

    @Test
    fun `applyMicroGManifestEdits rewrites Azota permissions, receivers, queries, and spoofing meta-data`() {
        val manifest = parseXml(
            """<manifest xmlns:android="http://schemas.android.com/apk/res/android">
                <uses-permission android:name="com.google.android.c2dm.permission.RECEIVE"/>
                <uses-permission android:name="com.google.android.providers.gsf.permission.READ_GSERVICES"/>
                <queries>
                    <intent>
                        <action android:name="com.android.vending.billing.InAppBillingService.BIND"/>
                    </intent>
                </queries>
                <application>
                    <receiver
                        android:name="io.flutter.plugins.firebase.messaging.FlutterFirebaseMessagingReceiver"
                        android:permission="com.google.android.c2dm.permission.SEND">
                        <intent-filter>
                            <action android:name="com.google.android.c2dm.intent.RECEIVE"/>
                        </intent-filter>
                    </receiver>
                    <receiver
                        android:name="com.google.firebase.iid.FirebaseInstanceIdReceiver"
                        android:permission="com.google.android.c2dm.permission.SEND">
                        <intent-filter>
                            <action android:name="com.google.android.c2dm.intent.RECEIVE"/>
                        </intent-filter>
                    </receiver>
                </application>
            </manifest>
            """.trimIndent(),
        )

        val vendorGroupId = GmsConstants.GMS_CORE_VENDOR_GROUP_ID
        val permissionReplacements = GmsConstants.PERMISSIONS.associateWith {
            it.replaceFirst("com.google", vendorGroupId)
        }
        applyMicroGManifestEdits(
            manifest,
            vendorGroupId,
            permissionReplacements,
            AzotaConstants.PACKAGE_NAME,
            AzotaConstants.ORIGINAL_CERT_SHA1,
        )

        val perms = (0 until manifest.getElementsByTagName("uses-permission").length)
            .map { (manifest.getElementsByTagName("uses-permission").item(it) as Element).getAttribute("android:name") }
        assertTrue("app.revanced.android.c2dm.permission.RECEIVE" in perms)
        assertTrue("app.revanced.android.providers.gsf.permission.READ_GSERVICES" in perms)
        assertTrue("org.microg.gms.permission.FAKE_PACKAGE_SIGNATURE" in perms)

        val receivers = (0 until manifest.getElementsByTagName("receiver").length)
            .map { manifest.getElementsByTagName("receiver").item(it) as Element }
        assertEquals(2, receivers.size)
        for (receiver in receivers) {
            assertEquals("app.revanced.android.c2dm.permission.SEND", receiver.getAttribute("android:permission"))
            val action = receiver.getElementsByTagName("action").item(0) as Element
            assertEquals("app.revanced.android.c2dm.intent.RECEIVE", action.getAttribute("android:name"))
        }

        val queryPackages = (0 until manifest.getElementsByTagName("package").length)
            .map { (manifest.getElementsByTagName("package").item(it) as Element).getAttribute("android:name") }
        assertEquals(queryPackages.size, queryPackages.toSet().size)
        assertTrue("app.revanced.android.gms" in queryPackages)
        assertTrue("com.mgoogle.android.gms" in queryPackages)
        assertTrue("org.microg.gms" in queryPackages)

        val meta = (0 until manifest.getElementsByTagName("meta-data").length)
            .map { manifest.getElementsByTagName("meta-data").item(it) as Element }
            .associate { it.getAttribute("android:name") to it.getAttribute("android:value") }
        assertEquals("azt.azt", meta["app.revanced.android.gms.SPOOFED_PACKAGE_NAME"])
        assertEquals(AzotaConstants.ORIGINAL_CERT_SHA1, meta["app.revanced.android.gms.SPOOFED_PACKAGE_SIGNATURE"])
        assertEquals("app.revanced.android.gms", meta["app.revanced.MICROG_PACKAGE_NAME"])
    }

    @Test
    fun `rewriteGmsString rewrites TYPE_GOOGLE_ID_TOKEN_CREDENTIAL while preserving SIWG and BUNDLE_KEY literals`() {
        val vendorGroupId = "app.revanced"
        val permissionReplacements = GmsConstants.PERMISSIONS.associateWith {
            it.replaceFirst("com.google", vendorGroupId)
        }
        val exactReplacements = microGExactStringReplacements(vendorGroupId, permissionReplacements)
        val authorityReplacements = GmsConstants.AUTHORITIES.associateWith {
            it.replaceFirst("com.google", vendorGroupId)
        }

        assertEquals(
            "app.revanced.android.libraries.identity.googleid.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL",
            rewriteGmsString(
                "com.google.android.libraries.identity.googleid.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL",
                exactReplacements,
                authorityReplacements,
            ),
        )
        assertNull(
            rewriteGmsString(
                "com.google.android.libraries.identity.googleid.TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL",
                exactReplacements,
                authorityReplacements,
            ),
        )
        assertNull(
            rewriteGmsString(
                "com.google.android.libraries.identity.googleid.BUNDLE_KEY_ID_TOKEN",
                exactReplacements,
                authorityReplacements,
            ),
        )
        assertNull(
            rewriteGmsString(
                "com.google.android.libraries.identity.googleid.siwg.BUNDLE_KEY_SERVER_CLIENT_ID",
                exactReplacements,
                authorityReplacements,
            ),
        )
    }

    @Test
    fun `credential hidden activities and pre-rewrite routing order prevent Android 14+ BAL block`() {
        assertTrue(
            "Landroidx/credentials/playservices/controllers/identityauth/HiddenActivity;" in
                CREDENTIAL_HIDDEN_ACTIVITY_CLASSES,
        )
        assertTrue(
            "Landroidx/credentials/playservices/controllers/identitycredentials/IdentityCredentialApiHiddenActivity;" in
                CREDENTIAL_HIDDEN_ACTIVITY_CLASSES,
        )

        val patchSource = File("src/main/kotlin/me/toidicakhia/patches/azota/AzotaMicroGSupportPatch.kt").readText()
        val executeBlock = patchSource.substringAfter("execute {")
        val rewriteIdx = executeBlock.indexOf("rewriteMicroGStrings(")
        assertTrue(rewriteIdx > 0, "Expected rewriteMicroGStrings( call inside execute block")

        val preRewriteSection = executeBlock.substring(0, rewriteIdx)
        listOf(
            "AzotaGooglePlayServicesAvailableFingerprint",
            "AzotaGoogleSignatureVerifierFingerprint",
            "AzotaFrameworkCredentialProviderAvailableFingerprint",
            "patchPlayServicesCredentialRouting()",
            "AzotaGetCredentialResponseFromIntentFingerprint",
            "AzotaGetCredentialExceptionFromIntentFingerprint",
        ).forEach { symbol ->
            assertTrue(
                symbol in preRewriteSection,
                "Expected $symbol before rewriteMicroGStrings( in execute block",
            )
        }
    }

    @Test
    fun `injectAzotaGoogleSignatureVerifier accepts MicroG package and guards register bounds`() {
        val method = syntheticStaticMethod(
            params = listOf("Landroid/content/pm/PackageInfo;", "Z"),
            returnType = "Z",
            registerCount = 14,
            body = listOf(ImmutableInstruction11x(Opcode.RETURN, 0)),
        )
        injectAzotaGoogleSignatureVerifier(method, "app.revanced")

        val insns = method.implementation!!.instructions
        assertTrue(
            insns.any {
                it.opcode == Opcode.IGET_OBJECT &&
                    ((it as ReferenceInstruction).reference as FieldReference).let { ref ->
                        ref.definingClass == "Landroid/content/pm/PackageInfo;" && ref.name == "packageName"
                    }
            },
        )
        assertTrue(
            insns.any {
                it.opcode == Opcode.CONST_STRING &&
                    ((it as ReferenceInstruction).reference as StringReference).string == "app.revanced.android.gms"
            },
        )
        val returnIdx = insns.indexOfFirst { it.opcode == Opcode.RETURN }
        assertTrue(returnIdx > 0)
        assertEquals(0x1, (insns[returnIdx - 1] as NarrowLiteralInstruction).narrowLiteral)
        assertEquals(Opcode.NOP, insns[returnIdx + 1].opcode)

        val tooFewRegs = syntheticStaticMethod(
            params = listOf("Landroid/content/pm/PackageInfo;", "Z"),
            returnType = "Z",
            registerCount = 3,
        )
        assertFailsWith<PatchException> { injectAzotaGoogleSignatureVerifier(tooFewRegs, "app.revanced") }

        val highParam = syntheticStaticMethod(
            params = listOf("Landroid/content/pm/PackageInfo;", "Z"),
            returnType = "Z",
            registerCount = 18,
        )
        assertFailsWith<PatchException> { injectAzotaGoogleSignatureVerifier(highParam, "app.revanced") }
    }

    @Test
    fun `resolveAndInjectAzotaCredentialResponseFromIntent guards SDK_INT 34 and register bounds`() {
        val parserRef = ImmutableMethodReference(
            "LParser;",
            "parse",
            listOf("Ljava/lang/String;", "Landroid/os/Bundle;"),
            "LCred;",
        )
        val body = listOf(
            ImmutableInstruction35c(Opcode.INVOKE_STATIC, 2, 0, 1, 0, 0, 0, parserRef),
            ImmutableInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0),
            ImmutableInstruction11x(Opcode.RETURN_OBJECT, 0),
        )
        val method = syntheticStaticMethod(
            params = listOf("Landroid/content/Intent;"),
            returnType = "LResp;",
            registerCount = 3,
            body = body,
        )

        resolveAndInjectAzotaCredentialResponseFromIntent(method)

        val insns = method.implementation!!.instructions
        val sdkField = (insns[0] as ReferenceInstruction).reference as FieldReference
        assertEquals(Opcode.SGET, insns[0].opcode)
        assertEquals("Landroid/os/Build\$VERSION;", sdkField.definingClass)
        assertEquals("SDK_INT", sdkField.name)
        assertEquals(Opcode.CONST_16, insns[1].opcode)
        assertEquals(0x22, (insns[1] as NarrowLiteralInstruction).narrowLiteral)
        assertEquals(Opcode.IF_LT, insns[2].opcode)
        assertTrue((insns[2] as OffsetInstruction).codeOffset > 0)

        assertTrue(
            insns.any {
                it.opcode == Opcode.INVOKE_VIRTUAL &&
                    ((it as ReferenceInstruction).reference as MethodReference).let { ref ->
                        ref.definingClass == "Landroid/content/Intent;" &&
                            ref.name == "getParcelableExtra" &&
                            ref.parameterTypes.map { t -> t.toString() } ==
                            listOf("Ljava/lang/String;", "Ljava/lang/Class;")
                    }
            },
        )
        assertTrue(
            insns.any {
                it.opcode == Opcode.INVOKE_VIRTUAL &&
                    ((it as ReferenceInstruction).reference as MethodReference).let { ref ->
                        ref.definingClass == "Landroid/content/Intent;" && ref.name == "getBundleExtra"
                    }
            },
        )
        val strings = insns.mapNotNull {
            if (it.opcode == Opcode.CONST_STRING) {
                ((it as ReferenceInstruction).reference as StringReference).string
            } else {
                null
            }
        }
        assertTrue("androidx.credentials.provider.extra.EXTRA_CREDENTIAL_TYPE" in strings)
        assertTrue("androidx.credentials.provider.extra.EXTRA_CREDENTIAL_DATA" in strings)
        assertTrue(
            insns.any {
                it.opcode == Opcode.INVOKE_STATIC &&
                    ((it as ReferenceInstruction).reference as MethodReference).let { ref ->
                        ref.definingClass == "LParser;" && ref.name == "parse"
                    }
            },
        )
        assertTrue(
            insns.any {
                it.opcode == Opcode.NEW_INSTANCE &&
                    ((it as ReferenceInstruction).reference).toString() == "LResp;"
            },
        )

        val tooFewRegs = syntheticStaticMethod(
            params = listOf("Landroid/content/Intent;"),
            returnType = "LResp;",
            registerCount = 2,
            body = body,
        )
        assertFailsWith<PatchException> { resolveAndInjectAzotaCredentialResponseFromIntent(tooFewRegs) }

        val highParam = syntheticStaticMethod(
            params = listOf("Landroid/content/Intent;"),
            returnType = "LResp;",
            registerCount = 17,
            body = body,
        )
        assertFailsWith<PatchException> { resolveAndInjectAzotaCredentialResponseFromIntent(highParam) }
    }

    @Test
    fun `resolveAndInjectAzotaCredentialExceptionFromIntent handles swapped and standard factory param orders`() {
        val swappedRef = ImmutableMethodReference(
            "LSwappedFactory;",
            "create",
            listOf("Ljava/lang/CharSequence;", "Ljava/lang/String;"),
            "LExc;",
        )
        val swappedBody = listOf(
            ImmutableInstruction35c(Opcode.INVOKE_STATIC, 2, 0, 1, 0, 0, 0, swappedRef),
            ImmutableInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0),
            ImmutableInstruction11x(Opcode.RETURN_OBJECT, 0),
        )
        val swappedMethod = syntheticStaticMethod(
            params = listOf("Landroid/content/Intent;"),
            returnType = "LExc;",
            registerCount = 3,
            body = swappedBody,
        )

        resolveAndInjectAzotaCredentialExceptionFromIntent(swappedMethod)

        val swappedInsns = swappedMethod.implementation!!.instructions
        assertEquals(Opcode.SGET, swappedInsns[0].opcode)
        assertEquals(Opcode.CONST_16, swappedInsns[1].opcode)
        assertEquals(0x22, (swappedInsns[1] as NarrowLiteralInstruction).narrowLiteral)
        assertEquals(Opcode.IF_LT, swappedInsns[2].opcode)
        val swappedInvoke = swappedInsns.first {
            it.opcode == Opcode.INVOKE_STATIC &&
                ((it as ReferenceInstruction).reference as MethodReference).let { ref ->
                    ref.definingClass == "LSwappedFactory;" && ref.name == "create"
                }
        } as FiveRegisterInstruction
        assertEquals(0, swappedInvoke.registerC)
        assertEquals(1, swappedInvoke.registerD)

        val standardRef = ImmutableMethodReference(
            "LHelper;",
            "from",
            listOf("Ljava/lang/String;", "Ljava/lang/CharSequence;"),
            "LExc;",
        )
        val standardBody = listOf(
            ImmutableInstruction35c(Opcode.INVOKE_STATIC, 2, 0, 1, 0, 0, 0, standardRef),
            ImmutableInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0),
            ImmutableInstruction11x(Opcode.RETURN_OBJECT, 0),
        )
        val standardMethod = syntheticStaticMethod(
            params = listOf("Landroid/content/Intent;"),
            returnType = "LExc;",
            registerCount = 3,
            body = standardBody,
        )

        resolveAndInjectAzotaCredentialExceptionFromIntent(standardMethod)

        val standardInvoke = standardMethod.implementation!!.instructions.first {
            it.opcode == Opcode.INVOKE_STATIC &&
                ((it as ReferenceInstruction).reference as MethodReference).let { ref ->
                    ref.definingClass == "LHelper;" && ref.name == "from"
                }
        } as FiveRegisterInstruction
        assertEquals(1, standardInvoke.registerC)
        assertEquals(0, standardInvoke.registerD)

        val tooFewRegs = syntheticStaticMethod(
            params = listOf("Landroid/content/Intent;"),
            returnType = "LExc;",
            registerCount = 2,
            body = swappedBody,
        )
        assertFailsWith<PatchException> { resolveAndInjectAzotaCredentialExceptionFromIntent(tooFewRegs) }

        val highParam = syntheticStaticMethod(
            params = listOf("Landroid/content/Intent;"),
            returnType = "LExc;",
            registerCount = 17,
            body = swappedBody,
        )
        assertFailsWith<PatchException> { resolveAndInjectAzotaCredentialExceptionFromIntent(highParam) }
    }
}
