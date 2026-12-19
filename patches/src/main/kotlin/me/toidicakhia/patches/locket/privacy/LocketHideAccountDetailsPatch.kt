/*
 * Copyright (C) 2026 toidicakhia
 *
 * This file is part of morphe-app-patches.
 *
 * morphe-app-patches is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * morphe-app-patches is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with morphe-app-patches.  If not, see <https://www.gnu.org/licenses/>.
 */
// Masks email address and phone number rows on the stock settings screen.

package me.toidicakhia.patches.locket.privacy

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.locket.LocketCategories
import me.toidicakhia.patches.locket.LocketMainApplicationOnCreateFingerprint
import me.toidicakhia.patches.locket.LocketSettingsRowFingerprint
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.locket.locketSettingsInitPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"
private const val ACCOUNT_PRIVACY = "Lme/toidicakhia/extension/locket/privacy/LocketAccountPrivacy;"

@Suppress("unused")
val locketHideAccountDetailsPatch = bytecodePatch(
    name = "Hide email & phone in settings",
    description = "Masks your email address and phone number rows on the stock settings screen " +
        "with placeholder bullets. Controlled by a Locket Extra switch (off by default).",
    default = true,
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.PRIVACY)
    dependsOn(locketSettingsInitPatch, locketExtraMenuPatch)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.addInstruction(
            1,
            "invoke-static {}, $SETTINGS->markHideAccountDetailsPatchApplied()V",
        )

        // Liag;.c has registers=37, ins=14 (p0=v23, p5=v28), so 16-bit moves are required to
        // bridge p0/p5 through low scratch registers v0/v1 at index 0.
        LocketSettingsRowFingerprint.matchSingle().method.addInstructions(
            0,
            """
                move-object/from16 v0, p0
                move-object/from16 v1, p5
                invoke-static {v0, v1}, $ACCOUNT_PRIVACY->maskSettingsRowValue(Ljava/lang/Object;Ljava/lang/String;)Ljava/lang/String;
                move-result-object v0
                move-object/16 p5, v0
            """.trimIndent(),
        )
    }
}
