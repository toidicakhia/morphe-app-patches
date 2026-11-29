package me.toidicakhia.patches.locket

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.resourcePatch
import java.security.MessageDigest
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val PATCH_NAME = "Keep Gold badge toggle state local"

/** SHA-1 of the 1.247.3 Hermes bundle without its 20-byte footer. */
private const val ORIGINAL_BUNDLE_SHA1 = "762558786869a28f3bcb885c283f312a4cb9067e"

/** Module that creates and exports `userPreferencesMMKV`. */
private const val USER_PREFERENCES_MMKV_MODULE_ID = 1442

/**
 * The user module factory is relocated so it can publish its own `require`
 * function as Metro's global `__r` before returning. The prelude does this only
 * when it is the first Metro bundle, which is not guaranteed for Locket's
 * release bundle; without the explicit store the badge getter crashed with
 * `undefined is not a function`.
 */
private val FACTORY_GOLD_STORE = "7301f5a82a020401".hexToByteArray()

/**
 * Unique global property that receives the captured require function. Metro's
 * `__r` can be replaced by Locket's async-bundle runtime after startup, so the
 * getter must not depend on it.
 */
private const val GLOBAL_REQUIRE_KEY = "locket_gold_badge"

/** Original 16-byte body of `doesUserHaveGoldBadge()`. */
private val ORIGINAL_GETTER = "2900002e0100046c00010f0000015c00".hexToByteArray()

/** The server-sync effect closure in `useCustomization()`. */
private val ORIGINAL_SYNC_EFFECT =
    ("2904002e0104037600bc6001002901012e02010837030201aab62e05040077020e0605027602900906" +
        "37020502bb6453060300022e050403bc2b06052e03010e030240020678a5400205cba42e05040440" +
        "0205c4842e040401400204e6b153020300022e0101115c015c00").hexToByteArray()

/** Highest register used by the relocated getter is r9. */
private const val GETTER_FRAME_SIZE = 12

/** Highest read-cache slot used by the relocated getter. */
private const val GETTER_HIGHEST_READ_CACHE_INDEX = 2

/**
 * Persists the "Locket Gold badge" toggle in Locket's own MMKV store, the same
 * way HushFacebook keeps its settings in a file separate from the app's
 * preferences:
 *
 * - The user module's factory keeps its `require` function in an environment
 *   slot used only by `doesUserHaveGoldBadge()`.
 * - `doesUserHaveGoldBadge()` is relocated before the Hermes footer. It reads
 *   `gold_badge_enabled` from `userPreferencesMMKV`.
 * - The `useCustomization()` effect calls the getter in "write" mode (two
 *   arguments); the getter writes `setBoolean` instead of reading.
 *
 * The getter never uses `global.__r`; the previous version did, and the release
 * bundle threw `TypeError: undefined is not a function` when that global was
 * missing.
 */
