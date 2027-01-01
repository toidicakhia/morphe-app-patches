package me.toidicakhia.patches.wifimap

import app.morphe.patcher.patch.*
import app.morphe.patcher.patch.PatchException
import me.toidicakhia.patches.shared.Constants.WIFIMAP_COMPATIBILITY
import java.security.MessageDigest

internal const val WIFIMAP_LIBDEXPROTECTOR_PATH = "lib/arm64-v8a/libdexprotector.so"

private const val LIBDEXPROTECTOR_SHA256 =
    "7f1f47cddeb0a894d3c89cb37f6ab0fada5b9e0d815b1881b7684759ea8e0a48"
private const val PHDR_OFFSET = 0x40
private const val PHDR_SIZE = 56
private const val PHDR_COUNT = 8
private const val PT_LOAD = 1
private const val PT_PHDR = 6
private const val NEW_SEGMENT_OFFSET = 0x74000
private const val NEW_SEGMENT_VADDR = 0x80000
private const val STUB_OFFSET_IN_SEGMENT = 0x200
private const val ORIGINAL_JNI_ONLOAD_CALL_SITE = 0x488
private const val ORIGINAL_JNI_ONLOAD_CALL_WORD = 0xd63f0100 // blr x8

/**
 * ARM64 stub appended as a new executable PT_LOAD segment to libdexprotector.so.
 *
 * JNI_OnLoad() is patched to call this stub instead of branching straight to
 * the unpacked libdp JNI entry (x8). The stub:
 *  - derives the libdp load base from the entry pointer (entry - 0x486b0),
 *  - temporarily makes the libdp text pages containing the integrity checks
 *    writable,
 *  - rewrites the key-derivation result to the original DexProtector master
 *    key (stored in the write table),
 *  - restores the text page protection and jumps to the original libdp entry
 *    with x0/x1 preserved.
 *
 * All offsets, the write table and the master key target WiFi Map 8.6.83.
 */
