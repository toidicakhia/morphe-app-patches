package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.locket.LocketCategories
import me.toidicakhia.patches.locket.LocketMainActivityOnCreateFingerprint
import me.toidicakhia.patches.locket.LocketMainApplicationOnCreateFingerprint
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val GATE = "Lme/toidicakhia/extension/locket/camera/LocketSendGate;"
private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"

private object SendReactorFingerprint : Fingerprint(
    definingClass = "Lig;", name = "invoke", parameters = emptyList(), returnType = "Ljava/lang/Object;"
)

private val sendGatePatch = patch {
    dependsOn(locketExtraMenuPatch)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainActivityOnCreateFingerprint.matchSingle().method.addInstruction(
            1, "invoke-static/range {p0 .. p0}, $GATE->setHost(Landroid/app/Activity;)V"
        )
        SendReactorFingerprint.matchSingle().method.addInstructions(0, """
            move-object/from16 v0, p0
            iget-byte v0, v0, Lig;->a:B
            const/4 v1, 0x4
            if-ne v0, v1, :stock
            invoke-static/range {p0 .. p0}, $GATE->intercept(Ljava/lang/Object;)Z
            move-result v0
            if-eqz v0, :stock
            sget-object v0, Lkotlin/Unit;->a:Lkotlin/Unit;
            return-object v0
            :stock
            nop
        """.trimIndent())
    }
}

@Suppress("unused")
val locketSendConfirmationPatch = patch(
    name = "Send confirmation",
    description = "Confirm before sending to Everyone or a configurable number of friends.",
    default = false
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CAMERA)
    dependsOn(sendGatePatch)
    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.addInstruction(
            0, "invoke-static {}, $SETTINGS->markSendConfirmationPatchApplied()V"
        )
    }
}

@Suppress("unused")
val locketUndoSendPatch = patch(
    name = "Undo send",
    description = "Hold a Locket in review briefly so you can undo the send.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CAMERA)
    dependsOn(sendGatePatch)
    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.addInstruction(
            0, "invoke-static {}, $SETTINGS->markUndoSendPatchApplied()V"
        )
    }
}
