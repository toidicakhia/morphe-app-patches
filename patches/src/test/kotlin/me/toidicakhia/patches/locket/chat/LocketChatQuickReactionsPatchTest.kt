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
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class LocketChatQuickReactionsPatchTest {
    @Test
    fun `replaces the direct reaction shortcut slice with the live limit`() {
        val method = method("Lqf4;", "d", 28, "const/4 v6, 0x3\ninvoke-static {v1, v6}, ${TAKE}\nmove-result-object v6\nreturn-object v6")
        method.hookQuickReactionLimit(limitRegister = 6, listRegister = 1, label = "test")

        val body = method.instructions.toList()
        val hookIndex = body.indexOfFirst { (it as? ReferenceInstruction)?.reference?.toString() == LIMIT }
        assertEquals(0, hookIndex)
        val hook = body[hookIndex]
        assertEquals(Opcode.INVOKE_STATIC, hook.opcode)
        assertEquals(0, (hook as FiveRegisterInstruction).registerCount)
        assertEquals(Opcode.MOVE_RESULT, body[hookIndex + 1].opcode)
        assertEquals(6, (body[hookIndex + 1] as OneRegisterInstruction).registerA)
        assertEquals(TAKE, (body[hookIndex + 2] as ReferenceInstruction).reference.toString())
        val take = body[hookIndex + 2] as FiveRegisterInstruction
        assertEquals(1, take.registerC)
        assertEquals(6, take.registerD)
    }

    @Test
    fun `rejects a slice whose taken limit is not three`() {
        val method = method("Lf1a;", "b", 60, "const/4 v2, 0x5\ninvoke-static {v3, v2}, ${TAKE}\nmove-result-object v2\nreturn-void")
        assertFailsWith<PatchException> { method.hookQuickReactionLimit(2, 3, "test") }
    }

    @Test
    fun `rejects a slice with different registers`() {
        val method = method("Lf1a;", "b", 60, "const/4 v2, 0x3\ninvoke-static {v4, v2}, ${TAKE}\nmove-result-object v2\nreturn-void")
        assertFailsWith<PatchException> { method.hookQuickReactionLimit(2, 3, "test") }
    }

    private fun method(type: String, name: String, registers: Int, smali: String): MutableMethod {
        val method = MutableMethod(
            ImmutableMethod(
                type, name, emptyList(), "Ljava/lang/Object;",
                AccessFlags.PUBLIC.value or AccessFlags.STATIC.value,
                null, null, MutableMethodImplementation(registers),
            ),
        )
        method.addInstructions(0, smali)
        return method
    }

    private companion object {
        const val TAKE = "Lkotlin/collections/CollectionsKt;->o0(Ljava/lang/Iterable;I)Ljava/util/List;"
        const val LIMIT = "Lme/toidicakhia/extension/locket/chat/LocketChatQuickReactions;->limit()I"
    }
}
