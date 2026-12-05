package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.resourcePatch
import java.security.MessageDigest
import me.toidicakhia.patches.locket.HERMES_BUNDLE_PATH
import me.toidicakhia.patches.locket.hermesStringId
import me.toidicakhia.patches.locket.replaceHermesFunctionBodyWithAppendedCopy
import me.toidicakhia.patches.locket.replaceHermesString
import me.toidicakhia.patches.locket.requireHermes96
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY
import me.toidicakhia.patches.util.HermesBytecodeBuilder

/**
 * `boom-gate-outline` in the untouched 1.247.3 bundle. It is only stored as
 * an unused icon name and owns its own storage range, so it can be rewritten
 * without changing any visible icon or touching a neighbouring string.
 */
private const val SLOT_TAG_SOURCE = "boom-gate-outline"
private const val SLOT_TAG = "locket-mic"

/** `Home` in the untouched Locket 1.247.3 bundle. */
private const val HOME_OFFSET = 9_758_565
private const val HOME_SIZE = 7_313

/**
 * SHA-256 of the original 7,313-byte `Home` body. The render tree has to match
 * this exact body; fail loudly instead of appending a slot to a different
 * screen.
 */
private const val HOME_SHA256 =
    "03b5942f6e0d217b8f89726c4a24e66069ac2d8cc93b13d7989e02273c5436c8"

/**
 * Renders a `View` slot in the camera screen's React tree. The native mic
 * button is mounted inside that slot, so it follows the screen's lifecycle
 * instead of being attached to the Activity's content view.
 *
 * The slot is cloned into the original Home root, inside the view that already
 * accounts for the status bar, so it sits below the camera header. React keeps
 * it above the camera UI and removes it when Home unmounts.
 */
internal val locketMicrophoneViewCodePatch = resourcePatch(
    description = "Adds the React camera-screen slot used by the microphone button."
) {
    compatibleWith(LOCKET_COMPATIBILITY)

    finalize {
        val bundle = get(HERMES_BUNDLE_PATH)
        var bytecode = bundle.readBytes()
        bytecode.requireHermes96(HERMES_BUNDLE_PATH)

        bytecode.replaceHermesString(
            oldValue = SLOT_TAG_SOURCE,
            newValue = SLOT_TAG,
            label = "the unused camera-slot icon string"
        )

        val original = bytecode.copyOfRange(HOME_OFFSET, HOME_OFFSET + HOME_SIZE)
        val originalSha256 = MessageDigest.getInstance("SHA-256")
            .digest(original)
            .joinToString("") { "%02x".format(it) }
        if (originalSha256 != HOME_SHA256) {
            throw PatchException(
                "Home does not match Locket 1.247.3 (sha256=$originalSha256)."
            )
        }

        val defaultId = bytecode.hermesStringId("default")
        val viewId = bytecode.hermesStringId("View")
        val jsxId = bytecode.hermesStringId("jsx")
        val cloneElementId = bytecode.hermesStringId("cloneElement")
        val propsId = bytecode.hermesStringId("props")
        val testId = bytecode.hermesStringId("testID")
        val collapsableId = bytecode.hermesStringId("collapsable")
        val styleId = bytecode.hermesStringId("style")
        val childrenId = bytecode.hermesStringId("children")
        val positionId = bytecode.hermesStringId("position")
        val absoluteId = bytecode.hermesStringId("absolute")
        val topId = bytecode.hermesStringId("top")
        val rightId = bytecode.hermesStringId("right")
        val widthId = bytecode.hermesStringId("width")
        val heightId = bytecode.hermesStringId("height")
        val slotTagId = bytecode.hermesStringId(SLOT_TAG)

        val slot = HermesBytecodeBuilder().apply {
            getEnvironment(100)
            loadFromEnvironment(101, 100, 7)
            getById(102, 101, 165, defaultId)
            getById(102, 102, 166, viewId)

            // position: 'absolute', top: 360, right: 24, width: 38, height: 38
            // 360 clears the profile button in the header.
            newObject(103)
            loadConstString(104, positionId)
            loadConstString(105, absoluteId)
            putNewOwnById(103, 105, positionId)
            loadConstInt(104, 360)
            putNewOwnById(103, 104, topId)
            loadConstInt(104, 24)
            putNewOwnById(103, 104, rightId)
            loadConstInt(104, 38)
            putNewOwnById(103, 104, widthId)
            putNewOwnById(103, 104, heightId)

            newObject(106)
            putNewOwnById(106, 103, styleId)
            loadConstString(104, testId)
            loadConstString(105, slotTagId)
            putNewOwnById(106, 105, testId)
            loadConstFalse(105)
            putNewOwnById(106, 105, collapsableId)

            loadFromEnvironment(107, 100, 78)
            getById(107, 107, 167, jsxId)
            loadConstUndefined(108)
            call3(109, 107, 108, 102, 106)

            // Append the slot to the original Home root. The root already has
            // the status-bar inset as a margin, so top: 72 clears the camera
            // header.
            loadFromEnvironment(110, 100, 4)
            getById(111, 110, 168, cloneElementId)
            getById(112, 0, 169, propsId)
            getById(113, 112, 170, childrenId)

            newArray(114, 2)
            putOwnByIndex(114, 113, 0)
            putOwnByIndex(114, 109, 1)
            newObject(115)
            putNewOwnById(115, 114, childrenId)

            loadConstUndefined(116)
            call3(0, 111, 116, 0, 115)
            ret(0)
        }.build()

        val bodyWithoutReturn = original.copyOfRange(0, original.size - 2)
        val replacement = bodyWithoutReturn + slot
        bytecode = bytecode.replaceHermesFunctionBodyWithAppendedCopy(
            pattern = original,
            replacement = replacement,
            highestReadCacheIndex = 170,
            label = "Home"
        )

        bundle.writeBytes(bytecode)
    }
}
