package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction23x
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import me.toidicakhia.patches.locket.LocketCameraLayoutFingerprint
import me.toidicakhia.patches.locket.LocketCategories
import me.toidicakhia.patches.locket.LocketMainActivityOnCreateFingerprint
import me.toidicakhia.patches.locket.LocketMainApplicationOnCreateFingerprint
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"
private const val COMPACT_SCALE = "Lme/toidicakhia/extension/locket/camera/LocketCompactPreviewScale;"

/**
 * Keeps the camera controls on-screen on short cover displays (e.g. Galaxy
 * Z Flip5 outer screen, 720x748). The camera layout budget in `c22.a`
 * derives the preview side from the maximum width and floors the leftover
 * spacing at zero even when the square already exceeds the vertical budget,
 * pushing the shutter and flip controls off the bottom. When the remaining
 * budget goes negative this patch reduces the preview side by the deficit
 * plus a 48dp navigation allowance (floored at 48dp) and zeroes the
 * leftover, so preview + controls fit the available height. Tall screens
 * keep a positive budget and are unaffected. Disabling the patch restores
 * the stock calculation.
 */
@Suppress("unused")
val locketCompactCameraPreviewPatch = bytecodePatch(
    name = "Compact camera preview for small screens",
    description = "Shrinks the camera preview and shutter buttons on short " +
        "cover-screen viewports so the controls stay on-screen. Tall screens are unchanged.",
    default = false
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CAMERA)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(1, "invoke-static {}, $SETTINGS->markCompactPreviewPatchApplied()V")
        }
        LocketMainActivityOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(1, "invoke-static {p0}, $COMPACT_SCALE->apply(Landroid/app/Activity;)V")
        }

        val method = LocketCameraLayoutFingerprint.matchSingle().method
        val instructions = method.implementation!!.instructions.toList()

        fun registersAt(position: Int) = instructions.getOrNull(position) as? BuilderInstruction23x

        val sites = instructions.indices.filter { index ->
            val sub = registersAt(index)
            val div = registersAt(index + 1)
            sub?.opcode == Opcode.SUB_FLOAT &&
                sub.registerA == 5 && sub.registerB == 5 && sub.registerC == 16 &&
                div?.opcode == Opcode.DIV_FLOAT &&
                div.registerA == 5 && div.registerB == 5 && div.registerC == 18
        }
        if (sites.size != 1) {
            throw PatchException(
                "Expected one camera layout budget site in Lc22;->a, found ${sites.size}."
            )
        }
        val site = sites.single()
        val hasWidthFraction = (maxOf(0, site - 24)..site).any { index ->
            (instructions[index] as? NarrowLiteralInstruction)?.narrowLiteral == 0x3df5c28f
        }
        if (!hasWidthFraction) {
            throw PatchException(
                "Camera layout budget site in Lc22;->a lacks the 0.12f width fraction anchor."
            )
        }

        method.addInstructions(
            site + 1,
            """
                const/high16 v19, 0x0
                cmpg-float v19, v5, v19
                if-gez v19, :cover_budget_done
                add-float v7, v7, v5
                const/high16 v19, 0x42400000
                sub-float v7, v7, v19
                const/high16 v19, 0x42400000
                cmpg-float v5, v7, v19
                if-gez v5, :cover_preview_ready
                move/from16 v7, v19
                :cover_preview_ready
                const/high16 v5, 0x0
                :cover_budget_done
            """.trimIndent()
        )

        // Shutter/gallery/flip size: v33 = maxHeight * 0.12 computed above,
        // passed through k22.D0 into e42.a as the button size float.
        val mulSites = instructions.indices.filter { index ->
            val mul = registersAt(index)
            mul?.opcode == Opcode.MUL_FLOAT &&
                mul.registerA == 33 && mul.registerB == 5 && mul.registerC == 18
        }
        if (mulSites.size != 1) {
            throw PatchException(
                "Expected one shutter size computation in Lc22;->a, found ${mulSites.size}."
            )
        }
        method.addInstructions(
            mulSites.single() + 1,
            """
                div-float v19, v5, v17
                const/high16 v17, 0x3fc00000
                cmpg-float v19, v19, v17
                if-gez v19, :compact_shutter_done
                const/high16 v19, 0x3f600000
                mul-float v33, v33, v19
                :compact_shutter_done
            """.trimIndent()
        )
    }
}
