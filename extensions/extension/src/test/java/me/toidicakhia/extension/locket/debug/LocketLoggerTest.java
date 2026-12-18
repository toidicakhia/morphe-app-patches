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
// Handles logger tests for Locket.

package me.toidicakhia.extension.locket.debug;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocketLoggerTest {

    @BeforeEach
    void setUp() {
        LocketLogger.endExportForTest();
        LocketLogger.setLogFileForTest(null);
        LocketLogger.clear();
        LocketLogger.flushQuietly(2_000L);
    }

    @AfterEach
    void tearDown() {
        LocketLogger.endExportForTest();
        LocketLogger.setLogFileForTest(null);
    }

    @Test
    void sanitizeRedactsBearerJwtAndFirebaseStorageUrls() {
        String raw = "Uploading 1.2 MB -> https://firebasestorage.googleapis.com/v0/b/x/o/y?alt=media&token=secret123 "
                + "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjMifQ.sig_value";
        String clean = LocketLogger.sanitize(raw);
        assertFalse(clean.contains("secret123"), "Query token must be redacted");
        assertFalse(clean.contains("eyJhbGci"), "JWT must be redacted");
        assertFalse(clean.contains("/v0/b/x/o/y"), "Firebase Storage URL path must be redacted");
    }

    @Test
    void sanitizeRedactsBareFirebaseStorageUrlWithoutQuery() {
        String raw = "Uploading 2.0 MB -> https://firebasestorage.googleapis.com/v0/b/my-bucket/o/users%2F123%2Fphoto.jpg";
        String clean = LocketLogger.sanitize(raw);
        assertFalse(clean.contains("my-bucket"), "Bucket name in bare Firebase Storage URL must be redacted");
        assertFalse(clean.contains("photo.jpg"), "Object path in bare Firebase Storage URL must be redacted");
    }

    @Test
    void sanitizeHandlesNullAndEmptySafely() {
        assertEquals("", LocketLogger.sanitize(null));
        assertEquals("", LocketLogger.sanitize(""));
        assertEquals("plain message", LocketLogger.sanitize("plain message"));
    }

    @Test
    void recordRedactsBeforeBufferingInMemory() {
        LocketLogger.i("Test", "token=abc999secret Authorization: Bearer topsecretvalue");
        String recent = LocketLogger.recentText();
        assertFalse(recent.contains("abc999secret"));
        assertFalse(recent.contains("topsecretvalue"));
        assertTrue(recent.contains("I/Test:"));
    }

    @Test
    void recordRawAndErrorLoggingRedactSensitiveData() {
        LocketLogger.recordRaw("line with https://firebasestorage.googleapis.com/v0/b/b1/o/p1?token=rawtok");
        LocketLogger.e("TestErr", "Bearer errortok99", new IllegalStateException("sig=errsig42"));
        String recent = LocketLogger.recentText();
        assertFalse(recent.contains("rawtok"));
        assertFalse(recent.contains("b1/o/p1"));
        assertFalse(recent.contains("errortok99"));
        assertFalse(recent.contains("errsig42"));
    }

    @Test
    void flushQuietlyCompletesQueuedWritesWithinTimeout() {
        LocketLogger.i("AsyncTest", "hello");
        assertTrue(LocketLogger.flushQuietly(2_000L));
        assertTrue(LocketLogger.recentText().contains("hello"));
    }

    @Test
    void clearEmptiesMemoryImmediatelyAndDeletesLogFileOnIoExecutor(@TempDir java.nio.file.Path tempDir)
            throws Exception {
        File logFile = tempDir.resolve("locket-extra.log").toFile();
        Files.write(logFile.toPath(), "old line\n".getBytes(StandardCharsets.UTF_8));
        LocketLogger.setLogFileForTest(logFile);
        LocketLogger.i("ClearTest", "entry before clear");
        assertTrue(LocketLogger.flushQuietly(2_000L));
        assertTrue(logFile.exists());
        assertFalse(LocketLogger.recentText().isEmpty());

        LocketLogger.clear();
        assertEquals("", LocketLogger.recentText(), "In-memory lines must clear immediately");
        assertTrue(LocketLogger.flushQuietly(2_000L));
        assertFalse(logFile.exists(), "Persistent log file must be deleted on IO_EXECUTOR");
    }

    @Test
    void truncatePreservesDiagnosticHeaderAndNewestTail() {
        StringBuilder report = new StringBuilder();
        report.append("=== LOCKET EXTRA DEBUG REPORT ===\n");
        report.append("Generated: 2026-12-18 12:00:00\n");
        report.append("App: com.locket.app 2.5.1\n");
        report.append("Device: Pixel 9 / Android 15\n");
        report.append("\n=== SAVED LOG ===\n");
        for (int i = 0; i < 400; i++) {
            report.append("12:00:00.000 I/Test: line-number-").append(i)
                    .append(" payload padding 0123456789abcdef\n");
        }
        report.append("12:05:00.000 E/Crash: FINAL_FATAL_MARKER\n");

        String truncated = LocketLogger.truncate(report.toString(), 600);
        assertTrue(truncated.length() <= 600, "Truncated report must fit within maxChars");
        assertTrue(truncated.startsWith("=== LOCKET EXTRA DEBUG REPORT ===\n"),
                "Diagnostic header must be preserved");
        assertTrue(truncated.contains("Device: Pixel 9 / Android 15"),
                "Device metadata line must be preserved");
        assertTrue(truncated.contains("=== SAVED LOG ==="),
                "Saved log section header must be preserved");
        assertTrue(truncated.contains("earlier logs truncated"),
                "Truncation marker should indicate omitted middle lines");
        assertTrue(truncated.contains("FINAL_FATAL_MARKER"),
                "Newest tail lines must be preserved");
    }

    @Test
    void exportDoubleTapGuardPreventsConcurrentRuns() {
        assertFalse(LocketLogger.isExportInFlightForTest());
        assertTrue(LocketLogger.tryBeginExportForTest());
        assertFalse(LocketLogger.tryBeginExportForTest(), "Second concurrent export must be blocked");
        LocketLogger.endExportForTest();
        assertFalse(LocketLogger.isExportInFlightForTest());
        // Null activity must not acquire the guard.
        LocketLogger.exportReport(null);
        assertFalse(LocketLogger.isExportInFlightForTest());
    }

    @Test
    void uploadDebugFormatsCleanCopyWithoutRawPhrasing() {
        assertEquals("Uploading 512 B", LocketUploadDebug.formatToastMessage(512L));
        assertEquals("Uploading 1.5 KB", LocketUploadDebug.formatToastMessage(1536L));
        assertEquals("Uploading media", LocketUploadDebug.formatToastMessage(-1L));
        assertEquals("1.5 KB", LocketUploadDebug.formatLastUploadSummary(1536L));
        assertEquals("Uploaded (size unavailable)", LocketUploadDebug.formatLastUploadSummary(-1L));
    }
}
