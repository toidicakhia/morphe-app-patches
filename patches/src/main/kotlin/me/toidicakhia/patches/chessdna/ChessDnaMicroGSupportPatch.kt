package me.toidicakhia.patches.chessdna

import app.morphe.patcher.patch.*
import me.toidicakhia.patches.shared.Constants.CHESSDNA_APKS_COMPATIBILITY
import me.toidicakhia.patches.shared.Constants.CHESSDNA_COMPATIBILITY
import me.toidicakhia.patches.shared.gms.applyStandardMicroGHooks
import me.toidicakhia.patches.shared.gms.isValidSha1Hex
import me.toidicakhia.patches.shared.gms.microGAvailability
import me.toidicakhia.patches.shared.gms.microGOptions
import me.toidicakhia.patches.shared.gms.microGResourcePatch

private const val CHESSDNA_PACKAGE_NAME = "com.base69a04516fd2be6e9fdd5fbde.app"

// Lowercase SHA-1 of Chess DNA's original signing certificate (verified with
// apksigner against the 1.0.21 x86_64 and arm64 base APKs; the compatibility
// declaration records the matching SHA-256).
internal const val CHESSDNA_ORIGINAL_CERT_SHA1 = "cdd999a1d79881befa291038ee23892c7378aab8"

/**
 * Chess DNA is a Flutter WebView shell whose account sign-in runs on the
 * remote chessdna.app site through the system browser (flutter_web_auth_2);
 * no native Google Sign-In or AndroidX Credential Manager classes are
 * bundled. Its Google Play Services dependency is push: Firebase Messaging
 * registers with FCM and OneSignal checks whether GMS is installed and up to
 * date before using FCM. Redirecting the GMS package, permissions, service
 * actions and content authorities to the installed MicroG vendor (plus the
 * spoofed package/signature metadata MicroG reads from the manifest) keeps
 * push registration working on de-Googled and re-signed builds. The standard
 * AndroidX Credential Manager hooks are skipped because this app does not
 * ship `androidx.credentials`.
 */
@Suppress("unused")
val chessDnaMicroGSupportPatch = patch(
    name = "MicroG-RE support",
    description = "Redirects Google Play Services, Firebase Cloud Messaging and OneSignal push registration to MicroG " +
        "(Morphe MicroG 8 / MicroG-RE, or a custom GmsCore vendor group ID) with package and signature spoofing so push " +
        "works on re-signed builds without Google Play services. Requires a MicroG provider app to be installed. " +
        "Applied at APK build time (not runtime-toggleable).",
    default = false,
) {
    compatibleWith(CHESSDNA_COMPATIBILITY, CHESSDNA_APKS_COMPATIBILITY)

    val microG = microGOptions(
        defaultCertSha1 = CHESSDNA_ORIGINAL_CERT_SHA1,
        certDescription = "SHA-1 of Chess DNA's original signing certificate, presented by MicroG for package and " +
            "signature spoofing.",
        certValidator = { isValidSha1Hex(it) },
    )
    val gmsCoreVendorGroupId by microG.vendorGroupId
    val spoofedSignatureSha1 by microG.spoofedSignatureSha1

    microGAvailability()

    dependsOn(chessDnaBypassPairIpPatch, microGResourcePatch)

    execute {
        val sha1 = spoofedSignatureSha1
            ?: throw PatchException("The signing certificate SHA-1 must be exactly 40 hex characters.")
        if (!isValidSha1Hex(sha1)) {
            throw PatchException("The signing certificate SHA-1 must be exactly 40 hex characters.")
        }
        applyStandardMicroGHooks(
            gmsCoreVendorGroupId,
            CHESSDNA_PACKAGE_NAME,
            sha1,
            includeCredentialManager = false,
        )
    }
}
