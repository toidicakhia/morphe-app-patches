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
// Ghost mode for chat.

package me.toidicakhia.patches.locket.privacy

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import me.toidicakhia.patches.locket.LocketCategories
import me.toidicakhia.patches.locket.LocketChatMarkAsReadAutoFingerprint
import me.toidicakhia.patches.locket.LocketChatViewModelClearedFingerprint
import me.toidicakhia.patches.locket.LocketChatViewModelInitFingerprint
import me.toidicakhia.patches.locket.LocketGroupMarkAsReadFingerprint
import me.toidicakhia.patches.locket.LocketMainActivityOnCreateFingerprint
import me.toidicakhia.patches.locket.LocketMainApplicationOnCreateFingerprint
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.locket.locketCameraControlsPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"
private const val GHOST_MODE = "Lme/toidicakhia/extension/locket/privacy/LocketGhostMode;"

@Suppress("unused")
val locketPrivacyGhostChatPatch = bytecodePatch(
    name = "Ghost mode for chat",
    description = "Stops Locket from telling the other person that you read their chat " +
            "messages, with a live manual Mark-as-Read eye button in the Chat header. " +
            "Off by default; enable it in Locket Extra. Takes effect immediately.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.PRIVACY)
    dependsOn(locketExtraMenuPatch)
    dependsOn(locketCameraControlsPatch)
    extendWith("extensions/extension.mpe")

    execute {
        // 🐉 privacy-ghost-chat-b11c7f
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(0, "invoke-static {p0}, $SETTINGS->init(Landroid/content/Context;)V")
            addInstruction(1, "invoke-static {}, $SETTINGS->markGhostChatPatchApplied()V")
        }

        // Install the floating Chat header Mark-as-Read eye button in MainActivity.onCreate.
        // MainActivity.onCreate has .locals 16 (p0=v16), so range-form invoke is required.
        LocketMainActivityOnCreateFingerprint.matchSingle().method.apply {
            val retIdx = instructions.indexOfLast { it.opcode == Opcode.RETURN_VOID }
            if (retIdx < 0) {
                throw PatchException("Could not locate return-void in MainActivity.onCreate.")
            }
            addInstruction(
                retIdx,
                "invoke-static/range {p0 .. p0}, $GHOST_MODE->install(Landroid/app/Activity;)V"
            )
        }

        // Capture active Lr77 ChatViewModel on construction and clear it on ViewModel.onCleared (Lr77.d).
        val chatInit = LocketChatViewModelInitFingerprint.matchSingle().method
        val chatInitRet = chatInit.instructions.indexOfLast { it.opcode == Opcode.RETURN_VOID }
        if (chatInitRet < 0) {
            throw PatchException("Could not locate return-void in Lr77.<init>.")
        }
        chatInit.addInstruction(
            chatInitRet,
            "invoke-static/range {p0 .. p0}, $GHOST_MODE->captureActiveChat(Ljava/lang/Object;)V"
        )

        val chatCleared = LocketChatViewModelClearedFingerprint.matchSingle().method
        chatCleared.addInstruction(
            0,
            "invoke-static/range {p0 .. p0}, $GHOST_MODE->clearActiveChat(Ljava/lang/Object;)V"
        )

        // Capture active Lr77 + latest message timestamp inside Ldg0.invokeSuspend (tag 3)
        // right before Lvy3.W(Lr77) -> Lm77.<init>(Lr77;JLpl3;B)V.
        val autoReadMethod = LocketChatMarkAsReadAutoFingerprint.matchSingle().method
        val autoBody = autoReadMethod.instructions.toList()
        val lm77InitIdx = autoBody.indexOfFirst { insn ->
            insn.opcode == Opcode.INVOKE_DIRECT_RANGE &&
                    (insn as? ReferenceInstruction)?.reference?.toString() == "Lm77;-><init>(Lr77;JLpl3;B)V"
        }
        if (lm77InitIdx < 0) {
            throw PatchException("Could not locate Lm77.<init> in Ldg0.invokeSuspend.")
        }
        val lm77Range = autoBody[lm77InitIdx] as RegisterRangeInstruction
        val vmReg = lm77Range.startRegister + 1
        val tsHiReg = vmReg + 2

        val scopeIdx = (lm77InitIdx - 1 downTo 0).firstOrNull { idx ->
            autoBody[idx].opcode == Opcode.INVOKE_STATIC &&
                    (autoBody[idx] as? ReferenceInstruction)?.reference?.toString() == "Lvy3;->W(Lwjg;)Ll13;"
        } ?: throw PatchException("Could not locate Lvy3.W(Lwjg) before Lm77.<init> in Ldg0.invokeSuspend.")
        val scopeVmReg = (autoBody[scopeIdx] as FiveRegisterInstruction).registerC
        if (scopeVmReg != vmReg) {
            throw PatchException(
                "Register mismatch in Ldg0.invokeSuspend: Lvy3.W uses v$scopeVmReg, Lm77.<init> uses v$vmReg."
            )
        }
        autoReadMethod.addInstruction(
            scopeIdx,
            "invoke-static/range {v$vmReg .. v$tsHiReg}, $GHOST_MODE->captureActiveChat(Ljava/lang/Object;J)V"
        )

        // Guard Lwc.d(String, long, Lpl3;) using conversationId (registerD of Lpa.<init>)
        // and atomic one-shot token consumption.
        val method = LocketGroupMarkAsReadFingerprint.matchSingle().method
        val body = method.instructions.toList()
        val insertions = body.indices.filter { index ->
            body[index].opcode == Opcode.NEW_INSTANCE &&
                    (body[index] as? ReferenceInstruction)?.reference?.toString() == "Lpa;"
        }
        if (insertions.isEmpty()) {
            throw PatchException("Could not locate the markAsRead command sites.")
        }
        for (index in insertions.sortedDescending()) {
            val scratch = (body[index] as OneRegisterInstruction).registerA
            val initInsn = body.getOrNull(index + 1) as? FiveRegisterInstruction
            val initRef = (initInsn as? ReferenceInstruction)?.reference?.toString()
            if (initInsn == null || initRef != "Lpa;-><init>(Ljava/lang/String;J)V") {
                throw PatchException("Could not locate Lpa.<init>(String, J)V after new-instance Lpa; at index $index.")
            }
            val convIdReg = initInsn.registerD
            method.addInstructions(
                index,
                """
                    invoke-static/range {v$convIdReg .. v$convIdReg}, $GHOST_MODE->shouldBlockMarkChatRead(Ljava/lang/String;)Z
                    move-result v$scratch
                    if-eqz v$scratch, :send
                    sget-object v$scratch, Lfz6;->a:Lfz6;
                    return-object v$scratch
                    :send
                    nop
                """.trimIndent()
            )
        }
    }
}
