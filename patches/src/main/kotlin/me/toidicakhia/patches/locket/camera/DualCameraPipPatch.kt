// patches/src/main/kotlin/me/toidicakhia/patches/locket/camera/DualCameraPipPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / BeReal-style 2-Shot Dual-Camera PiP Pipeline & Interactive Studio

package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.intOption
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.stringOption
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_CAMERA_MEDIA
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.MAIN_ACTIVITY_CLASS
import me.toidicakhia.patches.locket.shared.PREVIEW_VIEW_MANAGER_CLASS
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.PatchOptionId
import me.toidicakhia.patches.locket.shared.applyPatchDefaultInMainApplication
import me.toidicakhia.patches.locket.shared.ensureMainActivityTouchHooked
import me.toidicakhia.patches.locket.shared.ensurePreviewGridDrawableHooked
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication

private val ALLOWED_DUAL_CORNERS = setOf("top_left", "top_right", "bottom_left", "bottom_right")
private val ALLOWED_DUAL_BORDERS = setOf("gold_glow", "white", "polaroid", "dark")

/**
 * Enables a BeReal-style 2-shot Dual-Camera Picture-in-Picture workflow directly inside Locket's
 * viewfinder (tap the 'Dual' viewfinder button -> capture Back photo -> flip & capture Selfie ->
 * auto-composites rounded PiP inset before upload) plus an interactive Dual-Cam Studio for
 * composing any two Gallery photos with Gold Glow, White, Polaroid, or Matte Dark borders.
 */
@Suppress("unused")
val dualCameraPipPatch = bytecodePatch(
    name = "Dual-Camera PiP mode (BeReal style)",
    description = "Adds a BeReal-style 2-shot Front+Back Dual-Cam PiP capture pipeline (with viewfinder Dual toggle) and an interactive 2-photo Dual-Cam Studio supporting 4 corners, 4 border styles, and 1080×1080 export. [Toggle in Settings: Live]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_CAMERA_MEDIA)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch, liveCameraFiltersPatch)

    val pipCorner by stringOption(
        key = "pipCorner",
        default = "top_left",
        values = mapOf(
            "Top Left (Default)" to "top_left",
            "Top Right" to "top_right",
            "Bottom Left" to "bottom_left",
            "Bottom Right" to "bottom_right",
        ),
        title = "Dual-Cam PiP corner",
        description = "Default corner placement for the secondary PiP inset card.",
        required = false,
    ) { value -> value in ALLOWED_DUAL_CORNERS }

    val pipBorderStyle by stringOption(
        key = "pipBorderStyle",
        default = "gold_glow",
        values = mapOf(
            "Gold / Accent Glow (Default)" to "gold_glow",
            "Classic BeReal White" to "white",
            "Mini Polaroid Frame" to "polaroid",
            "Matte Dark Rim" to "dark",
        ),
        title = "Dual-Cam PiP border style",
        description = "Default border style around the secondary PiP inset.",
        required = false,
    ) { value -> value in ALLOWED_DUAL_BORDERS }

    val pipScalePct by intOption(
        key = "pipScalePct",
        default = 30,
        title = "Dual-Cam PiP size (%)",
        description = "Relative width of the secondary PiP card (22–40% of photo width).",
        required = false,
    ) { value -> value != null && value in 22..40 }

    val swapMainAndPip by booleanOption(
        key = "swapMainAndPip",
        default = false,
        title = "Swap Main & PiP shots",
        description = "Uses the second shot as the full background and places the first shot inside the PiP inset.",
        required = false,
    )

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.DUAL_CAMERA_PIP)

        val resolvedCorner = (pipCorner ?: "top_left").takeIf { it in ALLOWED_DUAL_CORNERS } ?: "top_left"
        val resolvedBorder = (pipBorderStyle ?: "gold_glow").takeIf { it in ALLOWED_DUAL_BORDERS } ?: "gold_glow"
        val resolvedScale = (pipScalePct ?: 30).coerceIn(22, 40)

        applyPatchDefaultInMainApplication(PatchOptionId.DUAL_CAM_CORNER, resolvedCorner)
        applyPatchDefaultInMainApplication(PatchOptionId.DUAL_CAM_BORDER_STYLE, resolvedBorder)
        applyPatchDefaultInMainApplication(PatchOptionId.DUAL_CAM_PIP_SCALE_PCT, resolvedScale.toString())
        applyPatchDefaultInMainApplication(
            PatchOptionId.DUAL_CAM_SWAP_MAIN_PIP,
            (swapMainAndPip ?: false).toString(),
        )

        ensurePreviewGridDrawableHooked(mutableClassDefBy(PREVIEW_VIEW_MANAGER_CLASS))
        ensureMainActivityTouchHooked(mutableClassDefBy(MAIN_ACTIVITY_CLASS))
    }
}
