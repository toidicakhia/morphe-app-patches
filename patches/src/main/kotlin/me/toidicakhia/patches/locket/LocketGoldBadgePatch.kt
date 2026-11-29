package me.toidicakhia.patches.locket

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.resourcePatch
import java.security.MessageDigest
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val PATCH_NAME = "Keep Gold badge toggle state local"

/** SHA-1 of the 1.247.3 Hermes bundle without its 20-byte footer. */
private const val ORIGINAL_BUNDLE_SHA1 = "762558786869a28f3bcb885c283f312a4cb9067e"

/**
 * Metro exports its `require` implementation as `globalThis.__r`; the bundle's
 * prelude calls `PutById "__r"` before any module runs. The name `require`
 * itself only exists as a parameter inside module factories, so a function
 * relocated outside a factory cannot use it.
 */
private const val METRO_REQUIRE = "__r"

/**
 * Module ID of the module that creates and exports `userPreferencesMMKV`.
 * Verified against 1.247.3: module 1441 is `debugMMKV`, module 1442 is the
 * user-preferences module. Using 1441 here made the badge getter call
 * `undefined.getBoolean()` and crashed the app.
 */
private const val USER_PREFERENCES_MMKV_MODULE_ID = 1442

/**
 * The original effect starts with
 *
 *   if (goldBadgeEnabled === undefined) return
 *
 * Keeping those 13 bytes avoids writing `undefined` to MMKV during the first
 * render, before the badge state has been initialized.
 */
private const val SYNC_EFFECT_GUARD_SIZE = 13

/** Highest register used by the relocated getter is r8. */
private const val GETTER_FRAME_SIZE = 10

/** Highest read-cache slot used by the relocated getter. */
private const val GETTER_HIGHEST_READ_CACHE_INDEX = 3

/** Original 16-byte body of `doesUserHaveGoldBadge()`. */
private val ORIGINAL_GETTER = "2900002e0100046c00010f0000015c00".hexToByteArray()

/** The server-sync effect closure in `useCustomization()`. */
private val ORIGINAL_SYNC_EFFECT =
    ("2904002e0104037600bc6001002901012e02010837030201aab62e05040077020e0605027602900906" +
        "37020502bb6453060300022e050403bc2b06052e03010e030240020678a5400205cba42e05040440" +
        "0205c4842e040401400204e6b153020300022e0101115c015c00").hexToByteArray()

/**
 * The patch keeps the badge toggle in Locket's own MMKV preferences instead of
 * sending it to Locket's servers:
 *
 * - `doesUserHaveGoldBadge()` is relocated to a short function appended before
 *   the Hermes footer. It reads `gold_badge_enabled` from
 *   `userPreferencesMMKV`, so the badge is drawn again on the next launch.
 * - The `useCustomization()` effect that used to call `updateGoldBadge()` is
 *   overwritten in place with a `setBoolean` write to the same MMKV key.
 *
 * Both functions reach Metro's module loader through `globalThis.__r`, which
 * is available outside a module factory. The original bundle is verified by
 * its Hermes SHA-1 footer and by both original byte patterns before anything is
 * written, so another Locket build fails with a clear error instead of
 * producing a broken APK.
 */
