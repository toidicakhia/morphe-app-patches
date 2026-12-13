package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.WideLiteralInstruction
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

        // Raise the capture state's video duration limit (its long parameter
        // third from the end of the parameter registers: ..., J, Z) to 60s.
        // Every stock construction path defaults it to 2500ms. The register
        // is derived from the actual parameter widths (`this` plus the
        // parameters before the duration long) so parameter-list changes
        // cannot silently shift it.
        val captureStateInit = LocketCaptureStateInitFingerprint.matchSingle().method
        val captureRegisters = captureStateInit.implementation?.registerCount
            ?: throw PatchException("CaptureState constructor has no body.")
        val captureWidths = captureStateInit.parameters.map {
            if (it.type == "J" || it.type == "D") 2 else 1
        }
        val durationRegister = captureRegisters - captureWidths.sum() - 1 +
            captureWidths.subList(0, captureWidths.lastIndex - 1).sum() + 1
        captureStateInit.addInstructions(
            0,
            "const-wide v$durationRegister, 0xea60"
        )

        // Raise the recording-start validation bound (10001 -> 60001) in the
        // method that hands the duration to the recorder output options.
        var patchedBounds = 0
        for (match in LocketRecordingDurationCheckFingerprint.matchAll()) {
            val method = match.method
            val body = method.instructions.toList()
            val setsDuration = body.any { instruction ->
                (instruction as? ReferenceInstruction)?.reference?.toString()
                    ?.contains("Lgv4;->W(J)V") == true
            }
            if (!setsDuration) {
                continue
            }
            for (index in body.indices.reversed()) {
                val instruction = body[index]
                val literalValue = when (instruction) {
                    is NarrowLiteralInstruction -> instruction.narrowLiteral.toLong()
                    is WideLiteralInstruction -> instruction.wideLiteral
                    else -> null
                }
                if (literalValue == 10001L) {
                    val register = (instruction as OneRegisterInstruction).registerA
                    method.replaceInstruction(index, "const-wide v$register, 0xea61")
                    patchedBounds++
                }
            }
        }
        if (patchedBounds == 0) {
            throw PatchException("Could not locate the recording duration validation.")
        }

        // Raise the capture trigger's matching duration validation bound.
        val triggerMethod = LocketCaptureTriggerDurationCheckFingerprint.matchSingle().method
        val triggerBody = triggerMethod.instructions.toList()
        var patchedTrigger = false
        for (index in triggerBody.indices.reversed()) {
            val instruction = triggerBody[index]
            val literalValue = when (instruction) {
                is NarrowLiteralInstruction -> instruction.narrowLiteral.toLong()
                is WideLiteralInstruction -> instruction.wideLiteral
                else -> null
            }
            if (literalValue == 10001L) {
                val register = (instruction as OneRegisterInstruction).registerA
                triggerMethod.replaceInstruction(index, "const-wide v$register, 0xea61")
                patchedTrigger = true
            }
        }
        if (!patchedTrigger) {
            throw PatchException("Could not locate the capture trigger duration validation.")
        }

        // Raise both video duration limits at GoldAccess construction so
        // every instance (including the stock 2500ms default used as the
        // initial state) carries 60s. The duration parameters are the fifth
        // and sixth constructor parameters (indexes 4 and 5); their
        // registers are derived from the actual parameter widths (`this`
        // plus the preceding parameters) so trailing parameter changes —
        // 2.2.3 adds a boolean after the Long — cannot silently shift them
        // onto neighbouring registers.
        val goldAccessInit = LocketGoldAccessInitFingerprint.matchSingle().method
        val paramRegisters = goldAccessInit.implementation?.registerCount
            ?: throw PatchException("GoldAccess constructor has no body.")
        val goldWidths = goldAccessInit.parameters.map {
            if (it.type == "J" || it.type == "D") 2 else 1
        }
        val standardRegister = paramRegisters - goldWidths.sum() - 1 +
            goldWidths.subList(0, 4).sum() + 1
        val goldRegister = standardRegister + goldWidths[4]
        goldAccessInit.addInstructions(
            0,
            """
                const-wide v$standardRegister, 0xea60
                const-wide v$goldRegister, 0xea60
            """.trimIndent()
        )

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
