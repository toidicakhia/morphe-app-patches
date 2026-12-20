package me.toidicakhia.patches.azota

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.returnEarly
import app.morphe.util.indexOfFirstInstructionOrThrow
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

@Suppress("unused")
val allowScreenshotsPatch = bytecodePatch(
    name = "Allow screenshots",
    description = "Allows taking screenshots and recording the screen in Azota Student by disabling FLAG_SECURE and screen-capture detection callbacks.",
    default = false
) {
    compatibleWith(AzotaConstants.COMPATIBILITY)
    dependsOn(azotaPairIpBypassPatch)

    execute {
        val attachMethod = NoScreenshotOnAttachedToEngineFingerprint.match().method
        val pluginClass = mutableClassDefBy(attachMethod.definingClass)

        // Hook A: Disable FLAG_SECURE in screenshotOff() by delegating to screenshotOn()
        // (clears FLAG_SECURE and persists is_screenshot_on = false) and returning true.
        val screenshotOffMethod = pluginClass.findNoScreenshotOffMethod()
        val screenshotOnMethod = pluginClass.findNoScreenshotOnMethod()
        screenshotOffMethod.addInstructions(
            0,
            """
                invoke-virtual {p0}, ${pluginClass.type}->${screenshotOnMethod.name}()Z
                const/4 v0, 0x1
                return v0
            """.trimIndent()
        )

        // Hook B: Suppress NoScreenshotPlugin's ActivityLifecycleCallbacks registration
        // without touching the R8-merged callback class shared with FirebaseMessaging.
        val registerCallbacksIdx = attachMethod.indexOfFirstInstructionOrThrow {
            opcode == Opcode.INVOKE_VIRTUAL &&
                ((this as? ReferenceInstruction)?.reference as? MethodReference)?.let { ref ->
                    ref.definingClass == "Landroid/app/Application;" &&
                        ref.name == "registerActivityLifecycleCallbacks" &&
                        ref.parameterTypes.map { it.toString() } ==
                        listOf("Landroid/app/Application\$ActivityLifecycleCallbacks;")
                } == true
        }
        attachMethod.replaceInstruction(registerCallbacksIdx, "nop")

        // Hook C: Disable Android 14+/15+ screen-capture and screen-recording callback registration.
        pluginClass.findNoScreenshotRegisterCallbacksMethod().returnEarly()
    }
}
