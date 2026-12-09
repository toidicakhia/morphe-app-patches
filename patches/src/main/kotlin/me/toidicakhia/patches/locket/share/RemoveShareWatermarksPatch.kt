// patches/src/main/kotlin/me/toidicakhia/patches/locket/share/RemoveShareWatermarksPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Locket Widget Remove share watermarks patch

package me.toidicakhia.patches.locket.share

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_CAMERA_MEDIA
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.guardEmptyArrayReturnEarly
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication

private val imageMarkerDrawFingerprint = Fingerprint(
    definingClass = "Lcom/jimmydaddy/imagemarker/a;",
    returnType = "Landroid/graphics/Bitmap;",
    strings = listOf("Watermark bitmap at index "),
)

@Suppress("unused")
val removeShareWatermarksPatch = bytecodePatch(
    name = "Remove share watermarks",
    description = "Strips Locket overlay watermarks from shared History and Moment images while preserving normal saving and scaling. [Toggle in Settings: Live]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_CAMERA_MEDIA)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.REMOVE_WATERMARKS)

        val composerMethod = imageMarkerDrawFingerprint.originalMethod
        val arrayGetters = composerMethod.instructions
            .mapNotNull { (it as? ReferenceInstruction)?.reference as? MethodReference }
            .filter { ref ->
                ref.name != "<init>" &&
                    ref.parameterTypes.isEmpty() &&
                    ref.returnType.startsWith("[L")
            }
            .distinctBy { "${it.definingClass}->${it.name}${it.returnType}" }

        if (arrayGetters.size != 1) {
            throw PatchException(
                "Expected 1 watermark overlay array getter in ${composerMethod.definingClass}, found ${arrayGetters.size}."
            )
        }

        val targetRef = arrayGetters[0]
        val targetClass = mutableClassDefBy(targetRef.definingClass)
        val targetMethod = targetClass.methods.firstOrNull { method ->
            method.name == targetRef.name &&
                method.parameterTypes.isEmpty() &&
                method.returnType == targetRef.returnType
        } ?: throw PatchException(
            "Unable to locate mutable watermark getter ${targetRef.definingClass}->${targetRef.name}()${targetRef.returnType}."
        )

        targetMethod.guardEmptyArrayReturnEarly(PatchFeatureId.REMOVE_WATERMARKS, targetMethod.returnType)
    }
}
