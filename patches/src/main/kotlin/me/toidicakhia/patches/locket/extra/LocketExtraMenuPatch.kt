// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "extra-menu-patch-da8bfb": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.patches.locket.extra

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val EXTRA_MENU_ENTRY = "Lme/toidicakhia/extension/locket/extra/LocketExtraEntry;"

private const val SETTINGS_ROW_METHOD =
    "Lwzf;->c(Lzyf;IFFLkotlin/jvm/functions/Function1;Ljava/lang/String;" +
        "Ljava/lang/String;JZZLtl6;II)V"

@Suppress("unused")
internal val locketExtraMenuPatch = bytecodePatch(
    description = "Adds a Locket Extra row to the Support section of the profile menu with " +
        "the Gold runtime switches, camera capture mode, JPEG quality, a pause control and " +
        "a restart action."
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    extendWith("extensions/extension.mpe")

    execute {

        LocketMainActivityOnResumeFingerprint.matchSingle().method.addInstruction(
            1,
            "invoke-static {p0}, $EXTRA_MENU_ENTRY->install(Landroid/app/Activity;)V"
        )

        LocketMainActivityOnNewIntentFingerprint.matchSingle().method.addInstruction(
            0,
            "invoke-static {p0, p1}, $EXTRA_MENU_ENTRY->handleIntent(Landroid/app/Activity;Landroid/content/Intent;)V"
        )

        val supportMethod = LocketProfileSupportSectionFingerprint.matchSingle().method
        val rowCall = supportMethod.instructions.toList().indexOfLast { instruction ->
            instruction.opcode == Opcode.INVOKE_STATIC_RANGE &&
                (instruction as? ReferenceInstruction)
                    ?.reference
                    ?.toString() == SETTINGS_ROW_METHOD
        }
        if (rowCall < 0) {
            throw PatchException("Could not find the Support row composable in zg6.invoke.")
        }

        supportMethod.addInstructions(
            rowCall + 1,
            """
                sget-object v8, Lzyf;->H0:Lzyf;
                const v9, 0x7f070180
                const v10, 0x41a347ae
                const v11, 0x41a347ae
                invoke-static {}, $EXTRA_MENU_ENTRY->menuAction()Lkotlin/jvm/functions/Function1;
                move-result-object v12
                const/4 v13, 0x0
                const-string v14, "Locket Extra"
                const-wide/16 v15, 0x0
                const/16 v17, 0x0
                const/16 v18, 0x0
                move-object/from16 v19, v0
                const/16 v20, 0xd86
                const/16 v21, 0x3a0
                invoke-static/range {v8 .. v21}, Lwzf;->c(Lzyf;IFFLkotlin/jvm/functions/Function1;Ljava/lang/String;Ljava/lang/String;JZZLtl6;II)V
            """
        )
    }
}
