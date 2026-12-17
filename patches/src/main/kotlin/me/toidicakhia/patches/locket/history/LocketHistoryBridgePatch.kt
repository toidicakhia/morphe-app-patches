/*
 * Copyright (C) 2026 toidicakhia, RyuuseiAkira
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
package me.toidicakhia.patches.locket.history

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"
private const val HISTORY_BRIDGE = "Lme/toidicakhia/extension/locket/history/LocketHistoryBridge;"
private const val QUICK_ACTION_PILL = "Lme/toidicakhia/extension/locket/history/LocketQuickActionPill;"

/**
 * Shared internal History bridge dependency patch hooking Locket 2.5.2's History feed model
 * (`Lhq7.<init>`), 3-column History Grid (`Lvn6.invoke`), active History viewer moment
 * (`Lao7.a` reading `B0:Lwl7;`), and installing the floating Quick-Action Pill on `MainActivity`.
 */
internal val locketHistoryBridgePatch = bytecodePatch(
    description = "Hooks Locket's History feed, grid, and active moment for Search, Bookmarks, VIP Auto-Save, and Quick-Action Pills."
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    dependsOn(locketSettingsInitPatch, locketCameraControlsPatch)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.addInstruction(
            1,
            "invoke-static {}, $SETTINGS->markHistoryBridgePatchApplied()V"
        )

        LocketMainActivityOnCreateFingerprint.matchSingle().method.addInstruction(
            1,
            "invoke-static/range {p0 .. p0}, $QUICK_ACTION_PILL->install(Landroid/app/Activity;)V"
        )

        // 1. Hook Lhq7.<init>(List<Lqi7>)V right after super.<init>() (index 2).
        val feedInitMethod = LocketHistoryFeedInitFingerprint.matchSingle().method
        val feedSuperIdx = feedInitMethod.instructions.toList().indexOfFirst { insn ->
            insn.opcode == Opcode.INVOKE_DIRECT &&
                    (insn as? ReferenceInstruction)?.reference?.toString() == "Ljava/lang/Object;-><init>()V"
        }
        if (feedSuperIdx < 0) {
            throw PatchException("Could not locate Object.<init>() in Lhq7.<init>.")
        }
        feedInitMethod.addInstructions(
            feedSuperIdx + 1,
            """
                invoke-static/range {p1 .. p1}, $HISTORY_BRIDGE->interceptFeedItems(Ljava/util/List;)Ljava/util/List;
                move-result-object p1
            """.trimIndent()
        )

        // 2. Hook Lvn6.invoke (3-column history-grid) where Leq7.a:List<Lwl7> is read.
        val gridMethod = LocketHistoryGridItemsFingerprint.matchSingle().method
        val gridInstructions = gridMethod.instructions.toList()
        val gridListIdx = gridInstructions.indexOfFirst { insn ->
            insn.opcode == Opcode.IGET_OBJECT &&
                    (insn as? ReferenceInstruction)?.reference?.toString() == "Leq7;->a:Ljava/util/List;"
        }
        if (gridListIdx < 0) {
            throw PatchException("Could not locate Leq7.a read in Lvn6.invoke.")
        }
        val gridListReg = (gridInstructions[gridListIdx] as OneRegisterInstruction).registerA
        gridMethod.addInstructions(
            gridListIdx + 1,
            """
                invoke-static/range {v$gridListReg .. v$gridListReg}, $HISTORY_BRIDGE->interceptGridPhotos(Ljava/util/List;)Ljava/util/List;
                move-result-object v$gridListReg
            """.trimIndent()
        )

        // 3. Hook Lao7.a where active HistoryPhoto B0:Lwl7 is loaded.
        val viewerMethod = LocketHistoryViewerLayoutFingerprint.matchSingle().method
        val viewerInstructions = viewerMethod.instructions.toList()
        val activeMomentIdx = viewerInstructions.indexOfFirst { insn ->
            insn.opcode == Opcode.IGET_OBJECT &&
                    (insn as? ReferenceInstruction)?.reference?.toString() == "Lao7;->B0:Lwl7;"
        }
        if (activeMomentIdx < 0) {
            throw PatchException("Could not locate Lao7.B0 read in Lao7.a.")
        }
        val momentReg = (viewerInstructions[activeMomentIdx] as OneRegisterInstruction).registerA
        viewerMethod.addInstruction(
            activeMomentIdx + 1,
            "invoke-static/range {v$momentReg .. v$momentReg}, $HISTORY_BRIDGE->onActiveMomentComposed(Ljava/lang/Object;)V"
        )
    }
}
