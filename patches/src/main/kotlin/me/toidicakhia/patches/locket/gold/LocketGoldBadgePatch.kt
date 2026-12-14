// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "gold-badge-patch-5d81a2": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.patches.locket.gold

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"

@Suppress("unused")
val locketGoldBadgePatch = bytecodePatch(
    name = "Keep Gold badge toggle state local",
    description = "Stores the Gold badge toggle locally so it works without a subscription.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.GOLD)
    dependsOn(locketExtraMenuPatch)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(0, "invoke-static {p0}, $SETTINGS->init(Landroid/content/Context;)V")
            addInstruction(1, "invoke-static {}, $SETTINGS->markGoldBadgePatchApplied()V")
        }

        LocketGoldBadgeStateFingerprint.matchSingle().method.addInstructions(
            0,
            """
                invoke-static {p1, p2}, $SETTINGS->goldBadgeServerValue(Ljava/lang/Boolean;Ljava/lang/Boolean;)Ljava/lang/Boolean;
                move-result-object p1
            """.trimIndent()
        )
    }
}
