package me.toidicakhia.patches.wifimap

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.*
import app.morphe.patcher.util.returnEarly
import me.toidicakhia.patches.shared.Constants.WIFIMAP_COMPATIBILITY
import me.toidicakhia.patches.shared.gms.MicroGResourceSession
import me.toidicakhia.patches.shared.gms.injectGoogleSignatureVerifier
import me.toidicakhia.patches.shared.gms.isValidSha1Hex
import me.toidicakhia.patches.shared.gms.microGAvailability
import me.toidicakhia.patches.shared.gms.microGOptions
import me.toidicakhia.patches.shared.gms.microGResourcePatch
import me.toidicakhia.patches.shared.gms.rewriteMicroGStrings

private const val WIFIMAP_PACKAGE_NAME = "io.wifimap.wifimap"

// Lowercase SHA-1 of WiFi Map's original signing certificate (verified with
// apksigner against the 8.6.83 arm64/armv7/x86_64 base APKs; the compatibility
// declaration records the matching SHA-256 8adafcc9…).
internal const val WIFIMAP_ORIGINAL_CERT_SHA1 = "d498f7188bbe0099368cfa47e68bc6eaf3be6b6f"

/**
 * The app bundles play-services-base, where the availability check lives in
 * `GooglePlayServicesUtilLight` (the `GooglePlayServicesUtil` wrapper just
 * delegates to it). Matched by class and signature because the utility methods
 * do not carry the fingerprint strings the shared
 * [me.toidicakhia.patches.shared.gms.GooglePlayServicesAvailableFingerprint]
 * expects.
 */
private val GooglePlayServicesUtilLightAvailableFingerprint = Fingerprint(
    definingClass = "Lcom/google/android/gms/common/GooglePlayServicesUtilLight;",
    name = "isGooglePlayServicesAvailable",
    parameters = listOf("Landroid/content/Context;", "I"),
    returnType = "I",
)

/**
 * `GoogleSignatureVerifier.zza(PackageInfo, boolean)` is the static signature
 * verifier. Its stock method references `com.android.vending` and the
 * certificate-history error string, while `com.google.android.gms` only appears
 * in the constructor, so the shared fingerprint based on all three strings does
 * not match here.
 */
private val GoogleSignatureVerifierZzaFingerprint = Fingerprint(
    definingClass = "Lcom/google/android/gms/common/GoogleSignatureVerifier;",
    name = "zza",
    parameters = listOf("Landroid/content/pm/PackageInfo;", "Z"),
    returnType = "Z",
)

/**
 * WiFi Map's default "Google maps" mode uses the Google Maps SDK, whose API
 * token is requested from Google Play services. GMS reads the calling app's
 * signing certificate in its own process and Google checks it against the app's
 * embedded Maps API key, so on a re-signed build Google rejects the pair
 * (`Authorization failure` / `INVALID_ARGUMENT`) and the map stays blank.
 *
 * Redirecting Google Play Services to MicroG with package and signature
 * spoofing (MicroG-RE / Morphe MicroG 8) makes the Maps SDK load MicroG's
 * maps module, and MicroG's `ApiTokenService` sends the spoofed stock
 * certificate digest with the app's key, which Google accepts. The map then
 * renders through MicroG's built-in renderer instead of the Google Play
 * services renderer. Requires a MicroG provider app to be installed. Applied
 * at APK build time (not runtime-toggleable).
 */
@Suppress("unused")
val wiFiMapMicroGSupportPatch = patch(
    name = "MicroG-RE support",
    description = "Redirects Google Play Services to MicroG (Morphe MicroG 8 / MicroG-RE, or a custom GmsCore vendor " +
        "group ID) with package and signature spoofing, so the Google Maps SDK request for an API token succeeds on " +
        "re-signed builds and the map renders through MicroG instead of Google Play services. Requires a MicroG " +
        "provider app to be installed. Applied at APK build time (not runtime-toggleable).",
    default = false,
) {
    compatibleWith(WIFIMAP_COMPATIBILITY)

    val microG = microGOptions(
        defaultCertSha1 = WIFIMAP_ORIGINAL_CERT_SHA1,
        certDescription = "SHA-1 of WiFi Map's original signing certificate, presented by MicroG for package and " +
            "signature spoofing.",
        certValidator = { isValidSha1Hex(it) },
    )
    val gmsCoreVendorGroupId by microG.vendorGroupId
    val spoofedSignatureSha1 by microG.spoofedSignatureSha1

    microGAvailability()

    dependsOn(microGResourcePatch)

    execute {
        val vendor = gmsCoreVendorGroupId
        val sha1 = spoofedSignatureSha1
            ?: throw PatchException("The signing certificate SHA-1 must be exactly 40 hex characters.")
        if (!isValidSha1Hex(sha1)) {
            throw PatchException("The signing certificate SHA-1 must be exactly 40 hex characters.")
        }

        // Play Services availability: the Maps SDK and the app's own
        // GoogleApiAvailability checks pass when the core availability check
        // reports success (0).
        GooglePlayServicesUtilLightAvailableFingerprint.match().method.returnEarly(0)
        injectGoogleSignatureVerifier(GoogleSignatureVerifierZzaFingerprint.match().method, vendor)

        // Rewrites the post-Google identifiers (package, permissions, service
        // actions, content authorities) to the installed MicroG vendor; the
        // resource pass adds the queries plus the package/signature spoof
        // metadata MicroG reads. No AndroidX Credential Manager classes are
        // bundled, so its hooks are not applied.
        val permissionReplacements = rewriteMicroGStrings(vendor)
        MicroGResourceSession.pending = vendor to permissionReplacements
        MicroGResourceSession.spoofedPackageName = WIFIMAP_PACKAGE_NAME
        MicroGResourceSession.spoofedSignatureSha1 = sha1
    }
}