@Suppress("unused")
val locketGoldBadgePatch = resourcePatch(
    name = PATCH_NAME,
    description = "Makes the 'Locket Gold badge' toggle work without a subscription. " +
        "The last on/off position is saved locally and restored after a restart, " +
        "instead of being written to Locket's servers, which reject badge changes " +
        "from unsubscribed accounts. Client-side only: the badge is not stored on " +
        "Locket's servers.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)

    execute {
        val bundle = get(HERMES_BUNDLE_PATH)
        val bytecode = bundle.readBytes()
        bytecode.requireHermes96(HERMES_BUNDLE_PATH)
        bytecode.requireOriginalBundle()

        val metroRequireId = bytecode.hermesStringId(METRO_REQUIRE)
        val mmkvPropertyId = bytecode.hermesStringId("userPreferencesMMKV")
        val getBooleanId = bytecode.hermesStringId("getBoolean")
        val setBooleanId = bytecode.hermesStringId("setBoolean")
        val keyId = bytecode.hermesStringId("gold_badge_enabled")
        val getterNameId = bytecode.hermesStringId("doesUserHaveGoldBadge")

        val getterOffset = bytecode.uniqueOffset(ORIGINAL_GETTER, "doesUserHaveGoldBadge()")
        val getterLocation = bytecode.findHermesFunctionHeader(getterOffset, ORIGINAL_GETTER.size)
        if (getterLocation.header.functionName != getterNameId) {
            throw PatchException(
                "The function at 0x${getterOffset.toString(16)} is not " +
                    "doesUserHaveGoldBadge() in $HERMES_BUNDLE_PATH."
            )
        }
        if (getterLocation.header.hasExceptionHandler || getterLocation.header.hasDebugInfo) {
            throw PatchException(
                "doesUserHaveGoldBadge() has exception/debug metadata; refusing to relocate it."
            )
        }

        val effectOffset = bytecode.uniqueOffset(
            ORIGINAL_SYNC_EFFECT,
            "Locket Gold badge state sync effect"
        )
        val effectLocation = bytecode.findHermesFunctionHeader(effectOffset, ORIGINAL_SYNC_EFFECT.size)
        if (effectLocation.header.hasExceptionHandler || effectLocation.header.hasDebugInfo) {
            throw PatchException(
                "The Gold badge sync effect has exception/debug metadata; refusing to overwrite it."
            )
        }

        val patchedGetter = buildPatchedGetter(
            metroRequireId = metroRequireId,
            mmkvPropertyId = mmkvPropertyId,
            getBooleanId = getBooleanId,
            keyId = keyId
        )
        val patchedEffect = buildPatchedSyncEffect(
            metroRequireId = metroRequireId,
            mmkvPropertyId = mmkvPropertyId,
            setBooleanId = setBooleanId,
            keyId = keyId
        )
        val footerOffset = bytecode.size - HERMES_SHA1_SIZE
        val patched = bytecode.copyOf(bytecode.size + patchedGetter.size)

        // Move the original SHA-1 footer to the new end of the file and use the
        // space it occupied for the relocated getter.
        bytecode.copyInto(patched, 0, 0, footerOffset)
        bytecode.copyInto(patched, patched.size - HERMES_SHA1_SIZE, footerOffset)
        patchedGetter.copyInto(patched, footerOffset)

        getterLocation.header
            .withBytecode(
                offset = footerOffset,
                bytecodeSize = patchedGetter.size,
                frameSize = GETTER_FRAME_SIZE,
                highestReadCacheIndex = GETTER_HIGHEST_READ_CACHE_INDEX,
                highestWriteCacheIndex = 0
            )
            .writeTo(patched, getterLocation.headerOffset)

        // The first SYNC_EFFECT_GUARD_SIZE bytes (the undefined check) and the
        // final Ret r0 are kept; only the server-sync body is replaced.
        val effectBodyOffset = effectOffset + SYNC_EFFECT_GUARD_SIZE
        val effectReturnOffset = effectOffset + ORIGINAL_SYNC_EFFECT.size - 2
        if (effectBodyOffset + patchedEffect.size > effectReturnOffset) {
            throw PatchException("The patched Gold badge effect does not fit in its original body.")
        }
        patchedEffect.copyInto(patched, effectBodyOffset)
        patched.fill(0, effectBodyOffset + patchedEffect.size, effectReturnOffset)

        patched.writeUInt32(32, patched.size)
        patched.rehashHermes()

        bundle.writeBytes(patched)
    }
}

private fun ByteArray.requireOriginalBundle() {
    val footerOffset = size - HERMES_SHA1_SIZE
    val digest = MessageDigest.getInstance("SHA-1")
    digest.update(this, 0, footerOffset)
    val actual = digest.digest()

    if (!copyOfRange(footerOffset, size).contentEquals(actual)) {
        throw PatchException("The Hermes footer in $HERMES_BUNDLE_PATH does not match its contents.")
    }

    val actualSha1 = actual.joinToString("") { "%02x".format(it) }
    if (actualSha1 != ORIGINAL_BUNDLE_SHA1) {
        throw PatchException(
            "Unsupported $HERMES_BUNDLE_PATH (sha1=$actualSha1); expected the " +
                "Locket 1.247.3 bundle."
        )
    }
}

