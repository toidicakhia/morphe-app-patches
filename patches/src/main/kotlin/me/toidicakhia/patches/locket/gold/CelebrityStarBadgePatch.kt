// patches/src/main/kotlin/me/toidicakhia/patches/locket/gold/CelebrityStarBadgePatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Self-Only Verified Celebrity Star Badge Cosmetic

package me.toidicakhia.patches.locket.gold

import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_GOLD_APPEARANCE
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.hermes.HermesMutation
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication
import me.toidicakhia.patches.locket.shared.queueBundleMutations

/**
 * Displays Locket's verified Celebrity Star badge (`CelebBadge`) next to the current user's own
 * moments in History (`RegularHistoryCellMetadata`, strictly gated on `props.itsMe`). Defaults OFF
 * in Locket Patches settings so users opt in intentionally.
 */
@Suppress("unused")
val celebrityStarBadgePatch = bytecodePatch(
    name = "Celebrity Star badge (self)",
    description = "Displays Locket's verified Celebrity star badge next to your own moments in History (strictly local & self-only; defaults OFF in Settings). [Toggle in Settings: Restart]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_GOLD_APPEARANCE)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.CELEBRITY_STAR_BADGE)

        queueBundleMutations(
            "Celebrity Star badge (self)",
            HermesMutation.ForceSelfCelebrityBadge(
                configKey = "showCelebrityBadge",
            ),
        )
    }
}
