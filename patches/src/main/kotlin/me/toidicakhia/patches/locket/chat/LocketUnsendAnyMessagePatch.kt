// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "unsend-any-message-0ed16d": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.patches.locket.chat

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"

@Suppress("unused")
val locketUnsendAnyMessagePatch = bytecodePatch(
    name = "Unsend any message",
    description = "Shows Undo Send for your own chat messages even after Locket's 24-hour window. " +
        "This is a build-time change, so pausing Locket Extra does not restore the 24-hour limit. " +
        "Experimental: the server may still refuse older messages.",
    default = false
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CHAT)
    dependsOn(locketUnsendMessagePatch)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(0, "invoke-static {p0}, $SETTINGS->init(Landroid/content/Context;)V")
            addInstruction(1, "invoke-static {}, $SETTINGS->markUnsendAnyMessagePatchApplied()V")
        }

        val method = LocketUnsendWindowFingerprint.matchSingle().method

        val scratch = 0
        method.addInstructions(
            0,
            """
                invoke-static/range {p0 .. p1}, $SETTINGS->unsendAnyOwnOnly(Ljava/lang/Object;Ljava/lang/String;)Ljava/lang/Boolean;
                move-result-object v$scratch
                if-eqz v$scratch, :stock
                invoke-virtual {v$scratch}, Ljava/lang/Boolean;->booleanValue()Z
                move-result v$scratch
                return v$scratch
                :stock
                nop
            """.trimIndent()
        )
    }
}
