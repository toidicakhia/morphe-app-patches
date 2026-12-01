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
 *   PutNewOwnById r2, r5, "owner_uid"
 *   PutNewOwnById r2, r4, "reaction"
 *   PutNewOwnById r2, r1, "intensity"
 *
 * Locket's current `reactToMoment` request only has `moment_uid`, `reaction`,
 * `intensity` and `from_memory` (see the iOS 2.75.0 request model and the
 * Python SDK). It has no `owner_uid`, so the stale Android field is rejected
 * by the request validation before the reaction is recorded, even though the
 * local animation plays.
 *
 * Delete `owner_uid` from the fresh payload object (`DelById` of a missing
 * property is a no-op) and keep sending intensity 0 so the payload matches the
 * working catch-up and poll reaction paths.
 */
private val HISTORY_SEND_PATTERN =
    "6c05016c04026c01032902022e02020b370302013bcd".hexToByteArray()

/** Offset of `LoadParam r1, 3` inside [HISTORY_SEND_PATTERN]. */
private const val INTENSITY_LOAD_OFFSET = 6

/** `LoadConstUInt8 r1, 0` in Hermes 96. */
private val ZERO_INTENSITY_LOAD = "6e0100".hexToByteArray()

/**
 * `GetByIdShort r5, r5, "user"` followed by
 * `PutNewOwnById r2, r5, "owner_uid"` in the History send generator.
 */
private val OWNER_UID_STORE_PATTERN = "36050503b84002054789".hexToByteArray()

/** Offset of the `PutNewOwnById` instruction inside [OWNER_UID_STORE_PATTERN]. */
private const val OWNER_UID_STORE_OFFSET = 5

/** `DelById r5, r2, "owner_uid"` in Hermes 96. */
private val REMOVE_OWNER_UID = "4705024789".hexToByteArray()

/**
 * Fixes the reaction icons under History. The History reaction bar adds a
 * stale `owner_uid` field to the `reactToMoment` payload; the current request
 * shape does not have it, so the reaction is rejected before it is recorded.
 * Removes the field and keeps the intensity at 0, matching the catch-up and
 * poll reaction paths.
 */
@Suppress("unused")
val locketHistoryReactionPatch = resourcePatch(
    name = PATCH_NAME,
    description = "Fixes tapping the reaction icons under History. Locket's History send " +
        "path adds a stale owner_uid field to the reactToMoment payload; the current request " +
        "shape only uses moment_uid, reaction, intensity and from_memory, so the reaction is " +
        "rejected before it is recorded. Removes owner_uid and sends intensity 0 like the " +
        "catch-up and poll reaction paths.",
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

        val ownerUidOffset = bytecode.indexOfSequence(OWNER_UID_STORE_PATTERN)
        if (ownerUidOffset == -1) {
            throw PatchException(
                "Could not locate the History owner_uid field in $HERMES_BUNDLE_PATH."
            )
        }
        if (bytecode.indexOfSequence(OWNER_UID_STORE_PATTERN, ownerUidOffset + 1) != -1) {
            throw PatchException(
                "The History owner_uid field is not unique in $HERMES_BUNDLE_PATH."
            )
        }

        REMOVE_OWNER_UID.copyInto(bytecode, ownerUidOffset + OWNER_UID_STORE_OFFSET)
        bytecode.rehashHermes()
        bundle.writeBytes(bytecode)
    }
}

private fun String.hexToByteArray(): ByteArray =
    chunked(2).map { it.toInt(16).toByte() }.toByteArray()
