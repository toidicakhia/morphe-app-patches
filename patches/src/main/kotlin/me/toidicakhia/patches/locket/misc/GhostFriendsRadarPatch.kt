// patches/src/main/kotlin/me/toidicakhia/patches/locket/misc/GhostFriendsRadarPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / 100% Offline Ghost Friends Detector & Activity Radar Studio

package me.toidicakhia.patches.locket.misc

import app.morphe.patcher.patch.intOption
import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.privacy.localFriendMutePatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.share.bulkSaveMomentsPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_FEED_PRIVACY
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.PatchOptionId
import me.toidicakhia.patches.locket.shared.applyPatchDefaultInMainApplication
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication

/**
 * Adds a 100% offline Ghost Friends Detector & Activity Radar Studio that analyzes local friend
 * directory entries and indexed History moments to surface dormant Ghost friends, Top Active
 * posters, and late-night Night Owls, with clipboard report copy and 1080×1080 PNG card export.
 */
@Suppress("unused")
val ghostFriendsRadarPatch = bytecodePatch(
    name = "Ghost Friends detector & activity radar",
    description = "100% offline Friend Activity Radar identifying dormant Ghost friends (configurable 7–180 day threshold), Top Active posters & Night Owls, with 1080×1080 PNG summary card export. [Toggle in Settings: Live]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_FEED_PRIVACY)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch, bulkSaveMomentsPatch, localFriendMutePatch)

    val ghostInactiveDays by intOption(
        key = "ghostInactiveDays",
        default = 30,
        title = "Ghost inactivity threshold (days)",
        description = "Minimum days without a Moment before classifying a friend as a Ghost (7–180 days).",
        required = false,
    ) { value -> value != null && value in 7..180 }

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.GHOST_FRIENDS_RADAR)

        val resolvedDays = (ghostInactiveDays ?: 30).coerceIn(7, 180)
        applyPatchDefaultInMainApplication(PatchOptionId.GHOST_RADAR_INACTIVE_DAYS, resolvedDays.toString())
    }
}
