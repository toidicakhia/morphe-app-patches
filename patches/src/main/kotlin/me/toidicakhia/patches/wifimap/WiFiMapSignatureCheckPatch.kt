package me.toidicakhia.patches.wifimap

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.shared.Constants.WIFIMAP_COMPATIBILITY

@Suppress("unused")
val wiFiMapSignatureCheckPatch = bytecodePatch(
    name = "Bypass signature check",
    description = "Skips the signing-certificate check that closes the repacked app on startup.",
    default = true
) {
    compatibleWith(WIFIMAP_COMPATIBILITY)

    execute {
        // The DexProtector-generated Application stub hashes the signing
        // certificate in attachBaseContext() and throws on mismatch.
        // Skipping it lets a repacked APK get past startup; the native
        // DexProtector library can still reject modified APKs on its own.
        CertificateCheckFingerprint.match().method.addInstructions(0, "return-void")
    }
}
