package me.toidicakhia.patches.locket.ui

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.resourcePatch
import me.toidicakhia.patches.locket.HERMES_BUNDLE_PATH
import me.toidicakhia.patches.locket.LocketCategories
import me.toidicakhia.patches.locket.hermesStringId
import me.toidicakhia.patches.locket.rehashHermes
import me.toidicakhia.patches.locket.requireHermes96
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY
import me.toidicakhia.patches.util.hexToByteArray
import me.toidicakhia.patches.util.uniqueOffset

/**
 * Object keys for the `VideoMoment` player: `useTextureView`, `ref`, `style`,
 * `onLoad`, `muted`, `repeat`. Rewriting the `muted` identifier to
 * `disableFocus` keeps the player's stock focus behavior; the bytecode patch
 * below then sets `muted` to false explicitly.
 */
private val VIDEO_PLAYER_KEYS =
    "510281621fe753b7c409a91e61".hexToByteArray()

/**
 * `VideoMoment`'s player construction. It builds the prop object with
 * `muted: true`, then sets `disableFocus` from `LoadConstTrue r9`. Flipping
 * that load to false and pointing the store at `muted` plays the video with
 * sound while the object literal still supplies `disableFocus: true`.
 */
private val VIDEO_PLAYER_BUILD = (
    "01060c000600c31d2f2c78093b0611011f003b061002e7003b060f03b7c43f060ed740060d6897370c0c" +
        "138a7d370c0c14626f40060cbdca40060b198140060ab469400609378a"
    ).hexToByteArray()

private const val TRUE_LOAD_OFFSET = 0x0a
private const val DISABLE_FOCUS_STORE_OFFSET = 0x42

@Suppress("unused")
val locketUnmuteVideoPatch = resourcePatch(
    name = "Unmute video playback",
    description = "Plays Locket videos with sound instead of muting them.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.APPEARANCE)

    finalize {
        val bundle = get(HERMES_BUNDLE_PATH)
        val bytecode = bundle.readBytes()
        bytecode.requireHermes96(HERMES_BUNDLE_PATH)

        val mutedId = bytecode.hermesStringId("muted")
        val disableFocusId = bytecode.hermesStringId("disableFocus")
        if (mutedId > 0xFFFF || disableFocusId > 0xFFFF) {
            throw PatchException(
                "The video player property IDs do not fit in the Hermes object tables."
            )
        }

        val keysOffset = bytecode.uniqueOffset(
            VIDEO_PLAYER_KEYS,
            "the VideoMoment player keys"
        )
        // The muted identifier is the fifth key in the run.
        val mutedKeyOffset = keysOffset + 9
        bytecode[mutedKeyOffset] = disableFocusId.toByte()
        bytecode[mutedKeyOffset + 1] = (disableFocusId ushr 8).toByte()

        val buildOffset = bytecode.uniqueOffset(
            VIDEO_PLAYER_BUILD,
            "the VideoMoment player construction"
        )
        // LoadConstTrue r9 -> LoadConstFalse r9.
        bytecode[buildOffset + TRUE_LOAD_OFFSET] = 0x79
        // PutNewOwnById r6, r9, "disableFocus" -> "muted".
        val storeOffset = buildOffset + DISABLE_FOCUS_STORE_OFFSET
        bytecode[storeOffset + 3] = mutedId.toByte()
        bytecode[storeOffset + 4] = (mutedId ushr 8).toByte()

        bytecode.rehashHermes()
        bundle.writeBytes(bytecode)
    }
}
