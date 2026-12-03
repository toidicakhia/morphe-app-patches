package me.toidicakhia.patches.locket

import app.morphe.patcher.patch.resourcePatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

/**
 * Hermes bytecode of `isApiLevelInRange(platformApiLevel, range)` in the
 * Locket 1.247.3 bundle. The function reads `range.min`/`range.max`, treating
 * missing bounds as -Infinity/Infinity, and returns whether the API level is
 * inside the range.
 *
 * The capture handler calls it only to decide whether the slow full
 * `takePhoto` path is required:
 *
 *   isApiLevelInRange(platformApiLevel, takePhotoApiLevels) ||
 *       captureMethod === 'takePhoto'
 *
 * Locket ships `take_photo_api_levels = { min: 34 }`, so on Android 14+ the
 * shipped `takeSnapshot` default is ignored and every capture uses
 * `takePhoto`. Returning false here keeps an explicit
 * `captureMethod: "takePhoto"` from Remote Config untouched.
 */
private val API_LEVEL_RANGE_PATTERN = (
    "6c0201760476038200036e0101aa0c000181000103be08000403008e068100010336030001b536010002" +
        "b011000304900700110001049217007704ba0e03047003000000000000f0ff150002039215007703ba0c" +
        "0103300339010303e76a130002015c00"
    ).hexToByteArray()

/**
 * Switches Android 14+ devices from `takePhoto` to Locket's shipped
 * `takeSnapshot` path. The change is opt-in because `takeSnapshot` captures
 * the current preview frame: focus and exposure may still be settling, and
 * HDR/multi-frame processing from a full capture is lost.
 */
@Suppress("unused")
val locketFastCameraPatch = resourcePatch(
    name = "Faster camera shutter",
    description = "Uses fast preview-frame capture on Android 14+ instead of a full photo. " +
        "Focus and exposure may not have settled, and HDR or low-light quality can drop.",
    default = false
) {
    compatibleWith(LOCKET_COMPATIBILITY)

    finalize {
        val bundle = get(HERMES_BUNDLE_PATH)
        val bytecode = bundle.readBytes()
        bytecode.requireHermes96(HERMES_BUNDLE_PATH)

        // LoadConstFalse r0; Ret r0, padded over the original body.
        bytecode.stubHermesBoolGetter(
            API_LEVEL_RANGE_PATTERN,
            value = false,
            label = "isApiLevelInRange"
        )

        bundle.writeBytes(bytecode)
    }
}
