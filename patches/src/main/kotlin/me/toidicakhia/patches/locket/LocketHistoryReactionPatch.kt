package me.toidicakhia.patches.locket

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.resourcePatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val PATCH_NAME = "Fix reactions in History"

/**
 * Hermes bytecode of the anonymous send generator inside
 * `ReactionSelectorWithEmojiPicker`, the reaction bar used by the History
 * screen. The function builds the Firebase `reactToMoment` payload:
 *
 *   LoadParam r5, 1          ; moment
 *   LoadParam r4, 2          ; reaction
 *   LoadParam r1, 3          ; intensity (press duration mapped to 0.0..1.0)
 *   ...
 *   PutNewOwnById r2, r1, "intensity"
 *
 * Locket's `reactToMoment` endpoint treats intensity as an integer
 * (`google.protobuf.Int64Value` in the REST schema). History is the only
 * caller that sends the fractional press-duration value; the catch-up and
 * poll reaction paths always send 0. The server rejects the fractional
 * payload, so the reaction is never recorded even though the local animation
 * plays.
 *
 * Replace only the intensity `LoadParam` with `LoadConstUInt8 r1, 0` (the same
 * three-byte length). The local reaction animation still uses the computed
 * intensity; only the network payload is clamped.
 */
private val HISTORY_SEND_PATTERN =
    "6c05016c04026c01032902022e02020b370302013bcd".hexToByteArray()

/** Offset of `LoadParam r1, 3` inside [HISTORY_SEND_PATTERN]. */
private const val INTENSITY_LOAD_OFFSET = 6

/** `LoadConstUInt8 r1, 0` in Hermes 96. */
private val ZERO_INTENSITY_LOAD = "6e0100".hexToByteArray()

/**
 * Fixes the reaction icons under History. The History reaction bar sends the
 * press-duration intensity as a fractional number, which `reactToMoment`
 * rejects, so tapping an icon does nothing. Sending 0 makes History match the
 * catch-up and poll reaction paths that already work.
 */
@Suppress("unused")
val locketHistoryReactionPatch = resourcePatch(
    name = PATCH_NAME,
    description = "Fixes tapping the reaction icons under History. Locket's History send " +
        "path includes the fractional press-duration intensity in the reactToMoment payload, " +
        "while the API expects an integer, so the reaction is rejected before it is recorded. " +
        "Sends intensity 0 like the catch-up and poll reaction paths.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)

    finalize {
        val bundle = get(HERMES_BUNDLE_PATH)
        val bytecode = bundle.readBytes()
        bytecode.requireHermes96(HERMES_BUNDLE_PATH)

        val offset = bytecode.indexOfSequence(HISTORY_SEND_PATTERN)
        if (offset == -1) {
            throw PatchException(
                "Could not locate the History reaction send function in $HERMES_BUNDLE_PATH."
            )
        }
        if (bytecode.indexOfSequence(HISTORY_SEND_PATTERN, offset + 1) != -1) {
            throw PatchException(
                "The History reaction send function is not unique in $HERMES_BUNDLE_PATH."
            )
        }

        ZERO_INTENSITY_LOAD.copyInto(bytecode, offset + INTENSITY_LOAD_OFFSET)
        bytecode.rehashHermes()
        bundle.writeBytes(bytecode)
    }
}

private fun String.hexToByteArray(): ByteArray =
    chunked(2).map { it.toInt(16).toByte() }.toByteArray()
