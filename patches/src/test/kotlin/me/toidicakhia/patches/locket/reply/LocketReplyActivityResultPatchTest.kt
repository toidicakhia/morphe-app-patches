package me.toidicakhia.patches.locket.reply

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.util.proxy.mutableTypes.MutableClass.Companion.toMutable
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OffsetInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.immutable.ImmutableClassDef
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class LocketReplyActivityResultPatchTest {
    @Test
    fun guardPreservesStockResultsAndFitsOneLocal() {
        val activity = "Landroid/app/Activity;"
        val intent = "Landroid/content/Intent;"
        val bridge = "Lme/toidicakhia/extension/locket/reply/LocketReplyToLocketBridge;"
        val owner = "Lp93;"
        val flags = AccessFlags.PUBLIC.value
        val signature = listOf("I", "I", intent).map { ImmutableMethodParameter(it, null, null) }
        val original = ImmutableMethod(owner, "onActivityResult", signature, "V", flags, null, null,
            MutableMethodImplementation(5))
        val method = ImmutableClassDef(owner, flags, activity, emptyList(), null, emptySet(), emptyList(),
            listOf(original)).toMutable().methods.single()
        method.addInstructions(0, """
            const/4 v0, 0x0
            invoke-super {p0, p1, p2, p3}, $activity->onActivityResult(II$intent)V
            return-void
        """.trimIndent())
        val stock = method.instructions.toList()

        installReplyActivityResultGuard(method)

        assertEquals(5, method.implementation!!.registerCount)
        val instructions = method.instructions.toList()
        assertEquals(listOf(Opcode.INVOKE_STATIC_RANGE, Opcode.MOVE_RESULT, Opcode.IF_EQZ,
            Opcode.INVOKE_STATIC, Opcode.MOVE_RESULT, Opcode.IF_EQZ, Opcode.RETURN_VOID),
            instructions.take(7).map { it.opcode })
        assertEquals(stock.size, instructions.drop(7).size)
        stock.forEachIndexed { index, instruction -> assertSame(instruction, instructions[index + 7]) }
        val ownership = instructions[0] as RegisterRangeInstruction
        assertEquals(2, ownership.startRegister)
        assertEquals(1, ownership.registerCount)
        assertEquals("$bridge->isOwnedRequest(I)Z", (ownership as ReferenceInstruction).reference.toString())
        val handle = instructions[3] as FiveRegisterInstruction
        assertEquals(3, handle.registerCount)
        assertEquals(listOf(2, 3, 4), listOf(handle.registerC, handle.registerD, handle.registerE))
        assertEquals("$bridge->handleActivityResult(II$intent)Z", (handle as ReferenceInstruction).reference.toString())
        for (index in listOf(1, 2, 4, 5)) {
            assertEquals(0, (instructions[index] as OneRegisterInstruction).registerA)
        }
        for (index in listOf(2, 5)) {
            assertEquals(instructions.subList(index, 7).sumOf { it.codeUnits },
                (instructions[index] as OffsetInstruction).codeOffset)
        }
    }
}