private fun ByteArray.uniqueOffset(pattern: ByteArray, label: String): Int {
    val offset = indexOfSequence(pattern)
    if (offset == -1) {
        throw PatchException("Could not locate $label in $HERMES_BUNDLE_PATH.")
    }
    if (indexOfSequence(pattern, offset + 1) != -1) {
        throw PatchException("$label is not unique in $HERMES_BUNDLE_PATH.")
    }
    return offset
}

/**
 * Reads `userPreferencesMMKV.getBoolean("gold_badge_enabled", false)` through
 * Metro's global require.
 */
private fun buildPatchedGetter(
    metroRequireId: Int,
    mmkvPropertyId: Int,
    getBooleanId: Int,
    keyId: Int
): ByteArray = HermesBytecodeBuilder().apply {
    getGlobalObject(0)
    getById(1, 0, 1, metroRequireId)
    loadConstInt(2, USER_PREFERENCES_MMKV_MODULE_ID)
    call2(3, 1, 0, 2)
    getById(4, 3, 2, mmkvPropertyId)
    getById(5, 4, 3, getBooleanId)
    loadConstString(6, keyId)
    loadConstFalse(7)
    call3(8, 5, 4, 6, 7)
    ret(8)
}.build()

/**
 * Body written after the original undefined check. The badge value already
 * lives in r1, so this writes
 * `userPreferencesMMKV.setBoolean("gold_badge_enabled", value)` and returns
 * undefined, matching the effect callback contract.
 */
private fun buildPatchedSyncEffect(
    metroRequireId: Int,
    mmkvPropertyId: Int,
    setBooleanId: Int,
    keyId: Int
): ByteArray = HermesBytecodeBuilder().apply {
    getGlobalObject(2)
    getById(3, 2, 0, metroRequireId)
    loadConstInt(0, USER_PREFERENCES_MMKV_MODULE_ID)
    call2(4, 3, 2, 0)
    getById(5, 4, 0, mmkvPropertyId)
    getById(6, 5, 0, setBooleanId)
    loadConstString(7, keyId)
    call3(8, 6, 5, 7, 1)
    loadConstUndefined(8)
    ret(8)
}.build()

/** Minimal Hermes 96 bytecode emitter for the two functions above. */
private class HermesBytecodeBuilder {
    private val output = java.io.ByteArrayOutputStream()

    fun build(): ByteArray = output.toByteArray()

    fun getGlobalObject(register: Int) {
        opcode(0x30)
        byte(register)
    }

    fun getById(dst: Int, obj: Int, cacheIndex: Int, stringId: Int) {
        opcode(0x37)
        byte(dst)
        byte(obj)
        byte(cacheIndex)
        short(stringId)
    }

    fun loadConstInt(register: Int, value: Int) {
        opcode(0x6F)
        byte(register)
        int(value)
    }

    fun call2(result: Int, callee: Int, thisRegister: Int, argument: Int) {
        opcode(0x53)
        byte(result)
        byte(callee)
        byte(thisRegister)
        byte(argument)
    }

    fun loadConstString(register: Int, stringId: Int) {
        opcode(0x73)
        byte(register)
        short(stringId)
    }

    fun loadConstFalse(register: Int) {
        opcode(0x79)
        byte(register)
    }

    fun loadConstUndefined(register: Int) {
        opcode(0x76)
        byte(register)
    }

    fun call3(result: Int, callee: Int, thisRegister: Int, firstArgument: Int, secondArgument: Int) {
        opcode(0x54)
        byte(result)
        byte(callee)
        byte(thisRegister)
        byte(firstArgument)
        byte(secondArgument)
    }

    fun ret(register: Int) {
        opcode(0x5C)
        byte(register)
    }

    private fun opcode(value: Int) = byte(value)

    private fun byte(value: Int) {
        require(value in 0..0xFF) { "Hermes byte operand out of range: $value" }
        output.write(value)
    }

    private fun short(value: Int) {
        require(value in 0..0xFFFF) { "Hermes short operand out of range: $value" }
        byte(value and 0xFF)
        byte((value ushr 8) and 0xFF)
    }

    private fun int(value: Int) {
        short(value and 0xFFFF)
        short(value ushr 16)
    }
}

private fun String.hexToByteArray(): ByteArray =
    chunked(2).map { it.toInt(16).toByte() }.toByteArray()
