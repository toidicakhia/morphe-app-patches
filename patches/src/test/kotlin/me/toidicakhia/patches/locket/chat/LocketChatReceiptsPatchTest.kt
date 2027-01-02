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
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LocketChatReceiptsPatchTest {
    @Test
    fun `keeps the peer receipt markers while mapping conversations`() {
        val method = mapperMethod()
        method.hookConversationReceipts()

        val body = method.instructions.toList()
        val hook = body.single {
            (it as? ReferenceInstruction)?.reference?.toString() == RECORD_HOOK
        }
        val index = body.indexOf(hook)
        val args = hook as FiveRegisterInstruction
        assertEquals(3, args.registerCount)
        assertEquals(listOf(1, 3, 8), listOf(args.registerC, args.registerD, args.registerE))
        assertEquals(
            "Lxg4;-><init>(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Lxj4;Ljava/lang/String;" +
                "Ljava/lang/String;Ljava/lang/String;Ljava/util/List;Lwh4;ZI)V",
            (body[index - 1] as ReferenceInstruction).reference.toString(),
        )
    }

    @Test
    fun `rejects a mapper layout without the latest message constructor`() {
        val method = mapperMethod(withConstructor = false)
        assertFailsWith<PatchException> { method.hookConversationReceipts() }
    }

    @Test
    fun `forces and decorates the direct bubble timestamp`() {
        val method = bubbleMethod()
        method.hookDirectBubbleReceipts()

        val body = method.instructions.toList()
        val flagHook = body.single {
            (it as? ReferenceInstruction)?.reference?.toString() == FLAG_HOOK
        }
        val flagIndex = body.indexOf(flagHook)
        assertEquals("Lpi4;->a:Z", (body[flagIndex - 1] as ReferenceInstruction).reference.toString())
        val flagArgs = flagHook as FiveRegisterInstruction
        assertEquals(2, flagArgs.registerCount)
        assertEquals(listOf(11, 0), listOf(flagArgs.registerC, flagArgs.registerD))

        val timestampHook = body.single {
            (it as? ReferenceInstruction)?.reference?.toString() == TIMESTAMP_HOOK
        }
        val timestampIndex = body.indexOf(timestampHook)
        assertEquals(
            "Lme0;->X(JJLso6;I)Ljava/lang/String;",
            (body[timestampIndex - 2] as ReferenceInstruction).reference.toString(),
        )
        val timestampArgs = timestampHook as FiveRegisterInstruction
        assertEquals(2, timestampArgs.registerCount)
        assertEquals(listOf(3, 0), listOf(timestampArgs.registerC, timestampArgs.registerD))
    }

    private fun mapperMethod(withConstructor: Boolean = true): MutableMethod {
        val method = MutableMethod(
            ImmutableMethod(
                "Lvq5;",
                "invoke",
                listOf(
                    ImmutableMethodParameter("Ljava/lang/Object;", null, null),
                    ImmutableMethodParameter("Ljava/lang/Object;", null, null),
                ),
                "Ljava/lang/Object;",
                AccessFlags.PUBLIC.value or AccessFlags.FINAL.value,
                null,
                null,
                MutableMethodImplementation(24),
            ),
        )
        val constructor = if (withConstructor) {
            "invoke-direct/range {v9 .. v20}, Lxg4;-><init>(Ljava/lang/String;Ljava/lang/String;" +
                "Ljava/lang/String;Lxj4;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;" +
                "Ljava/util/List;Lwh4;ZI)V"
        } else {
            "nop"
        }
        method.addInstructions(0, "$constructor\nmove-object v0, v6\nreturn-object v0")
        return method
    }

    private fun bubbleMethod(): MutableMethod {
        val parameters = listOf(
            "Lxg4;", "Lpi4;", "Lxg4;", "Z",
            "Ljava/lang/String;", "Ljava/lang/String;", "Ljava/lang/String;", "Ljava/lang/String;", "Ljava/lang/String;",
            "Lkotlin/jvm/functions/Function0;", "Lkotlin/jvm/functions/Function0;", "Lkotlin/jvm/functions/Function1;",
            "Ldc3;", "Z", "J", "La5a;", "Lkotlin/jvm/functions/Function1;", "Z", "Z",
            "Lso6;", "I", "I", "I",
        ).map { ImmutableMethodParameter(it, null, null) }
        val method = MutableMethod(
            ImmutableMethod(
                "Lsfa;",
                "g",
                parameters,
                "V",
                AccessFlags.PUBLIC.value or AccessFlags.STATIC.value or AccessFlags.FINAL.value,
                null,
                null,
                MutableMethodImplementation(69),
            ),
        )
        method.addInstructions(
            0,
            """
                move-object/from16 v0, p0
                move-object/from16 v1, p1
                iget-boolean v11, v1, Lpi4;->a:Z
                invoke-static/range {p11 .. p16}, Lme0;->X(JJLso6;I)Ljava/lang/String;
                move-result-object v3
                invoke-static {v3, v7, v12}, Lme0;->f(Ljava/lang/String;Lso6;I)V
                return-void
            """.trimIndent(),
        )
        return method
    }

    private companion object {
        const val RECORD_HOOK = "Lme/toidicakhia/extension/locket/chat/LocketChatReceipts;" +
            "->onConversationRecord(Ljava/lang/String;Ljava/lang/String;Ljava/lang/Object;)V"
        const val FLAG_HOOK = "Lme/toidicakhia/extension/locket/chat/LocketChatReceipts;" +
            "->shouldShowTimestamp(ZLjava/lang/Object;)Z"
        const val TIMESTAMP_HOOK = "Lme/toidicakhia/extension/locket/chat/LocketChatReceipts;" +
            "->decorateTimestamp(Ljava/lang/String;Ljava/lang/Object;)Ljava/lang/String;"
    }
}
