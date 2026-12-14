// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "notification-shield-patch-49ded6": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.patches.locket.privacy

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"

@Suppress("unused")
val locketNotificationShieldPatch = bytecodePatch(
    name = "Notification privacy shield",
    description = "Silences push notifications (no sender or message previews) " +
        "while on; widget updates pause too. Controlled by a Locket Extra " +
        "switch (off by default).",
    default = false
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.PRIVACY)
    dependsOn(locketExtraMenuPatch)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(0, "invoke-static {p0}, $SETTINGS->init(Landroid/content/Context;)V")
            addInstruction(1, "invoke-static {}, $SETTINGS->markNotificationShieldPatchApplied()V")
        }

        LocketWidgetPushHandlerFingerprint.matchSingle().method.apply {
            addInstructions(
                0,
                """
                    invoke-static {}, $SETTINGS->isNotificationShieldActive()Z
                    move-result v0
                    if-eqz v0, :shield_off
                    return-void
                    :shield_off
                    nop
                """.trimIndent()
            )
        }
    }
}
