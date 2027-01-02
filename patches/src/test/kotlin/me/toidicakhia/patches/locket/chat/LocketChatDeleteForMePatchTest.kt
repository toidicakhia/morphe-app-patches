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
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class LocketChatDeleteForMePatchTest {
    @Test
    fun `wraps the direct message action list before the action sheet call`() {
        val method = directMethod()
        method.hookDirectDeleteMenu()

        val body = method.instructions.toList()
        val hook = body.single {
            (it as? ReferenceInstruction)?.reference?.toString() == DIRECT_HOOK
        }
        val index = body.indexOf(hook)
        assertEquals(Opcode.MOVE_OBJECT_FROM16, body[index - 1].opcode)
        assertEquals(0, (body[index - 1] as TwoRegisterInstruction).registerA)
        assertEquals(18, (body[index - 1] as TwoRegisterInstruction).registerB)
        val args = hook as FiveRegisterInstruction
        assertEquals(3, args.registerCount)
        assertEquals(listOf(5, 8, 0), listOf(args.registerC, args.registerD, args.registerE))
        assertEquals(Opcode.MOVE_RESULT_OBJECT, body[index + 1].opcode)
        assertEquals(5, (body[index + 1] as OneRegisterInstruction).registerA)
    }

    @Test
    fun `rejects a direct chat layout with a different register count`() {
        val method = directMethod(91)
        assertFailsWith<PatchException> { method.hookDirectDeleteMenu() }
    }

    @Test
    fun `adds group delete action on both action list paths`() {
        val method = groupMethod(86)
        method.hookGroupDeleteForMeAction()

        val body = method.instructions.toList()
        val hooks = body.indices.filter { index ->
            (body[index] as? ReferenceInstruction)?.reference?.toString() == GROUP_HOOK
        }
        assertEquals(2, hooks.size)
        for (index in hooks) {
            val args = body[index] as FiveRegisterInstruction
            assertEquals(2, args.registerCount)
            assertEquals(listOf(6, 4), listOf(args.registerC, args.registerD))
        }
        val snapshotIndex = body.indexOfFirst {
            (it as? ReferenceInstruction)?.reference?.toString() == "Lkotlin/collections/a;->a(Lf89;)Lf89;"
        }
        assertTrue(hooks.any { it < snapshotIndex })
    }

    @Test
    fun `rejects a group chat layout without the action list snapshot`() {
        val method = groupMethod(86, withSnapshot = false)
        assertFailsWith<PatchException> { method.hookGroupDeleteForMeAction() }
    }

    private fun directMethod(registers: Int = 92): MutableMethod {
        val parameters = MutableList(20) { ImmutableMethodParameter("Ljava/lang/Object;", null, null) }
        val method = MutableMethod(
            ImmutableMethod(
                "Lkj4;",
                "a",
                parameters,
                "V",
                AccessFlags.PUBLIC.value or AccessFlags.STATIC.value or AccessFlags.FINAL.value,
                null,
                null,
                MutableMethodImplementation(registers),
            ),
        )
        method.addInstructions(
            0,
            """
                new-instance v2, Lti4;
                move-object/from16 v18, v0
                move-object/from16 v0, v16
                invoke-direct {v2, v1, v8, v9, v0}, Lti4;-><init>(ZLxg4;ZLgi7;)V
                const v0, 0x21f85366
                return-void
            """.trimIndent(),
        )
        return method
    }

    private fun groupMethod(registers: Int, withSnapshot: Boolean = true): MutableMethod {
        val parameters = MutableList(28) { ImmutableMethodParameter("Ljava/lang/Object;", null, null) }
        val method = MutableMethod(
            ImmutableMethod(
                "Ld97;",
                "d",
                parameters,
                "V",
                AccessFlags.PUBLIC.value or AccessFlags.STATIC.value or AccessFlags.FINAL.value,
                null,
                null,
                MutableMethodImplementation(registers),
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
        const val DIRECT_HOOK = "Lme/toidicakhia/extension/locket/chat/LocketChatDeleteForMe;" +
            "->decorateDirectMenu(Ljava/util/List;Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/List;"
        const val GROUP_HOOK = "Lme/toidicakhia/extension/locket/chat/LocketChatDeleteForMe;" +
            "->addGroupAction(Ljava/lang/Object;Ljava/lang/Object;)V"
    }
}
