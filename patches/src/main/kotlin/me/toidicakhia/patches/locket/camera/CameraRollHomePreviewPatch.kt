// patches/src/main/kotlin/me/toidicakhia/patches/locket/camera/CameraRollHomePreviewPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Unlock live Camera Roll thumbnail preview on home screen

package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_CAMERA_MEDIA
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.hermes.HbcOpcodes
import me.toidicakhia.patches.locket.shared.hermes.HermesMutation
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication
import me.toidicakhia.patches.locket.shared.queueBundleMutations

/**
 * Enables Locket's hidden `androidCameraRollHomePreviewEnabled` Remote Config gate so the home
 * camera screen displays a live preview thumbnail of the latest photo in your Camera Roll.
 */
@Suppress("unused")
val cameraRollHomePreviewPatch = bytecodePatch(
    name = "Camera roll home preview",
    description = "Unlocks the live thumbnail preview of your latest Camera Roll photo on Locket's home camera screen. [Toggle in Settings: Restart]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_CAMERA_MEDIA)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.CAMERA_ROLL_HOME_PREVIEW)

        queueBundleMutations(
            "Camera roll home preview",
            HermesMutation.GuardWithRNFBConfig(
                functionName = "androidCameraRollHomePreviewEnabled",
                configKey = "android_camera_roll_home_preview",
                stubReturnOpcode = HbcOpcodes.OP_LOAD_CONST_TRUE,
            ),
        )
    }
}
