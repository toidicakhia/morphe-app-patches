/*
 * Copyright (C) 2026 toidicakhia
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package me.toidicakhia.patches.locket.chat

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.BuilderOffsetInstruction
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class LocketGroupUnsendPatchTest {
    @Test
    fun `adds the hidden group unsend action on both action list paths`() {
        val method = groupMethod(86)
        method.hookGroupUnsendAction()

        val body = method.instructions.toList()
        val hooks = body.indices.filter { index ->
            (body[index] as? ReferenceInstruction)?.reference?.toString() == HOOK
        }
        assertEquals(2, hooks.size)
        for (index in hooks) {
            val move = body[index - 1]
            assertEquals(Opcode.MOVE_OBJECT_FROM16, move.opcode)
            assertEquals(7, (move as TwoRegisterInstruction).registerA)
            assertEquals(69, move.registerB)
            val args = body[index] as FiveRegisterInstruction
            assertEquals(3, args.registerCount)
            assertEquals(listOf(6, 4, 7), listOf(args.registerC, args.registerD, args.registerE))
        }

        val snapshotIndex = body.indexOfFirst {
            (it as? ReferenceInstruction)?.reference?.toString() == "Lkotlin/collections/a;->a(Lf89;)Lf89;"
        }
        val copyJump = body.indexOfFirst {
            it.opcode == Opcode.GOTO &&
                (it as BuilderOffsetInstruction).target.location.instruction === body[snapshotIndex]
        }
        val standaloneHook = hooks.single { it > copyJump }
        val copyHook = hooks.single { it < copyJump }
        assertTrue(copyHook < copyJump)
        assertTrue(standaloneHook < snapshotIndex)
        assertEquals(Opcode.GOTO, body[copyJump].opcode)
        assertEquals(snapshotIndex, (body[copyJump] as BuilderOffsetInstruction).target.location.index)
    }

    @Test
    fun `rejects a conversation layout with a different register count`() {
        val method = groupMethod(85)
        val before = method.instructions.toList()
        assertFailsWith<PatchException> { method.hookGroupUnsendAction() }
        assertEquals(before, method.instructions)
    }

    @Test
    fun `rejects a layout without the action list snapshot`() {
        val method = groupMethod(86, withSnapshot = false)
        assertFailsWith<PatchException> { method.hookGroupUnsendAction() }
    }

    private fun groupMethod(registers: Int, withSnapshot: Boolean = true): MutableMethod {
        val parameters = MutableList(28) { ImmutableMethodParameter("Ljava/lang/Object;", null, null) }
        val implementation = MutableMethodImplementation(registers)
        val method = MutableMethod(
            ImmutableMethod(
                "Ld97;",
                "d",
                parameters,
                "V",
                AccessFlags.PUBLIC.value or AccessFlags.STATIC.value or AccessFlags.FINAL.value,
                null,
                null,
                implementation,
            ),
        )
        val snapshot = if (withSnapshot) "invoke-static {v6}, Lkotlin/collections/a;->a(Lf89;)Lf89;" else ""
        method.addInstructions(
            0,
            """
                const/4 v4, 0x0
                const/4 v6, 0x0
                const/4 v7, 0x0
                iget-boolean v7, v4, Ll47;->l:Z
                if-eqz v7, :cond_77
                invoke-virtual {v6, v7}, Lf89;->add(Ljava/lang/Object;)Z
                goto :goto_52
                :cond_77
                invoke-virtual {v10}, Lso6;->v()V
                :goto_52
                $snapshot
                return-void
            """.trimIndent(),
        )
        return method
    }

    private companion object {
        const val HOOK = "Lme/toidicakhia/extension/locket/chat/LocketGroupUnsend;" +
            "->addAction(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V"
    }
}
