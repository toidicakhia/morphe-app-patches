// patches/src/main/kotlin/me/toidicakhia/patches/locket/misc/LocketWrappedStatsPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Offline Locket Wrapped & Activity Analytics Dashboard

package me.toidicakhia.patches.locket.misc

import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.privacy.localFriendMutePatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.share.bulkSaveMomentsPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_SYSTEM_TOOLS
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication

/**
 * Attachment: Launches `LocketStatsDialog` from `LocketPatchesDialog`, computing 100% offline
 * analytics over `LocketBulkSaveManager`'s indexed moment stream and `LocketFriendMuteStore`'s
 * cached friend names, plus 1-tap export of a 1080x1080 dark-gold Locket Wrapped PNG share card.
 */
@Suppress("unused")
val locketWrappedStatsPatch = bytecodePatch(
    name = "Locket Wrapped & activity analytics",
    description = "Adds an offline Locket Wrapped dashboard inside Settings (Top 10 Friends leaderboard, longest streak, photo/video ratio, peak hour) with 1-tap 1080x1080 Wrapped card export. [Toggle in Settings: Live]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_SYSTEM_TOOLS)

    dependsOn(
        locketSpoofFirebaseCertPatch,
        locketSettingsMenuPatch,
        bulkSaveMomentsPatch,
        localFriendMutePatch,
    )

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.LOCKET_WRAPPED_STATS)
    }
}
