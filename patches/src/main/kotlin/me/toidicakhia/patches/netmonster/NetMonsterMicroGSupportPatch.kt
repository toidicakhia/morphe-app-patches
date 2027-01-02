package me.toidicakhia.patches.netmonster

import app.morphe.patcher.patch.*
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.returnEarly
import me.toidicakhia.patches.shared.Constants.NETMONSTER_COMPATIBILITY
import me.toidicakhia.patches.shared.gms.MicroGResourceSession
import me.toidicakhia.patches.shared.gms.injectGoogleSignatureVerifier
import me.toidicakhia.patches.shared.gms.isValidSha1Hex
import me.toidicakhia.patches.shared.gms.microGAvailability
import me.toidicakhia.patches.shared.gms.microGOptions
import me.toidicakhia.patches.shared.gms.microGResourcePatch
import me.toidicakhia.patches.shared.gms.rewriteMicroGStrings

private const val NETMONSTER_PACKAGE_NAME = "cz.mroczis.netmonster"

// Lowercase SHA-1 of NetMonster's original signing certificate, verified with
// apksigner against the 5.5.0 (version code 289) base APK. The compatibility
// declaration records the matching APK SHA-256 ef328099….
internal const val NETMONSTER_ORIGINAL_CERT_SHA1 = "0462774e7e6528e8e9b54dce5824f8115434eb7c"

/**
 * NetMonster 5.5.0 draws its map with the Google Maps SDK. On a re-signed
 * build Google Play services reads the APK's signing certificate in its own
 * process and Google rejects it against the embedded Maps API key
 * (`Authorization failure` / `INVALID_ARGUMENT`), so the map stays blank; an
 * in-process certificate spoof cannot restore it because GMS reads the real
 * certificate (see NM-001 in docs/PATCH_QA_BUGS.md).
 *
 * Redirecting Google Play Services to MicroG with package and signature
 * spoofing (Morphe MicroG 8 / MicroG-RE) makes MicroG present the spoofed
 * stock certificate digest for the app and render the map through its own
 * maps module instead of Google Play services.
 * Requires a MicroG provider app to be installed. Applied at APK build time
 * (not runtime-toggleable).
 */
@Suppress("unused")
val netMonsterMicroGSupportPatch = patch(
    name = "MicroG-RE support",
    description = "Redirects Google Play Services to MicroG (Morphe MicroG 8 / MicroG-RE, or a custom GmsCore vendor " +
        "group ID) with package and signature spoofing, so the Google Maps SDK request for an API token succeeds on " +
        "re-signed builds and the map renders through MicroG instead of Google Play services. Requires a MicroG " +
        "provider app to be installed. Applied at APK build time (not runtime-toggleable).",
    default = false,
) {
    compatibleWith(NETMONSTER_COMPATIBILITY)

    val microG = microGOptions(
        defaultCertSha1 = NETMONSTER_ORIGINAL_CERT_SHA1,
        certDescription = "SHA-1 of NetMonster's original signing certificate, presented by MicroG for package and " +
            "signature spoofing.",
        certValidator = { isValidSha1Hex(it) },
    )
    val gmsCoreVendorGroupId by microG.vendorGroupId
    val spoofedSignatureSha1 by microG.spoofedSignatureSha1

    microGAvailability()

    // The repacked app only starts with the PairIP license check bypassed; the
    // shared resource patch adds the MicroG queries and spoof metadata.
    dependsOn(netMonsterBypassPairIpPatch, microGResourcePatch)

    execute {
        val vendor = gmsCoreVendorGroupId
        val sha1 = spoofedSignatureSha1
            ?: throw PatchException("The signing certificate SHA-1 must be exactly 40 hex characters.")
        if (!isValidSha1Hex(sha1)) {
            throw PatchException("The signing certificate SHA-1 must be exactly 40 hex characters.")
        }

        // NetMonster 5.5.0 R8-renames the GMS helpers the shared fingerprints
        // look for (GooglePlayServicesUtilLight / GoogleSignatureVerifier), so
        // match the obfuscated classes and hook the two methods directly.
        NetMonsterPlayServicesAvailableFingerprint.matchSingle().method.returnEarly(0)
        injectGoogleSignatureVerifier(
            NetMonsterSignatureVerifierFingerprint.matchSingle().method,
            vendor,
        )

        // Rewrites the post-Google identifiers (package, permissions, service
        // actions, content authorities) to the installed MicroG vendor; the
        // resource pass adds the queries plus the package/signature spoof
        // metadata MicroG reads. No AndroidX Credential Manager classes are
        // bundled, so its hooks are not applied.
        val permissionReplacements = rewriteMicroGStrings(vendor)
        MicroGResourceSession.pending = vendor to permissionReplacements
        MicroGResourceSession.spoofedPackageName = NETMONSTER_PACKAGE_NAME
        MicroGResourceSession.spoofedSignatureSha1 = sha1
    }
}
