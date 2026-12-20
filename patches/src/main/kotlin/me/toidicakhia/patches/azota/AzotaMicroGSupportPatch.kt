package me.toidicakhia.patches.azota

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.InstallerType
import app.morphe.patcher.patch.PatchAvailability
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.returnEarly
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import me.toidicakhia.patches.shared.gms.MicroGResourceSession
import me.toidicakhia.patches.shared.gms.isValidSha1Hex
import me.toidicakhia.patches.shared.gms.isValidVendorGroupId
import me.toidicakhia.patches.shared.gms.microGOptions
import me.toidicakhia.patches.shared.gms.microGResourcePatch
import me.toidicakhia.patches.shared.gms.patchPlayServicesCredentialRouting
import me.toidicakhia.patches.shared.gms.rewriteMicroGStrings

private const val GET_CREDENTIAL_RESPONSE_EXTRA =
    "android.service.credentials.extra.GET_CREDENTIAL_RESPONSE"
private const val GET_CREDENTIAL_EXCEPTION_EXTRA =
    "android.service.credentials.extra.GET_CREDENTIAL_EXCEPTION"
private const val CREDENTIAL_EXTRA_TYPE =
    "androidx.credentials.provider.extra.EXTRA_CREDENTIAL_TYPE"
private const val CREDENTIAL_EXTRA_DATA =
    "androidx.credentials.provider.extra.EXTRA_CREDENTIAL_DATA"
private const val CREDENTIAL_EXCEPTION_TYPE =
    "androidx.credentials.provider.extra.CREATE_CREDENTIAL_EXCEPTION_TYPE"
private const val CREDENTIAL_EXCEPTION_MESSAGE =
    "androidx.credentials.provider.extra.CREATE_CREDENTIAL_EXCEPTION_MESSAGE"

/**
 * Redirects Google Play Services and AndroidX Credential Manager calls in Azota Student
 * to MicroG-RE (or a custom GmsCore vendor group ID) without requiring stock GMS or
 * an `.mpe` extension payload.
 *
 * Independent sibling of [azotaSpoofFirebaseCertPatch]: both depend on
 * [azotaPairIpBypassPatch] with no dependency edge between them.
 */
@Suppress("unused")
val azotaMicroGSupportPatch = bytecodePatch(
    name = "MicroG-RE support",
    description = "Redirects Google Play Services and Credential Manager to MicroG-RE (or a custom GmsCore vendor group ID) with package and signature spoofing so Google Sign-In works on re-signed builds without Google Play services. Requires a MicroG provider app to be installed. Applied at APK build time (not runtime-toggleable).",
    default = false,
) {
    compatibleWith(AzotaConstants.COMPATIBILITY)
    dependsOn(azotaPairIpBypassPatch, microGResourcePatch)

    val microG = microGOptions(
        defaultCertSha1 = AzotaConstants.ORIGINAL_CERT_SHA1,
        certDescription = "SHA-1 of Azota Student's original signing certificate, presented by MicroG for Google Sign-In. Keep in sync with the Spoof Firebase signing certificate patch.",
        certValidator = { isValidSha1Hex(it) },
    )
    val gmsCoreVendorGroupId by microG.vendorGroupId
    val spoofedSignatureSha1 by microG.spoofedSignatureSha1

    availability { installer, _ ->
        when (installer) {
            InstallerType.MOUNT -> PatchAvailability.UNAVAILABLE
            InstallerType.STANDARD, InstallerType.SHIZUKU -> PatchAvailability.DISABLED
        }
    }

    execute {
        val vendorGroupId = gmsCoreVendorGroupId.trim()
        if (!isValidVendorGroupId(vendorGroupId)) {
            throw PatchException("Invalid GmsCore vendor group ID: '$vendorGroupId'.")
        }
        val sha1 = spoofedSignatureSha1?.trim()?.lowercase()?.takeIf(::isValidSha1Hex)
            ?: throw PatchException("The signing certificate SHA-1 must be exactly 40 hex characters.")

        // Resolve and patch every GMS / Credential Manager / GoogleSignatureVerifier hook
        // and PendingIntent BAL opt-in strictly before rewriting "com.google.android.gms"
        // string literals in bytecode.
        AzotaGooglePlayServicesAvailableFingerprint.match().method.returnEarly(0)
        injectAzotaGoogleSignatureVerifier(
            AzotaGoogleSignatureVerifierFingerprint.match().method,
            vendorGroupId,
        )
        AzotaFrameworkCredentialProviderAvailableFingerprint.match().method.returnEarly(false)
        patchPlayServicesCredentialRouting()
        resolveAndInjectAzotaCredentialResponseFromIntent(
            AzotaGetCredentialResponseFromIntentFingerprint.match().method,
        )
        resolveAndInjectAzotaCredentialExceptionFromIntent(
            AzotaGetCredentialExceptionFromIntentFingerprint.match().method,
        )

        val permissionReplacements = rewriteMicroGStrings(vendorGroupId)

        MicroGResourceSession.pending = vendorGroupId to permissionReplacements
        MicroGResourceSession.spoofedPackageName = AzotaConstants.PACKAGE_NAME
        MicroGResourceSession.spoofedSignatureSha1 = sha1
    }
}

