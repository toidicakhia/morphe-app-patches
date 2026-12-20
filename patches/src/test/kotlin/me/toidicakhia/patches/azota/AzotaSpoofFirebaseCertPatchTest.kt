package me.toidicakhia.patches.azota

import app.morphe.patcher.patch.Option
import app.morphe.patcher.patch.OptionException
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod.Companion.toMutable
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodImplementation
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction11n
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction11x
import me.toidicakhia.patches.shared.gms.microGResourcePatch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AzotaSpoofFirebaseCertPatchTest {
    @Test
    fun `patch metadata targets Azota Student 9_7_2 and defaults to enabled without MicroG resource dependency`() {
        assertEquals("Spoof Firebase signing certificate", azotaSpoofFirebaseCertPatch.name)
        assertTrue(azotaSpoofFirebaseCertPatch.default)
        assertNotNull(azotaSpoofFirebaseCertPatch.description)
        val compat = assertNotNull(azotaSpoofFirebaseCertPatch.compatibility)
            .single { it.packageName == AzotaConstants.PACKAGE_NAME }
        assertTrue(compat.targets.any { it.version == AzotaConstants.VERSION_NAME })
        assertTrue(azotaPairIpBypassPatch in azotaSpoofFirebaseCertPatch.dependencies)
        assertFalse(microGResourcePatch in azotaSpoofFirebaseCertPatch.dependencies)
    }

    @Test
    fun `originalCertSha1 option defaults to uppercase SHA-1 and validates 40-char hex`() {
        @Suppress("UNCHECKED_CAST")
        val opt = assertNotNull(azotaSpoofFirebaseCertPatch.options["originalCertSha1"]) as Option<String>
        assertEquals(AzotaConstants.ORIGINAL_CERT_SHA1.uppercase(), opt.default)
        try {
            opt.value = "  ${AzotaConstants.ORIGINAL_CERT_SHA1}  "
            assertFailsWith<OptionException.ValueValidationException> { opt.value = "" }
            assertFailsWith<OptionException.ValueValidationException> { opt.value = "4dd44e75" }
            assertFailsWith<OptionException.ValueValidationException> {
                opt.value = "zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz"
            }
        } finally {
            opt.reset()
        }
    }

    @Test
    fun `injectAzotaFirebaseCertSpoof guards on azt_azt package name and materializes 20-byte SHA-1`() {
        val method = syntheticStaticMethod(
            params = listOf("Landroid/content/Context;", "Ljava/lang/String;"),
            returnType = "[B",
            registerCount = 6,
            trailingInsns = listOf(
                ImmutableInstruction11n(Opcode.CONST_4, 0, 0),
                ImmutableInstruction11x(Opcode.RETURN_OBJECT, 0),
            ),
        )
        injectAzotaFirebaseCertSpoof(method, AzotaConstants.PACKAGE_NAME, AzotaConstants.ORIGINAL_CERT_SHA1.uppercase())

        val insns = method.implementation!!.instructions
        val firstString = (insns.first { it.opcode == Opcode.CONST_STRING } as ReferenceInstruction).reference as StringReference
        assertEquals("azt.azt", firstString.string)
        assertTrue(
            insns.any {
                it.opcode == Opcode.INVOKE_VIRTUAL &&
                    ((it as ReferenceInstruction).reference as MethodReference).name == "equals"
            },
        )
        assertTrue(insns.any { it.opcode == Opcode.IF_EQZ })
        assertEquals(20, insns.count { it.opcode == Opcode.APUT_BYTE })
        val newArrayIdx = insns.indexOfFirst { it.opcode == Opcode.NEW_ARRAY }
        assertEquals(0x14, (insns[newArrayIdx - 1] as NarrowLiteralInstruction).narrowLiteral)
        val byteLiterals = insns.mapIndexedNotNull { i, insn ->
            if (insn.opcode == Opcode.APUT_BYTE) (insns[i - 2] as NarrowLiteralInstruction).narrowLiteral else null
        }
        assertEquals(AzotaConstants.ORIGINAL_CERT_SHA1.chunked(2).map { it.toInt(16) }, byteLiterals)
        val nopIdx = insns.indexOfLast { it.opcode == Opcode.NOP }
        assertTrue(nopIdx > insns.indexOfFirst { it.opcode == Opcode.RETURN_OBJECT })
        assertEquals(Opcode.CONST_4, insns[nopIdx + 1].opcode)
        assertEquals(Opcode.RETURN_OBJECT, insns[nopIdx + 2].opcode)
    }

    @Test
    fun `injectAzotaFirebaseCertSpoof rejects insufficient registers or param index at or above 16`() {
        val tooFewRegs = syntheticStaticMethod(
            listOf("Landroid/content/Context;", "Ljava/lang/String;"),
            "[B",
            registerCount = 2,
        )
        assertFailsWith<PatchException> {
            injectAzotaFirebaseCertSpoof(tooFewRegs, AzotaConstants.PACKAGE_NAME, AzotaConstants.ORIGINAL_CERT_SHA1.uppercase())
        }
        // static 2-param method with registerCount = 17 -> p0 = 15, p1 = 16 (>= 16)
        val highParamReg = syntheticStaticMethod(
            listOf("Landroid/content/Context;", "Ljava/lang/String;"),
            "[B",
            registerCount = 17,
        )
        assertFailsWith<PatchException> {
            injectAzotaFirebaseCertSpoof(highParamReg, AzotaConstants.PACKAGE_NAME, AzotaConstants.ORIGINAL_CERT_SHA1.uppercase())
        }
    }

    private fun syntheticStaticMethod(
        params: List<String>,
        returnType: String,
        registerCount: Int,
        trailingInsns: List<Instruction> = emptyList(),
    ): MutableMethod {
        val impl = ImmutableMethodImplementation(registerCount, trailingInsns, null, null)
        return ImmutableMethod(
            "LTestCertDigest;",
            "getPackageCertificateHashBytes",
            params.map { ImmutableMethodParameter(it, null, null) },
            returnType,
            AccessFlags.PUBLIC.value or AccessFlags.STATIC.value,
            null,
            null,
            impl,
        ).toMutable()
    }
}
