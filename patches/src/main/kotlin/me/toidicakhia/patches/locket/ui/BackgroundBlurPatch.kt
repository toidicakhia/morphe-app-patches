// patches/src/main/kotlin/me/toidicakhia/patches/locket/ui/BackgroundBlurPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Locket Widget Frosted background blur patch

package me.toidicakhia.patches.locket.ui

import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_GOLD_APPEARANCE
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.hermes.HbcOpcodes
import me.toidicakhia.patches.locket.shared.hermes.HermesMutation
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication
import me.toidicakhia.patches.locket.shared.queueBundleMutations

@Suppress("unused")
val backgroundBlurPatch = bytecodePatch(
    name = "Frosted background blur",
    description = "Enables Locket's frosted glass background blur across navigation bars, reply bars, and sheets. [Toggle in Settings: Restart]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_GOLD_APPEARANCE)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.BACKGROUND_BLUR)

        queueBundleMutations(
            "Frosted background blur",
            HermesMutation.GuardWithRNFBConfig(
                functionName = "androidBackgroundBlurEnabled",
                configKey = "android_background_blur_enabled",
                stubReturnOpcode = HbcOpcodes.OP_LOAD_CONST_TRUE,
            ),
        )
    }
}
