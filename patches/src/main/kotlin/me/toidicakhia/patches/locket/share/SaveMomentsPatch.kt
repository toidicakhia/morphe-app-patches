// patches/src/main/kotlin/me/toidicakhia/patches/locket/share/SaveMomentsPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Locket Widget Save & share any moment patch

package me.toidicakhia.patches.locket.share

import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_CAMERA_MEDIA
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.hermes.HermesMutation
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication
import me.toidicakhia.patches.locket.shared.queueBundleMutations

/**
 * Attachment: `useCurrentHistoryMoment`, Rewind video config mapper, and `useShareMoment`.
 * Mechanism: Unlocks History Share on celebrity/restricted accounts (`canShare = true`), disables
 * Rewind TikTok watermark (`tikTokWatermark = false`), and upgrades video Memory shares to export
 * raw `.mp4` video without photo watermarking.
 * Constraint: Toggleable via `Locket Patches` Settings (Restart).
 */
@Suppress("unused")
val saveMomentsPatch = bytecodePatch(
    name = "Save & share any moment",
    description = "Unlocks History sharing on restricted/celebrity accounts, exports raw video Memories as MP4, and removes Rewind watermarks. [Toggle in Settings: Restart]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_CAMERA_MEDIA)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.SAVE_MOMENTS)

        queueBundleMutations(
            "Save & share any moment",
            HermesMutation.UnlockMomentSavingAndSharing(
                configKey = "android_history_share_config",
            ),
        )
    }
}
