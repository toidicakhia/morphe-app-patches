// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "default-back-camera-ae9a24": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"

@Suppress("unused")
val locketDefaultBackCameraPatch = bytecodePatch(
    name = "Default to back camera",
    description = "Starts the camera with the rear lens when Locket opens. A Locket Extra " +
        "switch can start with the front camera instead.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CAMERA)
    dependsOn(locketExtraMenuPatch)
    dependsOn(locketConfigConstantsPatch)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(0, "invoke-static {p0}, $SETTINGS->init(Landroid/content/Context;)V")
            addInstruction(1, "invoke-static {}, $SETTINGS->markBackCameraPatchApplied()V")
        }

        LocketCameraControllerInitFingerprint.matchSingle().method.apply {
            addInstructions(
                0,
                """
                    invoke-static/range {p2 .. p2}, $SETTINGS->applyInitialFacing(Z)Z
                    move-result p2
                """.trimIndent()
            )
        }

        LocketCameraStateInitFingerprint.matchSingle().method.apply {
            addInstruction(0, "invoke-static {p4}, $SETTINGS->noteCameraState(Z)V")
        }
    }
}
