package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.extensions.InstructionExtensions.removeInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val MICROPHONE = "Lme/toidicakhia/extension/locket/camera/LocketMicrophone;"
private const val MIC_BUTTON = "Lme/toidicakhia/extension/locket/camera/LocketMicButton;"

/**
 * Adds a mic button to the camera screen's React tree and makes VisionCamera's
 * recorder read the Extra setting when it prepares the next video.
 *
 * <p>The React bundle renders a `View` slot in `Home`; [LocketMicButton]
 * mounts itself inside that slot once the screen is laid out. The button
 * therefore follows the camera screen instead of sitting on top of the whole
 * Activity.
 *
 * <p>The stock video-output getter returns the JS `enableAudio` flag, which
 * [locketRecordVideoPatch] forces to true. Replacing the getter with the Extra
 * value lets the button mute the next clip without rebuilding the camera
 * output; the recorder calls this getter every time recording starts.
 */
@Suppress("unused")
val locketMicrophoneTogglePatch = bytecodePatch(
    name = "Microphone toggle",
    description = "Adds a mic button to Locket's camera view. Tap it to record the next " +
        "video with or without sound.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CAMERA)
    dependsOn(locketRecordVideoPatch)
    dependsOn(locketMicrophoneViewCodePatch)
    extendWith("extensions/extension.mpe")

    execute {
        LocketVideoOutputGetEnableAudioFingerprint.matchSingle().method.apply {
            removeInstructions(0, instructions.count())
            addInstructions(
                0,
                """
                    invoke-static {}, $MICROPHONE->audioEnabled()Ljava/lang/Boolean;
                    move-result-object v0
                    return-object v0
                """.trimIndent()
            )
        }

        // Install the slot watcher once the React activity exists. The watcher
        // waits for the camera screen's slot and attaches the button inside it.
        LocketMainActivityOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(
                instructions.count() - 1,
                "invoke-static {p0}, $MIC_BUTTON->install(Landroid/app/Activity;)V"
            )
        }
    }
}
