// patches/src/main/kotlin/me/toidicakhia/patches/locket/gold/LocketGoldRingPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Locket Widget Gold avatar ring & self-only heart badge patch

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
 * Displays Locket's client-side Gold `#FFB800` avatar ring and self-only Gold heart badge
 * (`ic_gold_heart`) locally on the device, with independent toggles in Locket Patches settings.
 */
@Suppress("unused")
val locketGoldRingPatch = bytecodePatch(
    name = "Locket Gold ring & badge",
    description = "Shows the client-side Locket Gold avatar ring and self-only Gold heart badge locally. [Toggle in Settings: Restart (badge defaults OFF)]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_GOLD_APPEARANCE)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.GOLD_RING)
        markFeatureAppliedInMainApplication(PatchFeatureId.GOLD_BADGE)

        queueBundleMutations(
            "Locket Gold ring & badge",
            HermesMutation.ForceGoldAvatarRing(
                configKey = "withBorderInGold",
            ),
            HermesMutation.ForceSelfGoldBadge(
                configKey = "gold_badge_enabled",
            ),
        )
    }
}
