// patches/src/main/kotlin/me/toidicakhia/patches/locket/camera/ForceJpegUploadsPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Force pure JPEG uploads instead of Android WebP down-conversion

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
 * Attachment: `androidUploadUseWebpThumbnail` (`func#16905`, referenced by Moment image upload,
 * thumbnail generation, and profile picture upload).
 * Mechanism: Guards `androidUploadUseWebpThumbnail()` behind `RNFBConfigModule` flag
 * `"android_upload_use_webp_thumbnail"` returning `false` when active so Locket Android uses
 * `ImageManipulator.SaveFormat.JPEG` (`.jpg`) matching iOS Locket instead of lossy WebP.
 */
@Suppress("unused")
val forceJpegUploadsPatch = bytecodePatch(
    name = "Force crisp JPEG uploads",
    description = "Disables Android's WebP thumbnail down-conversion so Locket uploads crisp universal JPEG images matching iOS quality. [Toggle in Settings: Restart]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_CAMERA_MEDIA)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.FORCE_JPEG_UPLOADS)

        queueBundleMutations(
            "Force crisp JPEG uploads",
            HermesMutation.GuardWithRNFBConfig(
                functionName = "androidUploadUseWebpThumbnail",
                configKey = "android_upload_use_webp_thumbnail",
                stubReturnOpcode = HbcOpcodes.OP_LOAD_CONST_FALSE,
            ),
        )
    }
}
