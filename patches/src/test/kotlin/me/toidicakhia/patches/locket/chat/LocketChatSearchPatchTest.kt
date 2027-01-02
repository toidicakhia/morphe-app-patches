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
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch

class LocketChatSearchPatchTest {
    @Test
    fun `binds the search action before the conversation state read`() {
        val method = conversationMethod(
            """
                if-eqz v4, :skip
                iget-object v4, v4, Ltf4;->h:Lzhc;
                :skip
                return-void
            """.trimIndent(),
        )
        method.bindChatSearch("Ltf4;->h:Lzhc;", viewModel = 4, composer = 10)

        val body = method.instructions.toList()
        val state = body.indexOfFirst {
            it.opcode == Opcode.IGET_OBJECT &&
                (it as ReferenceInstruction).reference.toString() == "Ltf4;->h:Lzhc;"
        }
        val bind = body[state - 1]
        assertEquals(Opcode.INVOKE_STATIC, bind.opcode)
        assertEquals(
            "Lme/toidicakhia/extension/locket/chat/LocketChatSearch;->bind(Ljava/lang/Object;Ljava/lang/Object;)V",
            (bind as ReferenceInstruction).reference.toString(),
        )
        val registers = bind as FiveRegisterInstruction
        assertEquals(2, registers.registerCount)
        assertEquals(4, registers.registerC)
        assertEquals(10, registers.registerD)
    }

    @Test
    fun `remains valid after the export hook inserted at the same place`() {
        val method = conversationMethod(
            """
                if-eqz v4, :skip
                invoke-static {v4, v10}, Lme/toidicakhia/extension/locket/chat/LocketChatExport;->bind(Ljava/lang/Object;Ljava/lang/Object;)V
                iget-object v4, v4, Ltf4;->h:Lzhc;
                :skip
                return-void
            """.trimIndent(),
            registers = 12,
        )
        method.bindChatSearch("Ltf4;->h:Lzhc;", viewModel = 4, composer = 10)

        val body = method.instructions.toList()
        val bindIndex = body.indexOfFirst {
            (it as? ReferenceInstruction)?.reference?.toString() ==
                "Lme/toidicakhia/extension/locket/chat/LocketChatSearch;->bind(Ljava/lang/Object;Ljava/lang/Object;)V"
        }
        assertTrue(bindIndex >= 0)
        assertEquals(
            "Lme/toidicakhia/extension/locket/chat/LocketChatExport;->bind(Ljava/lang/Object;Ljava/lang/Object;)V",
            (body[bindIndex - 1] as ReferenceInstruction).reference.toString(),
        )
        assertEquals(Opcode.IGET_OBJECT, body[bindIndex + 1].opcode)
    }

    @Test
    fun `rejects an unexpected composition`() {
        val method = conversationMethod(
            """
                iget-object v4, v6, Ltf4;->h:Lzhc;
                return-void
            """.trimIndent(),
        )
        assertFailsWith<PatchException> { method.bindChatSearch("Ltf4;->h:Lzhc;", viewModel = 4, composer = 10) }
    }

    @Test
    fun `chat export bind still works in either order with the search hook`() {
        fun guardedMethod() = conversationMethod(
            """
                if-eqz v4, :skip
                iget-object v4, v4, Ltf4;->h:Lzhc;
                :skip
                return-void
            """.trimIndent(),
        )

        val exportAfterSearch = guardedMethod()
        exportAfterSearch.bindChatSearch("Ltf4;->h:Lzhc;", viewModel = 4, composer = 10)
        exportAfterSearch.bindChatExport("Ltf4;->h:Lzhc;", viewModel = 4, composer = 10)
        val first = exportAfterSearch.instructions.toList().map {
            (it as? ReferenceInstruction)?.reference?.toString()
        }
        val exportAt = first.indexOf(
            "Lme/toidicakhia/extension/locket/chat/LocketChatExport;->bind(Ljava/lang/Object;Ljava/lang/Object;)V",
        )
        val searchAt = first.indexOf(
            "Lme/toidicakhia/extension/locket/chat/LocketChatSearch;->bind(Ljava/lang/Object;Ljava/lang/Object;)V",
        )
        assertTrue(exportAt >= 0 && searchAt >= 0)
        assertEquals(Opcode.IGET_OBJECT, exportAfterSearch.instructions.toList()[maxOf(exportAt, searchAt) + 1].opcode)

        val searchAfterExport = guardedMethod()
        searchAfterExport.bindChatExport("Ltf4;->h:Lzhc;", viewModel = 4, composer = 10)
        searchAfterExport.bindChatSearch("Ltf4;->h:Lzhc;", viewModel = 4, composer = 10)
        val second = searchAfterExport.instructions.toList()
        val stateRead = second.indexOfFirst { it.opcode == Opcode.IGET_OBJECT }
        assertTrue(
            (second[stateRead - 1] as ReferenceInstruction).reference.toString() ==
                "Lme/toidicakhia/extension/locket/chat/LocketChatSearch;->bind(Ljava/lang/Object;Ljava/lang/Object;)V",
        )
        assertTrue(
            (second[stateRead - 2] as ReferenceInstruction).reference.toString() ==
                "Lme/toidicakhia/extension/locket/chat/LocketChatExport;->bind(Ljava/lang/Object;Ljava/lang/Object;)V",
        )
    }

    @Test
    fun `patch is opt in and depends on the Locket Extra menu`() {
        assertEquals("Search in chat", locketChatSearchPatch.name)
        assertFalse(locketChatSearchPatch.default)
        assertTrue(locketExtraMenuPatch in locketChatSearchPatch.dependencies)
    }

    private fun conversationMethod(smali: String, registers: Int = 12): MutableMethod {
        val method = MutableMethod(
            ImmutableMethod(
                "Lkj4;", "a", emptyList(), "V",
                AccessFlags.PUBLIC.value or AccessFlags.STATIC.value,
                null, null, MutableMethodImplementation(registers),
            ),
        )
        method.addInstructions(0, smali)
        return method
    }
}