private val DEX_PROTECTOR_STUB: ByteArray = byteArrayOf(
        0xff.toByte(), 0x83.toByte(), 0x00.toByte(), 0xd1.toByte(), 0xe0.toByte(), 0x07.toByte(), 0x00.toByte(), 0xa9.toByte(), 0xf0.toByte(), 0x03.toByte(), 0x08.toByte(), 0xaa.toByte(), 0x11.toByte(), 0xd6.toByte(), 0x90.toByte(), 0xd2.toByte(),
        0x91.toByte(), 0x00.toByte(), 0xa0.toByte(), 0xf2.toByte(), 0x11.toByte(), 0x02.toByte(), 0x11.toByte(), 0xcb.toByte(), 0x20.toByte(), 0x22.toByte(), 0x41.toByte(), 0x91.toByte(), 0x01.toByte(), 0x00.toByte(), 0x86.toByte(), 0xd2.toByte(),
        0xe2.toByte(), 0x00.toByte(), 0x80.toByte(), 0xd2.toByte(), 0x48.toByte(), 0x1c.toByte(), 0x80.toByte(), 0xd2.toByte(), 0x01.toByte(), 0x00.toByte(), 0x00.toByte(), 0xd4.toByte(), 0xab.toByte(), 0x03.toByte(), 0x00.toByte(), 0x10.toByte(),
        0x4c.toByte(), 0x01.toByte(), 0x80.toByte(), 0xd2.toByte(), 0x6d.toByte(), 0x01.toByte(), 0x40.toByte(), 0xf9.toByte(), 0x6e.toByte(), 0x09.toByte(), 0x40.toByte(), 0xb9.toByte(), 0x2f.toByte(), 0x02.toByte(), 0x0d.toByte(), 0x8b.toByte(),
        0xee.toByte(), 0x01.toByte(), 0x00.toByte(), 0xb9.toByte(), 0x6b.toByte(), 0x41.toByte(), 0x00.toByte(), 0x91.toByte(), 0x8c.toByte(), 0x05.toByte(), 0x00.toByte(), 0xf1.toByte(), 0x41.toByte(), 0xff.toByte(), 0xff.toByte(), 0x54.toByte(),
        0x20.toByte(), 0xba.toByte(), 0x42.toByte(), 0x91.toByte(), 0x01.toByte(), 0x00.toByte(), 0x82.toByte(), 0xd2.toByte(), 0x62.toByte(), 0x00.toByte(), 0x80.toByte(), 0xd2.toByte(), 0x48.toByte(), 0x1c.toByte(), 0x80.toByte(), 0xd2.toByte(),
        0x01.toByte(), 0x00.toByte(), 0x00.toByte(), 0xd4.toByte(), 0xeb.toByte(), 0x06.toByte(), 0x00.toByte(), 0x10.toByte(), 0x2c.toByte(), 0xba.toByte(), 0x42.toByte(), 0x91.toByte(), 0x8c.toByte(), 0x61.toByte(), 0x08.toByte(), 0x91.toByte(),
        0x69.toByte(), 0x29.toByte(), 0x40.toByte(), 0xa9.toByte(), 0x89.toByte(), 0x29.toByte(), 0x00.toByte(), 0xa9.toByte(), 0x69.toByte(), 0x29.toByte(), 0x41.toByte(), 0xa9.toByte(), 0x89.toByte(), 0x29.toByte(), 0x01.toByte(), 0xa9.toByte(),
        0x20.toByte(), 0x22.toByte(), 0x41.toByte(), 0x91.toByte(), 0x01.toByte(), 0x00.toByte(), 0x86.toByte(), 0xd2.toByte(), 0xa2.toByte(), 0x00.toByte(), 0x80.toByte(), 0xd2.toByte(), 0x48.toByte(), 0x1c.toByte(), 0x80.toByte(), 0xd2.toByte(),
        0x01.toByte(), 0x00.toByte(), 0x00.toByte(), 0xd4.toByte(), 0xe0.toByte(), 0x07.toByte(), 0x40.toByte(), 0xa9.toByte(), 0xff.toByte(), 0x83.toByte(), 0x00.toByte(), 0x91.toByte(), 0x00.toByte(), 0x02.toByte(), 0x1f.toByte(), 0xd6.toByte(),
        0xe8.toByte(), 0x8c.toByte(), 0x04.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x80.toByte(), 0x52.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
        0x24.toByte(), 0x8d.toByte(), 0x04.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0xe8.toByte(), 0x03.toByte(), 0x1f.toByte(), 0x2a.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
        0xec.toByte(), 0x8d.toByte(), 0x04.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x6d.toByte(), 0x00.toByte(), 0x00.toByte(), 0x14.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
        0x78.toByte(), 0x92.toByte(), 0x04.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x08.toByte(), 0x7d.toByte(), 0x32.toByte(), 0x10.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
        0x7c.toByte(), 0x92.toByte(), 0x04.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0xe0.toByte(), 0xe3.toByte(), 0x02.toByte(), 0x91.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
        0x80.toByte(), 0x92.toByte(), 0x04.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x09.toByte(), 0x29.toByte(), 0x40.toByte(), 0xa9.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
        0x84.toByte(), 0x92.toByte(), 0x04.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x09.toByte(), 0x28.toByte(), 0x00.toByte(), 0xa9.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
        0x88.toByte(), 0x92.toByte(), 0x04.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x09.toByte(), 0x29.toByte(), 0x41.toByte(), 0xa9.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
        0x8c.toByte(), 0x92.toByte(), 0x04.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x09.toByte(), 0x28.toByte(), 0x01.toByte(), 0xa9.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
        0x90.toByte(), 0x92.toByte(), 0x04.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x1f.toByte(), 0x00.toByte(), 0x00.toByte(), 0x14.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
        0xb7.toByte(), 0x90.toByte(), 0x5b.toByte(), 0xff.toByte(), 0xb2.toByte(), 0x78.toByte(), 0xf0.toByte(), 0x82.toByte(), 0x91.toByte(), 0xca.toByte(), 0x10.toByte(), 0x12.toByte(), 0xa9.toByte(), 0x80.toByte(), 0x25.toByte(), 0xc5.toByte(),
        0x76.toByte(), 0x3b.toByte(), 0xd0.toByte(), 0x08.toByte(), 0x9f.toByte(), 0xc4.toByte(), 0x43.toByte(), 0x3d.toByte(), 0xa7.toByte(), 0x9d.toByte(), 0x54.toByte(), 0xbd.toByte(), 0x23.toByte(), 0x9c.toByte(), 0xfe.toByte(), 0xc5.toByte()
)

