// patches/src/main/kotlin/me/toidicakhia/patches/locket/camera/UnlockOverlaysPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Locket Widget Unlock all caption overlays patch

package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_CAMERA_MEDIA
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.hermes.HbcOpcodes
import me.toidicakhia.patches.locket.shared.hermes.HermesMutation
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication
import me.toidicakhia.patches.locket.shared.queueBundleMutations

/**
 * Attachment: `androidMusicCaptionSendEnabled` and `isItemEnabled` inside `useOverlays`.
 * Mechanism: Enables Music caption sending and bypasses Remote Config allowlists and time-window
 * (`startDate`/`endDate`/`dailyStartHour`) gates while keeping client-side local component checks.
 * Constraint: Toggleable via `Locket Patches` Settings (Restart).
 */
@Suppress("unused")
val unlockOverlaysPatch = bytecodePatch(
    name = "Unlock all caption overlays",
    description = "Unlocks Music, Weather, Location, Review, Streak, and all time-locked decorative camera overlays 24/7. [Toggle in Settings: Restart]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_CAMERA_MEDIA)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.UNLOCK_OVERLAYS)

        queueBundleMutations(
            "Unlock all caption overlays",
            HermesMutation.GuardWithRNFBConfig(
                functionName = "androidMusicCaptionSendEnabled",
                configKey = "android_overlay_items_enabled",
                stubReturnOpcode = HbcOpcodes.OP_LOAD_CONST_TRUE,
            ),
            HermesMutation.UnlockAllCaptionOverlays(
                configKey = "android_overlay_items_enabled",
            ),
        )
    }
}
