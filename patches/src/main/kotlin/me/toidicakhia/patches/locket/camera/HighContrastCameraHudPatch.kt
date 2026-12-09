// patches/src/main/kotlin/me/toidicakhia/patches/locket/camera/HighContrastCameraHudPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / High-contrast outdoor camera HUD readability boost

package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_CAMERA_MEDIA
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication

@Suppress("unused")
val highContrastCameraHudPatch = bytecodePatch(
    name = "High-contrast outdoor camera HUD",
    description = "Boosts camera HUD pill scrim opacity and WCAG AA contrast so zoom, timer, flash, and horizon overlays remain legible in direct sunlight. [Toggle in Settings: Live]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_CAMERA_MEDIA)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.HIGH_CONTRAST_CAMERA_HUD)
    }
}
