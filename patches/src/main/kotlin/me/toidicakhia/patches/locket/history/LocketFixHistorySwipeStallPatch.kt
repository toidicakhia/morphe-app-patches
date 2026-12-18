/*
 * Copyright (C) 2026 toidicakhia, RyuuseiAkira
 * SPDX-License-Identifier: GPL-3.0-or-later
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
// Fix History swipe stall caused by outer home VerticalPager overscroll lock.

package me.toidicakhia.patches.locket.history

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import me.toidicakhia.patches.locket.LocketCategories
import me.toidicakhia.patches.locket.LocketHomePagerContainerFingerprint
import me.toidicakhia.patches.locket.LocketHomePagerNestedScrollPreFlingFingerprint
import me.toidicakhia.patches.locket.LocketVerticalPagerHelperFingerprint
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val OVERSCROLL_FACTORY_REF = "Lm0b;->b(Lgo6;)Ll0b;"
private const val PAGER_FLING_BEHAVIOR_REF = "Lmt7;->x(Lz2b;Lr2b;Lgj5;Lgo6;II)Lpff;"
private const val DEFAULT_NESTED_SCROLL_REF = "Lmt7;->J(Lz2b;Lmxa;Lgo6;I)Lo34;"
private const val SNAPPY_SPRING_FACTORY_REF = "Lza8;->S()Lqse;"
private const val HOME_PAGER_NESTED_SCROLL_TYPE = "Lgu7;"
private const val HOME_PAGER_NESTED_SCROLL_INIT_REF = "Lgu7;-><init>(Lp34;Lpff;)V"

private const val DEFAULT_FLING_MASK = 0x1e
private const val CUSTOM_SPRING_FLING_MASK = 0x16
private const val NESTED_SCROLL_DEFAULT_BIT = 0x800
private const val STOCK_PRE_FLING_DEADZONE_BITS = 0x38d1b717 // 1e-4f
private const val PATCHED_PRE_FLING_DEADZONE_BITS = 0x3ca3d70a // 0.02f

@Suppress("unused")
val locketFixHistorySwipeStallPatch = bytecodePatch(
    name = "Fix history swipe stall",
    description = "Fixes rapid upward swipes in History stalling for several seconds by disabling " +
        "overscroll stretch on the outer Camera/History pager, tightening its settle spring, " +
        "and raising its nested-scroll pre-fling deadzone while preserving stretch overscroll " +
        "on the History feed itself.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.HISTORY)

    execute {
        // ---------------------------------------------------------------------
        // Hooks 1 & 2A: Lju7;->f (VerticalPager wrapper)
        //   Two callers exist in Locket 2.5.2:
        //     - "home-vertical-pager"  (Lqt7.f): p8 = Lgu7, (p15 & 0x800) == 0
        //     - "history-viewer-pager" (Lao7.a): p8 = null, (p15 & 0x800) != 0
        //   Applied bottom-to-top so Hook 1's insertion does not shift Hook 2A's index.
        // ---------------------------------------------------------------------
        val pagerMethod = LocketVerticalPagerHelperFingerprint.matchSingle().method
        val pagerInsns = pagerMethod.instructions.toList()

        // Locate Hook 1 site: `invoke-static {v3}, Lm0b;->b(Lgo6;)Ll0b;` + `move-result-object v13`.
        val overscrollCallIdx = pagerInsns.indices.firstOrNull { idx ->
            pagerInsns[idx].opcode == Opcode.INVOKE_STATIC &&
                (pagerInsns[idx] as? ReferenceInstruction)?.reference?.toString() == OVERSCROLL_FACTORY_REF
        } ?: throw PatchException("Could not locate $OVERSCROLL_FACTORY_REF in Lju7;->f.")

        val overscrollMoveInsn = pagerInsns.getOrNull(overscrollCallIdx + 1)
        if (overscrollMoveInsn == null || overscrollMoveInsn.opcode != Opcode.MOVE_RESULT_OBJECT) {
            throw PatchException("Expected move-result-object after $OVERSCROLL_FACTORY_REF in Lju7;->f.")
        }
        val overscrollReg = (overscrollMoveInsn as OneRegisterInstruction).registerA

        // Locate the preceding `Lwga;` resolution:
        //   and-int/lit16 v5, v7, 0x800
        //   if-eqz v5, :caller_supplied
        //   ... invoke-static ..., Lmt7;->J(...)Lo34; / move-result-object v5 ... goto :after
        //   :caller_supplied
        //   move-object v5, v14
        val defaultConnCallIdx = (0 until overscrollCallIdx).lastOrNull { idx ->
            pagerInsns[idx].opcode == Opcode.INVOKE_STATIC &&
                (pagerInsns[idx] as? ReferenceInstruction)?.reference?.toString() == DEFAULT_NESTED_SCROLL_REF
        } ?: throw PatchException("Could not locate $DEFAULT_NESTED_SCROLL_REF before overscroll in Lju7;->f.")

        val defaultConnMoveIdx = (defaultConnCallIdx + 1 until overscrollCallIdx).lastOrNull { idx ->
            pagerInsns[idx].opcode == Opcode.MOVE_OBJECT
        } ?: throw PatchException("Could not locate caller Lwga move-object in Lju7;->f.")
        val connMoveInsn = pagerInsns[defaultConnMoveIdx] as TwoRegisterInstruction
        val connReg = connMoveInsn.registerA
        val paramConnReg = connMoveInsn.registerB

        val defaultConnResultInsn = pagerInsns.getOrNull(defaultConnCallIdx + 1)
        if (defaultConnResultInsn?.opcode != Opcode.MOVE_RESULT_OBJECT ||
            (defaultConnResultInsn as OneRegisterInstruction).registerA != connReg
        ) {
            throw PatchException("Resolved Lwga register mismatch (expected v$connReg) in Lju7;->f.")
        }

        val defaultMaskTestIdx = (maxOf(0, defaultConnCallIdx - 8) until defaultConnCallIdx).lastOrNull { idx ->
            val insn = pagerInsns[idx]
            insn.opcode == Opcode.AND_INT_LIT16 &&
                (insn as? NarrowLiteralInstruction)?.narrowLiteral == NESTED_SCROLL_DEFAULT_BIT
        } ?: throw PatchException("Could not locate 0x800 default-mask test before $DEFAULT_NESTED_SCROLL_REF in Lju7;->f.")
        val defaultMaskReg = (pagerInsns[defaultMaskTestIdx] as TwoRegisterInstruction).registerB

        // Confirm defaultMaskReg (v7) is dead between `move-result-object v13` and its unconditional
        // overwrite (`move-object v7, v12` at @0104) with no intervening reads.
        val defaultMaskOverwriteIdx = (overscrollCallIdx + 2..minOf(pagerInsns.lastIndex, overscrollCallIdx + 10))
            .firstOrNull { idx ->
                val insn = pagerInsns[idx]
                insn.opcode == Opcode.MOVE_OBJECT &&
                    (insn as TwoRegisterInstruction).registerA == defaultMaskReg &&
                    insn.registerB != defaultMaskReg
            } ?: throw PatchException("Could not confirm dead scratch register v$defaultMaskReg after overscroll in Lju7;->f.")
        val defaultMaskReadBeforeOverwrite = (overscrollCallIdx + 2 until defaultMaskOverwriteIdx).any { idx ->
            referencesRegister(pagerInsns[idx], defaultMaskReg)
        }
        if (defaultMaskReadBeforeOverwrite) {
            throw PatchException("Register v$defaultMaskReg is unexpectedly read before overwrite in Lju7;->f.")
        }

        if (overscrollReg > 15 || connReg > 15 || paramConnReg > 15 || defaultMaskReg > 15 ||
            defaultMaskReg == connReg || defaultMaskReg == overscrollReg
        ) {
            throw PatchException(
                "Unexpected register layout for Hook 1 in Lju7;->f: " +
                    "overscroll=v$overscrollReg, conn=v$connReg, paramConn=v$paramConnReg, mask=v$defaultMaskReg."
            )
        }

        // Locate Hook 2A site: `invoke-static/range {v0..v5}, Lmt7;->x(...)Lpff;` before Hook 1.
        val pagerFlingCallIdx = (0 until defaultMaskTestIdx).lastOrNull { idx ->
            pagerInsns[idx].opcode == Opcode.INVOKE_STATIC_RANGE &&
                (pagerInsns[idx] as? ReferenceInstruction)?.reference?.toString() == PAGER_FLING_BEHAVIOR_REF
        } ?: throw PatchException("Could not locate $PAGER_FLING_BEHAVIOR_REF in Lju7;->f.")

        val pagerFlingRange = pagerInsns[pagerFlingCallIdx] as RegisterRangeInstruction
        if (pagerFlingRange.registerCount != 6) {
            throw PatchException("Expected 6 range registers for $PAGER_FLING_BEHAVIOR_REF in Lju7;->f.")
        }
        val pagerSpringArgReg = pagerFlingRange.startRegister + 2
        val pagerDefaultArgReg = pagerFlingRange.startRegister + 5

        val hasStockDefaultMaskInHelper = (maxOf(0, pagerFlingCallIdx - 8) until pagerFlingCallIdx).any { idx ->
            val insn = pagerInsns[idx]
            insn.opcode == Opcode.CONST_16 &&
                (insn as OneRegisterInstruction).registerA == pagerDefaultArgReg &&
                (insn as NarrowLiteralInstruction).narrowLiteral == DEFAULT_FLING_MASK
        }
        if (!hasStockDefaultMaskInHelper) {
            throw PatchException("Expected const/16 v$pagerDefaultArgReg, 0x1e before $PAGER_FLING_BEHAVIOR_REF in Lju7;->f.")
        }

        // Confirm dead scratch register v6 (copied from p14 `$changed` at entry, last read by
        // `and-int/lit8 v2, v6, 0x1` before defaults branch, unconditionally overwritten by
        // `move/from16 v6, v28` before `Lvj7;->d`).
        val changedBitTestIdx = (0 until pagerFlingCallIdx).lastOrNull { idx ->
            val insn = pagerInsns[idx]
            insn.opcode == Opcode.AND_INT_LIT8 &&
                (insn as NarrowLiteralInstruction).narrowLiteral == 1 &&
                (insn as TwoRegisterInstruction).registerB !in
                pagerFlingRange.startRegister until (pagerFlingRange.startRegister + pagerFlingRange.registerCount)
        } ?: throw PatchException("Could not locate dead changed-mask scratch register in Lju7;->f.")
        val flingScratchReg = (pagerInsns[changedBitTestIdx] as TwoRegisterInstruction).registerB

        val flingScratchOverwriteIdx = (pagerFlingCallIdx + 1..pagerInsns.lastIndex).firstOrNull { idx ->
            val insn = pagerInsns[idx]
            insn.opcode == Opcode.MOVE_FROM16 &&
                (insn as TwoRegisterInstruction).registerA == flingScratchReg &&
                insn.registerB != flingScratchReg
        } ?: throw PatchException("Could not confirm dead scratch register v$flingScratchReg overwrite in Lju7;->f.")
        val flingScratchUsedAfterTest = (changedBitTestIdx + 1 until flingScratchOverwriteIdx).any { idx ->
            referencesRegister(pagerInsns[idx], flingScratchReg)
        }
        if (flingScratchUsedAfterTest ||
            flingScratchReg > 15 ||
            flingScratchReg == defaultMaskReg ||
            flingScratchReg == paramConnReg ||
            flingScratchReg in pagerFlingRange.startRegister until (pagerFlingRange.startRegister + pagerFlingRange.registerCount)
        ) {
            throw PatchException(
                "Register v$flingScratchReg is not a safe dead scratch register for Hook 2A in Lju7;->f."
            )
        }

        // Apply Hook 1 (after `Lm0b;->b` + `move-result-object`, preserving Compose slot table).
        pagerMethod.addInstructions(
            overscrollCallIdx + 2,
            """
                instance-of v$defaultMaskReg, v$connReg, $HOME_PAGER_NESTED_SCROLL_TYPE
                if-eqz v$defaultMaskReg, :keep_overscroll
                const/4 v$overscrollReg, 0x0
                :keep_overscroll
                nop
            """.trimIndent()
        )

        // Apply Hook 2A (before `Lmt7;->x`, gated strictly on home-vertical-pager's Lgu7 + mask bit).
        pagerMethod.addInstructions(
            pagerFlingCallIdx,
            """
                and-int/lit16 v$flingScratchReg, v$defaultMaskReg, 0x800
                if-nez v$flingScratchReg, :keep_default_spring
                instance-of v$flingScratchReg, v$paramConnReg, $HOME_PAGER_NESTED_SCROLL_TYPE
                if-eqz v$flingScratchReg, :keep_default_spring
                invoke-static {}, $SNAPPY_SPRING_FACTORY_REF
                move-result-object v$pagerSpringArgReg
                const/16 v$pagerDefaultArgReg, 0x${CUSTOM_SPRING_FLING_MASK.toString(16)}
                :keep_default_spring
                nop
            """.trimIndent()
        )

        // ---------------------------------------------------------------------
        // Hook 2B: Lhu7;->c — Snappy settle spring Lza8;->S() for Lgu7's flingBehavior
        //   Lhu7;->c calls Lmt7;->x twice:
        //     1st (@03b5, defaultMask=0x1e): vertical pager flingBehavior passed to Lgu7.<init>
        //     2nd (@03cc, defaultMask=0x16): horizontal pager flingBehavior (already custom spring)
        //   Target ONLY the 0x1e call feeding Lgu7.<init>.
        // ---------------------------------------------------------------------
        val homeContainerMethod = LocketHomePagerContainerFingerprint.matchSingle().method
        val homeInsns = homeContainerMethod.instructions.toList()

        val homeVerticalFlingIdx = homeInsns.indices.firstOrNull { idx ->
            val insn = homeInsns[idx]
            if (insn.opcode != Opcode.INVOKE_STATIC_RANGE) return@firstOrNull false
            if ((insn as? ReferenceInstruction)?.reference?.toString() != PAGER_FLING_BEHAVIOR_REF) {
                return@firstOrNull false
            }
            val range = insn as RegisterRangeInstruction
            if (range.registerCount != 6) return@firstOrNull false
            val defaultReg = range.startRegister + 5
            val hasDefaultMask = (maxOf(0, idx - 16) until idx).any { prevIdx ->
                val prev = homeInsns[prevIdx]
                prev.opcode == Opcode.CONST_16 &&
                    (prev as OneRegisterInstruction).registerA == defaultReg &&
                    (prev as NarrowLiteralInstruction).narrowLiteral == DEFAULT_FLING_MASK
            }
            val feedsHomeNestedScroll = (idx + 1..minOf(homeInsns.lastIndex, idx + 40)).any { nextIdx ->
                homeInsns[nextIdx].opcode == Opcode.INVOKE_DIRECT &&
                    (homeInsns[nextIdx] as? ReferenceInstruction)?.reference?.toString() == HOME_PAGER_NESTED_SCROLL_INIT_REF
            }
            hasDefaultMask && feedsHomeNestedScroll
        } ?: throw PatchException("Could not locate vertical-pager $PAGER_FLING_BEHAVIOR_REF call in Lhu7;->c.")

        val homeFlingRange = homeInsns[homeVerticalFlingIdx] as RegisterRangeInstruction
        val homeSpringArgReg = homeFlingRange.startRegister + 2
        val homeDefaultArgReg = homeFlingRange.startRegister + 5

        // Verify homeSpringArgReg (v4) and homeDefaultArgReg (v7) are overwritten before any read
        // after Lmt7;->x (immediately reused to set up the horizontal pager's Lmt7;->x call).
        val homeSpringOverwrittenCleanly = isOverwrittenBeforeRead(
            homeInsns,
            homeVerticalFlingIdx + 1,
            minOf(homeInsns.lastIndex, homeVerticalFlingIdx + 12),
            homeSpringArgReg
        )
        val homeDefaultOverwrittenCleanly = isOverwrittenBeforeRead(
            homeInsns,
            homeVerticalFlingIdx + 1,
            minOf(homeInsns.lastIndex, homeVerticalFlingIdx + 12),
            homeDefaultArgReg
        )
        if (!homeSpringOverwrittenCleanly || !homeDefaultOverwrittenCleanly) {
            throw PatchException(
                "Could not confirm v$homeSpringArgReg / v$homeDefaultArgReg are dead after $PAGER_FLING_BEHAVIOR_REF in Lhu7;->c."
            )
        }

        homeContainerMethod.addInstructions(
            homeVerticalFlingIdx,
            """
                invoke-static {}, $SNAPPY_SPRING_FACTORY_REF
                move-result-object v$homeSpringArgReg
                const/16 v$homeDefaultArgReg, 0x${CUSTOM_SPRING_FLING_MASK.toString(16)}
            """.trimIndent()
        )

        // ---------------------------------------------------------------------
        // Hook 3: Lgu7;->T (onPreFling) — Raise residual deadzone 1e-4f -> 0.02f
        // ---------------------------------------------------------------------
        val preFlingMethod = LocketHomePagerNestedScrollPreFlingFingerprint.matchSingle().method
        val preFlingInsns = preFlingMethod.instructions.toList()

        val deadzoneIdx = preFlingInsns.indices.firstOrNull { idx ->
            val insn = preFlingInsns[idx]
            insn.opcode == Opcode.CONST &&
                (insn as NarrowLiteralInstruction).narrowLiteral == STOCK_PRE_FLING_DEADZONE_BITS &&
                preFlingInsns.getOrNull(idx + 1)?.opcode == Opcode.CMPG_FLOAT
        } ?: throw PatchException(
            "Could not locate 1e-4f (0x38d1b717) deadzone constant before cmpg-float in Lgu7;->T."
        )
        val deadzoneReg = (preFlingInsns[deadzoneIdx] as OneRegisterInstruction).registerA

        preFlingMethod.replaceInstruction(
            deadzoneIdx,
            "const v$deadzoneReg, 0x${PATCHED_PRE_FLING_DEADZONE_BITS.toString(16)}"
        )
    }
}

private fun referencesRegister(insn: com.android.tools.smali.dexlib2.iface.instruction.Instruction, reg: Int): Boolean {
    if (insn is OneRegisterInstruction && insn.registerA == reg) return true
    if (insn is TwoRegisterInstruction && insn.registerB == reg) return true
    if (insn is com.android.tools.smali.dexlib2.iface.instruction.ThreeRegisterInstruction && insn.registerC == reg) {
        return true
    }
    if (insn is com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction) {
        val count = insn.registerCount
        val regs = intArrayOf(insn.registerC, insn.registerD, insn.registerE, insn.registerF, insn.registerG)
        for (i in 0 until count) {
            if (regs[i] == reg) return true
        }
    }
    if (insn is RegisterRangeInstruction) {
        if (reg in insn.startRegister until (insn.startRegister + insn.registerCount)) return true
    }
    return false
}

private fun isOverwrittenBeforeRead(
    insns: List<com.android.tools.smali.dexlib2.iface.instruction.Instruction>,
    startIdx: Int,
    endIdx: Int,
    reg: Int
): Boolean {
    for (idx in startIdx..endIdx) {
        val insn = insns[idx]
        if (insn is com.android.tools.smali.dexlib2.iface.instruction.OffsetInstruction) return false
        val isTwoAddr = insn.opcode.name.endsWith("/2addr")
        val writesA = insn.opcode.setsRegister() && !isTwoAddr && insn is OneRegisterInstruction && insn.registerA == reg
        val readsReg = when {
            isTwoAddr && insn is OneRegisterInstruction && insn.registerA == reg -> true
            insn is TwoRegisterInstruction && insn.registerB == reg -> true
            insn is com.android.tools.smali.dexlib2.iface.instruction.ThreeRegisterInstruction && insn.registerC == reg -> true
            insn is com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction -> {
                val regs = intArrayOf(insn.registerC, insn.registerD, insn.registerE, insn.registerF, insn.registerG)
                (0 until insn.registerCount).any { regs[it] == reg }
            }
            insn is RegisterRangeInstruction -> reg in insn.startRegister until (insn.startRegister + insn.registerCount)
            !insn.opcode.setsRegister() && insn is OneRegisterInstruction && insn.registerA == reg -> true
            else -> false
        }
        if (readsReg) return false
        if (writesA) return true
    }
    return false
}
