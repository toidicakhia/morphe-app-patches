// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "microphone-toggle-patch-91e254": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val MICROPHONE = "Lme/toidicakhia/extension/locket/camera/LocketMicrophone;"
private const val CAMERA_CONTROLS =
    "Lme/toidicakhia/extension/locket/camera/LocketCameraControls;"

@Suppress("unused")
val locketMicrophoneTogglePatch = bytecodePatch(
    name = "Microphone toggle",
    description = "Adds a mic button to the top-right of Locket's camera preview in video " +
        "mode. Tap it to record the next video with or without sound.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CAMERA)
    dependsOn(locketRecordVideoPatch)
    extendWith("extensions/extension.mpe")

    execute {

        val onCreate = LocketMainActivityOnCreateFingerprint.matchSingle().method
        val returnIndex = onCreate.implementation!!.instructions
            .indexOfLast { it.opcode == Opcode.RETURN_VOID }
        onCreate.addInstruction(
            returnIndex,
            "invoke-static {p0}, $MICROPHONE->installButton(Landroid/app/Activity;)V"
        )

        val startMethod = LocketPendingRecordingStartFingerprint.matchSingle().method
        val startImplementation = startMethod.implementation
            ?: throw PatchException("PendingRecording start has no mutable implementation.")
        val startBody = startImplementation.instructions.toList()
        val newIndex = startBody.indexOfFirst { instruction ->
            instruction.opcode == Opcode.NEW_INSTANCE &&
                (instruction as? ReferenceInstruction)?.reference?.toString() == "Ld51;"
        }
        if (newIndex < 0) {
            throw PatchException("Could not locate the recording record creation.")
        }
        val setIndex = (newIndex until minOf(startBody.size, newIndex + 16)).firstOrNull { index ->
            val instruction = startBody[index]
            instruction.opcode == Opcode.INVOKE_VIRTUAL &&
                (instruction as? ReferenceInstruction)?.reference?.toString() ==
                "Ljava/util/concurrent/atomic/AtomicBoolean;->set(Z)V"
        } ?: throw PatchException("Could not locate the recording audio flag write.")
        val setInvoke = startBody[setIndex] as? FiveRegisterInstruction
            ?: throw PatchException("The recording audio flag write is not a 35c invoke.")
        val audioRegister = setInvoke.registerD
        startMethod.addInstructions(
            setIndex,
            """
                invoke-static {}, $MICROPHONE->audioEnabled()Z
                move-result v$audioRegister
            """.trimIndent()
        )

        LocketCameraControlVisibilityFingerprint.matchSingle().method.apply {
            addInstruction(
                0,
                "invoke-static {p0, p3}, $CAMERA_CONTROLS->onCameraControlVisibility(ZLjava/lang/Object;)V"
            )
        }
    }
}
