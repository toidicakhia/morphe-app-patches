package me.toidicakhia.patches.locket.share

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11n
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21t
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction22c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction35c
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableTypeReference
import me.toidicakhia.patches.locket.LocketCategories
import me.toidicakhia.patches.locket.LocketMainApplicationOnCreateFingerprint
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"
private const val COMPOSER_CLASS = "Lcom/jimmydaddy/imagemarker/a;"

/**
 * The share composer builds its watermark overlays from a zero-argument array
 * getter on the image-marker class. Returning an empty array from that getter
 * (gated by the Locket Extra switch) strips the overlays from shared images
 * while leaving normal saving and scaling untouched.
 */
@Suppress("unused")
val locketRemoveShareWatermarksPatch = bytecodePatch(
    name = "Remove share watermarks",
    description = "Strips Locket overlays when sharing images. A Locket Extra switch can turn it off.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CAMERA)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(2, "invoke-static {}, $SETTINGS->markRemoveShareWatermarksPatchApplied()V")
        }

        val composerClass = mutableClassDefBy(COMPOSER_CLASS)
        val composerMethod = composerClass.methods.firstOrNull { method ->
            method.returnType == "Landroid/graphics/Bitmap;" &&
                method.instructions.any { insn ->
                    (insn as? ReferenceInstruction)?.reference?.toString()
                        ?.contains("Watermark bitmap at index") == true
                }
        } ?: throw PatchException("Could not locate the image-marker composer in $COMPOSER_CLASS.")

        val arrayGetters = composerMethod.instructions
            .mapNotNull { (it as? ReferenceInstruction)?.reference as? MethodReference }
            .filter { ref -> ref.parameterTypes.isEmpty() && ref.returnType.startsWith("[L") }
            .distinctBy { "${it.definingClass}->${it.name}${it.returnType}" }
        if (arrayGetters.size != 1) {
            throw PatchException(
                "Expected 1 watermark overlay array getter in ${composerMethod.definingClass}, " +
                    "found ${arrayGetters.size}."
            )
        }
        val ref = arrayGetters[0]
        val targetClass = mutableClassDefBy(ref.definingClass)
        val targetMethod = targetClass.methods.firstOrNull { method ->
            method.name == ref.name &&
                method.parameterTypes.isEmpty() &&
                method.returnType == ref.returnType
        } ?: throw PatchException(
            "Unable to locate mutable watermark getter ${ref.definingClass}->${ref.name}()${ref.returnType}."
        )

        val implementation = targetMethod.implementation
            ?: throw PatchException("Watermark getter ${ref.name} has no body.")
        if (implementation.registerCount < 2) {
            throw PatchException("Watermark getter ${ref.name} has an unexpected register layout.")
        }
        val scratch = implementation.registerCount - 2
        val stock = implementation.newLabelForIndex(0)
        val checkRef = ImmutableMethodReference(
            SETTINGS, "isRemoveShareWatermarksEnabled", emptyList(), "Z"
        )
        implementation.addInstruction(
            0,
            BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, checkRef)
        )
        implementation.addInstruction(1, BuilderInstruction11x(Opcode.MOVE_RESULT, scratch))
        implementation.addInstruction(2, BuilderInstruction21t(Opcode.IF_EQZ, scratch, stock))
        implementation.addInstruction(3, BuilderInstruction11n(Opcode.CONST_4, scratch, 0))
        implementation.addInstruction(
            4,
            BuilderInstruction22c(Opcode.NEW_ARRAY, scratch, scratch, ImmutableTypeReference(ref.returnType))
        )
        implementation.addInstruction(5, BuilderInstruction11x(Opcode.RETURN_OBJECT, scratch))
    }
}
