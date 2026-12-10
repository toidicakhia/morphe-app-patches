package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val MICROPHONE = "Lme/toidicakhia/extension/locket/camera/LocketMicrophone;"

/**
 * Adds a mic button over the camera preview (top-right corner, below the
 * Locket Extra button). Tap it to record the next video with or without
 * sound; the state is kept in the Locket Extra preference and the microphone
 * permission is requested when audio is enabled.
 *
 * <p>Depends on the Record video patch, which provides the video mode and
 * the permission prompt.
 */
@Suppress("unused")
val locketMicrophoneTogglePatch = bytecodePatch(
    name = "Microphone toggle",
    description = "Adds a mic button to the top-right of Locket's camera preview. Tap it to record " +
        "the next video with or without sound.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CAMERA)
    dependsOn(locketRecordVideoPatch)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainActivityOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(
                implementation!!.instructions.size - 1,
                "invoke-static {p0}, $MICROPHONE->installButton(Landroid/app/Activity;)V"
            )
        }
    }
}
