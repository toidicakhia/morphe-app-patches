// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "camera-settings-patch-6292ed": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import me.toidicakhia.patches.locket.LocketCameraSettingsResolveFingerprint
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val CAMERA_SETTINGS =
    "Lme/toidicakhia/extension/locket/camera/LocketCameraSettings;"

internal val locketCameraSettingsPatch = bytecodePatch(
    description = "Adjusts the resolved camera settings for the Locket Extra switches."
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    extendWith("extensions/extension.mpe")

    execute {
        val method = LocketCameraSettingsResolveFingerprint.matchSingle().method
        val instructions = method.implementation?.instructions?.toList()
            ?: throw PatchException("Camera settings resolver has no body.")

        val returns = mutableListOf<Pair<Int, Int>>()
        for (index in instructions.indices) {
            val instruction = instructions[index]
            if (instruction.opcode != Opcode.RETURN_OBJECT) {
                continue
            }
            val constructorNearby = (index - 1 downTo maxOf(0, index - 3)).any { candidate ->
                (instructions[candidate] as? ReferenceInstruction)?.reference
                    ?.toString()?.contains("Lva4;-><init>") == true
            }
            if (constructorNearby) {
                returns += index to (instruction as OneRegisterInstruction).registerA
            }
        }
        if (returns.isEmpty()) {
            throw PatchException("Could not locate a camera settings return site.")
        }

        for ((index, register) in returns.sortedByDescending { it.first }) {
            method.addInstruction(
                index,
                """
                    invoke-static/range {v$register .. v$register}, $CAMERA_SETTINGS->adjust(Ljava/lang/Object;)Ljava/lang/Object;
                    move-result-object v$register
                """.trimIndent()
            )
        }
    }
}
