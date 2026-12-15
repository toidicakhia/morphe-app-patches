package me.toidicakhia.patches.locket.privacy

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

// LocationManagerCompat.getCurrentLocation Consumer (`fw.accept`).
private object CurrentLocationConsumerFingerprint : Fingerprint(
    definingClass = "Lfw;",
    name = "accept",
    parameters = listOf("Ljava/lang/Object;"),
    returnType = "V"
)

// LocationManager.requestLocationUpdates LocationListener (`hw.onLocationChanged`).
private object LocationUpdateListenerFingerprint : Fingerprint(
    definingClass = "Lhw;",
    name = "onLocationChanged",
    parameters = listOf("Landroid/location/Location;"),
    returnType = "V"
)

// Coroutine that reads LocationManager.getLastKnownLocation before falling back.
private object LastKnownLocationCoroutineFingerprint : Fingerprint(
    definingClass = "Lyc;",
    name = "invokeSuspend",
    parameters = listOf("Ljava/lang/Object;"),
    returnType = "Ljava/lang/Object;"
)

private const val SPOOFS = "Lme/toidicakhia/extension/locket/spoof/LocketSpoofs;"
private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"

@Suppress("unused")
val locketLocationSpoofPatch = bytecodePatch(
    name = "[Indev] Spoof location (weather)",
    description = "[Indev] Reports custom coordinates to the weather/location overlays, so weather " +
        "and place names show for the spoofed location. Set coordinates in Locket Extra.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.PRIVACY)
    dependsOn(locketExtraMenuPatch)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(0, "invoke-static {p0}, $SETTINGS->init(Landroid/content/Context;)V")
            addInstruction(1, "invoke-static {}, $SETTINGS->markLocationSpoofPatchApplied()V")
        }

        val consumerMethod = CurrentLocationConsumerFingerprint.matchSingle().method
        val checkCastIndex = consumerMethod.instructions.indexOfFirst { instruction ->
            instruction.opcode == Opcode.CHECK_CAST
        }
        if (checkCastIndex < 0) {
            throw PatchException("Could not find Location check-cast in Lfw;->accept.")
        }
        consumerMethod.addInstructions(
            checkCastIndex + 1,
            """
                invoke-static {p1}, $SPOOFS->spoofLocation(Landroid/location/Location;)Landroid/location/Location;
                move-result-object p1
            """.trimIndent()
        )

        LocationUpdateListenerFingerprint.matchSingle().method.addInstructions(
            0,
            """
                invoke-static {p1}, $SPOOFS->spoofLocation(Landroid/location/Location;)Landroid/location/Location;
                move-result-object p1
            """.trimIndent()
        )

        val lastKnownMethod = LastKnownLocationCoroutineFingerprint.matchSingle().method
        val lastKnownBody = lastKnownMethod.instructions.toList()
        val getLastKnownIndex = lastKnownBody.indices.firstOrNull { index ->
            (lastKnownBody[index] as? ReferenceInstruction)?.reference?.toString()
                ?.contains("Landroid/location/LocationManager;->getLastKnownLocation(Ljava/lang/String;)Landroid/location/Location;") == true
        } ?: throw PatchException("Could not find getLastKnownLocation in Lyc;->invokeSuspend.")
        val moveResultIndex = (getLastKnownIndex + 1..minOf(lastKnownBody.lastIndex, getLastKnownIndex + 3))
            .firstOrNull { candidate -> lastKnownBody[candidate].opcode == Opcode.MOVE_RESULT_OBJECT }
            ?: throw PatchException("Could not find getLastKnownLocation result register.")
        val locReg = (lastKnownBody[moveResultIndex] as OneRegisterInstruction).registerA
        lastKnownMethod.addInstructions(
            moveResultIndex + 1,
            """
                invoke-static/range {v$locReg .. v$locReg}, $SPOOFS->spoofLocation(Landroid/location/Location;)Landroid/location/Location;
                move-result-object v$locReg
            """.trimIndent()
        )
    }
}