/**
 * Prepends a null-safe package check to the `GoogleSignatureVerifier` helper so the
 * configured MicroG provider package (`$vendorGroupId.android.gms`) passes signature
 * verification while every other package falls through to `:microg_orig`.
 */
internal fun injectAzotaGoogleSignatureVerifier(
    method: MutableMethod,
    vendorGroupId: String,
) {
    requireMethodRegistersAndParamBelow16(method, minRegisters = 4, 0)
    val gmsCorePackageName = "$vendorGroupId.android.gms"
    method.addInstructions(
        0,
        """
            if-eqz p0, :microg_orig
            iget-object v0, p0, Landroid/content/pm/PackageInfo;->packageName:Ljava/lang/String;
            const-string v1, "$gmsCorePackageName"
            invoke-virtual {v1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
            move-result v0
            if-eqz v0, :microg_orig
            const/4 v0, 0x1
            return v0
            :microg_orig
            nop
        """.trimIndent(),
    )
}

/**
 * Structurally resolves the `(String, Bundle)` credential parser invoked inside [method]
 * and prepends a `Build.VERSION.SDK_INT >= 34` guarded Bundle fallback for MicroG's
 * `GetCredentialResponse` intent results.
 */
internal fun resolveAndInjectAzotaCredentialResponseFromIntent(method: MutableMethod) {
    val responseType = method.returnType
    val parserRef = method.implementation?.instructions
        ?.filter { it.opcode == Opcode.INVOKE_STATIC }
        ?.mapNotNull { (it as? ReferenceInstruction)?.reference as? MethodReference }
        ?.firstOrNull { ref ->
            ref.parameterTypes.map { it.toString() } == listOf("Ljava/lang/String;", "Landroid/os/Bundle;") &&
                ref.returnType != "V" &&
                ref.returnType != responseType
        }
        ?: throw PatchException("Failed to resolve Credential parser helper in getCredentialResponse")

    requireMethodRegistersAndParamBelow16(method, minRegisters = 3, 0)
    val credentialBaseType = parserRef.returnType
    method.addInstructions(
        0,
        """
            sget v0, Landroid/os/Build${'$'}VERSION;->SDK_INT:I
            const/16 v1, 0x22
            if-lt v0, v1, :microg_orig
            const-string v0, "$GET_CREDENTIAL_RESPONSE_EXTRA"
            const-class v1, Landroid/credentials/GetCredentialResponse;
            invoke-virtual {p0, v0, v1}, Landroid/content/Intent;->getParcelableExtra(Ljava/lang/String;Ljava/lang/Class;)Ljava/lang/Object;
            move-result-object v0
            if-nez v0, :microg_orig
            const-string v0, "$GET_CREDENTIAL_RESPONSE_EXTRA"
            invoke-virtual {p0, v0}, Landroid/content/Intent;->getBundleExtra(Ljava/lang/String;)Landroid/os/Bundle;
            move-result-object v0
            if-eqz v0, :microg_orig
            const-string v1, "$CREDENTIAL_EXTRA_TYPE"
            invoke-virtual {v0, v1}, Landroid/os/BaseBundle;->getString(Ljava/lang/String;)Ljava/lang/String;
            move-result-object v1
            if-eqz v1, :microg_ret_null
            const-string p0, "$CREDENTIAL_EXTRA_DATA"
            invoke-virtual {v0, p0}, Landroid/os/Bundle;->getBundle(Ljava/lang/String;)Landroid/os/Bundle;
            move-result-object v0
            if-eqz v0, :microg_ret_null
            invoke-static {v1, v0}, ${parserRef.definingClass}->${parserRef.name}(Ljava/lang/String;Landroid/os/Bundle;)$credentialBaseType
            move-result-object v0
            new-instance v1, $responseType
            invoke-direct {v1, v0}, $responseType-><init>($credentialBaseType)V
            return-object v1
            :microg_ret_null
            const/4 v0, 0x0
            return-object v0
            :microg_orig
            nop
        """.trimIndent(),
    )
}

