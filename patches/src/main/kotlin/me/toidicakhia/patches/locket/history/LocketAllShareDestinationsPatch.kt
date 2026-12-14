// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "all-share-destinations-0f2def": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.patches.locket.history

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"

@Suppress("unused")
val locketAllShareDestinationsPatch = bytecodePatch(
    name = "All History share destinations",
    description = "Offers every share destination (WhatsApp, Telegram, Messenger, Line, " +
        "KakaoTalk, Zalo, Instagram and more) when sharing from History. " +
        "Applies after restart.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.HISTORY)
    dependsOn(locketExtraMenuPatch)
    dependsOn(locketConfigConstantsPatch)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(
                1,
                "invoke-static {}, $SETTINGS->markAllShareDestinationsPatchApplied()V"
            )
        }
    }
}
