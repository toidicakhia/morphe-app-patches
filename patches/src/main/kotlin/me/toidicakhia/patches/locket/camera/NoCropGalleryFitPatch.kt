// patches/src/main/kotlin/me/toidicakhia/patches/locket/camera/NoCropGalleryFitPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / No-Crop Gaussian Blur Fit & Polaroid Frame for gallery photos

package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.stringOption
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_CAMERA_MEDIA
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.PatchOptionId
import me.toidicakhia.patches.locket.shared.applyPatchDefaultInMainApplication
import me.toidicakhia.patches.locket.shared.ensurePhotoPipelineHooked
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication

private val ALLOWED_FIT_STYLES = setOf(
    "blur_fit",
    "polaroid_white",
    "polaroid_black",
    "polaroid_date",
    "cinema_matte",
)

/**
 * Intercepts `expo-image-manipulator`'s square center-crop on non-square portrait (`9:16` / `3:4`)
 * or landscape (`16:9` / `4:3`) gallery uploads and composes the full uncropped photo inside a `1:1`
 * square over a smooth Gaussian-blurred backdrop or classic white/black Polaroid frame.
 */
@Suppress("unused")
val noCropGalleryFitPatch = bytecodePatch(
    name = "No-Crop gallery blur fit & Polaroid",
    description = "Keeps full portrait/landscape gallery photos uncropped inside a 1:1 Gaussian-blurred background or white/black Polaroid frame instead of slicing them square. [Toggle in Settings: Live, default OFF]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_CAMERA_MEDIA)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    val frameStyle by stringOption(
        key = "frameStyle",
        default = "blur_fit",
        values = mapOf(
            "Gaussian Blur Fit (Default)" to "blur_fit",
            "White Polaroid Frame" to "polaroid_white",
            "Black Darkroom Frame" to "polaroid_black",
            "Polaroid + Auto Date" to "polaroid_date",
            "Cinema Matte Frame" to "cinema_matte",
        ),
        title = "Default No-Crop frame style",
        description = "Background frame style for uncropped gallery photos (switchable live in Settings).",
        required = false,
    ) { value -> value in ALLOWED_FIT_STYLES }

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.NO_CROP_GALLERY_FIT)

        val resolvedStyle = (frameStyle ?: "blur_fit").takeIf { it in ALLOWED_FIT_STYLES } ?: "blur_fit"
        applyPatchDefaultInMainApplication(PatchOptionId.NO_CROP_FIT_STYLE, resolvedStyle)

        ensurePhotoPipelineHooked()
    }
}
