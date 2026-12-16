package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"
private const val QUICK_SNAP = "Lme/toidicakhia/extension/locket/camera/LocketQuickSnap;"

private object QuickSnapShutterRowFingerprint : Fingerprint(
    definingClass = "Lcm2;",
    name = "a",
    parameters = listOf(
        "F", "Lgm2;", "Lkotlin/jvm/functions/Function1;",
        "Lkotlin/jvm/functions/Function0;", "Lug2;", "Lkotlin/jvm/functions/Function1;",
        "Lkotlin/jvm/functions/Function2;", "Lkotlin/jvm/functions/Function0;",
        "Lyn6;", "I"
    ),
    returnType = "V"
)

@Suppress("unused")
val locketQuickSnapPatch = bytecodePatch(
    name = "Quick snap",
    description = "Instagram-style instant capture: pressing the shutter immediately sends the Locket without stopping on the review screen. Toggleable in Locket Extra.",
    default = false
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CAMERA)
    dependsOn(locketExtraMenuPatch)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(0, "invoke-static {p0}, $SETTINGS->init(Landroid/content/Context;)V")
            addInstruction(1, "invoke-static {}, $SETTINGS->markQuickSnapPatchApplied()V")
        }
        LocketMainActivityOnCreateFingerprint.matchSingle().method.addInstruction(
            1,
            "invoke-static/range {p0 .. p0}, $QUICK_SNAP->setHostActivity(Landroid/app/Activity;)V"
        )
        QuickSnapShutterRowFingerprint.matchSingle().method.addInstructions(
            0,
            """
                move-object/from16 v0, p1
                move-object/from16 v1, p3
                invoke-static {v0, v1}, $QUICK_SNAP->onCameraState(Ljava/lang/Object;Ljava/lang/Object;)V
            """.trimIndent()
        )
    }
}