/**
 * Rewrites lib/arm64-v8a/libdexprotector.so so DexProtector's runtime engine
 * (libdp) accepts a re-signed/repacked APK on Android arm64:
 *
 *  - adds a ninth PT_LOAD segment holding a relocated copy of the program
 *    headers and the stub (the original program-header table has no free slot),
 *  - points e_phoff/e_phnum and PT_PHDR at the new table,
 *  - turns the JNI_OnLoad `blr x8` into `bl stub`.
 *
 * The patch is version-pinned: a different libdexprotector.so build fails the
 * SHA-256 check before any byte is modified.
 */
internal fun patchWiFiMapDexProtector(original: ByteArray): ByteArray {
    val actualSha = MessageDigest.getInstance("SHA-256").digest(original)
        .joinToString("") { "%02x".format(it) }
    if (actualSha != LIBDEXPROTECTOR_SHA256) {
        throw PatchException(
            "Unexpected libdexprotector.so SHA-256 ($actualSha); this patch targets WiFi Map 8.6.83.",
        )
    }
    return patchWiFiMapDexProtectorElf(original, DEX_PROTECTOR_STUB)
}

internal fun patchWiFiMapDexProtectorElf(original: ByteArray, stub: ByteArray): ByteArray {
    if (original.size < PHDR_OFFSET + PHDR_COUNT * PHDR_SIZE) {
        throw PatchException("libdexprotector.so is too small to contain ELF program headers.")
    }
    val phdrCount = original.getU16Le(56)
    if (phdrCount != PHDR_COUNT) {
        throw PatchException("Unexpected libdexprotector.so program header count: $phdrCount.")
    }
    val phdrOffset = original.getU64Le(32).toInt()
    if (phdrOffset != PHDR_OFFSET) {
        throw PatchException("Unexpected libdexprotector.so program header offset: $phdrOffset.")
    }
    if (original.getU32Le(ORIGINAL_JNI_ONLOAD_CALL_SITE) != ORIGINAL_JNI_ONLOAD_CALL_WORD) {
        throw PatchException("Unexpected JNI_OnLoad call site at 0x488 in libdexprotector.so.")
    }
    if (original.getU32Le(PHDR_OFFSET) != PT_PHDR.toLong()) {
        throw PatchException("First libdexprotector.so program header is not PT_PHDR.")
    }
    if (original.size > NEW_SEGMENT_OFFSET) {
        throw PatchException("libdexprotector.so is larger than the reserved stub segment offset.")
    }
    if (stub.isEmpty()) throw PatchException("Empty DexProtector stub.")

    val out = ByteArray(NEW_SEGMENT_OFFSET + STUB_OFFSET_IN_SEGMENT + stub.size)
    System.arraycopy(original, 0, out, 0, original.size)

    // Copy the existing 8 program headers into the new segment and update PT_PHDR
    // to point at the relocated table (inside the new PT_LOAD so CheckPhdr passes).
    val table = ByteArray((PHDR_COUNT + 1) * PHDR_SIZE)
    System.arraycopy(original, PHDR_OFFSET, table, 0, PHDR_COUNT * PHDR_SIZE)
    val phdrTableSize = (PHDR_COUNT + 1).toLong() * PHDR_SIZE
    table.putU64Le(8, NEW_SEGMENT_OFFSET.toLong())       // p_offset
    table.putU64Le(16, NEW_SEGMENT_VADDR.toLong())      // p_vaddr
    table.putU64Le(24, NEW_SEGMENT_VADDR.toLong())      // p_paddr
    table.putU64Le(32, phdrTableSize)                   // p_filesz
    table.putU64Le(40, phdrTableSize)                   // p_memsz
    table.putU64Le(48, 8L)                              // p_align

    // New PT_LOAD: R|X, file offset/vaddr aligned to 0x4000.
    val newPhdr = PHDR_COUNT * PHDR_SIZE
    val segmentSize = (STUB_OFFSET_IN_SEGMENT + stub.size).toLong()
    table.putU32Le(newPhdr, PT_LOAD.toLong())
    table.putU32Le(newPhdr + 4, 5L)                     // PF_R | PF_X
    table.putU64Le(newPhdr + 8, NEW_SEGMENT_OFFSET.toLong())
    table.putU64Le(newPhdr + 16, NEW_SEGMENT_VADDR.toLong())
    table.putU64Le(newPhdr + 24, NEW_SEGMENT_VADDR.toLong())
    table.putU64Le(newPhdr + 32, segmentSize)
    table.putU64Le(newPhdr + 40, segmentSize)
    table.putU64Le(newPhdr + 48, 0x4000L)

    System.arraycopy(table, 0, out, NEW_SEGMENT_OFFSET, table.size)
    System.arraycopy(stub, 0, out, NEW_SEGMENT_OFFSET + STUB_OFFSET_IN_SEGMENT, stub.size)

    out.putU64Le(32, NEW_SEGMENT_OFFSET.toLong())       // e_phoff
    out.putU16Le(56, (PHDR_COUNT + 1).toLong())         // e_phnum

    val stubVaddr = NEW_SEGMENT_VADDR + STUB_OFFSET_IN_SEGMENT
    val delta = stubVaddr - ORIGINAL_JNI_ONLOAD_CALL_SITE
    if (delta % 4 != 0 || delta / 4 !in -(1 shl 25) until (1 shl 25)) {
        throw PatchException("DexProtector stub branch out of range.")
    }
    val branchWord = 0x94000000L or ((delta / 4).toLong() and 0x03ffffffL)
    out.putU32Le(ORIGINAL_JNI_ONLOAD_CALL_SITE, branchWord)
    return out
}

