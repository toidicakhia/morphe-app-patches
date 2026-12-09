// patches/src/main/kotlin/me/toidicakhia/patches/locket/ui/HideRollcallBannersPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Hide intrusive Rollcall home & profile banners

package me.toidicakhia.patches.locket.ui

import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_FEED_PRIVACY
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.hermes.HbcOpcodes
import me.toidicakhia.patches.locket.shared.hermes.HermesMutation
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication
import me.toidicakhia.patches.locket.shared.queueBundleMutations

/**
 * Suppresses Locket's Rollcall promotional banners on both the Home camera screen and Profile
 * screen while keeping normal Rollcall posts accessible.
 */
@Suppress("unused")
val hideRollcallBannersPatch = bytecodePatch(
    name = "Hide Rollcall banners",
    description = "Hides intrusive Rollcall promotional banners on the Home camera and Profile screens without breaking friends' Rollcall posts. [Toggle in Settings: Restart]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_FEED_PRIVACY)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.HIDE_ROLLCALL_BANNERS)

        queueBundleMutations(
            "Hide Rollcall banners",
            HermesMutation.GuardWithRNFBConfig(
                functionName = "androidRollcallBannerHomeEnabledNow",
                configKey = "android_rollcall_banner_config",
                stubReturnOpcode = HbcOpcodes.OP_LOAD_CONST_FALSE,
            ),
            HermesMutation.GuardWithRNFBConfig(
                functionName = "androidRollcallBannerProfileEnabledNow",
                configKey = "android_rollcall_banner_config",
                stubReturnOpcode = HbcOpcodes.OP_LOAD_CONST_FALSE,
            ),
        )
    }
}