/**
 * Structurally resolves the `GetCredentialException` factory invoked inside [method]
 * (handling both `(String, CharSequence)` and R8-swapped `(CharSequence, String)` orders)
 * and prepends a `Build.VERSION.SDK_INT >= 34` guarded Bundle fallback.
 */
internal fun resolveAndInjectAzotaCredentialExceptionFromIntent(method: MutableMethod) {
    val returnType = method.returnType
    val factoryRef = method.implementation?.instructions
        ?.filter { it.opcode == Opcode.INVOKE_STATIC }
        ?.mapNotNull { (it as? ReferenceInstruction)?.reference as? MethodReference }
        ?.firstOrNull { ref ->
            val paramTypes = ref.parameterTypes.map { it.toString() }
            ref.returnType == returnType &&
                paramTypes.size == 2 &&
                paramTypes.toSet() == setOf("Ljava/lang/CharSequence;", "Ljava/lang/String;")
        }
        ?: throw PatchException("Failed to resolve Credential exception helper in getCredentialException")

    val invokeArgs = if (factoryRef.parameterTypes.first().toString() == "Ljava/lang/String;") {
        "v1, v0"
    } else {
        "v0, v1"
    }
    requireMethodRegistersAndParamBelow16(method, minRegisters = 3, 0)
    val paramTypesDescriptor = factoryRef.parameterTypes.joinToString("")
    method.addInstructions(
        0,
        """
            sget v0, Landroid/os/Build${'$'}VERSION;->SDK_INT:I
            const/16 v1, 0x22
            if-lt v0, v1, :microg_orig
            const-string v0, "$GET_CREDENTIAL_EXCEPTION_EXTRA"
            const-class v1, Landroid/credentials/GetCredentialException;
            invoke-virtual {p0, v0, v1}, Landroid/content/Intent;->getSerializableExtra(Ljava/lang/String;Ljava/lang/Class;)Ljava/io/Serializable;
            move-result-object v0
            if-nez v0, :microg_orig
            const-string v0, "$GET_CREDENTIAL_EXCEPTION_EXTRA"
            invoke-virtual {p0, v0}, Landroid/content/Intent;->getBundleExtra(Ljava/lang/String;)Landroid/os/Bundle;
            move-result-object v0
            if-eqz v0, :microg_orig
            const-string v1, "$CREDENTIAL_EXCEPTION_TYPE"
            invoke-virtual {v0, v1}, Landroid/os/BaseBundle;->getString(Ljava/lang/String;)Ljava/lang/String;
            move-result-object v1
            if-eqz v1, :microg_ret_null
            const-string p0, "$CREDENTIAL_EXCEPTION_MESSAGE"
            invoke-virtual {v0, p0}, Landroid/os/Bundle;->getCharSequence(Ljava/lang/String;)Ljava/lang/CharSequence;
            move-result-object v0
            invoke-static {$invokeArgs}, ${factoryRef.definingClass}->${factoryRef.name}($paramTypesDescriptor)$returnType
            move-result-object v0
            return-object v0
            :microg_ret_null
            const/4 v0, 0x0
            return-object v0
            :microg_orig
            nop
        """.trimIndent(),
    )
}
