package me.toidicakhia.patches.locket

import app.morphe.patcher.patch.PatchException

/** BytecodeFileHeader size for Hermes 96. Function headers immediately follow it. */
internal const val HERMES_FILE_HEADER_SIZE = 128

/** SmallFuncHeader size for Hermes 96. */
internal const val HERMES_FUNCTION_HEADER_SIZE = 16

/**
 * A Hermes 96 SmallFuncHeader. The bit layout comes from
 * `hermes/BCGen/HBC/BytecodeFileFormat.h` and is stable for the bytecode
 * version pinned by [requireHermes96].
 */
internal data class HermesFunctionHeader(
    val offset: Int,
    val paramCount: Int,
    val bytecodeSize: Int,
    val functionName: Int,
    val infoOffset: Int,
    val frameSize: Int,
    val environmentSize: Int,
    val highestReadCacheIndex: Int,
    val highestWriteCacheIndex: Int,
    val flags: Int
) {
    val hasExceptionHandler: Boolean get() = flags and 0x08 != 0
    val hasDebugInfo: Boolean get() = flags and 0x10 != 0

    fun withBytecode(
        offset: Int,
        bytecodeSize: Int,
        frameSize: Int = this.frameSize,
        highestReadCacheIndex: Int = this.highestReadCacheIndex,
        highestWriteCacheIndex: Int = this.highestWriteCacheIndex
    ): HermesFunctionHeader = copy(
        offset = offset,
        bytecodeSize = bytecodeSize,
        frameSize = frameSize,
        highestReadCacheIndex = highestReadCacheIndex,
        highestWriteCacheIndex = highestWriteCacheIndex
    )

    fun writeTo(bytes: ByteArray, headerOffset: Int) {
        val word0 = (offset and 0x01FFFFFF) or ((paramCount and 0x7F) shl 25)
        val word1 = (bytecodeSize and 0x7FFF) or ((functionName and 0x1FFFF) shl 15)
        val word2 = (infoOffset and 0x01FFFFFF) or ((frameSize and 0x7F) shl 25)
        val word3 = (environmentSize and 0xFF) or
            ((highestReadCacheIndex and 0xFF) shl 8) or
            ((highestWriteCacheIndex and 0xFF) shl 16) or
            ((flags and 0xFF) shl 24)

        bytes.writeUInt32(headerOffset, word0)
        bytes.writeUInt32(headerOffset + 4, word1)
        bytes.writeUInt32(headerOffset + 8, word2)
        bytes.writeUInt32(headerOffset + 12, word3)
    }

    companion object {
        const val SIZE = HERMES_FUNCTION_HEADER_SIZE

        fun readFrom(bytes: ByteArray, headerOffset: Int): HermesFunctionHeader {
            val word0 = bytes.readUInt32(headerOffset)
            val word1 = bytes.readUInt32(headerOffset + 4)
            val word2 = bytes.readUInt32(headerOffset + 8)
            val word3 = bytes.readUInt32(headerOffset + 12)

            return HermesFunctionHeader(
                offset = word0 and 0x01FFFFFF,
                paramCount = word0 ushr 25,
                bytecodeSize = word1 and 0x7FFF,
                functionName = word1 ushr 15,
                infoOffset = word2 and 0x01FFFFFF,
                frameSize = word2 ushr 25,
                environmentSize = word3 and 0xFF,
                highestReadCacheIndex = (word3 ushr 8) and 0xFF,
                highestWriteCacheIndex = (word3 ushr 16) and 0xFF,
                flags = (word3 ushr 24) and 0xFF
            )
        }
    }
}

internal data class HermesFunctionLocation(
    val headerOffset: Int,
    val header: HermesFunctionHeader
)

/**
 * Finds the function table entry that points at [bytecodeOffset]. There must be
 * exactly one such entry.
 */
