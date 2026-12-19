package me.toidicakhia.patches.vtvgo

import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.InstallerType
import app.morphe.patcher.patch.PatchAvailability
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.returnEarly
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction10x
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import me.toidicakhia.patches.shared.Constants.VTVGO_COMPATIBILITY
import me.toidicakhia.patches.shared.gms.*

private const val VTVGO_PACKAGE_NAME = "vn.vtv.vtvgo"

/**
 * Replace the static "Reply already submitted" reporter call in the Flutter
 * platform-message reply guard with a bare return. The first reply still
 * goes through normally; any later reply is dropped quietly instead of
 * aborting the engine task runner with IllegalStateException.
 */
internal fun patchDuplicateFlutterReply(method: MutableMethod) {
    val instructions = method.implementation?.instructions
        ?: throw PatchException("Duplicate-reply guard has no instructions.")
    val messageIndex = instructions.indexOfFirst { instruction ->
        instruction.opcode == Opcode.CONST_STRING &&
            ((instruction as? ReferenceInstruction)?.reference as? StringReference)?.string ==
            "Reply already submitted"
    }
    if (messageIndex < 0) {
        throw PatchException("Missing \"Reply already submitted\" branch in duplicate-reply guard.")
    }
    val reportIndex = instructions.indices.firstOrNull { index ->
        if (index <= messageIndex) return@firstOrNull false
        val instruction = instructions[index]
        if (instruction.opcode != Opcode.INVOKE_STATIC) return@firstOrNull false
        val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference
        reference != null &&
            reference.returnType == "V" &&
            reference.parameterTypes.size == 1 &&
            reference.parameterTypes[0].toString() == "Ljava/lang/String;"
    } ?: throw PatchException("Missing duplicate-reply reporter call.")
    method.replaceInstruction(reportIndex, BuilderInstruction10x(Opcode.RETURN_VOID))
}

// Lowercase form of the signing certificate SHA-1 shared with
// VtvgoSpoofFirebaseCertPatch: the original VTVGo signing-certificate SHA-1
// MicroG presents when Google Sign-In requests an ID token for this package.
internal const val VTVGO_ORIGINAL_CERT_SHA1 = "4a659e758c7170c3a2252f21fac6362dfa353ff5"

/**
 * Repacked VTVGo is signed with a different key, so Google Sign-In fails
 * with DEVELOPER_ERROR on a stock build, and the google_sign_in_android
 * plugin cannot work at all on devices without Google Play services.
 * Redirecting the GMS package, permissions, service actions and content
 * authorities to the installed MicroG vendor (plus the spoofed package /
 * signature metadata MicroG reads from the manifest) lets MicroG answer
 * with an ID token issued for the original package and certificate, which
 * VTVGo's /auth/login endpoint accepts. Adapted from the W3Schools
 * MicroG-RE support patch in this repository.
 */
@Suppress("unused")
val vtvgoMicroGSupportPatch = bytecodePatch(
    name = "MicroG-RE support",
    description = "Redirects Google Play Services and Credential Manager to MicroG-RE (or a custom GmsCore vendor group ID) " +
            "with package and signature spoofing so Google Sign-In works on re-signed builds without Google Play services. " +
            "Requires a MicroG provider app to be installed. Applied at APK build time (not runtime-toggleable).",
    default = false
) {
    compatibleWith(VTVGO_COMPATIBILITY)

    val microG = microGOptions(
        defaultCertSha1 = VTVGO_ORIGINAL_CERT_SHA1,
        certDescription = "SHA-1 of VTVGo's original signing certificate, presented by MicroG for Google Sign-In. " +
                "Keep in sync with the Spoof Firebase signing certificate patch.",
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

    dependsOn(microGResourcePatch)

    execute {
        val vendorGroupId = gmsCoreVendorGroupId
        val sha1 = spoofedSignatureSha1
            ?: throw PatchException("Enter the original signing certificate SHA-1.")
        if (!isValidSha1Hex(sha1)) {
            throw PatchException("The signing certificate SHA-1 must be exactly 40 hex characters.")
        }

        // Resolve and stub methods before rewriting "com.google.android.gms" strings in bytecode:
        // the availability fingerprints match on that literal.
        VtvgoGooglePlayServicesCheckFingerprint.match().method.returnEarly(0)
        VtvgoServiceCheckFingerprint.match().method.returnEarly()

        // Force Credential Manager through CredentialProviderPlayServicesImpl -> MicroG instead of
        // the Android 14+ system Credential Manager, which has no Google provider on MicroG devices.
        VtvgoFrameworkCredentialProviderFingerprint.match().method.returnEarly(false)

        // Keep CredentialProviderPlayServicesImpl.onGetCredential on the Play Services
        // sign-in path GmsCore implements (upstream GmsCore routing patch; no-op when
        // this AndroidX build has no 252400000 availability gate).
        patchPlayServicesCredentialRouting()

        // MicroG sign-in can deliver the Credential Manager reply twice (seen when
        // AssistedSignInActivity is BAL-blocked). Flutter's reply callback throws
        // IllegalStateException("Reply already submitted") for the duplicate, which
        // kills the process. Ignore the duplicate after the first reply is sent.
        patchDuplicateFlutterReply(VtvgoDuplicateFlutterReplyFingerprint.matchSingle().method)

        val permissionReplacements = rewriteMicroGStrings(vendorGroupId)

        MicroGResourceSession.pending = vendorGroupId to permissionReplacements
        MicroGResourceSession.spoofedPackageName = VTVGO_PACKAGE_NAME
        MicroGResourceSession.spoofedSignatureSha1 = sha1
    }
}
