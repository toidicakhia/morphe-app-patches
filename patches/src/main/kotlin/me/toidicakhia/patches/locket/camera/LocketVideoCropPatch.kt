package me.toidicakhia.patches.locket.camera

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
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val VIDEO_CROP =
    "Lme/toidicakhia/extension/locket/camera/LocketVideoCrop;"

/**
 * The native video transformer always re-encodes through Media3 with a square
 * presentation. When the source already has the requested square size (and
 * stays under Locket's ~10 MB upload ceiling) the helper stream-copies the
 * file and the transformer call is skipped entirely. Otherwise a bitrate
 * plan is staged from the source metadata and applied to the encoder
 * settings the transformer builds, so the output stays under the upload
 * ceiling.
 */
@Suppress("unused")
val locketVideoCropPatch = bytecodePatch(
    name = "Skip redundant video crop",
    description = "Copies a video that already matches the crop size instead of re-encoding it, " +
        "and caps the remaining Media3 transcode so uploads stay under Locket's ~10 MB limit.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CAMERA)
    extendWith("extensions/extension.mpe")

    execute {
        val method = LocketVideoTransformFingerprint.matchSingle().method

        // Entry hook: identity copy short-circuits the suspend function with
        // Unit; otherwise stage the adaptive bitrate plan for this call.
        // Parameters occupy the top registers: this, input file, output file,
        // poster file, wide long, square size (int), continuation.
        val registerCount = method.implementation?.registerCount
            ?: throw PatchException("Video transformer entry has no body.")
        val inputRegister = registerCount - 7
        val outputRegister = registerCount - 6
        val sizeRegister = registerCount - 2
        method.addInstructions(
            0,
            """
                move-object v1, v$inputRegister
                move-object v2, v$outputRegister
                move v3, v$sizeRegister
                invoke-static {v1, v2, v3}, $VIDEO_CROP->copyIfIdentityFile(Ljava/io/File;Ljava/io/File;I)Z
                move-result v0
                if-eqz v0, :stock
                sget-object v0, Lkotlin/Unit;->a:Lkotlin/Unit;
                return-object v0
                :stock
                invoke-virtual {v1}, Ljava/io/File;->getAbsolutePath()Ljava/lang/String;
                move-result-object v1
                int-to-double v2, v3
                int-to-double v4, v3
                invoke-static {v1, v2, v4}, $VIDEO_CROP->stagePlan(Ljava/lang/String;DD)V
            """.trimIndent()
        )

        // Apply the staged bitrate to the encoder settings the transformer
        // constructs (only present when the stock path customizes them).
        val body = method.instructions.toList()
        val insertions = mutableListOf<Pair<Int, Int>>()
        for (index in body.indices) {
            val reference = (body[index] as? ReferenceInstruction)?.reference ?: continue
            if (!reference.toString().contains("Lalf;-><init>")) {
                continue
            }
            val instanceIndex = (index - 1 downTo maxOf(0, index - 25)).firstOrNull { candidate ->
                body[candidate].opcode == Opcode.NEW_INSTANCE
            } ?: throw PatchException("Could not find the encoder settings allocation.")
            val register = (body[instanceIndex] as OneRegisterInstruction).registerA
            insertions += (index + 1) to register
        }
        for ((insertIndex, register) in insertions.sortedByDescending { it.first }) {
            method.addInstruction(
                insertIndex,
                """
                    invoke-static/range {v$register .. v$register}, $VIDEO_CROP->applyPendingBitrate(Ljava/lang/Object;)Ljava/lang/Object;
                    move-result-object v$register
                """.trimIndent()
            )
        }
    }
}
