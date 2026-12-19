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
// Camera zoom picker driven natively through Locket's stock Compose Lhb2;.a zoom button.

package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import me.toidicakhia.patches.locket.LocketCameraLayoutFingerprint
import me.toidicakhia.patches.locket.LocketCameraStateInitFingerprint
import me.toidicakhia.patches.locket.LocketCategories
import me.toidicakhia.patches.locket.LocketZoomButtonFingerprint
import me.toidicakhia.patches.locket.locketCameraControlsPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val ZOOM_PICKER =
    "Lme/toidicakhia/extension/locket/camera/LocketZoomPicker;"
private const val CAMERA_CONTROLS =
    "Lme/toidicakhia/extension/locket/camera/LocketCameraControls;"

@Suppress("unused")
val locketZoomPickerPatch = bytecodePatch(
    name = "Camera zoom picker",
    description = "Shows Locket's native Compose camera zoom button on every device. Tapping it " +
        "cycles through 0.5x, 1x, 2x, 3x and 5x (limited to the zoom range your camera reports), " +
        "wrapping back to the first ratio after the highest; pinch-to-zoom still works continuously.",
    default = true,
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CAMERA)
    dependsOn(locketCameraZoomClampPatch, locketCameraControlsPatch)
    extendWith("extensions/extension.mpe")

    execute {
        // 1. Widen stock zoom button visibility predicate in Lxk2;.a so Lhb2;.a renders even on
        //    single-lens devices (minZoom == 1.0f), inserting at `new-instance ..., Lbl2;` after
        //    the `0983` branch merge where zero branches target the insertion index.
        val layoutMethod = LocketCameraLayoutFingerprint.matchSingle().method
        val layoutInsns = layoutMethod.instructions.toList()
        val zoomFieldMatches = layoutInsns.indices.filter { idx ->
            val insn = layoutInsns[idx]
            insn.opcode == Opcode.IGET_OBJECT &&
                (insn as? ReferenceInstruction)?.reference?.toString() == "Lwm2;->B:Lcb2;"
        }
        if (zoomFieldMatches.size != 1) {
            throw PatchException(
                "Expected one Lwm2;->B:Lcb2; read in Lxk2;.a, found ${zoomFieldMatches.size}.",
            )
        }
        val zoomReadIdx = zoomFieldMatches.single()
        val zoomReadInsn = layoutInsns[zoomReadIdx] as TwoRegisterInstruction
        val zoomShowReg = zoomReadInsn.registerA
        val captureUiReg = zoomReadInsn.registerB
        if (zoomShowReg !in 0..15 || captureUiReg !in 0..15) {
            throw PatchException(
                "Expected 4-bit registers for Lxk2;.a zoom visibility (show=v$zoomShowReg, ui=v$captureUiReg).",
            )
        }
        val topEndMergeIdx = (zoomReadIdx + 1..minOf(layoutInsns.lastIndex, zoomReadIdx + 20)).firstOrNull { idx ->
            val insn = layoutInsns[idx]
            insn.opcode == Opcode.SGET_OBJECT &&
                (insn as? ReferenceInstruction)?.reference?.toString() == "Llz3;->b:Lmi1;"
        } ?: throw PatchException("Could not locate TopEnd merge Llz3;->b:Lmi1; after Lwm2;->B in Lxk2;.a.")
        val bl2NewIdx = (topEndMergeIdx + 1..minOf(layoutInsns.lastIndex, topEndMergeIdx + 30)).firstOrNull { idx ->
            val insn = layoutInsns[idx]
            insn.opcode == Opcode.NEW_INSTANCE &&
                (insn as? ReferenceInstruction)?.reference?.toString() == "Lbl2;"
        } ?: throw PatchException("Could not locate new-instance Lbl2; after Llz3;->b in Lxk2;.a.")
        val clobbered = (topEndMergeIdx until bl2NewIdx).any { idx ->
            val insn = layoutInsns[idx]
            insn.opcode.setsRegister() &&
                ((insn as? OneRegisterInstruction)?.registerA == zoomShowReg ||
                    (insn as? OneRegisterInstruction)?.registerA == captureUiReg)
        }
        if (clobbered) {
            throw PatchException(
                "Zoom visibility register v$zoomShowReg or captureUi v$captureUiReg was clobbered before Lbl2; in Lxk2;.a.",
            )
        }
        layoutMethod.addInstructions(
            bl2NewIdx,
            """
                invoke-static {v$zoomShowReg, v$captureUiReg}, $ZOOM_PICKER->shouldShowNativeZoomButton(ZLjava/lang/Object;)Z
                move-result v$zoomShowReg
            """.trimIndent(),
        )

        // 2. Drive Locket's stock Compose zoom button (Lhb2;.a, regs=25, p0..p5 = v17..v22,
        //    v0..v16 dead at index 0) natively in-place rather than suppressing it.
        LocketZoomButtonFingerprint.matchSingle().method.apply {
            addInstructions(
                0,
                """
                    move-object/from16 v0, p0
                    move-object/from16 v1, p5
                    invoke-static {v1}, $CAMERA_CONTROLS->captureZoomToggleCallback(Ljava/lang/Object;)V
                    invoke-static {v0}, $CAMERA_CONTROLS->captureZoomFallback(Ljava/lang/Object;)V
                    invoke-static {v0}, $ZOOM_PICKER->resolveNativeZoomState(Ljava/lang/Object;)Ljava/lang/Object;
                    move-result-object v2
                    check-cast v2, Lcb2;
                    move-object/16 p0, v2
                    move/from16 v2, p1
                    invoke-static {v2}, $ZOOM_PICKER->resolveNativeIconMode(Z)Z
                    move-result v2
                    move/16 p1, v2
                    invoke-static {v1, v0}, $ZOOM_PICKER->wrapNativeZoomClick(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
                    move-result-object v1
                    check-cast v1, Lkotlin/jvm/functions/Function0;
                    move-object/16 p5, v1
                """.trimIndent(),
            )
        }

        // 3. Capture standaloneUltrawide (p10: Boolean?), ultrawideBound (p11: boolean),
        //    and zoom state fallback (p9: Lcb2).
        LocketCameraStateInitFingerprint.matchSingle().method.apply {
            addInstructions(
                0,
                """
                    invoke-static/range {p10 .. p11}, $CAMERA_CONTROLS->captureUltrawideState(Ljava/lang/Boolean;Z)V
                    invoke-static/range {p9 .. p9}, $CAMERA_CONTROLS->captureZoomFallback(Ljava/lang/Object;)V
                """.trimIndent(),
            )
        }
    }
}
