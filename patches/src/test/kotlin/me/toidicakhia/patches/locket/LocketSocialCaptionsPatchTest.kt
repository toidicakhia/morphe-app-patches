package me.toidicakhia.patches.locket

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod.Companion.toMutable
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import me.toidicakhia.patches.locket.captions.injectSocialCaptionCollector
import me.toidicakhia.patches.locket.captions.locketCustomCaptionsPatch
import me.toidicakhia.patches.locket.captions.locketInstagramCaptionPatch
import me.toidicakhia.patches.locket.captions.locketMapLocationCaptionPatch

class LocketSocialCaptionsPatchTest {
    @Test fun `separate default-on Morphe patches depend on the shared custom captions hook`() {
        assertEquals("Map location caption", locketMapLocationCaptionPatch.name)
        assertEquals("Instagram branded caption", locketInstagramCaptionPatch.name)
        for (patch in listOf(locketMapLocationCaptionPatch, locketInstagramCaptionPatch)) {
            assertTrue(patch.default)
            assertTrue(locketCustomCaptionsPatch in patch.dependencies)
        }
    }

    @Test fun `both collector hooks update the final checked List in its original register`() {
        val method = ImmutableMethod(
            "Lk2e;", "d", listOf(ImmutableMethodParameter("Ljava/lang/Object;", null, null)),
            "V", AccessFlags.PUBLIC.value or AccessFlags.FINAL.value, null, null,
            MutableMethodImplementation(24),
        ).toMutable().apply {
            addInstructions(
                0,
                """
                    check-cast p1, Ljava/util/List;
                    move-object/from16 v19, p1
                    check-cast v19, Ljava/util/List;
                    invoke-interface/range {v19 .. v19}, Ljava/util/List;->size()I
                    return-void
                """.trimIndent(),
            )
        }
        val hooks = listOf("addMapLocationCaptions", "addInstagramCaptions")
        hooks.forEach { injectSocialCaptionCollector(method, it) }

        assertEquals(24, method.implementation!!.registerCount)
        val instructions = method.instructions.toList()
        assertEquals(23, (instructions[0] as OneRegisterInstruction).registerA)
        assertEquals(19, (instructions[2] as OneRegisterInstruction).registerA)
        for ((index, hook) in hooks.withIndex()) {
            val start = 3 + index * 3
            val call = instructions[start]
            val target = (call as ReferenceInstruction).reference as MethodReference
            assertEquals(Opcode.INVOKE_STATIC_RANGE, call.opcode)
            val range = call as RegisterRangeInstruction
            assertEquals(19, range.startRegister)
            assertEquals(1, range.registerCount)
            assertEquals("Lme/toidicakhia/extension/locket/captions/social/LocketSocialCaptions;", target.definingClass)
            assertEquals(hook, target.name)
            assertEquals(listOf("Ljava/lang/Object;"), target.parameterTypes.map { it.toString() })
            assertEquals("Ljava/lang/Object;", target.returnType)
            val moveResult = instructions[start + 1]
            assertEquals(Opcode.MOVE_RESULT_OBJECT, moveResult.opcode)
            assertEquals(19, (moveResult as OneRegisterInstruction).registerA)
            val cast = instructions[start + 2]
            assertEquals(Opcode.CHECK_CAST, cast.opcode)
            assertEquals(19, (cast as OneRegisterInstruction).registerA)
            assertEquals("Ljava/util/List;", (cast as ReferenceInstruction).reference.toString())
        }
        assertEquals(Opcode.INVOKE_INTERFACE_RANGE, instructions[9].opcode)
        assertEquals(19, (instructions[9] as RegisterRangeInstruction).startRegister)
        assertEquals(Opcode.RETURN_VOID, instructions[10].opcode)
    }
}
