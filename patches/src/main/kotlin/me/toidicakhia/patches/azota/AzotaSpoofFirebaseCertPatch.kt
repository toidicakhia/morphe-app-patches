package me.toidicakhia.patches.azota

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import me.toidicakhia.patches.shared.gms.isValidSha1Hex
import me.toidicakhia.patches.shared.option.certSha1Option

/**
 * Re-signing the APK changes `X-Android-Cert` seen by Firebase, which can break
 * Firebase Auth, FCM, and Remote Config requests. This patch prepends a pure-smali
 * package-scoped guard to the Firebase/GMS certificate digest helper so requests for
 * Azota Student return the original signing-certificate SHA-1 bytes while other
 * packages continue through the stock implementation.
 */
@Suppress("unused")
val azotaSpoofFirebaseCertPatch = bytecodePatch(
    name = "Spoof Firebase signing certificate",
    description = "Uses the original signing-certificate SHA-1 for Firebase requests after repackaging, so Firebase Auth, FCM, and Remote Config keep working.",
    default = true,
) {
    compatibleWith(AzotaConstants.COMPATIBILITY)
    dependsOn(azotaPairIpBypassPatch)

    val originalCert by certSha1Option(
        key = "originalCertSha1",
        default = AzotaConstants.ORIGINAL_CERT_SHA1.uppercase(),
        title = "Original Firebase SHA-1",
        description = "SHA-1 of Azota Student's original signing certificate, sent as X-Android-Cert. Keep in sync with the MicroG-RE support patch.",
        uppercase = true,
        required = true,
        validator = { isValidSha1Hex(it) },
    )

    execute {
        val sha1 = originalCert?.takeIf(::isValidSha1Hex)
            ?: throw PatchException("The original Firebase certificate SHA-1 must be exactly 40 hex characters.")
        val method = AzotaFirebaseCertDigestFingerprint.match().method
        injectAzotaFirebaseCertSpoof(method, AzotaConstants.PACKAGE_NAME, sha1)
    }
}

/**
 * Prepends a pure-smali guard to [method] that returns the 20-byte SHA-1 digest decoded
 * from [sha1Hex] when `p1` equals [packageName], and falls through to `:azota_cert_original`
 * (terminated with `nop`) with unmodified `p0`/`p1` for any other package.
 *
 * `p0` and `p1` are reused as scratch registers only after the package check passes and the
 * spoof branch unconditionally returns `v0`.
 */
internal fun injectAzotaFirebaseCertSpoof(
    method: MutableMethod,
    packageName: String,
    sha1Hex: String,
) {
    if (!isValidSha1Hex(sha1Hex)) {
        throw PatchException("The certificate SHA-1 must be exactly 40 hex characters.")
    }
    requireMethodRegistersAndParamBelow16(method, minRegisters = 3, 0, 1)

    val normalizedSha1 = sha1Hex.trim().uppercase()
    val prologue = buildString {
        appendLine("const-string v0, \"$packageName\"")
        appendLine("invoke-virtual {v0, p1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z")
        appendLine("move-result v0")
        appendLine("if-eqz v0, :azota_cert_original")
        appendLine("const/16 p0, 0x14")
        appendLine("new-array v0, p0, [B")
        normalizedSha1.chunked(2).forEachIndexed { index, byteHex ->
            appendLine("const/16 p0, 0x$byteHex")
            appendLine("const/16 p1, 0x${index.toString(16)}")
            appendLine("aput-byte p0, v0, p1")
        }
        appendLine("return-object v0")
        appendLine(":azota_cert_original")
        append("nop")
    }

    method.addInstructions(0, prologue)
}
