package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private object CaptureShutterRowFingerprint : Fingerprint(
    definingClass = "Lcl2;",
    name = "a",
    parameters = listOf(
        "F",
        "Lgl2;",
        "Lkotlin/jvm/functions/Function1;",
        "Lkotlin/jvm/functions/Function0;",
        "Lvf2;",
        "Lkotlin/jvm/functions/Function1;",
        "Lkotlin/jvm/functions/Function2;",
        "Lkotlin/jvm/functions/Function0;",
        "Ltl6;",
        "I"
    ),
    returnType = "V"
)

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"
private const val TIMER = "Lme/toidicakhia/extension/locket/camera/LocketTimer;"

@Suppress("unused")
val locketCameraTimerPatch = bytecodePatch(
    name = "[Indev] Camera timer",
    description = "[Indev] Adds a countdown timer selector button (3s/5s/10s/Off) in the " +
        "preview's bottom-right corner. Tap the timer button to pick the duration, then tap " +
        "the shutter button to start the countdown and snap. Controlled by a Locket Extra switch.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CAMERA)
    dependsOn(locketExtraMenuPatch)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(0, "invoke-static {p0}, $SETTINGS->init(Landroid/content/Context;)V")
            addInstruction(1, "invoke-static {}, $SETTINGS->markCameraTimerPatchApplied()V")
        }

        LocketMainActivityOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(1, "invoke-static {p0}, $TIMER->apply(Landroid/app/Activity;)V")
        }

        CaptureShutterRowFingerprint.matchSingle().method.addInstructions(
            0,
            """
                move-object/from16 v0, p1
                move-object/from16 v1, p2
                invoke-static {v0, v1}, $TIMER->wrapPhotoShutter(Ljava/lang/Object;Lkotlin/jvm/functions/Function1;)Lkotlin/jvm/functions/Function1;
                move-result-object v0
                move-object/from16 p2, v0
            """.trimIndent()
        )
    }
}
