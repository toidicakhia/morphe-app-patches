package me.toidicakhia.patches.locket.chat

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.util.proxy.mutableTypes.MutableClass.Companion.toMutable
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.immutable.ImmutableClassDef
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch

class LocketChatWallpaperPatchTest {
    @Test
    fun `adds the wallpaper to the tagged message list modifier`() {
        val method = method(40, emptyList(), """
            const-string v4, "conversation-messages"
            invoke-static {v1, v4}, Ledh;->g0(La5a;Ljava/lang/String;)La5a;
            move-result-object v16
            invoke-static/range {v16 .. v29}, $column
            return-void
        """.trimIndent())

        method.hookConversationWallpaper()

        val body = method.instructions.toList()
        assertEquals("Lz07;->b:Ljava/util/List;", (body[3] as ReferenceInstruction).reference.toString())
        assertEquals(12, (body[3] as TwoRegisterInstruction).registerB)
        val invoke = body[5] as FiveRegisterInstruction
        assertEquals(listOf(4, 1), listOf(invoke.registerC, invoke.registerD))
        assertEquals(hook, (invoke as ReferenceInstruction).reference.toString())
        assertEquals(16, (body[6] as OneRegisterInstruction).registerA)
        assertEquals(column, (body[8] as ReferenceInstruction).reference.toString())
    }

    @Test
    fun `adds the wallpaper to the direct conversation message list modifier`() {
        val method = method(31, emptyList(), """
            const-string v6, "conversation-messages"
            invoke-static {v2, v6}, Ledh;->g0(La5a;Ljava/lang/String;)La5a;
            move-result-object v20
            invoke-static/range {v5 .. v18}, $column
            return-void
        """.trimIndent())

        method.hookDirectConversationWallpaper()

        val body = method.instructions.toList()
        assertEquals("Lwi4;->a:Lqi4;", (body[4] as ReferenceInstruction).reference.toString())
        assertEquals(0, (body[4] as TwoRegisterInstruction).registerB)
        assertEquals("Lqi4;->a:Ldg4;", (body[5] as ReferenceInstruction).reference.toString())
        assertEquals("Ldg4;->a:Ljava/util/List;", (body[6] as ReferenceInstruction).reference.toString())
        val invoke = body[7] as FiveRegisterInstruction
        assertEquals(listOf(6, 7), listOf(invoke.registerC, invoke.registerD))
        assertEquals(hook, (invoke as ReferenceInstruction).reference.toString())
        assertEquals(20, (body[8] as OneRegisterInstruction).registerA)
        assertEquals(20, (body[9] as OneRegisterInstruction).registerA)
        assertEquals(column, (body[10] as ReferenceInstruction).reference.toString())
    }

    @Test
    fun `restores the sheet list argument after passing conversation state to the hook`() {
        val method = method(85, listOf("Lz07;"), """
            const/4 v3, 0x0
            invoke-static/range {v0 .. v13}, $column
            return-void
        """.trimIndent())

        method.hookConversationSheetWallpaper()

        val body = method.instructions.toList()
        val invoke = body[3] as FiveRegisterInstruction
        assertEquals(listOf(0, 3), listOf(invoke.registerC, invoke.registerD))
        assertEquals(hook, (invoke as ReferenceInstruction).reference.toString())
        assertEquals(0, (body[4] as OneRegisterInstruction).registerA)
        assertEquals(Opcode.CONST_4, body[6].opcode)
        assertEquals(3, (body[6] as OneRegisterInstruction).registerA)
        assertEquals(column, (body[7] as ReferenceInstruction).reference.toString())
    }

    @Test
    fun `rejects a list whose modifier register changed`() {
        val method = method(85, listOf("Lz07;"), """
            invoke-static/range {v1 .. v14}, $column
            return-void
        """.trimIndent())

        assertFailsWith<PatchException> { method.hookConversationSheetWallpaper() }
    }

