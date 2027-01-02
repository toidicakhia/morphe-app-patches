package me.toidicakhia.patches.iqchess

import app.morphe.patcher.patch.*
import me.toidicakhia.patches.shared.Constants.IQCHESS_COMPATIBILITY
import me.toidicakhia.patches.shared.gms.applyStandardMicroGHooks
import me.toidicakhia.patches.shared.gms.isValidSha1Hex
import me.toidicakhia.patches.shared.gms.microGAvailability
import me.toidicakhia.patches.shared.gms.microGOptions
import me.toidicakhia.patches.shared.gms.microGResourcePatch

private const val IQCHESS_PACKAGE_NAME = "org.iqchess.iqchess"

// Lowercase SHA-1 of IQChess's original signing certificate (verified with
// apksigner against the 2.5.5 arm64, x86_64 and armeabi-v7a base APKs; the
// compatibility declaration records the matching SHA-256).
internal const val IQCHESS_ORIGINAL_CERT_SHA1 = "d309e880ed90a1a07b76a80b7e9d7dec8f5f42f7"

/**
 * IQChess signs in through Amazon Cognito Hosted UI (Google/Facebook/Apple
 * OAuth in the system browser/WebView) and bundles no native Google Sign-In
 * or AndroidX Credential Manager classes. Its Google Play Services dependency
 * is mainly Firebase Cloud Messaging push plus advertising SDKs. Redirecting
 * the GMS package, permissions, service actions and content authorities to
 * the installed MicroG vendor (plus the spoofed package/signature metadata
 * MicroG reads from the manifest) keeps FCM push registration working on
 * de-Googled and re-signed builds. The standard AndroidX Credential Manager
 * hooks are skipped because this app does not ship `androidx.credentials`.
 */
@Suppress("unused")
val iqChessMicroGSupportPatch = patch(
    name = "MicroG-RE support",
    description = "Redirects Google Play Services and Firebase Cloud Messaging push registration to MicroG " +
        "(Morphe MicroG 8 / MicroG-RE, or a custom GmsCore vendor group ID) with package and signature spoofing so " +
        "push works on re-signed builds without Google Play services. Requires a MicroG provider app to be installed. " +
        "Applied at APK build time (not runtime-toggleable).",
    default = false,
) {
    compatibleWith(IQCHESS_COMPATIBILITY)

    val microG = microGOptions(
        defaultCertSha1 = IQCHESS_ORIGINAL_CERT_SHA1,
        certDescription = "SHA-1 of IQChess's original signing certificate, presented by MicroG for package and " +
            "signature spoofing.",
        certValidator = { isValidSha1Hex(it) },
    )
    val gmsCoreVendorGroupId by microG.vendorGroupId
    val spoofedSignatureSha1 by microG.spoofedSignatureSha1

    microGAvailability()

    dependsOn(iqChessBypassPairIpPatch, microGResourcePatch)

    execute {
        val sha1 = spoofedSignatureSha1
            ?: throw PatchException("The signing certificate SHA-1 must be exactly 40 hex characters.")
        if (!isValidSha1Hex(sha1)) {
            throw PatchException("The signing certificate SHA-1 must be exactly 40 hex characters.")
        }
        applyStandardMicroGHooks(
            gmsCoreVendorGroupId,
            IQCHESS_PACKAGE_NAME,
            sha1,
            includeCredentialManager = false,
        )
    }
}
