// patches/src/main/kotlin/me/toidicakhia/patches/locket/privacy/MomentSearchAndVaultPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Offline Moment Search & Biometric-Locked Secret Vault

package me.toidicakhia.patches.locket.privacy

import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.share.bulkSaveMomentsPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_FEED_PRIVACY
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication

/**
 * Enables Studio #29 (`LocketSearchVaultDialog` + `LocketSecretVault`): instant offline search
 * over cached `TAG_MOMENTS` history by caption/friend/media type plus a `.nomedia`-isolated private
 * Secret Photo Vault gated strictly behind `LocketAppLock.authenticateAction`.
 */
@Suppress("unused")
val momentSearchAndVaultPatch = bytecodePatch(
    name = "Offline Moment Search & Biometric Secret Vault",
    description = "Adds Studio #29 for offline search across cached Locket history by caption, friend & Photo/Video filter, plus a private .nomedia Secret Photo Vault locked behind biometric/PIN authentication. [Toggle in Settings: Live]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_FEED_PRIVACY)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch, bulkSaveMomentsPatch, appChatLockPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.MOMENT_SEARCH_VAULT)
    }
}
