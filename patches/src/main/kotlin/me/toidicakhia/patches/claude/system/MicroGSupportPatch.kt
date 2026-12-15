package me.toidicakhia.patches.claude.system

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.InstallerType
import app.morphe.patcher.patch.PatchAvailability
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.patch.stringOption
import app.morphe.patcher.util.returnEarly
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import me.toidicakhia.patches.shared.Constants.CLAUDE_COMPATIBILITY
import me.toidicakhia.patches.shared.gms.GmsConstants.GMS_CORE_VENDOR_GROUP_ID
import me.toidicakhia.patches.shared.gms.MicroGResourceSession
import me.toidicakhia.patches.shared.gms.applyMicroGManifestEdits
import me.toidicakhia.patches.shared.gms.isValidVendorGroupId
import me.toidicakhia.patches.shared.gms.rewriteMicroGStrings

private const val CLAUDE_PACKAGE_NAME = "com.anthropic.claude"

// Lowercase form of ORIGINAL_CERT_SHA1 in SpoofFirebaseCertPatch: the
// original Claude signing-certificate SHA-1 MicroG presents when Google
// Sign-In requests an ID token for this package.
internal const val CLAUDE_ORIGINAL_CERT_SHA1 = "a2fc9db5a6a9fe2e3694a33cf32aaa9941fd5a1d"
internal val CLAUDE_CERT_SHA1_HEX = Regex("^[0-9A-Fa-f]{40}$")

/**
 * GooglePlayServicesUtil.isGooglePlayServicesAvailable(Context, int) in
 * 1.261211.51 (GMS common, obfuscated to Ln61/j;). The instance wrapper
 * Ln61/g; and its subclass Ln61/f; (GoogleApiAvailability) delegate here,
 * and CredentialProviderPlayServicesImpl gates on Ln61/f;->K, so returning
 * SUCCESS (0) makes every caller talk to the MicroG vendor package (after
 * the package-string rewrite) instead of requiring real Google Play
 * services. Pinned by the "GooglePlayServicesUtil" log tag plus the
 * "com.google.android.gms" literal; unlike other builds this one keeps the
 * "com.google.android.gms.version" literal in the metadata reader it calls
 * (Ln65/c7;), so the (Context, int) -> int signature does the disambiguating.
 */
private object ClaudeGooglePlayServicesCheckFingerprint : Fingerprint(
    definingClass = "Ln61/j;",
    name = "J",
    parameters = listOf("Landroid/content/Context;", "I"),
    returnType = "I",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    strings = listOf(
        "GooglePlayServicesUtil",
        "com.google.android.gms",
    ),
)

/**
 * GooglePlayServicesUtil.ensureAllServicesAvailable equivalent in
 * 1.261211.51: Ln61/j;->B(Context, int) runs the check above and throws
 * GooglePlayServicesNotAvailableException / RepairableException when it
 * reports an error. Pinned by its error log literal.
 */
private object ClaudeServiceCheckFingerprint : Fingerprint(
    definingClass = "Ln61/j;",
    name = "B",
    parameters = listOf("Landroid/content/Context;", "I"),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    strings = listOf("GooglePlayServices not available due to error "),
)

/**
 * AndroidX CredentialProviderFrameworkImpl.isAvailableOnDevice in
 * 1.261211.51 (credentials core, obfuscated to Lr4/s;). The credential
 * provider factory (obfuscated to Lb18/l;) prefers this Android 14+
 * system Credential Manager provider when it reports available; returning
 * false forces it back to CredentialProviderPlayServicesImpl, whose GMS
 * intents are rewritten to the MicroG vendor package. Pinned by the
 * Build.VERSION.SDK_INT availability check.
 */
private object ClaudeFrameworkCredentialProviderFingerprint : Fingerprint(
    definingClass = "Lr4/s;",
    name = "isAvailableOnDevice",
    parameters = emptyList(),
    returnType = "Z",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    custom = { method, _ ->
        method.implementation?.instructions?.any { instruction ->
            ((instruction as? ReferenceInstruction)?.reference as? FieldReference)?.let { reference ->
                reference.definingClass == "Landroid/os/Build\$VERSION;" &&
                    reference.name == "SDK_INT"
            } == true
        } == true
    },
)

