package me.toidicakhia.patches.locket.friends

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val LOOKUP =
    "Lme/toidicakhia/extension/locket/friends/LocketUsernameLookup;"

/**
 * Locket's `getUserByUsername` callable is App Check gated. On a modified
 * build Play Integrity cannot issue a token, so the stock callable fails.
 * The public profile page and `fetchUserV2` do not require App Check, so
 * this patch resolves the same username through those two paths when no App
 * Check token can be issued, returning the stock callable's response shape.
 * A genuine build keeps using the original callable. It does not make the
 * write endpoints (add friend, username change, uploads) pass App Check.
 */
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
        // p1 = callable name, p2 = serialized JSON payload. Parameters sit in
        // the top registers; move them to low registers for the 35c invoke.
        LocketCallableInvokeFingerprint.matchSingle().method.apply {
            addInstructions(
                0,
                """
                    move-object v0, p1
                    move-object v1, p2
                    invoke-static {v0, v1}, $LOOKUP->lookupUsernameJson(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;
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
