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
// Handles extra menu patch for Locket.

package me.toidicakhia.patches.locket.extra

import app.morphe.patcher.patch.*

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import me.toidicakhia.patches.locket.LocketMainActivityOnCreateFingerprint
import me.toidicakhia.patches.locket.LocketMainActivityOnNewIntentFingerprint
import me.toidicakhia.patches.locket.LocketMainActivityOnResumeFingerprint
import me.toidicakhia.patches.locket.LocketProfilePrivacySectionFingerprint
import me.toidicakhia.patches.locket.history.computeCodeUnits
import me.toidicakhia.patches.locket.history.isRegisterDeadFrom
import me.toidicakhia.patches.locket.history.writesRegister
import me.toidicakhia.patches.locket.locketSettingsInitPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val EXTRA_MENU_ENTRY = "Lme/toidicakhia/extension/locket/extra/LocketExtraEntry;"
private const val LOCKET_LOCALE = "Lme/toidicakhia/extension/locket/LocketLocale;"

private const val SETTINGS_ROW_METHOD =
    "Liag;->c(Lc9g;IFFLkotlin/jvm/functions/Function1;Ljava/lang/String;" + "Ljava/lang/String;JZZLso6;II)V"

/**
 * Injects the Locket Extra settings entrypoints into Locket:
 * - Hooks `MainActivity.onResume` -> `LocketExtraEntry.install(Activity)`
 * - Hooks `MainActivity.onNewIntent` -> `LocketExtraEntry.handleIntent(Activity, Intent)`
 * - Adds a "Locket Extra" row below Blocked in Profile → Privacy (`Lti4.invoke`)
 */
@Suppress("unused")
internal val locketExtraMenuPatch = patch(
    description = "Adds the Locket Extra settings screen to the Privacy section of the profile " +
        "menu with live search, category filters, runtime controls, sub-settings, and tools.",
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    dependsOn(locketSettingsInitPatch, locketExtraStringsPatch)
    extendWith("extensions/extension.mpe")

    execute {

        LocketMainActivityOnCreateFingerprint.matchSingle().method.addInstruction(
            1,
            "invoke-static/range {p0 .. p0}, $LOCKET_LOCALE->applyToActivity(Landroid/app/Activity;)V",
        )

        LocketMainActivityOnResumeFingerprint.matchSingle().method.addInstruction(1,
            "invoke-static/range {p0 .. p0}, $EXTRA_MENU_ENTRY->install(Landroid/app/Activity;)V")

        LocketMainActivityOnNewIntentFingerprint.matchSingle().method.addInstruction(
            0,
            "invoke-static/range {p0 .. p1}, $EXTRA_MENU_ENTRY->handleIntent(Landroid/app/Activity;Landroid/content/Intent;)V",
        )

        injectExtraPrivacyRow(LocketProfilePrivacySectionFingerprint.matchSingle().method)
    }
}

internal fun injectExtraPrivacyRow(privacyMethod: MutableMethod) {
    val impl = privacyMethod.implementation
        ?: throw PatchException("Lti4.invoke has no mutable implementation.")
    val insns = privacyMethod.instructions.toList()
    // The Blocked row is emitted before the optional Privacy and Data branch.
    val rowCall = insns.indices.singleOrNull { index ->
        val insn = insns[index]
        if (insn.opcode != Opcode.INVOKE_STATIC_RANGE ||
            (insn as? ReferenceInstruction)?.reference?.toString() != SETTINGS_ROW_METHOD
        ) return@singleOrNull false
        val base = (insn as RegisterRangeInstruction).startRegister
        val writer = (index - 1 downTo 0).firstOrNull { writesRegister(insns[it], base) }
            ?.let(insns::get)
        writer?.opcode == Opcode.SGET_OBJECT &&
            (writer as? ReferenceInstruction)?.reference?.toString() == "Lc9g;->J0:Lc9g;"
    } ?: throw PatchException("Expected one Blocked row composable in Lti4.invoke.")

    val rowRange = insns[rowCall] as RegisterRangeInstruction
    val baseReg = rowRange.startRegister
    val endReg = baseReg + 13
    if (rowRange.registerCount != 14 || endReg >= impl.registerCount) {
        throw PatchException("Unexpected Blocked row register range in Lti4.invoke.")
    }
    val composerReg = baseReg + 11
    val codeUnits = computeCodeUnits(insns)
    val liveOverwritten = (baseReg..endReg).filter { reg ->
        reg != composerReg && !isRegisterDeadFrom(insns, codeUnits, rowCall + 1, reg, impl.tryBlocks)
    }
    if (liveOverwritten.isNotEmpty()) {
        throw PatchException("Refusing to clobber live registers $liveOverwritten after the Blocked row in Lti4.invoke.")
    }

    privacyMethod.addInstructions(
        rowCall + 1,
        """
            sget-object v$baseReg, Lc9g;->H0:Lc9g;
            const v${baseReg + 1}, 0x7f070180
            const v${baseReg + 2}, 0x41a347ae
            const v${baseReg + 3}, 0x41a347ae
            invoke-static {}, $EXTRA_MENU_ENTRY->menuAction()Lkotlin/jvm/functions/Function1;
            move-result-object v${baseReg + 4}
            const/16 v${baseReg + 5}, 0x0
            const-string v${baseReg + 6}, "Locket Extra"
            const-wide/16 v${baseReg + 7}, 0x0
            const/16 v${baseReg + 9}, 0x0
            const/16 v${baseReg + 10}, 0x0
            const/16 v${baseReg + 12}, 0xd86
            const/16 v${baseReg + 13}, 0x3a0
            invoke-static/range {v$baseReg .. v$endReg}, $SETTINGS_ROW_METHOD
        """,
    )
}
