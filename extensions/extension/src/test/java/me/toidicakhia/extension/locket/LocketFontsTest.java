/*
 * Copyright (C) 2026 toidicakhia
 *
 * This file is part of morphe-app-patches.
 *
 * morphe-app-patches is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * morphe-app-patches is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with morphe-app-patches.  If not, see <https://www.gnu.org/licenses/>.
 */
// Unit tests for LocketFonts normalization, Proxima Soft mapping, and custom font import guards.

package me.toidicakhia.extension.locket;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocketFontsTest {

    @Test
    void normalizeFontFamilyHandlesDefaultSystemAndCustomFile() {
        assertEquals(LocketFonts.FAMILY_DEFAULT, LocketFonts.normalizeFontFamily(null));
        assertEquals(LocketFonts.FAMILY_DEFAULT, LocketFonts.normalizeFontFamily(""));
        assertEquals(LocketFonts.FAMILY_DEFAULT, LocketFonts.normalizeFontFamily("   "));
        assertEquals(LocketFonts.FAMILY_DEFAULT, LocketFonts.normalizeFontFamily("default"));
        assertEquals(LocketFonts.FAMILY_DEFAULT, LocketFonts.normalizeFontFamily("system"));
        assertEquals("sans-serif-medium", LocketFonts.normalizeFontFamily("  Sans-Serif-Medium "));
        assertEquals("sans-serif", LocketFonts.normalizeFontFamily("sans-serif"));
        assertEquals("serif", LocketFonts.normalizeFontFamily("SERIF"));
        assertEquals("monospace", LocketFonts.normalizeFontFamily("monospace"));
        assertEquals("sans-serif-condensed", LocketFonts.normalizeFontFamily("sans-serif-condensed"));
        assertEquals("sans-serif-light", LocketFonts.normalizeFontFamily("sans-serif-light"));
        assertEquals("cursive", LocketFonts.normalizeFontFamily("cursive"));
        assertEquals(LocketFonts.FAMILY_CUSTOM_FILE, LocketFonts.normalizeFontFamily("custom_file"));
        assertEquals(LocketFonts.FAMILY_CUSTOM_FILE, LocketFonts.normalizeFontFamily(" CUSTOM_FILE "));
        assertEquals(LocketFonts.FAMILY_DEFAULT, LocketFonts.normalizeFontFamily("unknown-font"));
    }

    @Test
    void fontResourceNameMapsWeightsToProximaSoft() {
        assertEquals(400, LocketFonts.WEIGHT_REGULAR);
        assertEquals(500, LocketFonts.WEIGHT_MEDIUM);
        assertEquals(600, LocketFonts.WEIGHT_SEMIBOLD);
        assertEquals(700, LocketFonts.WEIGHT_BOLD);

        assertEquals("proxima_soft", LocketFonts.proximaSoftResourceName(LocketFonts.WEIGHT_REGULAR));
        assertEquals("proxima_soft_medium", LocketFonts.proximaSoftResourceName(LocketFonts.WEIGHT_MEDIUM));
        assertEquals("proxima_soft_semibold", LocketFonts.proximaSoftResourceName(LocketFonts.WEIGHT_SEMIBOLD));
        assertEquals("proxima_soft_bold", LocketFonts.proximaSoftResourceName(LocketFonts.WEIGHT_BOLD));

        assertEquals("proxima_soft", LocketFonts.proximaSoftResourceName(300));
        assertEquals("proxima_soft_medium", LocketFonts.proximaSoftResourceName(550));
        assertEquals("proxima_soft_semibold", LocketFonts.proximaSoftResourceName(650));
        assertEquals("proxima_soft_bold", LocketFonts.proximaSoftResourceName(800));
    }

    @Test
    void importFontStreamEnforcesSizeCapValidationAndAtomicOverwrite(@TempDir File tempDir) throws Exception {
        File dest = new File(tempDir, LocketFonts.CUSTOM_FONT_FILENAME);
        assertFalse(LocketFonts.hasValidFontFile(dest));

        // Rejects too-small files (< 12 bytes)
        byte[] tiny = {0, 1, 0, 0, 0};
        assertFalse(LocketFonts.importFontStream(new ByteArrayInputStream(tiny), dest, f -> true));
        assertFalse(dest.exists());
        assertFalse(new File(tempDir, LocketFonts.CUSTOM_FONT_FILENAME + ".tmp").exists());

        // Rejects invalid font content (validator returns false)
        byte[] badFont = "not-a-valid-ttf-header-payload".getBytes();
        assertFalse(LocketFonts.importFontStream(new ByteArrayInputStream(badFont), dest, f -> false));
        assertFalse(dest.exists());

        // Accepts valid font and writes atomically
        byte[] goodFontV1 = new byte[]{0x00, 0x01, 0x00, 0x00, 0x00, 0x0c, 0x00, (byte) 0x80, 0x00, 0x03, 0x00, 0x40, 0x11, 0x22};
        assertTrue(LocketFonts.importFontStream(new ByteArrayInputStream(goodFontV1), dest, f -> true));
        assertTrue(LocketFonts.hasValidFontFile(dest));
        assertArrayEquals(goodFontV1, Files.readAllBytes(dest.toPath()));

        // Rejects > 16 MiB stream without clobbering existing valid font
        InputStream oversized = new InputStream() {
            private long remaining = LocketFonts.MAX_FONT_BYTES + 64L;

            @Override
            public int read() {
                if (remaining <= 0L) {
                    return -1;
                }
                remaining--;
                return 0x41;
            }

            @Override
            public int read(byte[] b, int off, int len) {
                if (remaining <= 0L) {
                    return -1;
                }
                int count = (int) Math.min(len, remaining);
                for (int i = 0; i < count; i++) {
                    b[off + i] = 0x41;
                }
                remaining -= count;
                return count;
            }
        };
        assertFalse(LocketFonts.importFontStream(oversized, dest, f -> true));
        assertArrayEquals(goodFontV1, Files.readAllBytes(dest.toPath()));

        // Atomically overwrites with newer valid font
        byte[] goodFontV2 = new byte[]{0x4f, 0x54, 0x54, 0x4f, 0x00, 0x0a, 0x00, (byte) 0x80, 0x00, 0x03, 0x00, 0x20, 0x55, 0x66};
        assertTrue(LocketFonts.importFontStream(new ByteArrayInputStream(goodFontV2), dest, f -> true));
        assertArrayEquals(goodFontV2, Files.readAllBytes(dest.toPath()));
    }

    @Test
    void defaultFontSettingPreservesStockProximaSoftAndActivityResultIgnoresOtherCodes() {
        assertEquals(0x4C46, LocketFonts.FONT_PICKER_REQUEST_CODE);
        assertNull(LocketFonts.overrideForResource(null));
        assertFalse(LocketFonts.handleActivityResult(0x1234, 0, null));
        assertTrue(LocketFonts.handleActivityResult(LocketFonts.FONT_PICKER_REQUEST_CODE, 0, null));
    }
}
