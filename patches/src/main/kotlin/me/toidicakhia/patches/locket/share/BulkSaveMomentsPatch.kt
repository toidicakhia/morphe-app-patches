// patches/src/main/kotlin/me/toidicakhia/patches/locket/share/BulkSaveMomentsPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Locket Widget Bulk save moments downloader patch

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
 * Attachment:
 * - HBC (`HistoryProvider` `fn#38679`, `FriendsProvider` sync `fn#43104`, and `MainNavigator`
 *   `CommandChannel` `fn#36102` inside `assets/index.android.bundle`, HBC v96).
 * - Extension (`LocketBulkSaveManager` + `LocketBulkSaveDialog`): requests chunked moment metadata
 *   over `CommandChannel` (`"moments"` -> `"locket:moments:"`) and downloads full-resolution photos
 *   and `.mp4` videos to `DCIM/Locket` (`MediaStore` `IS_PENDING` on API 29+, `MediaScannerConnection`
 *   on API 26–28) with original capture dates and persistent `canonical_uid` deduplication.
 * Constraint: Dormant until launched from `Locket Patches`; gated live via `LocketPatchesSettings.isActive`
 * with paired `cancelCurrentJob()` cleanup on dialog cancel or teardown.
 */
@Suppress("unused")
val bulkSaveMomentsPatch = bytecodePatch(
    name = "Bulk save moments",
    description = "Batch-downloads loaded History photos and videos in full quality to DCIM/Locket with original capture timestamps, friend/scope filters, and duplicate skip tracking. [Toggle in Settings: Live]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_CAMERA_MEDIA)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.BULK_SAVE_MOMENTS)

        queueBundleMutations(
            "Bulk save moments",
            HermesMutation.CommandChannel,
            HermesMutation.FriendDirectorySync,
            HermesMutation.BulkSaveMoments,
        )
    }
}
