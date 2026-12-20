package me.toidicakhia.patches.azota

import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.returnEarly

/**
 * Internal dependency patch that stubs PairIP's `LicenseClient` checks so the
 * re-signed Azota Student APK launches without Play Licensing failures.
 */
internal val azotaPairIpBypassPatch = bytecodePatch {
    execute {
        AzotaPairIpCheckLicenseFingerprint.match().method.returnEarly()
        AzotaPairIpInitializeLicenseCheckFingerprint.match().method.returnEarly()
        AzotaPairIpIsLocalCheckPassedFingerprint.match().method.returnEarly(true)
        AzotaPairIpPerformLocalInstallerCheckFingerprint.match().method.returnEarly(true)
    }
}
