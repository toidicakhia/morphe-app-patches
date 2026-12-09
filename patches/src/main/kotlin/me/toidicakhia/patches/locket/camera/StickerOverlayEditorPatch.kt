// patches/src/main/kotlin/me/toidicakhia/patches/locket/camera/StickerOverlayEditorPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Interactive Film/VN Stickers & SAF Transparent PNG Editor

package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_CAMERA_MEDIA
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication

/**
 * Unlocks `LocketStickerEngine` inside `LocketPhotoEditorDialog`: 12 built-in Film & VN badge
 * stickers plus SAF transparent PNG cutout import with interactive 2-finger pinch-to-scale,
 * rotation, drag positioning, and full undo history.
 */
@Suppress("unused")
val stickerOverlayEditorPatch = bytecodePatch(
    name = "Interactive Sticker & Transparent PNG Editor",
    description = "Upgrades Photo Editor with 12 Film/VN stickers plus SAF transparent PNG cutout import supporting drag, 2-finger pinch scale, and rotation before saving to DCIM/Locket. [Toggle in Settings: Live]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_CAMERA_MEDIA)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch, doodleBlurEditorPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.STICKER_OVERLAY_EDITOR)
    }
}
