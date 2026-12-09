// patches/src/main/kotlin/me/toidicakhia/patches/locket/camera/DoodleBlurEditorPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Interactive Doodle, Privacy Mosaic Blur & Stamp Studio

package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.patch.intOption
import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_CAMERA_MEDIA
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.PatchOptionId
import me.toidicakhia.patches.locket.shared.applyPatchDefaultInMainApplication
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication

/**
 * Attachment: Mounts `LocketPhotoEditorDialog` in Settings and Drafts Studio using
 * `LocketResultActivity` for Android 15-safe SAF gallery picking.
 * Mechanism: Native Canvas touch editor offering 8-color freehand doodle brush, real block-average
 * mosaic privacy blur brush (for faces/plates), text stamps, undo stack, and DCIM/Locket export.
 */
@Suppress("unused")
val doodleBlurEditorPatch = bytecodePatch(
    name = "Doodle & privacy mosaic blur studio",
    description = "Built-in touch photo editor to freehand draw, mosaic-blur sensitive faces or license plates, add text stamps & save straight to DCIM/Locket. [Toggle in Settings: Live]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_CAMERA_MEDIA)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    val mosaicBlockPx by intOption(
        key = "mosaicBlockPx",
        default = 24,
        title = "Default privacy mosaic block size (px)",
        description = "Pixelation block size for the privacy blur brush (12..48 px).",
        required = false,
    ) { value -> value != null && value in 12..48 }

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.DOODLE_BLUR_EDITOR)
        val resolvedBlock = (mosaicBlockPx ?: 24).coerceIn(12, 48)
        applyPatchDefaultInMainApplication(PatchOptionId.EDITOR_MOSAIC_BLOCK_PX, resolvedBlock.toString())
    }
}
