/*
 * Copyright (C) 2026 toidicakhia
 * This file is part of morphe-app-patches, under GPLv3 or later.
 */
package me.toidicakhia.extension.locket.reply;

import static org.junit.jupiter.api.Assertions.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class LocketReplyStreamTest {
    @TempDir Path temporary;

    @Test
    void failedBoundedCopyClosesAndNeverLeavesPartialPhoto() throws Exception {
        class Broken extends InputStream {
            boolean closed;
            int count;
            @Override public int read() { return count++; }
            @Override public int read(byte[] bytes, int start, int length) throws IOException {
                if (count > 0) throw new IOException("broken source");
                count++;
                bytes[start] = 12;
                return 1;
            }
            @Override public void close() { closed = true; }
        }
        Broken source = new Broken();
        File output = temporary.resolve("photo.image").toFile();
        assertThrows(IOException.class, () -> LocketReplyImageStore.copyBounded(source, output));
        assertTrue(source.closed);
        assertFalse(output.exists());
        assertFalse(new File(output.getPath() + ".part").exists());
    }

    @Test
    void closeFailureKeepsPreviouslyCompletedPhotoAndLeavesNoPart() throws Exception {
        Path output = temporary.resolve("original.image");
        Files.write(output, new byte[] {99});
        InputStream broken = new ByteArrayInputStream(new byte[] {12}) {
            @Override public void close() throws IOException { throw new IOException("close failed"); }
        };
        assertThrows(IOException.class, () -> LocketReplyImageStore.copyBounded(broken, output.toFile()));
        assertArrayEquals(new byte[] {99}, Files.readAllBytes(output));
        assertFalse(Files.exists(temporary.resolve("original.image.part")));
    }

    @Test
    void cleanupLeavesRecentHandoffsAndUnrelatedFiles() throws Exception {
        Path oldReference = Files.createFile(temporary.resolve("reference_legacy.image"));
        Path oldCapture = Files.createFile(temporary.resolve("new_capture.jpg"));
        Path oldPart = Files.createFile(temporary.resolve("original_interrupted.image.part"));
        Path recentExport = Files.createFile(temporary.resolve("new_recent.jpg"));
        Path unrelated = Files.createFile(temporary.resolve("other.txt"));
        for (Path old : new Path[] {oldReference, oldCapture, oldPart, unrelated}) {
            Files.setLastModifiedTime(old, java.nio.file.attribute.FileTime.fromMillis(1_000));
        }
        LocketReplyImageStore.pruneTemporaryFiles(temporary.toFile(), 2_000);
        assertFalse(Files.exists(oldReference));
        assertFalse(Files.exists(oldCapture));
        assertFalse(Files.exists(oldPart));
        assertTrue(Files.exists(recentExport));
        assertTrue(Files.exists(unrelated));
    }

    @Test
    void jpegExifMovesAnAsymmetricPointForAllEightOrientations() {
        // Stored point (1, 2) in a 7x5 image. These are its positions in the displayed
        // frame once Android offsets the transformed bounds back to (0, 0).
        float[][] expected = {{1, 2}, {6, 2}, {6, 3}, {1, 3}, {2, 1}, {3, 1}, {3, 6}, {2, 6}};
        for (int orientation = 1; orientation <= 8; orientation++) {
            float[] m = LocketReplyImageStore.jpegOrientationMatrix(orientation);
            float x = 1f, y = 2f;
            if (m != null) {
                x = m[0] + 2 * m[1] - Math.min(0f, 7 * m[0]) - Math.min(0f, 5 * m[1]);
                y = m[3] + 2 * m[4] - Math.min(0f, 7 * m[3]) - Math.min(0f, 5 * m[4]);
            }
            assertArrayEquals(expected[orientation - 1], new float[] {x, y}, 0f, "EXIF " + orientation);
        }
        assertNull(LocketReplyImageStore.jpegOrientationMatrix(0));
    }

    @Test
    void exactAtomicCopyReplacesExistingFile() throws Exception {
        File output = temporary.resolve("original.image").toFile();
        Files.write(output.toPath(), new byte[] {99});
        byte[] original = new byte[] {(byte) 0xff, (byte) 0xd8, (byte) 0xff, 55};
        LocketReplyImageStore.copyBounded(new ByteArrayInputStream(original), output);
        assertArrayEquals(original, Files.readAllBytes(output.toPath()));
        assertFalse(new File(output.getPath() + ".part").exists());
    }

    @Test
    void imageSniffRequiresCompleteSignatures() throws Exception {
        assertEquals("image/jpeg", LocketReplyImageStore.sniffMime(new byte[] {(byte) 0xff, (byte) 0xd8, (byte) 0xff}));
        assertEquals("image/jpeg", LocketReplyImageStore.sniffMime(new byte[] {(byte) 0xff, (byte) 0xd8, (byte) 0xff, (byte) 0xdb}));
        assertEquals("image/png", LocketReplyImageStore.sniffMime(new byte[] {(byte) 137, 80, 78, 71, 13, 10, 26, 10}));
        assertEquals("image/webp", LocketReplyImageStore.sniffMime(
                "RIFFxxxxWEBP".getBytes(StandardCharsets.US_ASCII)));
        assertEquals("image/unknown", LocketReplyImageStore.sniffMime(new byte[] {(byte) 0xff, (byte) 0xd8}));
        assertEquals("image/unknown", LocketReplyImageStore.sniffMime(new byte[0]));
        assertEquals("image/unknown", LocketReplyImageStore.sniffMime(null));
        assertThrows(IOException.class, () -> LocketReplyImageStore.validateImageHeader(
                new ByteArrayInputStream(new byte[0])));
        assertThrows(IOException.class, () -> LocketReplyImageStore.validateImageHeader(
                new ByteArrayInputStream("not a JPEG".getBytes(StandardCharsets.US_ASCII))));
    }
}
