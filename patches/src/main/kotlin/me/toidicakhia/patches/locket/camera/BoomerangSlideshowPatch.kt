// patches/src/main/kotlin/me/toidicakhia/patches/locket/camera/BoomerangSlideshowPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Hardware H.264 Boomerang & Photo-to-Video Slideshow Reel Studio

package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.stringOption
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_CAMERA_MEDIA
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.PatchOptionId
import me.toidicakhia.patches.locket.shared.applyPatchDefaultInMainApplication
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication

internal val VALID_REEL_MOTION_STYLES = setOf("ken_burns", "crossfade", "polaroid_flip", "film_flash")

/**
 * Enables Studio #26 (`LocketBoomerangDialog`) and `LocketReelEncoder`: pure Android API 26+
 * hardware H.264 `MediaCodec` + `MediaMuxer` encoder for 2–5 photo Ken Burns / Crossfade Reels
 * and smooth Forward-Reverse Video Boomerang loops exported under 10 MiB to `Movies/Locket`.
 */
@Suppress("unused")
val boomerangSlideshowPatch = bytecodePatch(
    name = "Boomerang & Photo-to-Video Reel Studio",
    description = "Adds Studio #26 with pure Android hardware H.264 encoding for 2–5 photo Ken Burns/Crossfade MP4 Reels and smooth Forward-Reverse Video Boomerang loops saved to Movies/Locket. [Toggle in Settings: Live]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_CAMERA_MEDIA)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch, locketVideoUploadPatch)

    val defaultMotionStyle by stringOption(
        key = "defaultMotionStyle",
        default = "ken_burns",
        values = mapOf(
            "Ken Burns Zoom (Default)" to "ken_burns",
            "Smooth Crossfade" to "crossfade",
            "Polaroid Flip" to "polaroid_flip",
            "Vintage Film Flash" to "film_flash",
        ),
        title = "Default Photo Reel animation",
        description = "Transition animation preselected in the Boomerang & Photo Reel Studio.",
        required = false,
    ) { value -> value in VALID_REEL_MOTION_STYLES }

    execute {
        val resolved = defaultMotionStyle ?: "ken_burns"
        if (resolved !in VALID_REEL_MOTION_STYLES) {
            throw PatchException("defaultMotionStyle must be one of $VALID_REEL_MOTION_STYLES (got '$resolved').")
        }
        markFeatureAppliedInMainApplication(PatchFeatureId.BOOMERANG_SLIDESHOW)
        applyPatchDefaultInMainApplication(PatchOptionId.REEL_MOTION_STYLE, resolved)
        applyPatchDefaultInMainApplication(PatchOptionId.REEL_CLIP_DURATION_SEC, "5")
    }
}
