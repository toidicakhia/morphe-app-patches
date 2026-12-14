// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "config-constants-patch-3dfe5f": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.patches.locket

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val RUNTIME = "Lme/toidicakhia/extension/locket/LocketRuntime;"
private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"

internal val locketConfigConstantsPatch = bytecodePatch(
    description = "Publishes the Locket Extra switch values to the native feature configuration."
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(0, "invoke-static {p0}, $SETTINGS->init(Landroid/content/Context;)V")
        }

        val method = LocketConfigSnapshotFingerprint.matchSingle().method
        val instructions = method.instructions.toList()
        var constructorIndex = -1
        var mapRegister = -1
        for ((index, instruction) in instructions.withIndex()) {
            val reference = (instruction as? ReferenceInstruction)?.reference ?: continue
            if (reference.toString().contains("Lq85;-><init>(JLjava/util/Map;)V")) {
                constructorIndex = index

                mapRegister = (instruction as FiveRegisterInstruction).registerF
                break
            }
        }
        if (constructorIndex < 0) {
            throw PatchException("Could not locate the feature-configuration snapshot constructor call.")
        }
        method.addInstruction(
            constructorIndex,
            "invoke-static {v$mapRegister}, $RUNTIME->addConfigConstants(Ljava/util/Map;)V"
        )
    }
}
