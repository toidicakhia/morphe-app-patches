package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.locket.LocketCategories
import me.toidicakhia.patches.locket.LocketMainActivityOnCreateFingerprint
import me.toidicakhia.patches.locket.LocketMainApplicationOnCreateFingerprint
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"
private const val Z_FLIP_COVER = "Lme/toidicakhia/extension/locket/camera/LocketZFlipCover;"

/**
 * Galaxy Z Flip cover screens are short and near-square, so Locket's
 * tall-phone layout overflows and the capture/gallery buttons fall off the
 * bottom. When the Locket Extra switch is on, `MainActivity.onCreate` shrinks
 * the resource density on such displays so the whole layout fits, leaving
 * normal tall screens untouched.
 */
@Suppress("unused")
val locketZFlipCoverPatch = bytecodePatch(
    name = "Z Flip cover screen fit",
    description = "Shrinks the layout on short cover displays so the capture and gallery buttons stay visible. A Locket Extra switch controls it.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CAMERA)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(1, "invoke-static {}, $SETTINGS->markZFlipCoverPatchApplied()V")
        }
        LocketMainActivityOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(1, "invoke-static {p0}, $Z_FLIP_COVER->apply(Landroid/app/Activity;)V")
        }
    }
}