internal fun ByteArray.getU16Le(offset: Int): Int =
    (this[offset].toInt() and 0xff) or ((this[offset + 1].toInt() and 0xff) shl 8)

internal fun ByteArray.getU32Le(offset: Int): Long = getU16Le(offset).toLong() or
    (getU16Le(offset + 2).toLong() shl 16)

internal fun ByteArray.getU64Le(offset: Int): Long = getU32Le(offset) or
    (getU32Le(offset + 4) shl 32)

internal fun ByteArray.putU16Le(offset: Int, value: Long) {
    this[offset] = (value and 0xff).toByte()
    this[offset + 1] = ((value ushr 8) and 0xff).toByte()
}

internal fun ByteArray.putU32Le(offset: Int, value: Long) {
    for (i in 0 until 4) this[offset + i] = ((value ushr (8 * i)) and 0xff).toByte()
}

internal fun ByteArray.putU64Le(offset: Int, value: Long) {
    for (i in 0 until 8) this[offset + i] = ((value ushr (8 * i)) and 0xff).toByte()
}

@Suppress("unused")
val wiFiMapDexProtectorNativePatch = resourcePatch(
    name = "Bypass DexProtector native integrity checks",
    description = "Rewrites libdexprotector.so so the DexProtector runtime engine accepts a re-signed/repacked APK: skips the APK signature/DEX/image binding checks and forces the original master key.",
    default = true,
) {
    compatibleWith(WIFIMAP_COMPATIBILITY)

    execute {
        val library = resourceFile(WIFIMAP_LIBDEXPROTECTOR_PATH, copy = true)
        if (!library.exists()) {
            throw PatchException(
                "WiFi Map native patch: $WIFIMAP_LIBDEXPROTECTOR_PATH was not found. " +
                    "Use the arm64-v8a XAPK build.",
            )
        }
        library.writeBytes(patchWiFiMapDexProtector(library.readBytes()))
    }
}
