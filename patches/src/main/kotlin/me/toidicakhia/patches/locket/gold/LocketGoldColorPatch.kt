// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "gold-color-patch-4712af": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.patches.locket.gold

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"

@Suppress("unused")
val locketGoldColorPatch = bytecodePatch(
    name = "Gold colour",
    description = "Changes the Gold theme accent to another colour from Locket's own palette. " +
        "Choose the colour in Locket Extra. Applies after restart.",
    default = false
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.APPEARANCE)
    dependsOn(locketExtraMenuPatch)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(0, "invoke-static {p0}, $SETTINGS->init(Landroid/content/Context;)V")
            addInstruction(1, "invoke-static {}, $SETTINGS->markGoldColorPatchApplied()V")
        }

        val method = LocketThemeInitFingerprint.matchSingle().method
        val body = method.instructions.toList()
        val index = body.indexOfFirst { instruction ->
            instruction.opcode == Opcode.SPUT_WIDE &&
                (instruction as? ReferenceInstruction)?.reference?.toString() == "Lbf9;->b:J"
        }
        if (index < 0) {
            throw PatchException("Could not locate the Gold accent initialization.")
        }

        method.addInstructions(
            index + 1,
            """
                invoke-static {}, $SETTINGS->goldAccentArgb()J
                move-result-wide v0
                invoke-static {v0, v1}, Lmpg;->m(J)J
                move-result-wide v0
                sput-wide v0, Lbf9;->b:J
            """.trimIndent()
        )
    }
}
