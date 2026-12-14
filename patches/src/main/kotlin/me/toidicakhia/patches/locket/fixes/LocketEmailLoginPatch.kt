// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "email-login-patch-03cdb7": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.patches.locket.fixes

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"

@Suppress("unused")
val locketEmailLoginPatch = bytecodePatch(
    name = "Show email login",
    description = "Keeps the email sign-in and sign-up options visible even when Locket's " +
        "Remote Config selects a phone-only login screen. Applies after restart.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.FIXES)
    dependsOn(locketExtraMenuPatch)
    dependsOn(locketConfigConstantsPatch)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(0, "invoke-static {p0}, $SETTINGS->init(Landroid/content/Context;)V")
            addInstruction(1, "invoke-static {}, $SETTINGS->markEmailLoginPatchApplied()V")
        }
    }
}