internal fun ByteArray.findHermesFunctionHeader(
    bytecodeOffset: Int,
    bytecodeSize: Int
): HermesFunctionLocation {
    val functionCount = readUInt32(40)
    var result: HermesFunctionLocation? = null

    for (index in 0 until functionCount) {
        val headerOffset = HERMES_FILE_HEADER_SIZE + index * HERMES_FUNCTION_HEADER_SIZE
        val header = HermesFunctionHeader.readFrom(this, headerOffset)
        if (header.offset != bytecodeOffset || header.bytecodeSize != bytecodeSize) continue

        if (result != null) {
            throw PatchException(
                "Multiple functions in $HERMES_BUNDLE_PATH share the bytecode offset " +
                    "0x${bytecodeOffset.toString(16)}."
            )
        }
        result = HermesFunctionLocation(headerOffset, header)
    }

    return result ?: throw PatchException(
        "Could not find a function at bytecode offset 0x${bytecodeOffset.toString(16)} " +
            "in $HERMES_BUNDLE_PATH."
    )
}

/**
 * Resolves a string from the Hermes global string table. Using the table
 * instead of hardcoded string IDs keeps the patch readable and makes a future
 * bundle with different IDs fail with a clear error.
 */
internal fun ByteArray.hermesStringId(value: String): Int {
    val functionCount = readUInt32(40)
    val stringKindCount = readUInt32(44)
    val identifierCount = readUInt32(48)
    val stringCount = readUInt32(52)
    val overflowStringCount = readUInt32(56)
    val stringStorageSize = readUInt32(60)

    val stringKindsOffset = HERMES_FILE_HEADER_SIZE + functionCount * HERMES_FUNCTION_HEADER_SIZE
    val identifierHashesOffset = stringKindsOffset + stringKindCount * 4
    val stringTableOffset = identifierHashesOffset + identifierCount * 4
    val overflowTableOffset = stringTableOffset + stringCount * 4
    val stringStorageOffset = overflowTableOffset + overflowStringCount * 8
    val stringStorageEnd = stringStorageOffset + stringStorageSize

    if (stringStorageEnd > size) {
        throw PatchException("Invalid Hermes string table in $HERMES_BUNDLE_PATH.")
    }

    for (id in 0 until stringCount) {
        val string = readHermesString(
            id = id,
            stringTableOffset = stringTableOffset,
            overflowTableOffset = overflowTableOffset,
            stringStorageOffset = stringStorageOffset,
            stringStorageEnd = stringStorageEnd
        )
        if (string == value) return id
    }

    throw PatchException("Could not find the Hermes string \"$value\" in $HERMES_BUNDLE_PATH.")
}

private fun ByteArray.readHermesString(
    id: Int,
    stringTableOffset: Int,
    overflowTableOffset: Int,
    stringStorageOffset: Int,
    stringStorageEnd: Int
): String {
    val entry = readUInt32(stringTableOffset + id * 4)
    val isUtf16 = entry and 1 != 0
    var stringOffset = (entry ushr 1) and 0x1FFFFF
    var length = (entry ushr 24) and 0xFF

    if (length == 0xFF) {
        val overflowIndex = stringOffset
        stringOffset = readUInt32(overflowTableOffset + overflowIndex * 8)
        length = readUInt32(overflowTableOffset + overflowIndex * 8 + 4)
    }

    // String offsets are byte offsets for both encodings; length is measured in
    // UTF-16 code units, so only the byte count doubles for UTF-16.
    val start = stringStorageOffset + stringOffset
    val end = start + length * if (isUtf16) 2 else 1
    if (start < stringStorageOffset || end > stringStorageEnd) {
        throw PatchException("Invalid Hermes string #$id in $HERMES_BUNDLE_PATH.")
    }

    val bytes = copyOfRange(start, end)
    return if (isUtf16) String(bytes, Charsets.UTF_16LE) else String(bytes, Charsets.UTF_8)
}

internal fun ByteArray.readUInt32(offset: Int): Int =
    (this[offset].toInt() and 0xFF) or
        ((this[offset + 1].toInt() and 0xFF) shl 8) or
        ((this[offset + 2].toInt() and 0xFF) shl 16) or
        ((this[offset + 3].toInt() and 0xFF) shl 24)

internal fun ByteArray.writeUInt32(offset: Int, value: Int) {
    this[offset] = value.toByte()
    this[offset + 1] = (value ushr 8).toByte()
    this[offset + 2] = (value ushr 16).toByte()
    this[offset + 3] = (value ushr 24).toByte()
}
