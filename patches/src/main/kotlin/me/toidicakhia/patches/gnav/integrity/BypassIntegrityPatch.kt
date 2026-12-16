package me.toidicakhia.patches.gnav.integrity

import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.gnav.requireMinMatches
import me.toidicakhia.patches.gnav.stubReturnBoolean
import me.toidicakhia.patches.gnav.stubVoid
import me.toidicakhia.patches.shared.Constants.GNAV_COMPATIBILITY

@Suppress("unused")
val gnavBypassIntegrityPatch = bytecodePatch(
    name = "Disable signature & license verification",
    description = "Disables APK signing certificate verification, invalid-install redirect checks, and PairIP license verification so modified builds run.",
    default = true,
) {
    compatibleWith(GNAV_COMPATIBILITY)

    execute {
        requireMinMatches(
            "App signature check",
            if (stubReturnBoolean(SignatureCertCheckFingerprint, true)) 1 else 0,
            minRequired = 1,
        )
        requireMinMatches(
            "Invalid install gate",
            if (stubReturnBoolean(InvalidInstallGateFingerprint, false)) 1 else 0,
            minRequired = 1,
        )

        var pairipMatched = 0
        if (stubVoid(PairipCheckLicenseFingerprint)) pairipMatched++
        if (stubVoid(PairipInitializeLicenseCheckFingerprint)) pairipMatched++
        if (stubReturnBoolean(PairipIsLocalCheckPassedFingerprint, true)) pairipMatched++
        if (stubReturnBoolean(PairipPerformLocalInstallerCheckFingerprint, true)) pairipMatched++

        requireMinMatches("PairIP license client", pairipMatched, minRequired = 2)
    }
}
