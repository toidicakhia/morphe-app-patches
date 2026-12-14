// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "camera-zoom-clamp-0455f9": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.locket.LocketCameraSetZoomRatioFingerprint
import me.toidicakhia.patches.locket.LocketZoomControllerInitFingerprint
import me.toidicakhia.patches.locket.LocketCategories
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val CAMERA_ZOOM =
    "Lme/toidicakhia/extension/locket/camera/LocketCameraZoom;"

@Suppress("unused")
val locketCameraZoomClampPatch = bytecodePatch(
    name = "Clamp camera zoom to hardware range",
    description = "Clamps every camera zoom request to the active lens's reported " +
        "minimum and maximum so an out-of-range level cannot freeze the preview.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CAMERA)
    extendWith("extensions/extension.mpe")

    execute {

        LocketCameraSetZoomRatioFingerprint.matchSingle().method.apply {
            addInstructions(
                0,
                """
                    iget-object v0, p0, Lzz1;->i:Lvtg;
                    iget v0, v0, Lvtg;->d:F
                    iget-object v1, p0, Lzz1;->i:Lvtg;
                    iget v1, v1, Lvtg;->e:F
                    invoke-static {p0, v0, v1}, $CAMERA_ZOOM->captureActive(Ljava/lang/Object;FF)V
                    invoke-static {p1, v0, v1}, $CAMERA_ZOOM->clampRatio(FFF)F
                    move-result p1
                """.trimIndent()
            )
        }

        LocketZoomControllerInitFingerprint.matchSingle().method.apply {
            addInstructions(
                implementation!!.instructions.size - 1,
                """
                    iget v11, p8, Lvtg;->d:F
                    iget v12, p8, Lvtg;->e:F
                    invoke-static {p0, v11, v12}, $CAMERA_ZOOM->capture(Ljava/lang/Object;FF)V
                """.trimIndent()
            )
        }
    }
}
