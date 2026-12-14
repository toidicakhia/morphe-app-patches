// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "history-reaction-patch-ab1f5d": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.patches.locket.fixes

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"

@Suppress("unused")
val locketHistoryReactionPatch = bytecodePatch(
    name = "Fix reactions in History",
    description = "Adds the from_memory flag to reactions sent from History so they " +
        "register for the recipient.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.FIXES)
    dependsOn(locketExtraMenuPatch)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(0, "invoke-static {p0}, $SETTINGS->init(Landroid/content/Context;)V")
            addInstruction(1, "invoke-static {}, $SETTINGS->markHistoryReactionPatchApplied()V")
        }

        val senderMethod = LocketHistoryReactionSenderFingerprint.matchSingle().method
        val senderBody = senderMethod.instructions.toList()
        val launchIndex = senderBody.indexOfFirst { instruction ->
            (instruction as? ReferenceInstruction)?.reference?.toString()
                ?.contains("Lfr5;-><init>") == true
        }
        if (launchIndex < 0) {
            throw PatchException("Could not locate the History reaction launch.")
        }
        senderMethod.addInstruction(
            launchIndex,
            "invoke-static {}, $SETTINGS->markHistoryReactionContext()V"
        )

        LocketReactToMomentRequestFingerprint.matchSingle().method.addInstructions(
            0,
            """
                invoke-static {}, $SETTINGS->consumeHistoryReaction()Z
                move-result v0
                if-eqz v0, :stock
                or-int/lit8 p1, p1, 0x8
                sget-object v0, Ljava/lang/Boolean;->TRUE:Ljava/lang/Boolean;
                new-instance v1, Leog;
                invoke-direct {v1, v0}, Leog;-><init>(Ljava/lang/Object;)V
                move-object p5, v1
                :stock
                nop
            """.trimIndent()
        )
    }
}
