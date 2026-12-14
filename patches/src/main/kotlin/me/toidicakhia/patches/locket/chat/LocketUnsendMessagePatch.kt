// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "unsend-message-patch-c68b2b": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.patches.locket.chat

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"

@Suppress("unused")
val locketUnsendMessagePatch = bytecodePatch(
    name = "Enable unsend message",
    description = "Shows Undo Send for your own chat messages within Locket's 24-hour window. " +
        "A Locket Extra switch can turn it off. Experimental: the server must accept the unsend.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CHAT)
    dependsOn(locketExtraMenuPatch)
    dependsOn(locketConfigConstantsPatch)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(0, "invoke-static {p0}, $SETTINGS->init(Landroid/content/Context;)V")
            addInstruction(1, "invoke-static {}, $SETTINGS->markUnsendMessagePatchApplied()V")
        }

        LocketMessageActionInitFingerprint.matchSingle().method.apply {
            addInstructions(
                0,
                """
                    invoke-static {p1, p5}, $SETTINGS->applyUnsendGate(Ljava/lang/String;Z)Z
                    move-result p5
                """.trimIndent()
            )
        }
    }
}
