package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.extensions.InstructionExtensions.removeInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val MICROPHONE = "Lme/toidicakhia/extension/locket/camera/LocketMicrophone;"
private const val MIC_BUTTON = "Lme/toidicakhia/extension/locket/camera/LocketMicButton;"

/**
 * Adds a mic button over the camera preview and makes VisionCamera's recorder
 * read the Extra setting when it prepares the next video.
 *
 * <p>The stock video-output getter returns the JS `enableAudio` flag, which
 * [locketRecordVideoPatch] forces to true. Replacing the getter with the Extra
 * value lets the button mute the next clip without rebuilding the camera
 * output; the recorder calls this getter every time recording starts.
 */
@Suppress("unused")
val locketMicrophoneTogglePatch = bytecodePatch(
    name = "Microphone toggle",
    description = "Adds a mic button over Locket's camera view. Tap it to record the next " +
        "video with or without sound.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CAMERA)
    dependsOn(locketRecordVideoPatch)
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

        // createViewInstance() ends with `return-object view`. Add the attach
        // watcher just before it so the button follows the camera screen.
        LocketPreviewViewManagerCreateViewFingerprint.matchSingle().method.apply {
            val returnIndex = instructions.indexOfLast { it.opcode == Opcode.RETURN_OBJECT }
            if (returnIndex == -1) {
                throw PatchException(
                    "PreviewViewManager.createViewInstance() has no return-object."
                )
            }
            val viewRegister = getInstruction<OneRegisterInstruction>(returnIndex).registerA
            addInstruction(
                returnIndex,
                "invoke-static {v$viewRegister}, $MIC_BUTTON->watch(Landroid/view/View;)V"
            )
        }
    }
}
