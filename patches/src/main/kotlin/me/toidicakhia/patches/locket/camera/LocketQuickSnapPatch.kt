package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"
private const val QUICK_SNAP = "Lme/toidicakhia/extension/locket/camera/LocketQuickSnap;"

private object QuickSnapShutterRowFingerprint : Fingerprint(
    definingClass = "Lcl2;",
    name = "a",
    parameters = listOf(
        "F", "Lgl2;", "Lkotlin/jvm/functions/Function1;",
        "Lkotlin/jvm/functions/Function0;", "Lvf2;", "Lkotlin/jvm/functions/Function1;",
        "Lkotlin/jvm/functions/Function2;", "Lkotlin/jvm/functions/Function0;",
        "Ltl6;", "I"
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
            "invoke-static {p0}, $QUICK_SNAP->setHostActivity(Landroid/app/Activity;)V"
        )
        QuickSnapShutterRowFingerprint.matchSingle().method.addInstruction(
            0,
            "invoke-static/range {p1 .. p1}, $QUICK_SNAP->onCameraState(Ljava/lang/Object;)V"
        )
    }
}
