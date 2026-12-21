package me.toidicakhia.patches.locket.widget

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.matchSingle
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import me.toidicakhia.patches.locket.LocketCategories
import me.toidicakhia.patches.locket.LocketMainApplicationOnCreateFingerprint
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val PIN = "Lme/toidicakhia/extension/locket/widget/LocketPin;"
private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"

private object HistoryShare : Fingerprint(definingClass = "Lhq7;", name = "a", returnType = "V")
private object HistoryShareTile : Fingerprint(definingClass = "Lhq7;", name = "e", returnType = "V")
private object AccountRepository : Fingerprint(definingClass = "Lko5;", name = "<init>", returnType = "V")
private object WidgetSnapshot : Fingerprint(
    definingClass = "Lzug;", name = "g", parameters = listOf("Lfm3;", "Ljava/util/Set;", "Z"),
    returnType = "Ljava/lang/Object;"
)
private object SignOut : Fingerprint(
    definingClass = "Lcom/google/firebase/auth/FirebaseAuth;", name = "c", parameters = emptyList(), returnType = "V"
)

@Suppress("unused")
val locketPinPatch = patch(
    name = "Pin a Locket",
    description = "Pin a History moment to general home-screen widgets.",
    default = false
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.WIDGET)
    dependsOn(locketExtraMenuPatch)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.addInstruction(
            0, "invoke-static {}, $SETTINGS->markPinALocketPatchApplied()V"
        )
        AccountRepository.matchSingle().method.apply {
            val end = instructions.indexOfLast { it.opcode == Opcode.RETURN_VOID }
            check(end >= 0)
            addInstruction(end, "invoke-static/range {p0 .. p0}, $PIN->bind(Ljava/lang/Object;)V")
        }
        SignOut.matchSingle().method.addInstruction(0, "invoke-static {}, $PIN->clear()V")

        HistoryShare.matchSingle().method.addInstructions(0, """
            move-object/from16 v0, p1
            move-object/from16 v1, p2
            move-object/from16 v2, p3
            invoke-static {v0, v1, v2}, $PIN->shareTile(Ljava/lang/Object;Ljava/util/List;Ljava/util/List;)Ljava/lang/Object;
            move-result-object v3
            invoke-static {v1, v3}, $PIN->withShareTile(Ljava/util/List;Ljava/lang/Object;)Ljava/util/List;
            move-result-object p2
            invoke-static {v2, v3}, $PIN->withShareTile(Ljava/util/List;Ljava/lang/Object;)Ljava/util/List;
            move-result-object p3
            move-object/from16 v1, p7
            move-object/from16 v2, p9
            invoke-static {v0, v1, v2}, $PIN->wrapShareAction(Ljava/lang/Object;Lkotlin/jvm/functions/Function2;Lkotlin/jvm/functions/Function0;)Lkotlin/jvm/functions/Function2;
            move-result-object p7
        """.trimIndent())
        HistoryShareTile.matchSingle().method.addInstructions(0, """
            invoke-static/range {p0 .. p1}, $PIN->shareLabel(Ljava/lang/String;Ljava/lang/Object;)Ljava/lang/String;
            move-result-object p0
        """.trimIndent())

        WidgetSnapshot.matchSingle().method.apply {
            val moment = instructions.indexOfFirst {
                it.opcode == Opcode.IGET_OBJECT &&
                    (it as ReferenceInstruction).reference.toString() == "Lgwg;->d:Lw6a;"
            }
            check(moment >= 0)
            addInstructions(moment, """
                move-object/from16 v4, p0
                invoke-static {v0, v4, v3}, $PIN->widgetSnapshot(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object v0
                check-cast v0, Lgwg;
            """.trimIndent())
        }
    }
}
