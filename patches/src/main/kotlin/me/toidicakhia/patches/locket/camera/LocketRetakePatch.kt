package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.matchSingle
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import me.toidicakhia.patches.locket.LocketCategories
import me.toidicakhia.patches.locket.LocketMainApplicationOnCreateFingerprint
import me.toidicakhia.patches.locket.LocketSendReactorInitFingerprint
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val RETAKE = "Lme/toidicakhia/extension/locket/camera/LocketRetake;"
private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"

private object CloseCaptureFingerprint : Fingerprint(
    definingClass = "Lfn2;", name = "i", parameters = listOf("Levb;"), returnType = "V"
)

private object PrepareComposerFingerprint : Fingerprint(
    definingClass = "Laa;", name = "invokeSuspend", parameters = listOf("Ljava/lang/Object;"),
    returnType = "Ljava/lang/Object;"
)

private object ResetComposerFingerprint : Fingerprint(
    definingClass = "Lr2e;", name = "d", parameters = emptyList(), returnType = "V"
)

private object BackFromReviewFingerprint : Fingerprint(
    definingClass = "Llj2;", name = "invoke", parameters = emptyList(), returnType = "Ljava/lang/Object;"
)

@Suppress("unused")
val locketRetakePatch = patch(
    name = "Retake without losing caption",
    description = "Carry the caption, style and available recipients into the next capture after Retake.",
    default = false
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CAMERA)
    dependsOn(locketExtraMenuPatch)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.addInstruction(
            0, "invoke-static {}, $SETTINGS->markKeepCaptionOnRetakePatchApplied()V"
        )
        LocketSendReactorInitFingerprint.matchSingle().method.apply {
            val end = instructions.indices.single { instructions[it].opcode == Opcode.RETURN_VOID }
            addInstruction(end, "invoke-static/range {p0 .. p0}, $RETAKE->captureReactor(Ljava/lang/Object;)V")
        }
        CloseCaptureFingerprint.matchSingle().method.addInstruction(
            0, "invoke-static/range {p0 .. p1}, $RETAKE->onClose(Ljava/lang/Object;Ljava/lang/Object;)V"
        )
        ResetComposerFingerprint.matchSingle().method.addInstruction(
            0, "invoke-static/range {p0 .. p0}, $RETAKE->beforeReset(Ljava/lang/Object;)V"
        )
        BackFromReviewFingerprint.matchSingle().method.apply {
            val back = instructions.indices.single {
                val instruction = instructions[it]
                instruction is ReferenceInstruction &&
                    instruction.reference.toString() == "Lfn2;->h(ZZ)Z"
            }
            addInstruction(back + 1, "invoke-static {}, $RETAKE->clear()V")
        }
        PrepareComposerFingerprint.matchSingle().method.apply {
            val captureWrite = instructions.indices.single {
                val instruction = instructions[it]
                instruction.opcode == Opcode.IPUT_OBJECT &&
                    (instruction as ReferenceInstruction).reference.toString() == "Lr2e;->r:Ljava/util/UUID;"
            }
            val write = instructions[captureWrite] as TwoRegisterInstruction
            addInstruction(captureWrite + 1,
                "invoke-static {v${write.registerB}, v${write.registerA}}, $RETAKE->onCapture(Ljava/lang/Object;Ljava/lang/Object;)V")
        }
    }
}
