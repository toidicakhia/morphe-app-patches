/*
 * Copyright (C) 2026 toidicakhia
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package me.toidicakhia.patches.locket.chat

import app.morphe.patcher.extensions.InstructionExtensions.instructions
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LocketChatMutePatchTest {
    @Test
    fun `drops muted chat pushes at the start of the push handler`() {
        val method = pushHandler(registerCount = 21)
        method.hookMutedChatPush()

        val body = method.instructions.toList()
        val hook = body[0]
        assertEquals(Opcode.INVOKE_STATIC_RANGE, hook.opcode)
        assertEquals(
            "Lme/toidicakhia/extension/locket/chat/LocketChatMute;->shouldDropPush(Ljava/lang/Object;)Z",
            (hook as ReferenceInstruction).reference.toString(),
        )
        assertEquals(20, (hook as RegisterRangeInstruction).startRegister)
        assertEquals(1, hook.registerCount)
        assertEquals(Opcode.MOVE_RESULT, body[1].opcode)
        assertEquals(0, (body[1] as OneRegisterInstruction).registerA)
        assertEquals(Opcode.IF_EQZ, body[2].opcode)
        assertEquals(0, (body[2] as OneRegisterInstruction).registerA)
        assertEquals(Opcode.RETURN_VOID, body[3].opcode)
        assertEquals(Opcode.NOP, body[4].opcode)
    }

    @Test
    fun `rejects a push handler without a free local register`() {
        // Instance method with one Map parameter: 2 registers means zero locals.
        val method = pushHandler(registerCount = 2)
        assertFailsWith<PatchException> { method.hookMutedChatPush() }
    }

    @Test
    fun `patch is enabled by default and depends on the chat preview and Extra menu`() {
        assertEquals("Mute chat notifications", locketChatMutePatch.name)
        assertEquals(true, locketChatMutePatch.default)
        assertEquals(
            setOf(locketExtraMenuPatch, locketChatPreviewPatch),
            locketChatMutePatch.dependencies,
        )
    }

    private fun pushHandler(registerCount: Int): MutableMethod {
        return MutableMethod(
            ImmutableMethod(
                "Lcom/locket/data/firebase/WidgetPushService;",
                "d",
                listOf(ImmutableMethodParameter("Ljava/util/Map;", null, null)),
                "V",
                AccessFlags.PUBLIC.value or AccessFlags.FINAL.value,
                null,
                null,
                MutableMethodImplementation(registerCount),
            ),
        )
    }
}
