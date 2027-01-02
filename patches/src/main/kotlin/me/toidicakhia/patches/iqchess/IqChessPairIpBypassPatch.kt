package me.toidicakhia.patches.iqchess

import app.morphe.patcher.patch.*
import me.toidicakhia.patches.shared.Constants.IQCHESS_COMPATIBILITY
import me.toidicakhia.patches.shared.bypassPairIpLicenseClient

private const val PATCH_NAME = "IQChess Bypass PairIP"

/**
 * IQChess 2.5.5 ships PairIP 1.x (license check only): no PairIP VM,
 * startup launcher or signature check classes are present. The generated
 * `com.pairip.application.Application` runs `LicenseClient.checkLicense()`
 * in `attachBaseContext`, which rejects re-signed/repacked builds with the
 * Play licensing error dialog ("Something went wrong").
 *
 * Stubbing the Play licensing client, its local installer checks and the
 * LicenseActivity dialog lets the re-signed app start normally. The manifest
 * keeps PairIP's Application wrapper; only its license entry points are
 * neutralized.
 */
@Suppress("unused")
val iqChessBypassPairIpPatch = patch(
    name = "Bypass PairIP",
    description = "Bypasses the PairIP license check and the Play licensing error dialog so re-signed builds start without Google Play signature or installer checks.",
    default = true,
) {
    compatibleWith(IQCHESS_COMPATIBILITY)

    execute {
        bypassPairIpLicenseClient(includeLocalChecks = true, minRequired = 4)
    }
}
