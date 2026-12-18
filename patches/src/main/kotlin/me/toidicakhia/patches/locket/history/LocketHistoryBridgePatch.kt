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
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.smali.ExternalLabel
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OffsetInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ThreeRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"
private const val HISTORY_BRIDGE = "Lme/toidicakhia/extension/locket/history/LocketHistoryBridge;"
private const val QUICK_ACTION_PILL = "Lme/toidicakhia/extension/locket/history/LocketQuickActionPill;"
private const val COMPOSE_BRIDGE = "Lme/toidicakhia/extension/locket/ui/LocketComposeBridge;"
private const val VIEWFINDER_CONTROLS_GROUP_KEY = 0xf5213d67.toInt()
private const val HISTORY_EMPTY_STATE_GROUP_KEY = 0x51a0c1e0

/**
 * Shared internal History bridge dependency patch hooking Locket 2.5.2's History feed model
 * (`Lhq7.<init>`), 3-column History Grid (`Lvn6.invoke`), active History viewer moment
 * (`Lao7.a` reading `B0:Lwl7;`), and native Jetpack Compose Quick-Action Pills inside
 * `Lhk2.a` (Camera Viewfinder) and `Lao7.a` (History Viewer).
 */
internal val locketHistoryBridgePatch = bytecodePatch(
    description = "Hooks Locket's History feed, grid, and active moment for Search, Bookmarks, VIP Auto-Save, and native Compose Quick-Action Pills."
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

        // 4. Hook A — Native Compose Viewfinder Quick-Action Pill inside Lhk2.a's 0xf5213d67
        //    controls group (clipped rounded preview Box). Located structurally so sibling
        //    patches on Lhk2.a (CompactCameraPreview, ViewfinderDrawer) never break offsets.
        val cameraMethod = LocketCameraLayoutFingerprint.matchSingle().method
        val cameraInsns = cameraMethod.instructions.toList()
        val controlsGroupConstIdx = cameraInsns.indices.firstOrNull { idx ->
            val insn = cameraInsns[idx]
            (insn as? NarrowLiteralInstruction)?.narrowLiteral == VIEWFINDER_CONTROLS_GROUP_KEY &&
                    (idx + 1..minOf(cameraInsns.lastIndex, idx + 4)).any { j ->
                        cameraInsns[j].opcode == Opcode.INVOKE_VIRTUAL &&
                                (cameraInsns[j] as? ReferenceInstruction)?.reference?.toString() ==
                                "Lgo6;->h0(I)V"
                    }
        } ?: throw PatchException("Could not locate 0xf5213d67 controls group start in Lhk2.a.")

        val modeSelectorIdx = (controlsGroupConstIdx + 1..cameraInsns.lastIndex).firstOrNull { idx ->
            val insn = cameraInsns[idx]
            (insn.opcode == Opcode.INVOKE_STATIC || insn.opcode == Opcode.INVOKE_STATIC_RANGE) &&
                    (insn as? ReferenceInstruction)?.reference?.toString()?.startsWith("Ldh8;->b(") == true
        } ?: throw PatchException("Could not locate Ldh8;->b call inside 0xf5213d67 controls group in Lhk2.a.")

        val captureUiReadIdx = (controlsGroupConstIdx until modeSelectorIdx).lastOrNull { idx ->
            val insn = cameraInsns[idx]
            insn.opcode == Opcode.IGET_BOOLEAN &&
                    (insn as? ReferenceInstruction)?.reference?.toString()?.startsWith("Lhm2;->") == true
        } ?: throw PatchException("Could not locate Lhm2 field read inside 0xf5213d67 controls group in Lhk2.a.")
        val captureUiReg = (cameraInsns[captureUiReadIdx] as TwoRegisterInstruction).registerB

        val centerOverlayCallIdx = (modeSelectorIdx + 1..cameraInsns.lastIndex).firstOrNull { idx ->
            val insn = cameraInsns[idx]
            (insn.opcode == Opcode.INVOKE_STATIC || insn.opcode == Opcode.INVOKE_STATIC_RANGE) &&
                    (insn as? ReferenceInstruction)?.reference?.toString()?.startsWith("Lce7;->n(") == true
        } ?: throw PatchException("Could not locate Lce7;->n call after Ldh8;->b in Lhk2.a.")

        // In Lhk2.a, both branches of the final controls-group conditional merge into
        // `Lgo6;->r(Z)V` right after `Lce7;->n`, followed by `goto` jumping over the
        // tail-merged empty branch to the controls-group closing `Lgo6;->r(Z)V`.
        // Inserting right before that `goto` runs on both branches right before the
        // controls-group closing `r(Z)V` without colliding with dexlib2 branch labels.
        val innerCloseIdx = (centerOverlayCallIdx + 1..minOf(cameraInsns.lastIndex, centerOverlayCallIdx + 6))
            .firstOrNull { idx ->
                cameraInsns[idx].opcode == Opcode.INVOKE_VIRTUAL &&
                        (cameraInsns[idx] as? ReferenceInstruction)?.reference?.toString() == "Lgo6;->r(Z)V"
            } ?: throw PatchException("Could not locate inner Lgo6;->r(Z)V after Lce7;->n in Lhk2.a.")

        val gotoToControlsCloseIdx = (innerCloseIdx + 1..minOf(cameraInsns.lastIndex, innerCloseIdx + 8))
            .firstOrNull { idx ->
                val op = cameraInsns[idx].opcode
                op == Opcode.GOTO || op == Opcode.GOTO_16 || op == Opcode.GOTO_32
            } ?: throw PatchException("Could not locate controls-group exit goto after Lce7;->n in Lhk2.a.")

        val cameraCodeUnits = IntArray(cameraInsns.size)
        var camOffset = 0
        for (i in cameraInsns.indices) {
            cameraCodeUnits[i] = camOffset
            camOffset += cameraInsns[i].codeUnits
        }
        val gotoTargetOffset = cameraCodeUnits[gotoToControlsCloseIdx] +
                (cameraInsns[gotoToControlsCloseIdx] as OffsetInstruction).codeOffset
        val gotoTargetIdx = cameraCodeUnits.indexOfFirst { it == gotoTargetOffset }
        if (gotoTargetIdx < 0) {
            throw PatchException("Controls-group exit goto target could not be resolved in Lhk2.a.")
        }
        val controlsCloseIdx = (gotoTargetIdx..minOf(cameraInsns.lastIndex, gotoTargetIdx + 6))
            .firstOrNull { idx ->
                cameraInsns[idx].opcode == Opcode.INVOKE_VIRTUAL &&
                        (cameraInsns[idx] as? ReferenceInstruction)?.reference?.toString() == "Lgo6;->r(Z)V"
            } ?: throw PatchException("Controls-group exit goto in Lhk2.a did not reach Lgo6;->r(Z)V.")

        val cameraComposerReg = (cameraInsns[controlsCloseIdx] as FiveRegisterInstruction).registerC
        val innerComposerReg = (cameraInsns[innerCloseIdx] as FiveRegisterInstruction).registerC
        if (cameraComposerReg != innerComposerReg || cameraComposerReg > 15 || captureUiReg > 15) {
            throw PatchException(
                "Unexpected live registers in Lhk2.a controls group: composer=v$cameraComposerReg/v$innerComposerReg, captureUi=v$captureUiReg."
            )
        }
        cameraMethod.addInstruction(
            gotoToControlsCloseIdx,
            "invoke-static {v$cameraComposerReg, v$captureUiReg}, $QUICK_ACTION_PILL->composeViewfinderPill(Ljava/lang/Object;Ljava/lang/Object;)V"
        )

        // 5. Hook B — Native Compose History Quick-Action Pill inside Lao7.a's BoxWithConstraints.
        //    Located structurally at the last `Lnp1;->a(Lu3a;Lot;)Lu3a;` right before the bottom
        //    dock (`Lv94;->t`) & snackbar (`Lkh2;->i`), where Composer (`Lgo6`), BoxWithConstraintsScope
        //    (`Lnp1`), and `this` (`Lao7`) are all live in 4-bit registers (`<= 15`).
        val updatedViewerInsns = viewerMethod.instructions.toList()
        val snackbarIdx = updatedViewerInsns.indices.lastOrNull { idx ->
            val insn = updatedViewerInsns[idx]
            (insn.opcode == Opcode.INVOKE_STATIC || insn.opcode == Opcode.INVOKE_STATIC_RANGE) &&
                    (insn as? ReferenceInstruction)?.reference?.toString()?.startsWith("Lkh2;->i(") == true
        } ?: throw PatchException("Could not locate snackbar Lkh2;->i call in Lao7.a.")

        val bottomDockIdx = (0 until snackbarIdx).lastOrNull { idx ->
            val insn = updatedViewerInsns[idx]
            (insn.opcode == Opcode.INVOKE_STATIC || insn.opcode == Opcode.INVOKE_STATIC_RANGE) &&
                    (insn as? ReferenceInstruction)?.reference?.toString()?.startsWith("Lv94;->t(") == true
        } ?: throw PatchException("Could not locate bottom dock Lv94;->t call in Lao7.a.")

        val lastBoxAlignIdx = (0 until bottomDockIdx).lastOrNull { idx ->
            val insn = updatedViewerInsns[idx]
            insn.opcode == Opcode.INVOKE_VIRTUAL &&
                    (insn as? ReferenceInstruction)?.reference?.toString() == "Lnp1;->a(Lu3a;Lot;)Lu3a;"
        } ?: throw PatchException("Could not locate final Lnp1;->a call before Lv94;->t in Lao7.a.")

        val headerCallIdx = (maxOf(0, lastBoxAlignIdx - 12) until lastBoxAlignIdx).lastOrNull { idx ->
            val insn = updatedViewerInsns[idx]
            insn.opcode == Opcode.INVOKE_STATIC_RANGE &&
                    (insn as? ReferenceInstruction)?.reference?.toString()?.startsWith("Lv94;->r(") == true
        } ?: throw PatchException("Could not locate preceding Lv94;->r call before Lnp1;->a in Lao7.a.")

        val boxScopeReg = (updatedViewerInsns[lastBoxAlignIdx] as FiveRegisterInstruction).registerC

        val composerAfterIdx = (lastBoxAlignIdx + 1 until bottomDockIdx).firstOrNull { idx ->
            val insn = updatedViewerInsns[idx]
            insn.opcode == Opcode.INVOKE_VIRTUAL &&
                    (insn as? ReferenceInstruction)?.reference?.toString()?.startsWith("Lgo6;->") == true
        } ?: throw PatchException("Could not locate Lgo6 composer use after Lnp1;->a in Lao7.a.")
        val historyComposerReg = (updatedViewerInsns[composerAfterIdx] as FiveRegisterInstruction).registerC

        // Confirm historyComposerReg was restored from Lv94;->r's Lgo6 argument (arg index 7).
        val headerComposerSrcReg = (updatedViewerInsns[headerCallIdx] as RegisterRangeInstruction).startRegister + 7
        val composerRestored = (headerCallIdx + 1 until lastBoxAlignIdx).any { idx ->
            val insn = updatedViewerInsns[idx]
            (insn.opcode == Opcode.MOVE_OBJECT || insn.opcode == Opcode.MOVE_OBJECT_FROM16) &&
                    (insn as? TwoRegisterInstruction)?.registerA == historyComposerReg &&
                    (insn as? TwoRegisterInstruction)?.registerB == headerComposerSrcReg
        }
        if (!composerRestored) {
            throw PatchException(
                "Could not confirm live Lgo6 register v$historyComposerReg between Lv94;->r and Lnp1;->a in Lao7.a."
            )
        }

        val ao7AfterIdx = (lastBoxAlignIdx + 1 until bottomDockIdx).firstOrNull { idx ->
            val insn = updatedViewerInsns[idx]
            insn.opcode == Opcode.IGET_OBJECT &&
                    (insn as? ReferenceInstruction)?.reference?.toString()?.startsWith("Lao7;->") == true
        } ?: throw PatchException("Could not locate Lao7 field read after Lnp1;->a in Lao7.a.")
        val ao7Reg = (updatedViewerInsns[ao7AfterIdx] as TwoRegisterInstruction).registerB

        val ao7BeforeConfirmed = (maxOf(0, headerCallIdx - 30) until headerCallIdx).any { idx ->
            val insn = updatedViewerInsns[idx]
            insn.opcode == Opcode.IGET_OBJECT &&
                    (insn as? ReferenceInstruction)?.reference?.toString()?.startsWith("Lao7;->") == true &&
                    (insn as? TwoRegisterInstruction)?.registerB == ao7Reg
        }
        if (!ao7BeforeConfirmed || historyComposerReg > 15 || boxScopeReg > 15 || ao7Reg > 15) {
            throw PatchException(
                "Unexpected live registers in Lao7.a: composer=v$historyComposerReg, boxScope=v$boxScopeReg, ao7=v$ao7Reg."
            )
        }

        viewerMethod.addInstruction(
            lastBoxAlignIdx,
            "invoke-static {v$historyComposerReg, v$boxScopeReg, v$ao7Reg}, $QUICK_ACTION_PILL->composeHistoryPill(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V"
        )

        // 6. Hook 6 — Reactive vertical History feed filtering in Lza8.k.
        //    Includes `LocketComposeBridge.observeHistoryTick()` via `Lgo6.e(I)Z` (`changed(Int)`)
        //    in `remember(eq7.a, eq7.c) { Lgy5.I(eq7) }` so toggling Bookmark/Search/Clear rebuilds
        //    `Lhq7` immediately (downstream interstitial/ad remembers auto-rerun since `Lhq7` uses
        //    reference identity equality).
        val historyScreenMethod = LocketHistoryScreenFingerprint.matchSingle().method
        val screenInsns = historyScreenMethod.instructions.toList()
        val gy5CallIdx = screenInsns.indexOfFirst { insn ->
            (insn.opcode == Opcode.INVOKE_STATIC || insn.opcode == Opcode.INVOKE_STATIC_RANGE) &&
                    (insn as? ReferenceInstruction)?.reference?.toString() == "Lgy5;->I(Leq7;)Lhq7;"
        }
        if (gy5CallIdx < 0) {
            throw PatchException("Could not locate Lgy5;->I(Leq7;)Lhq7; in Lza8.k.")
        }
        val feedRememberSlotIdx = (maxOf(0, gy5CallIdx - 12) until gy5CallIdx).lastOrNull { idx ->
            screenInsns[idx].opcode == Opcode.INVOKE_VIRTUAL &&
                    (screenInsns[idx] as? ReferenceInstruction)?.reference?.toString() == "Lgo6;->T()Ljava/lang/Object;"
        } ?: throw PatchException("Could not locate Lgo6;->T() before Lgy5;->I in Lza8.k.")

        val feedOrIdx = feedRememberSlotIdx - 1
        val feedOrInsn = screenInsns.getOrNull(feedOrIdx)
        val feedChangedReg = when (feedOrInsn?.opcode) {
            Opcode.OR_INT_2ADDR -> (feedOrInsn as TwoRegisterInstruction).registerA
            Opcode.OR_INT -> (feedOrInsn as ThreeRegisterInstruction).registerA
            else -> throw PatchException("Expected OR_INT(_2ADDR) before Lgo6;->T() in Lza8.k, found ${feedOrInsn?.opcode}.")
        }
        val feedMoveResultInsn = screenInsns.getOrNull(feedRememberSlotIdx + 1)
        if (feedMoveResultInsn?.opcode != Opcode.MOVE_RESULT_OBJECT) {
            throw PatchException("Expected move-result-object after Lgo6;->T() in Lza8.k.")
        }
        val feedScratchReg = (feedMoveResultInsn as OneRegisterInstruction).registerA
        val feedComposerReg = (screenInsns[feedRememberSlotIdx] as FiveRegisterInstruction).registerC
        if (feedComposerReg > 15 || feedChangedReg > 15 || feedScratchReg > 15 ||
            setOf(feedComposerReg, feedChangedReg, feedScratchReg).size != 3
        ) {
            throw PatchException(
                "Unexpected live registers in Lza8.k remember site: composer=v$feedComposerReg, changed=v$feedChangedReg, scratch=v$feedScratchReg."
            )
        }
        historyScreenMethod.addInstructions(
            feedRememberSlotIdx,
            """
                invoke-static {}, $COMPOSE_BRIDGE->observeHistoryTick()I
                move-result v$feedScratchReg
                invoke-virtual {v$feedComposerReg, v$feedScratchReg}, Lgo6;->e(I)Z
                move-result v$feedScratchReg
                or-int/2addr v$feedChangedReg, v$feedScratchReg
            """.trimIndent()
        )

        // 7. Hook 7 — Reactive 3-column History Grid filtering in Lun6.a.
        //    Includes `LocketComposeBridge.observeHistoryTick()` via `Lgo6.e(I)Z` in `Lvn6`'s
        //    `remember(...)` invalidation flag so grid items re-filter immediately on filter change.
        val gridHostMethod = LocketHistoryGridHostFingerprint.matchSingle().method
        val gridHostInsns = gridHostMethod.instructions.toList()
        val vn6InitIdx = gridHostInsns.indexOfFirst { insn ->
            (insn.opcode == Opcode.INVOKE_DIRECT || insn.opcode == Opcode.INVOKE_DIRECT_RANGE) &&
                    (insn as? ReferenceInstruction)?.reference?.toString()?.startsWith("Lvn6;-><init>(") == true
        }
        if (vn6InitIdx < 0) {
            throw PatchException("Could not locate Lvn6;-><init> in Lun6.a.")
        }
        val gridRememberSlotIdx = (maxOf(0, vn6InitIdx - 20) until vn6InitIdx).lastOrNull { idx ->
            gridHostInsns[idx].opcode == Opcode.INVOKE_VIRTUAL &&
                    (gridHostInsns[idx] as? ReferenceInstruction)?.reference?.toString() == "Lgo6;->T()Ljava/lang/Object;"
        } ?: throw PatchException("Could not locate Lgo6;->T() before Lvn6;-><init> in Lun6.a.")

        val gridMoveResultInsn = gridHostInsns.getOrNull(gridRememberSlotIdx + 1)
        if (gridMoveResultInsn?.opcode != Opcode.MOVE_RESULT_OBJECT) {
            throw PatchException("Expected move-result-object after Lgo6;->T() in Lun6.a.")
        }
        val gridScratchReg = (gridMoveResultInsn as OneRegisterInstruction).registerA
        val gridBranchInsn = gridHostInsns.getOrNull(gridRememberSlotIdx + 2)
        if (gridBranchInsn?.opcode != Opcode.IF_NEZ) {
            throw PatchException("Expected if-nez after Lgo6;->T() move-result-object in Lun6.a, found ${gridBranchInsn?.opcode}.")
        }
        val gridChangedReg = (gridBranchInsn as OneRegisterInstruction).registerA
        val gridComposerReg = (gridHostInsns[gridRememberSlotIdx] as FiveRegisterInstruction).registerC
        if (gridComposerReg > 15 || gridChangedReg > 15 || gridScratchReg > 15 ||
            setOf(gridComposerReg, gridChangedReg, gridScratchReg).size != 3
        ) {
            throw PatchException(
                "Unexpected live registers in Lun6.a remember site: composer=v$gridComposerReg, changed=v$gridChangedReg, scratch=v$gridScratchReg."
            )
        }
        gridHostMethod.addInstructions(
            gridRememberSlotIdx,
            """
                invoke-static {}, $COMPOSE_BRIDGE->observeHistoryTick()I
                move-result v$gridScratchReg
                invoke-virtual {v$gridComposerReg, v$gridScratchReg}, Lgo6;->e(I)Z
                move-result v$gridScratchReg
                or-int/2addr v$gridChangedReg, v$gridScratchReg
            """.trimIndent()
        )

        // 8. Hook 8 — Native Compose empty-filter gate inside Lao7.a's `hq7.a.isEmpty()` branch.
        //    Placed right before `iget-boolean v7, v1, Leq7;->d:Z` so when a Bookmark/Search filter
        //    is active, BOTH stock `"Send your first Locket"` AND the `eq7.e` empty-group void
        //    (`0x954faf73`) are bypassed cleanly while preserving exact Compose `h0`/`r` group
        //    balance and jumping to the post-pager merge preamble (`+0213`) so the header, pill,
        //    and bottom dock still render.
        val emptyViewerInsns = viewerMethod.instructions.toList()
        val emptyLoadingReadIdx = emptyViewerInsns.indexOfFirst { insn ->
            insn.opcode == Opcode.IGET_BOOLEAN &&
                    (insn as? ReferenceInstruction)?.reference?.toString() == "Leq7;->d:Z"
        }
        if (emptyLoadingReadIdx <= 0) {
            throw PatchException("Could not locate Leq7;->d:Z read in Lao7.a empty branch.")
        }
        val emptyFalseConstInsn = emptyViewerInsns[emptyLoadingReadIdx - 1]
        if (emptyFalseConstInsn.opcode != Opcode.CONST_4 ||
            (emptyFalseConstInsn as NarrowLiteralInstruction).narrowLiteral != 0
        ) {
            throw PatchException("Expected const/4 0x0 immediately before Leq7;->d:Z in Lao7.a.")
        }
        val emptyFalseReg = (emptyFalseConstInsn as OneRegisterInstruction).registerA
        val emptyScratchReg = (emptyViewerInsns[emptyLoadingReadIdx] as TwoRegisterInstruction).registerA

        val pagerCallIdx = (0 until emptyLoadingReadIdx).lastOrNull { idx ->
            val insn = emptyViewerInsns[idx]
            (insn.opcode == Opcode.INVOKE_STATIC || insn.opcode == Opcode.INVOKE_STATIC_RANGE) &&
                    (insn as? ReferenceInstruction)?.reference?.toString()?.startsWith("Lju7;->f(") == true
        } ?: throw PatchException("Could not locate VerticalPager Lju7;->f call before Leq7;->d:Z in Lao7.a.")

        val pagerCloseIdx = (pagerCallIdx + 1..minOf(emptyLoadingReadIdx - 1, pagerCallIdx + 6)).firstOrNull { idx ->
            emptyViewerInsns[idx].opcode == Opcode.INVOKE_VIRTUAL &&
                    (emptyViewerInsns[idx] as? ReferenceInstruction)?.reference?.toString() == "Lgo6;->r(Z)V"
        } ?: throw PatchException("Could not locate Lgo6;->r(Z)V closing pager group in Lao7.a.")

        val pagerCloseInsn = emptyViewerInsns[pagerCloseIdx] as FiveRegisterInstruction
        val emptyComposerReg = pagerCloseInsn.registerC
        if (pagerCloseInsn.registerD != emptyFalseReg) {
            throw PatchException(
                "Mismatched false register closing pager group in Lao7.a: expected v$emptyFalseReg, found v${pagerCloseInsn.registerD}."
            )
        }
        val firstEmptyGroupIdx = (emptyLoadingReadIdx + 1..minOf(emptyViewerInsns.lastIndex, emptyLoadingReadIdx + 8))
            .firstOrNull { idx ->
                emptyViewerInsns[idx].opcode == Opcode.INVOKE_VIRTUAL &&
                        (emptyViewerInsns[idx] as? ReferenceInstruction)?.reference?.toString() == "Lgo6;->h0(I)V"
            } ?: throw PatchException("Could not locate Lgo6;->h0(I)V after Leq7;->d:Z in Lao7.a.")
        if ((emptyViewerInsns[firstEmptyGroupIdx] as FiveRegisterInstruction).registerC != emptyComposerReg) {
            throw PatchException("Composer register mismatch across Lao7.a empty branch.")
        }

        val postEmptyMergeIdx = pagerCloseIdx + 1
        val mergeGotoPresent = (postEmptyMergeIdx..minOf(emptyLoadingReadIdx - 1, postEmptyMergeIdx + 10)).any { idx ->
            val op = emptyViewerInsns[idx].opcode
            op == Opcode.GOTO || op == Opcode.GOTO_16 || op == Opcode.GOTO_32
        }
        if (!mergeGotoPresent) {
            throw PatchException("Could not confirm post-empty merge goto after Lju7;->f in Lao7.a.")
        }

        val boxScopeCastIdx = (0 until emptyLoadingReadIdx).firstOrNull { idx ->
            emptyViewerInsns[idx].opcode == Opcode.CHECK_CAST &&
                    (emptyViewerInsns[idx] as? ReferenceInstruction)?.reference?.toString() == "Lnp1;"
        } ?: throw PatchException("Could not locate Lnp1 check-cast in Lao7.a.")
        val emptyBoxScopeReg = (emptyViewerInsns[boxScopeCastIdx] as OneRegisterInstruction).registerA

        val emptyAlignIdx = (emptyLoadingReadIdx + 1..minOf(emptyViewerInsns.lastIndex, emptyLoadingReadIdx + 40))
            .firstOrNull { idx ->
                emptyViewerInsns[idx].opcode == Opcode.INVOKE_VIRTUAL &&
                        (emptyViewerInsns[idx] as? ReferenceInstruction)?.reference?.toString() == "Lnp1;->a(Lu3a;Lot;)Lu3a;"
            } ?: throw PatchException("Could not confirm live Lnp1 boxScope after Leq7;->d:Z in Lao7.a.")
        if ((emptyViewerInsns[emptyAlignIdx] as FiveRegisterInstruction).registerC != emptyBoxScopeReg) {
            throw PatchException(
                "BoxScope register mismatch in Lao7.a empty branch: cast=v$emptyBoxScopeReg, align=v${(emptyViewerInsns[emptyAlignIdx] as FiveRegisterInstruction).registerC}."
            )
        }

        if (emptyComposerReg > 15 || emptyBoxScopeReg > 15 || emptyFalseReg > 15 || emptyScratchReg > 15 ||
            setOf(emptyComposerReg, emptyBoxScopeReg, emptyFalseReg, emptyScratchReg).size != 4
        ) {
            throw PatchException(
                "Unexpected live registers in Lao7.a empty-filter gate: composer=v$emptyComposerReg, boxScope=v$emptyBoxScopeReg, false=v$emptyFalseReg, scratch=v$emptyScratchReg."
            )
        }

        val postEmptyMergeTarget = viewerMethod.getInstruction(postEmptyMergeIdx)
        val stockEmptyTarget = viewerMethod.getInstruction(emptyLoadingReadIdx)
        viewerMethod.addInstructionsWithLabels(
            emptyLoadingReadIdx,
            """
                invoke-static {}, $HISTORY_BRIDGE->isHistoryFilterActive()Z
                move-result v$emptyScratchReg
                if-eqz v$emptyScratchReg, :stock_empty_state
                const v$emptyScratchReg, 0x${HISTORY_EMPTY_STATE_GROUP_KEY.toString(16)}
                invoke-virtual {v$emptyComposerReg, v$emptyScratchReg}, Lgo6;->h0(I)V
                invoke-static {v$emptyComposerReg, v$emptyBoxScopeReg}, $QUICK_ACTION_PILL->composeHistoryEmptyState(Ljava/lang/Object;Ljava/lang/Object;)V
                invoke-virtual {v$emptyComposerReg, v$emptyFalseReg}, Lgo6;->r(Z)V
                goto/16 :post_empty_merge
            """.trimIndent(),
            ExternalLabel("stock_empty_state", stockEmptyTarget),
            ExternalLabel("post_empty_merge", postEmptyMergeTarget)
        )
    }
}
