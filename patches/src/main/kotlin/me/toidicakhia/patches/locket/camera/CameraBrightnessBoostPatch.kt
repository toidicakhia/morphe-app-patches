// patches/src/main/kotlin/me/toidicakhia/patches/locket/camera/CameraBrightnessBoostPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Live max screen brightness boost + viewfinder sun toggle

package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_CAMERA_MEDIA
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.MAIN_ACTIVITY_CLASS
import me.toidicakhia.patches.locket.shared.PREVIEW_VIEW_MANAGER_CLASS
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.ensureMainActivityTouchHooked
import me.toidicakhia.patches.locket.shared.ensurePreviewGridDrawableHooked
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication

/**
 * Adds a 1-tap max screen brightness boost (night selfie fill-light / QR scanner helper) inside
 * both Locket Patches settings and the frosted camera viewfinder drawer (`^` -> Sun icon).
 */
@Suppress("unused")
val cameraBrightnessBoostPatch = bytecodePatch(
    name = "Camera brightness boost",
    description = "Adds a 1-tap max screen brightness boost (selfie fill-light / QR helper) in Settings and the camera viewfinder drawer. [Toggle in Settings: Live, default OFF]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_CAMERA_MEDIA)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.CAMERA_BRIGHTNESS_BOOST)

        ensurePreviewGridDrawableHooked(mutableClassDefBy(PREVIEW_VIEW_MANAGER_CLASS))
        ensureMainActivityTouchHooked(mutableClassDefBy(MAIN_ACTIVITY_CLASS))
    }
}