private val claudeMicroGResourcePatch = resourcePatch {
    execute {
        MicroGResourceSession.reset()
    }

    finalize {
        try {
            val (vendorGroupId, permissionReplacements) = MicroGResourceSession.pending ?: return@finalize
            document("AndroidManifest.xml").use { manifest ->
                applyMicroGManifestEdits(
                    manifest,
                    vendorGroupId,
                    permissionReplacements,
                    MicroGResourceSession.spoofedPackageName,
                    MicroGResourceSession.spoofedSignatureSha1,
                )
            }
        } finally {
            MicroGResourceSession.reset()
        }
    }
}

/**
 * Repacked Claude is signed with a different key, so Google Sign-In fails
 * with DEVELOPER_ERROR on a stock build, and the Credential Manager flow
 * cannot work at all on devices without Google Play services: on
 * Android 14+ the provider factory picks the system Credential Manager,
 * which has no Google provider under MicroG. Redirecting the GMS package,
 * permissions, service actions and content authorities to the installed
 * MicroG vendor (plus the spoofed package / signature metadata MicroG
 * reads from the manifest) lets MicroG answer with an ID token issued for
 * the original package and certificate, which Anthropic's sign-in endpoint
 * accepts (the token is requested with the `google_sign_in_web_client_id`
 * server client ID). Adapted from the VTVGo/W3Schools MicroG-RE support
 * patches in this repository.
 */
@Suppress("unused")
val claudeMicroGSupportPatch = bytecodePatch(
    name = "MicroG-RE support",
    description = "Redirects Google Play Services and Credential Manager to MicroG-RE (or a custom GmsCore vendor group ID) " +
        "with package and signature spoofing so Google Sign-In works on re-signed builds without Google Play services. " +
        "Requires a MicroG provider app to be installed. Applied at APK build time (not runtime-toggleable).",
    default = false
) {
    compatibleWith(CLAUDE_COMPATIBILITY)

    val gmsCoreVendorGroupId by stringOption(
        key = "gmsCoreVendorGroupId",
        default = GMS_CORE_VENDOR_GROUP_ID,
        values = mapOf(
            "MicroG-RE (app.revanced)" to "app.revanced",
            "Vanced microG (com.mgoogle)" to "com.mgoogle",
            "Upstream microG (org.microg)" to "org.microg",
        ),
        title = "GmsCore vendor group ID",
        description = "Package prefix of the installed GmsCore / MicroG provider (e.g. app.revanced -> app.revanced.android.gms).",
        required = true,
        validator = { isValidVendorGroupId(it) },
    )

    val spoofedSignatureSha1 by stringOption(
        key = "spoofedSignatureSha1",
        default = CLAUDE_ORIGINAL_CERT_SHA1,
        title = "Original signing certificate SHA-1",
        description = "SHA-1 of Claude's original signing certificate, presented by MicroG for Google Sign-In. " +
            "Keep in sync with the Spoof Firebase signing certificate patch.",
        required = true,
        validator = { CLAUDE_CERT_SHA1_HEX.matches(it?.trim().orEmpty()) },
    )

    availability { installer, _ ->
        when (installer) {
            InstallerType.MOUNT -> PatchAvailability.UNAVAILABLE
            InstallerType.STANDARD, InstallerType.SHIZUKU -> PatchAvailability.DISABLED
        }
    }

    dependsOn(claudeMicroGResourcePatch)

    execute {
        val vendorGroupId = gmsCoreVendorGroupId?.trim()?.takeIf { it.isNotEmpty() } ?: GMS_CORE_VENDOR_GROUP_ID
        val sha1 = spoofedSignatureSha1?.trim()?.lowercase()
            ?: throw PatchException("Enter the original signing certificate SHA-1.")
        if (!CLAUDE_CERT_SHA1_HEX.matches(sha1)) {
            throw PatchException("The signing certificate SHA-1 must be exactly 40 hex characters.")
        }

        // Resolve and stub methods before rewriting "com.google.android.gms" strings in bytecode:
        // the availability fingerprint matches on that literal.
        ClaudeGooglePlayServicesCheckFingerprint.match().method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                return v0
            """.trimIndent()
        )
        ClaudeServiceCheckFingerprint.match().method.returnEarly()

        // Force Credential Manager through CredentialProviderPlayServicesImpl -> MicroG instead of
        // the Android 14+ system Credential Manager, which has no Google provider on MicroG devices.
        ClaudeFrameworkCredentialProviderFingerprint.match().method.returnEarly(false)

        val permissionReplacements = rewriteMicroGStrings(vendorGroupId)

        MicroGResourceSession.pending = vendorGroupId to permissionReplacements
        MicroGResourceSession.spoofedPackageName = CLAUDE_PACKAGE_NAME
        MicroGResourceSession.spoofedSignatureSha1 = sha1
    }
}
