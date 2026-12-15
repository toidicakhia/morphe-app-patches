package me.toidicakhia.patches.httpmock

import app.morphe.patcher.Fingerprint
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

internal const val VIP_CONFIG_CLASS = "Lcom/mock/sample/respository/model/VipConfigModel;"
private const val LICENSE_CLIENT_CLASS = "Lcom/pairip/licensecheck/LicenseClient;"

internal fun fieldNames(method: com.android.tools.smali.dexlib2.iface.Method): List<String> =
    method.implementation?.instructions
        ?.filterIsInstance<ReferenceInstruction>()
        ?.mapNotNull { (it.reference as? FieldReference)?.name }
        .orEmpty()

internal fun hasMethodCall(method: com.android.tools.smali.dexlib2.iface.Method): Boolean =
    method.implementation?.instructions
        ?.filterIsInstance<ReferenceInstruction>()
        ?.any { it.reference is MethodReference } == true

val CheckLicenseFingerprint = Fingerprint(
    definingClass = LICENSE_CLIENT_CLASS,
    name = "checkLicense",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC)
)
