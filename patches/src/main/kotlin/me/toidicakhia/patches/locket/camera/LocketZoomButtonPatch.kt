package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.resourcePatch
import me.toidicakhia.patches.locket.HERMES_BUNDLE_PATH
import me.toidicakhia.patches.locket.LocketCategories
import me.toidicakhia.patches.locket.replaceHermesFunctionBody
import me.toidicakhia.patches.locket.requireHermes96
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY
import me.toidicakhia.patches.util.HermesBytecodeBuilder
import me.toidicakhia.patches.util.Label
import me.toidicakhia.patches.util.hexToByteArray
import me.toidicakhia.patches.util.uniqueOffset

private const val OP_LESS = 0x12
private const val OP_LESS_EQUAL = 0x13
private const val OP_JUMP_LESS = 0x98
private const val OP_JUMP_LESS_EQUAL = 0xA0

/**
 * Home's camera overlay render condition in Locket 1.247.3:
 *
 *   Less r50, r59, r58
 *
 * `r59` is `minZoom` and `r58` is `neutralZoom`. Home only renders
 * `CameraZoomOverlay` when the device reports an ultra-wide minimum zoom
 * (`minZoom < neutralZoom`). Android cameras report both values as 1, so the
 * button never appears.
 */
private val HOME_ZOOM_CONDITION = "12323b3a".hexToByteArray()

/**
 * `getNextZoomValue(neutralZoom, currentZoom, minZoom)` in Locket 1.247.3. The
 * stock function only toggles between `neutralZoom` and `minZoom`, so it is a
 * no-op when both are 1.
 */
private val GET_NEXT_ZOOM_VALUE = (
    "6c00016c02026c0103981000029a080102a00602005c005c015c00"
    ).hexToByteArray()

/**
 * The front camera shows an icon instead of the zoom value. `JLess` selects
 * `ic_collapse_content` only while the display value is below 1x; the patched
 * `JLessEqual` also selects it at 1x so a tap visibly switches to 2x.
 */
private val ZOOM_BUTTON_ICON_CONDITION = "983706092e0d0109".hexToByteArray()

/**
 * Shows Locket's built-in camera zoom overlay on every device. Tapping the
 * button toggles 1x/2x digital zoom; pinch-to-zoom is unchanged.
 *
 * Resource patches run their finalize blocks in reverse name order. The
 * "Camera..." name makes this block run after the patches that replace Home
 * ("Locket..." and "Microphone...") so it edits their final Home body.
 */
internal val locketZoomButtonPatch = resourcePatch(
    name = "Camera zoom button",
    description = "Shows Locket's camera zoom button on every device. Tapping it toggles " +
        "between 1x and 2x digital zoom; pinch-to-zoom still works continuously.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CAMERA)

    finalize {
        val bundle = get(HERMES_BUNDLE_PATH)
        val bytecode = bundle.readBytes()
        bytecode.requireHermes96(HERMES_BUNDLE_PATH)

        // Show the overlay when minZoom == neutralZoom too. It stays hidden if a
        // camera reports a minimum zoom above its neutral zoom.
        val conditionOffset = bytecode.uniqueOffset(
            HOME_ZOOM_CONDITION,
            "Home's zoom-button condition"
        )
        if (bytecode[conditionOffset] != OP_LESS.toByte()) {
            throw PatchException("Unexpected Home zoom-button condition opcode.")
        }
        bytecode[conditionOffset] = OP_LESS_EQUAL.toByte()

        val iconOffset = bytecode.uniqueOffset(
            ZOOM_BUTTON_ICON_CONDITION,
            "CameraOverlayZoomButton's icon condition"
        )
        if (bytecode[iconOffset] != OP_JUMP_LESS.toByte()) {
            throw PatchException("Unexpected CameraOverlayZoomButton icon condition opcode.")
        }
        bytecode[iconOffset] = OP_JUMP_LESS_EQUAL.toByte()

        // Toggle between 1x (neutral) and 2x digital zoom. This replaces the
        // stock toggle that only knows the minimum and neutral zoom levels.
        val twoX = Label()
        val nextZoom = HermesBytecodeBuilder().apply {
            loadParam(0, 1) // neutralZoom
            loadParam(2, 2) // current zoom
            strictEq(1, 2, 0)
            jmpTrue(twoX, 1)
            ret(0)
            mark(twoX)
            loadConstInt(1, 2)
            ret(1)
        }.build()
        bytecode.replaceHermesFunctionBody(
            pattern = GET_NEXT_ZOOM_VALUE,
            replacement = nextZoom,
            label = "getNextZoomValue()"
        )

        bundle.writeBytes(bytecode)
    }
}
