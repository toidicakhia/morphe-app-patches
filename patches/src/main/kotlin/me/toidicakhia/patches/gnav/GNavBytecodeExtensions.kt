package me.toidicakhia.patches.gnav

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.StringReference

internal const val GNAV_ORIGINAL_CERT_SHA1 = "177dee4a9790e7bf529b45c16c11c68065445f70"
internal const val GNAV_SIGNATURE_SHA256 =
    "aa43e2978fcc41aa7e6d0714b52e49b2e9b7c7d93b3f374ed3cff72230db8a07"
internal const val GNAV_DEBUG_SIGNATURE_SHA256 =
    "aa3789b31095b7b602352fa8bf64bce3813cc7eb69f14ea4a1c00692cdb4d46d"
internal const val LIFETIME_PRODUCT_ID = "nav_premium_lifetime"

internal fun MutableMethod.stubVoid(): Boolean {
    addInstructions(0, "return-void")
    return true
}

internal fun MutableMethod.stubReturnBoolean(value: Boolean): Boolean {
    val lit = if (value) "0x1" else "0x0"
    addInstructions(
        0,
        """
            const/4 v0, $lit
            return v0
        """,
    )
    return true
}

internal fun MutableMethod.stubReturnNull(): Boolean {
    addInstructions(
        0,
        """
            const/4 v0, 0x0
            return-object v0
        """,
    )
    return true
}

internal fun BytecodePatchContext.stubVoid(fingerprint: Fingerprint): Boolean {
    val target = fingerprint.methodOrNull ?: return false
    return target.stubVoid()
}

internal fun BytecodePatchContext.stubReturnBoolean(fingerprint: Fingerprint, value: Boolean): Boolean {
    val target = fingerprint.methodOrNull ?: return false
    return target.stubReturnBoolean(value)
}

internal fun BytecodePatchContext.stubReturnNull(fingerprint: Fingerprint): Boolean {
    val target = fingerprint.methodOrNull ?: return false
    return target.stubReturnNull()
}

internal fun Method.referencesString(value: String): Boolean =
    implementation?.instructions?.any { insn ->
        val ref = (insn as? ReferenceInstruction)?.reference
        (ref as? StringReference)?.string == value
    } == true

internal fun Method.referencesDescriptorSubstring(fragment: String): Boolean =
    implementation?.instructions?.any { insn ->
        (insn as? ReferenceInstruction)?.reference?.toString()?.contains(fragment) == true
    } == true

internal fun MutableMethod.setRegisterConstAfter(moveResultIndex: Int, value: Int) {
    val insn = getInstruction(moveResultIndex)
    if (insn.opcode != Opcode.MOVE_RESULT) {
        throw PatchException(
            "Expected MOVE_RESULT at index $moveResultIndex in $definingClass->$name, found ${insn.opcode}",
        )
    }
    if (value !in Short.MIN_VALUE..Short.MAX_VALUE) {
        throw PatchException(
            "Constant value $value out of 16-bit signed range in $definingClass->$name",
        )
    }
    val reg = (insn as OneRegisterInstruction).registerA
    val lit = if (value < 0) "-0x${(-value).toString(16)}" else "0x${value.toString(16)}"
    val constInsn = if (reg < 16 && value in -8..7) {
        "const/4 v$reg, $lit"
    } else {
        "const/16 v$reg, $lit"
    }
    addInstruction(moveResultIndex + 1, constInsn)
}

internal fun requireMinMatches(groupName: String, matched: Int, minRequired: Int = 1) {
    if (matched < minRequired) {
        throw PatchException(
            "Bytecode group '$groupName' matched $matched fingerprint(s) (expected at least $minRequired).",
        )
    }
}
