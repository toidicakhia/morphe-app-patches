// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "username-lookup-patch-71982d": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.patches.locket.friends

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"
private const val LOOKUP =
    "Lme/toidicakhia/extension/locket/friends/LocketUsernameLookup;"

@Suppress("unused")
val locketUsernameLookupPatch = bytecodePatch(
    name = "Bypass Play Integrity for username search",
    description = "When App Check is unavailable, resolves username search through " +
        "Locket's public profile page and fetchUserV2 instead of the gated search " +
        "callable. Search results still appear on modified builds; adding the friend " +
        "still uses the normal App Check protected endpoint.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.FRIENDS)
    extendWith("extensions/extension.mpe")

    execute {

        LocketMainApplicationOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(0, "invoke-static {p0}, $SETTINGS->init(Landroid/content/Context;)V")
            addInstruction(1, "invoke-static {}, $LOOKUP->warmUp()V")
        }

        LocketCallableInvokeFingerprint.matchSingle().method.apply {
            addInstructions(
                0,
                """
                    invoke-static/range {p1 .. p2}, $LOOKUP->lookupUsernameJson(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;
                    move-result-object v0
                    if-eqz v0, :stock
                    return-object v0
                    :stock
                    nop
                """.trimIndent()
            )
        }
    }
}
