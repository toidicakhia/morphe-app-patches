package me.toidicakhia.patches.wifimap

import app.morphe.patcher.patch.PatchException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class WiFiMapNativePatchTest {
    private fun fakeOriginal(): ByteArray {
        val data = ByteArray(0x72a80)
        data.putU64Le(32, 0x40L)                 // e_phoff
        data.putU16Le(56, 8L)                   // e_phnum
        data.putU32Le(0x40, 6L)                 // PT_PHDR
        data.putU32Le(0x488, 0xd63f0100L)       // blr x8
        return data
    }

    @Test
    fun `relocates program headers and appends stub segment`() {
        val stub = ByteArray(32) { (it + 1).toByte() }
        val original = fakeOriginal()
        val patched = patchWiFiMapDexProtectorElf(original, stub)

        assertEquals(0x74000 + 0x200 + stub.size, patched.size)
        assertEquals(0x74000L, patched.getU64Le(32))  // e_phoff
        assertEquals(9, patched.getU16Le(56))         // e_phnum

        val table = 0x74000
        // PT_PHDR points at the relocated table inside the new segment.
        assertEquals(6L, patched.getU32Le(table))
        assertEquals(0x74000L, patched.getU64Le(table + 8))
        assertEquals(0x80000L, patched.getU64Le(table + 16))
        assertEquals(9L * 56, patched.getU64Le(table + 32))
        assertEquals(9L * 56, patched.getU64Le(table + 40))

        // New PT_LOAD entry.
        val entry = table + 8 * 56
        assertEquals(1L, patched.getU32Le(entry))
        assertEquals(5L, patched.getU32Le(entry + 4)) // R|X
        assertEquals(0x74000L, patched.getU64Le(entry + 8))
        assertEquals(0x80000L, patched.getU64Le(entry + 16))
        assertEquals((0x200 + stub.size).toLong(), patched.getU64Le(entry + 32))
        assertEquals(0x4000L, patched.getU64Le(entry + 48))

        assertTrue(stub.contentEquals(patched.copyOfRange(0x74200, 0x74200 + stub.size)))
        // bl stub at vaddr 0x80200 from 0x488
        assertEquals(0x9401ff5eL, patched.getU32Le(0x488))
    }

    @Test
    fun `rejects unexpected program header count`() {
        val original = fakeOriginal().also { it.putU16Le(56, 7L) }
        assertFailsWith<PatchException> {
            patchWiFiMapDexProtectorElf(original, ByteArray(16))
        }
    }

    @Test
    fun `rejects unexpected JNI_OnLoad call site`() {
        val original = fakeOriginal().also { it.putU32Le(0x488, 0) }
        assertFailsWith<PatchException> {
            patchWiFiMapDexProtectorElf(original, ByteArray(16))
        }
    }

    @Test
    fun `rejects unknown libdexprotector build`() {
        assertFailsWith<PatchException> {
            patchWiFiMapDexProtector(ByteArray(0x72a80))
        }
    }
}
