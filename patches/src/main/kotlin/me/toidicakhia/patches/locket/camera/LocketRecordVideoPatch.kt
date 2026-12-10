package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"
private const val MICROPHONE = "Lme/toidicakhia/extension/locket/camera/LocketMicrophone;"
private const val RECORD_VIDEO = "Lme/toidicakhia/extension/locket/camera/LocketRecordVideo;"

/**
 * Adds a "Record video" switch to Locket Extra. While it is on, Locket shows
 * the video camera mode (`video`/`longer_video` gates enabled), records up to
 * 60-second clips and applies the bitrate chosen in Locket Extra
 * (600-1,200 kbps, default 1,000 kbps). The switch is read when the feature
 * configuration and camera settings are resolved, so toggling it applies
 * after an app restart; the microphone permission is requested up front.
 */
@Suppress("unused")
val locketRecordVideoPatch = bytecodePatch(
    name = "Record video",
    description = "Shows Locket's video camera mode and records up to 60-second clips with audio " +
        "without Locket Gold. A Locket Extra switch can turn it off and a slider sets the " +
        "video bitrate.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CAMERA)
    dependsOn(locketExtraMenuPatch)
    dependsOn(locketConfigConstantsPatch)
    dependsOn(locketCameraSettingsPatch)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(0, "invoke-static {p0}, $SETTINGS->init(Landroid/content/Context;)V")
            addInstruction(1, "invoke-static {}, $SETTINGS->markRecordVideoPatchApplied()V")
        }

        // Flip the video gates to enabled in the resolved gate map.
        LocketFeatureGatesFingerprint.matchSingle().method.apply {
            val returnIndex = implementation?.instructions?.indexOfLast {
                it.opcode == Opcode.RETURN_OBJECT
            } ?: -1
            if (returnIndex < 0) {
                throw PatchException("Feature-gates builder has no object return.")
            }
            val register = (implementation!!.instructions[returnIndex] as OneRegisterInstruction).registerA
            addInstruction(
                returnIndex,
                """
                    invoke-static/range {v$register .. v$register}, $RECORD_VIDEO->enableVideoGates(Ljava/lang/Object;)Ljava/lang/Object;
                    move-result-object v$register
                """.trimIndent()
            )
        }

        // Raise both video duration limits in the resolved GoldAccess value.
        LocketGoldAccessFingerprint.matchSingle().method.apply {
            val returnIndex = implementation?.instructions?.indexOfLast {
                it.opcode == Opcode.RETURN_OBJECT
            } ?: -1
            if (returnIndex < 0) {
                throw PatchException("GoldAccess builder has no object return.")
            }
            val register = (implementation!!.instructions[returnIndex] as OneRegisterInstruction).registerA
            addInstruction(
                returnIndex,
                """
                    invoke-static/range {v$register .. v$register}, $RECORD_VIDEO->extendDurations(Ljava/lang/Object;)Ljava/lang/Object;
                    move-result-object v$register
                """.trimIndent()
            )
        }

        // Ask for the microphone permission that stock Locket never requests
        // because its stock video recorder is silent.
        LocketMainActivityOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(
                implementation!!.instructions.size - 1,
                "invoke-static {p0}, $MICROPHONE->requestIfNeeded(Landroid/app/Activity;)V"
            )
        }
    }
}
