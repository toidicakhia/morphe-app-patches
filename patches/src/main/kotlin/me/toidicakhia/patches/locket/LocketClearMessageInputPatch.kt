package me.toidicakhia.patches.locket

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.resourcePatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val PATCH_NAME = "Clear the message box after sending"

/**
 * `SendMessageInput`, the compose bar at the bottom of a conversation, exposes
 * two send handlers:
 *
 *  - `handleSubmit` - wired to the `TextInput` `onSubmitEditing` (the keyboard's
 *    "send" key). It sends the message and then clears the input state, so the
 *    typed text disappears.
 *  - `handleSend` - wired to the on-screen send button. It sends the message
 *    but never clears the input state, so the text stays in the box after the
 *    message goes out.
 *
 * Locket keeps this inconsistency in the stock build; the issue is that the
 * send button leaves the typed text behind while the keyboard key does not.
 *
 * The `TextInput` and the send button are two separate props, so the fix is to
 * point the button at the same `handleSubmit` handler the keyboard uses. In the
 * component prologue the props are read into registers:
 *
 *   GetById r20, props, "handleSubmit"
 *   GetById r14, props, "handleSend"
 *
 * and the send button uses `handleSend`:
 *
 *   ... 03 11 3f 11 0e c0   ; PutNewOwnByIdShort onPress <- r14 (handleSend)
 *
 * Rewriting that one register byte (r14 -> r20) makes the button call
 * `handleSubmit`, which sends and clears the input. The `EmojiShortcutSlot`
 * `onSend` prop is left on `handleSend`, so only the send button changes.
 *
 * The edit keeps the instruction size and the bundle layout unchanged; only the
 * footer SHA-1 is recomputed.
 */
@Suppress("unused")
val locketClearMessageInputPatch = resourcePatch(
    name = PATCH_NAME,
    description = "Clears the message box after tapping the on-screen send button. The button " +
        "and the keyboard's send key use different handlers in the stock build: the keyboard " +
        "key clears the typed text, the button does not. Points the button at the same handler " +
        "the keyboard uses, so the text is cleared after the message is sent.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)

    finalize {
        val bundle = get(HERMES_BUNDLE_PATH)
        val bytecode = bundle.readBytes()
        bytecode.requireHermes96(HERMES_BUNDLE_PATH)

        val anchor = bytecode.indexOfSequence(SEND_BUTTON_ANCHOR)
        if (anchor == -1) {
            throw PatchException(
                "Could not locate the SendMessageInput send button in $HERMES_BUNDLE_PATH."
            )
        }
        if (bytecode.indexOfSequence(SEND_BUTTON_ANCHOR, anchor + 1) != -1) {
            throw PatchException(
                "The SendMessageInput send button is not unique in $HERMES_BUNDLE_PATH."
            )
        }

        val valueRegisterOffset = anchor + SEND_BUTTON_VALUE_REGISTER_OFFSET
        if (bytecode[valueRegisterOffset] != HANDLE_SEND_REGISTER) {
            throw PatchException(
                "The SendMessageInput send button no longer uses handleSend in $HERMES_BUNDLE_PATH."
            )
        }

        bytecode[valueRegisterOffset] = HANDLE_SUBMIT_REGISTER
        bytecode.rehashHermes()
        bundle.writeBytes(bytecode)
    }
}

/**
 * `GetById r19, <send>, ...` bytes leading into the `PutNewOwnByIdShort` that
 * stores the send button's `onPress`. The 13-byte prefix is the instruction
 * sequence just before the value register:
 *
 *   ...03 11 3f 11 <val> c0 0b 15 0d 3f 11 15 39 54 11 14
 *          ^^^^^ PutNewOwnByIdShort  onPress <val>
 *
 * The run before the store is unique across the bundle.
 */
private val SEND_BUTTON_ANCHOR =
    "1101053613110f5c03113f110ec0".hexToByteArray()

/** Byte offset inside [SEND_BUTTON_ANCHOR] holding the `PutNewOwnByIdShort` value register. */
private const val SEND_BUTTON_VALUE_REGISTER_OFFSET = 12

/** `r14`, the `TextInput`/emitter register that holds `handleSend`. */
private const val HANDLE_SEND_REGISTER: Byte = 0x0e

/** `r20`, the register that holds `handleSubmit`. */
private const val HANDLE_SUBMIT_REGISTER: Byte = 0x14

private fun String.hexToByteArray(): ByteArray =
    chunked(2).map { it.toInt(16).toByte() }.toByteArray()
