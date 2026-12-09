// patches/src/main/kotlin/me/toidicakhia/patches/locket/camera/CameraOrientationRotationPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Unlock camera orientation rotation support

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
 * Unlocks `androidOrientationRotationEnabled` so camera controls and captured photo orientation
 * adapt smoothly when holding the phone sideways in landscape orientation.
 */
@Suppress("unused")
val cameraOrientationRotationPatch = bytecodePatch(
    name = "Camera orientation rotation",
    description = "Unlocks automatic camera control rotation and orientation handling when holding the phone sideways. [Toggle in Settings: Restart]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_CAMERA_MEDIA)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.CAMERA_ORIENTATION_ROTATION)

        queueBundleMutations(
            "Camera orientation rotation",
            HermesMutation.GuardWithRNFBConfig(
                functionName = "androidOrientationRotationEnabled",
                configKey = "android_orientation_rotation_enabled",
                stubReturnOpcode = HbcOpcodes.OP_LOAD_CONST_TRUE,
            ),
        )
    }
}
