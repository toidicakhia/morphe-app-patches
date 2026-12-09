// patches/src/main/kotlin/me/toidicakhia/patches/locket/share/AutoSaveVipMomentsPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Automatic incoming Moment archiver for starred VIP friends

package me.toidicakhia.patches.locket.share

import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.privacy.localFriendMutePatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_CAMERA_MEDIA
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.PatchOptionId
import me.toidicakhia.patches.locket.shared.applyPatchDefaultInMainApplication
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication

/**
 * Attachment: Reuses `bulkSaveMomentsPatch` moment-index stream (`LocketBulkSaveManager.onMomentsChunkFromJs`)
 * and `localFriendMutePatch` friend directory (`LocketFriendMuteStore`).
 * Mechanism: Whenever new Moments from user-selected VIP friend UIDs are indexed, `LocketVipStore`
 * automatically archives full-resolution photos & videos to `DCIM/Locket/VIP` (deduplicated via
 * a persistent ledger so each moment is downloaded once).
 */
@Suppress("unused")
val autoSaveVipMomentsPatch = bytecodePatch(
    name = "VIP friends incoming auto-save",
    description = "Star chosen VIP friends in Settings to automatically archive their incoming photos & videos in full resolution to DCIM/Locket/VIP with deduplication. [Toggle in Settings: Live, default OFF]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_CAMERA_MEDIA)

    dependsOn(
        locketSpoofFirebaseCertPatch,
        locketSettingsMenuPatch,
        bulkSaveMomentsPatch,
        localFriendMutePatch,
    )

    val vipSubfolder by booleanOption(
        key = "vipSubfolder",
        default = true,
        title = "Save into DCIM/Locket/VIP subfolder",
        description = "Keeps VIP friends' auto-saved moments in a dedicated VIP album folder.",
        required = false,
    )

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.AUTO_SAVE_VIP_MOMENTS)
        applyPatchDefaultInMainApplication(
            PatchOptionId.VIP_AUTO_SAVE_SUBFOLDER,
            (vipSubfolder ?: true).toString(),
        )
    }
}
