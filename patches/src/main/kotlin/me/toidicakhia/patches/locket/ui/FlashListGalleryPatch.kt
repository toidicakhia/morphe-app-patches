// patches/src/main/kotlin/me/toidicakhia/patches/locket/ui/FlashListGalleryPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Enable high-performance FlashList gallery recycler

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

/**
 * Forces `androidGalleryFlashListEnabled` on so Locket's History / Gallery grid uses FlashList
 * view recycling for smoother high-refresh-rate scrolling across large photo archives.
 */
@Suppress("unused")
val flashListGalleryPatch = bytecodePatch(
    name = "FlashList fast gallery",
    description = "Enables Locket's high-performance FlashList gallery grid recycler for smoother 120Hz scrolling in History. [Toggle in Settings: Restart]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_GOLD_APPEARANCE)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.FLASHLIST_GALLERY)

        queueBundleMutations(
            "FlashList fast gallery",
            HermesMutation.GuardWithRNFBConfig(
                functionName = "androidGalleryFlashListEnabled",
                configKey = "android_gallery_flash_list_enabled",
                stubReturnOpcode = HbcOpcodes.OP_LOAD_CONST_TRUE,
            ),
        )
    }
}