@Suppress("unused")
val locketGoldBadgePatch = resourcePatch(
    name = PATCH_NAME,
    description = "Makes the 'Locket Gold badge' toggle work without a subscription. " +
        "The last on/off position is stored in Locket's local MMKV state file and " +
        "restored after a restart, instead of being written to Locket's servers, " +
        "which reject badge changes from unsubscribed accounts. Client-side only: " +
        "the badge is not stored on Locket's servers.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)

    execute {
        val bundle = get(HERMES_BUNDLE_PATH)
        val bytecode = bundle.readBytes()
        bytecode.requireHermes96(HERMES_BUNDLE_PATH)
        bytecode.requireOriginalBundle()

        val keyId = bytecode.hermesStringId("gold_badge_enabled")
        val mmkvPropertyId = bytecode.hermesStringId("userPreferencesMMKV")
        val getBooleanId = bytecode.hermesStringId("getBoolean")
        val setBooleanId = bytecode.hermesStringId("setBoolean")
        val getterNameId = bytecode.hermesStringId("doesUserHaveGoldBadge")
        val requireGlobalId = bytecode.hermesStringId(GLOBAL_REQUIRE_KEY)
        val functionTypeId = bytecode.hermesStringId("function")

        val getterOffset = bytecode.uniqueOffset(ORIGINAL_GETTER, "doesUserHaveGoldBadge()")
        val getterHeaderOffset = bytecode.findHermesFunctionHeaderOffset(
            getterOffset,
            ORIGINAL_GETTER.size
        )

        val effectOffset = bytecode.uniqueOffset(
            ORIGINAL_SYNC_EFFECT,
            "Locket Gold badge state sync effect"
        )

        // Relocate the user module factory and append a store of its require
        // function into Metro's global __r. This runs before the badge getter
        // is ever called.
        val factoryStoreOffset = bytecode.uniqueOffset(
            FACTORY_GOLD_STORE,
            "the user module's locket_gold environment slot"
        )
        val factoryHeaderOffset = bytecode.findHermesFunctionContainingOffset(factoryStoreOffset)
        val factoryOffset = bytecode.readUInt32(factoryHeaderOffset) and 0x01FFFFFF
        val factorySize = bytecode.readUInt32(factoryHeaderOffset + 4) and 0x7FFF
        val relocatedFactory = buildRelocatedFactory(
            bytecode = bytecode,
            factoryOffset = factoryOffset,
            factorySize = factorySize,
            requireGlobalId = requireGlobalId
        )

        val patchedGetter = buildPatchedGetter(
            keyId = keyId,
            mmkvPropertyId = mmkvPropertyId,
            getBooleanId = getBooleanId,
            setBooleanId = setBooleanId,
            requireGlobalId = requireGlobalId,
            functionTypeId = functionTypeId
        )
        val patchedEffect = buildPatchedSyncEffect(getterNameId, keyId)

        val footerOffset = bytecode.size - HERMES_SHA1_SIZE
        val patched = bytecode.copyOf(bytecode.size + patchedGetter.size + relocatedFactory.size)

        // Move the original SHA-1 footer to the new end of the file and use the
        // space it occupied for the relocated getter and factory.
        bytecode.copyInto(patched, 0, 0, footerOffset)
        bytecode.copyInto(patched, patched.size - HERMES_SHA1_SIZE, footerOffset)
        patchedGetter.copyInto(patched, footerOffset)
        val relocatedFactoryOffset = footerOffset + patchedGetter.size
        relocatedFactory.copyInto(patched, relocatedFactoryOffset)

        val originalWord0 = patched.readUInt32(getterHeaderOffset)
        val paramCount = (originalWord0 ushr 25) and 0x7F
        val functionName = (patched.readUInt32(getterHeaderOffset + 4) ushr 15) and 0x1FFFF
        val infoOffset = patched.readUInt32(getterHeaderOffset + 8) and 0x01FFFFFF
        val flags = (patched.readUInt32(getterHeaderOffset + 12) ushr 24) and 0xFF

        patched.writeUInt32(
            getterHeaderOffset,
            (footerOffset and 0x01FFFFFF) or (paramCount shl 25)
        )
        patched.writeUInt32(
            getterHeaderOffset + 4,
            (patchedGetter.size and 0x7FFF) or (functionName shl 15)
        )
        patched.writeUInt32(
            getterHeaderOffset + 8,
            infoOffset or (GETTER_FRAME_SIZE shl 25)
        )
        patched.writeUInt32(
            getterHeaderOffset + 12,
            (GETTER_HIGHEST_READ_CACHE_INDEX shl 8) or (flags shl 24)
        )

        val factoryWord0 = patched.readUInt32(factoryHeaderOffset)
        val factoryParamCount = (factoryWord0 ushr 25) and 0x7F
        val factoryFunctionName = (patched.readUInt32(factoryHeaderOffset + 4) ushr 15) and 0x1FFFF
        val factoryWord2 = patched.readUInt32(factoryHeaderOffset + 8)
        val factoryInfoOffset = factoryWord2 and 0x01FFFFFF
        val factoryFrameSize = factoryWord2 ushr 25
        val factoryWord3 = patched.readUInt32(factoryHeaderOffset + 12)

        patched.writeUInt32(
            factoryHeaderOffset,
            (relocatedFactoryOffset and 0x01FFFFFF) or (factoryParamCount shl 25)
        )
        patched.writeUInt32(
            factoryHeaderOffset + 4,
            (relocatedFactory.size and 0x7FFF) or (factoryFunctionName shl 15)
        )
        patched.writeUInt32(
            factoryHeaderOffset + 8,
            factoryInfoOffset or (factoryFrameSize shl 25)
        )
        // Keep the original environment size, cache limits and flags.
        patched.writeUInt32(factoryHeaderOffset + 12, factoryWord3)

        val effectBodyOffset = effectOffset + 13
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
 * Copies the user module factory without its final `Ret` and appends a store of
 * the factory's `require` parameter into Metro's global `__r`.
 */
private fun buildRelocatedFactory(
    bytecode: ByteArray,
    factoryOffset: Int,
    factorySize: Int,
    requireGlobalId: Int
): ByteArray {
    val bodySize = factorySize - 2
    if (bodySize < 0 ||
        !bytecode.copyOfRange(factoryOffset + bodySize, factoryOffset + factorySize)
            .contentEquals(byteArrayOf(0x5C, 0x00))
    ) {
        throw PatchException("The user module factory does not end with Ret.")
    }

    val relocated = ByteArray(bodySize + 13)
    bytecode.copyInto(relocated, 0, factoryOffset, factoryOffset + bodySize)

    var position = bodySize
    // LoadParam r3, 2
    relocated[position++] = 0x6C
    relocated[position++] = 0x03
    relocated[position++] = 0x02
    // GetGlobalObject r1
    relocated[position++] = 0x30
    relocated[position++] = 0x01
    // PutById r1, r3, 0, "__r"
    relocated[position++] = 0x3B
    relocated[position++] = 0x01
    relocated[position++] = 0x03
    relocated[position++] = 0x00
    relocated[position++] = requireGlobalId.toByte()
    relocated[position++] = (requireGlobalId ushr 8).toByte()
    // Ret r0
    relocated[position++] = 0x5C
    relocated[position] = 0x00
    return relocated
}

/**
 * Reads `userPreferencesMMKV.getBoolean("gold_badge_enabled", false)` normally.
 * When called with a second argument (from the effect), writes
 * `userPreferencesMMKV.setBoolean("gold_badge_enabled", value)` instead.
 */
private fun buildPatchedGetter(
    keyId: Int,
    mmkvPropertyId: Int,
    getBooleanId: Int,
    setBooleanId: Int,
    requireGlobalId: Int,
    functionTypeId: Int
): ByteArray {
    val read = Label()
    val fallback = Label()
    val fallbackRead = Label()
    val fallbackWrite = Label()

    return HermesBytecodeBuilder().apply {
        getGlobalObject(0)
        getById(1, 0, 1, requireGlobalId)
        typeOf(10, 1)
        loadConstString(0, functionTypeId)
        jStrictNotEqualLong(fallback, 10, 0)

        loadConstInt(2, USER_PREFERENCES_MMKV_MODULE_ID)
        loadConstUndefined(0)
        call2(3, 1, 0, 2)
        loadConstUndefined(0)
        jStrictEqualLong(fallback, 3, 0)
        tryGetById(4, 3, 1, mmkvPropertyId)
        loadConstUndefined(0)
        jStrictEqualLong(fallback, 4, 0)

        loadConstUndefined(0)
        getArgumentsLength(9, 0)
        loadConstUInt8(1, 1)
        jNotGreaterLong(read, 9, 1)

        // Write mode.
        tryGetById(5, 4, 2, setBooleanId)
        typeOf(10, 5)
        loadConstString(0, functionTypeId)
        jStrictNotEqualLong(fallbackWrite, 10, 0)
        loadConstZero(1)
        getArgumentsPropByVal(7, 1, 0)
        loadConstString(6, keyId)
        call3(8, 5, 4, 6, 7)
        loadConstUndefined(0)
        ret(0)

        mark(read)
        tryGetById(5, 4, 2, getBooleanId)
        typeOf(10, 5)
        loadConstString(0, functionTypeId)
        jStrictNotEqualLong(fallbackRead, 10, 0)
        loadConstString(6, keyId)
        loadConstFalse(7)
        call3(8, 5, 4, 6, 7)
        ret(8)

        // No usable module loader or MMKV method: use the session flag that
        // the effect writes before calling the getter.
        mark(fallback)
        loadConstUndefined(0)
        getArgumentsLength(9, 0)
        loadConstUInt8(1, 1)
        jNotGreaterLong(fallbackRead, 9, 1)
        mark(fallbackWrite)
        loadConstUndefined(0)
        ret(0)

        mark(fallbackRead)
        getGlobalObject(0)
        getById(1, 0, 1, keyId)
        not(1, 1)
        not(1, 1)
        ret(1)
    }.build()
}

/**
 * Body written after the original undefined check. It calls the getter with
 * `(value, true)`, which makes the getter write instead of read.
 */
private fun buildPatchedSyncEffect(getterNameId: Int, keyId: Int): ByteArray =
    HermesBytecodeBuilder().apply {
        // Session fallback: works even if MMKV/module loading is unavailable.
        getGlobalObject(2)
        putById(2, 1, 0, keyId)

        getEnvironment(3, 1)
        loadFromEnvironment(4, 3, 8)
        getById(5, 4, 0, getterNameId)
        loadConstTrue(6)
        call3(7, 5, 0, 1, 6)
        loadConstUndefined(0)
        ret(0)
    }.build()

private class Label {
    var position: Int = -1
}

/** Minimal Hermes 96 bytecode emitter for the two functions above. */
private class HermesBytecodeBuilder {
    private val output = java.io.ByteArrayOutputStream()
    private val branchFixups = mutableListOf<Pair<Int, Label>>()
    private val longBranchFixups = mutableListOf<Pair<Int, Label>>()

    fun build(): ByteArray {
        val bytes = output.toByteArray()
        branchFixups.forEach { (addressOffset, label) ->
            if (label.position < 0) {
                throw PatchException("Unresolved Hermes branch label.")
            }
            val instructionOffset = addressOffset - 1
            val delta = label.position - instructionOffset
            require(delta in -128..127) { "Hermes branch out of range: $delta" }
            bytes[addressOffset] = delta.toByte()
        }
        longBranchFixups.forEach { (addressOffset, label) ->
            if (label.position < 0) {
                throw PatchException("Unresolved Hermes branch label.")
            }
            val instructionOffset = addressOffset - 1
            val delta = label.position - instructionOffset
            bytes[addressOffset] = delta.toByte()
            bytes[addressOffset + 1] = (delta ushr 8).toByte()
            bytes[addressOffset + 2] = (delta ushr 16).toByte()
            bytes[addressOffset + 3] = (delta ushr 24).toByte()
        }
        return bytes
    }

    fun mark(label: Label) {
        label.position = output.size()
    }

    fun getGlobalObject(register: Int) {
        opcode(0x30)
        byte(register)
    }

    fun getEnvironment(register: Int, level: Int) {
        opcode(0x29)
        byte(register)
        byte(level)
    }

    fun loadFromEnvironment(dst: Int, env: Int, slot: Int) {
        opcode(0x2E)
        byte(dst)
        byte(env)
        byte(slot)
    }

    fun loadConstInt(register: Int, value: Int) {
        opcode(0x6F)
        byte(register)
        int(value)
    }

    fun loadConstUInt8(register: Int, value: Int) {
        opcode(0x6E)
        byte(register)
        byte(value)
    }

    fun loadConstZero(register: Int) {
        opcode(0x7A)
        byte(register)
    }

    fun loadConstFalse(register: Int) {
        opcode(0x79)
        byte(register)
    }

    fun loadConstTrue(register: Int) {
        opcode(0x78)
        byte(register)
    }

    fun loadConstUndefined(register: Int) {
        opcode(0x76)
        byte(register)
    }

    fun loadConstString(register: Int, stringId: Int) {
        opcode(0x73)
        byte(register)
        short(stringId)
    }

    fun getById(dst: Int, obj: Int, cacheIndex: Int, stringId: Int) {
        opcode(0x37)
        byte(dst)
        byte(obj)
        byte(cacheIndex)
        short(stringId)
    }

    fun tryGetById(dst: Int, obj: Int, cacheIndex: Int, stringId: Int) {
        opcode(0x39)
        byte(dst)
        byte(obj)
        byte(cacheIndex)
        short(stringId)
    }

    fun putById(obj: Int, value: Int, cacheIndex: Int, stringId: Int) {
        opcode(0x3B)
        byte(obj)
        byte(value)
        byte(cacheIndex)
        short(stringId)
    }

    fun typeOf(dst: Int, src: Int) {
        opcode(0x0D)
        byte(dst)
        byte(src)
    }

    fun not(dst: Int, src: Int) {
        opcode(0x0B)
        byte(dst)
        byte(src)
    }

    fun call2(result: Int, callee: Int, thisRegister: Int, argument: Int) {
        opcode(0x53)
        byte(result)
        byte(callee)
        byte(thisRegister)
        byte(argument)
    }

    fun call3(result: Int, callee: Int, thisRegister: Int, firstArgument: Int, secondArgument: Int) {
        opcode(0x54)
        byte(result)
        byte(callee)
        byte(thisRegister)
        byte(firstArgument)
        byte(secondArgument)
    }

    fun getArgumentsLength(dst: Int, arguments: Int) {
        opcode(0x82)
        byte(dst)
        byte(arguments)
    }

    fun getArgumentsPropByVal(dst: Int, index: Int, arguments: Int) {
        opcode(0x81)
        byte(dst)
        byte(index)
        byte(arguments)
    }

    fun jNotGreater(label: Label, left: Int, right: Int) {
        opcode(0xAA)
        val addressOffset = output.size()
        byte(0)
        byte(left)
        byte(right)
        branchFixups.add(addressOffset to label)
    }

    fun jNotGreaterLong(label: Label, left: Int, right: Int) {
        opcode(0xAB)
        val addressOffset = output.size()
        int(0)
        byte(left)
        byte(right)
        longBranchFixups.add(addressOffset to label)
    }

    fun jStrictEqualLong(label: Label, left: Int, right: Int) {
        opcode(0xBD)
        val addressOffset = output.size()
        int(0)
        byte(left)
        byte(right)
        longBranchFixups.add(addressOffset to label)
    }

    fun jStrictNotEqualLong(label: Label, left: Int, right: Int) {
        opcode(0xBF)
        val addressOffset = output.size()
        int(0)
        byte(left)
        byte(right)
        longBranchFixups.add(addressOffset to label)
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