    @Test
    fun `binds the per-chat wallpaper button before the conversation state read`() {
        val method = method(12, emptyList(), """
            if-eqz v4, :skip
            iget-object v4, v4, Ltf4;->h:Lzhc;
            :skip
            return-void
        """.trimIndent())

        method.bindChatWallpaper("Ltf4;->h:Lzhc;", viewModel = 4, composer = 10)

        val body = method.instructions.toList()
        val state = body.indexOfFirst {
            it.opcode == Opcode.IGET_OBJECT &&
                (it as ReferenceInstruction).reference.toString() == "Ltf4;->h:Lzhc;"
        }
        val bind = body[state - 1]
        assertEquals(Opcode.INVOKE_STATIC, bind.opcode)
        assertEquals(
            "Lme/toidicakhia/extension/locket/chat/LocketChatWallpaper;->bind(Ljava/lang/Object;Ljava/lang/Object;)V",
            (bind as ReferenceInstruction).reference.toString(),
        )
        val registers = bind as FiveRegisterInstruction
        assertEquals(2, registers.registerCount)
        assertEquals(4, registers.registerC)
        assertEquals(10, registers.registerD)
    }

    @Test
    fun `binds after chat export and search hooks already inserted at the same read`() {
        val method = method(12, emptyList(), """
            if-eqz v2, :skip
            invoke-static {v2, v7}, Lme/toidicakhia/extension/locket/chat/LocketChatExport;->bind(Ljava/lang/Object;Ljava/lang/Object;)V
            invoke-static {v2, v7}, Lme/toidicakhia/extension/locket/chat/LocketChatSearch;->bind(Ljava/lang/Object;Ljava/lang/Object;)V
            iget-object v1, v2, Ld87;->p:Lzhc;
            :skip
            return-void
        """.trimIndent())

        method.bindChatWallpaper("Ld87;->p:Lzhc;", viewModel = 2, composer = 7)

        val body = method.instructions.toList()
        val state = body.indexOfFirst { it.opcode == Opcode.IGET_OBJECT }
        assertEquals(
            "Lme/toidicakhia/extension/locket/chat/LocketChatWallpaper;->bind(Ljava/lang/Object;Ljava/lang/Object;)V",
            (body[state - 1] as ReferenceInstruction).reference.toString(),
        )
        assertEquals(
            "Lme/toidicakhia/extension/locket/chat/LocketChatSearch;->bind(Ljava/lang/Object;Ljava/lang/Object;)V",
            (body[state - 2] as ReferenceInstruction).reference.toString(),
        )
        assertEquals(
            "Lme/toidicakhia/extension/locket/chat/LocketChatExport;->bind(Ljava/lang/Object;Ljava/lang/Object;)V",
            (body[state - 3] as ReferenceInstruction).reference.toString(),
        )
    }

    @Test
    fun `rejects an unexpected conversation composition`() {
        val method = method(12, emptyList(), """
            iget-object v4, v6, Ltf4;->h:Lzhc;
            return-void
        """.trimIndent())

        assertFailsWith<PatchException> {
            method.bindChatWallpaper("Ltf4;->h:Lzhc;", viewModel = 4, composer = 10)
        }
    }

    @Test
    fun `patch is opt in and depends on the Locket Extra menu`() {
        assertEquals("Chat Wallpaper Background", locketChatWallpaperPatch.name)
        assertFalse(locketChatWallpaperPatch.default)
        assertTrue(locketExtraMenuPatch in locketChatWallpaperPatch.dependencies)
    }

    private fun method(registers: Int, parameters: List<String>, smali: String): MutableMethod {
        val type = "LTest;"
        val access = AccessFlags.PUBLIC.value or AccessFlags.STATIC.value
        val original = ImmutableMethod(type, "test", parameters.map { ImmutableMethodParameter(it, null, null) },
            "V", access, null, null, MutableMethodImplementation(registers))
        val mutableClass = ImmutableClassDef(type, AccessFlags.PUBLIC.value, "Ljava/lang/Object;",
            emptyList(), null, emptySet(), emptyList(), listOf(original)).toMutable()
        return mutableClass.methods.single().apply { addInstructions(0, smali) }
    }

    private companion object {
        const val column = "Lggh;->j(La5a;Lgz8;Ld3b;ZLfs0;Lni1;Ly06;ZLs1b;Lo34;Lkotlin/jvm/functions/Function1;Lso6;II)V"
        const val hook = "Lme/toidicakhia/extension/locket/chat/LocketChatWallpaper;" +
            "->background(Ljava/lang/Object;Ljava/util/List;)Ljava/lang/Object;"
    }
}
