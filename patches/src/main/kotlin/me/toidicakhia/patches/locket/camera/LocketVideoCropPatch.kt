package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction10x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21t
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction35c
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val VIDEO_CROP =
    "Lme/toidicakhia/extension/locket/camera/LocketVideoCrop;"
private const val VIDEO_ENCODER =
    "Lme/toidicakhia/extension/locket/camera/LocketVideoEncoder;"

/**
 * `VideoTransformer.cropVideo(path, width, height, promise)` always starts a
 * Media3 `Transformer` with a square `Presentation` effect. That effect is a
 * no-op only when the recorded video already has the requested width and
 * height, but the transformer still decodes and re-encodes the whole file.
 *
 * The guard below asks the extension to stream-copy the file in that case. It
 * resolves the same `{ path, durationMs }` promise result as the transformer
 * and lets the stock code run for every video that still needs a real crop.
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
        LocketVideoTransformerCropFingerprint.matchSingle().method.apply {
            val implementation = implementation
                ?: throw PatchException("VideoTransformer.cropVideo() has no body.")
            val body = instructions
            // After File.createTempFile(...) the method converts both crop
            // dimensions to ints:
            //
            //   double-to-int v5, v5
            //   double-to-int v6, v7
            //   const/4 v7, #1
            //   invoke-static {v5, v6, v7}, LD3/e1;->j(III)LD3/e1;
            //
            // v0 holds the output file, v4 the source URI, v5/v6 the target
            // size and v9 the Promise.
            //
            // The conversion sequence is located dynamically instead of by
            // fixed index: the kazexor-ported Video Speed patch prepends its
            // own hook instructions to this method (between the conversions
            // and the const/4), shifting the stock prologue, and a fixed
            // index would then fail the check below. The guard therefore
            // anchors on the const/4 immediately preceding the LD3/e1;->j
            // invoke that consumes the converted dimensions.
            val convIndex = body.indices.firstOrNull { index ->
                body[index].opcode == Opcode.DOUBLE_TO_INT &&
                    body.getOrNull(index + 1)?.opcode == Opcode.DOUBLE_TO_INT
            } ?: throw PatchException(
                "VideoTransformer.cropVideo() has an unexpected prologue."
            )
            val guardIndex = (convIndex + 2 until body.size).firstOrNull { index ->
                body[index].opcode == Opcode.CONST_4 &&
                    (index + 1..minOf(index + 3, body.size - 1)).any { next ->
                        (body[next] as? com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction)
                            ?.reference?.let { ref ->
                                ref is com.android.tools.smali.dexlib2.iface.reference.MethodReference &&
                                    ref.name == "j" && ref.parameterTypes.size == 3
                            } == true
                    }
            } ?: throw PatchException(
                "VideoTransformer.cropVideo() has an unexpected prologue."
            )
            val original = implementation.newLabelForIndex(guardIndex)
            val copyIfIdentity = ImmutableMethodReference(
                VIDEO_CROP,
                "copyIfIdentity",
                listOf(
                    "Ljava/lang/String;",
                    "Ljava/io/File;",
                    "I",
                    "I",
                    "Ljava/lang/Object;"
                ),
                "Z"
            )

            implementation.addInstruction(
                guardIndex,
                BuilderInstruction35c(
                    Opcode.INVOKE_STATIC,
                    5,
                    4,
                    0,
                    5,
                    6,
                    9,
                    copyIfIdentity
                )
            )
            implementation.addInstruction(guardIndex + 1, BuilderInstruction11x(Opcode.MOVE_RESULT, 1))
            implementation.addInstruction(guardIndex + 2, BuilderInstruction21t(Opcode.IF_EQZ, 1, original))
            implementation.addInstruction(guardIndex + 3, BuilderInstruction10x(Opcode.RETURN_VOID))

            // Probe the source and lower the target bitrate/resolution when the
            // clip would otherwise exceed Locket's ~10 MB upload ceiling. The
            // plan is staged before the doubles are converted to ints.
            this.addInstructions(
                convIndex,
                """
                    invoke-static/range {p2 .. p5}, $VIDEO_CROP->scaleWidth(DD)D
                    move-result-wide p2
                    invoke-static/range {p2 .. p5}, $VIDEO_CROP->scaleHeight(DD)D
                    move-result-wide p4
                """.trimIndent()
            )
            this.addInstructions(
                0,
                "invoke-static/range {p1 .. p5}, " +
                    "$VIDEO_CROP->stagePlan(Ljava/lang/String;DD)V"
            )
        }

        // The staged bitrate must be applied by Media3's encoder factory. This
        // lives here (instead of the Record video patch) so camera-roll videos
        // keep the adaptive cap even when the recorded-video switch is off.
        LocketVideoEncoderFactoryInitFingerprint.matchSingle().method.apply {
            addInstruction(
                1,
                "invoke-static {p1}, $VIDEO_ENCODER->configureEncoderBuilder(Ljava/lang/Object;)V"
            )
        }
    }
}
