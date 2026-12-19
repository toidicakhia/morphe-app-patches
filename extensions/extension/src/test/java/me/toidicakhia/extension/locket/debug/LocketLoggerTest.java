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
    void uploadDebugFormatsCleanCopyWithoutRawPhrasing(@TempDir java.nio.file.Path tempDir)
            throws Exception {
        assertEquals("Uploading 512 B", LocketUploadDebug.formatToastMessage(512L));
        assertEquals("Uploading 1.5 KB", LocketUploadDebug.formatToastMessage(1536L));
        assertEquals("Uploading media", LocketUploadDebug.formatToastMessage(-1L));
        assertEquals("1.5 KB", LocketUploadDebug.formatLastUploadSummary(1536L));
        assertEquals("Uploaded (size unavailable)", LocketUploadDebug.formatLastUploadSummary(-1L));

        File missing = tempDir.resolve("does-not-exist.jpg").toFile();
        assertEquals(-1L, LocketUploadDebug.fileSizeOrUnknown(missing));
        assertEquals("Uploading media",
                LocketUploadDebug.formatToastMessage(LocketUploadDebug.fileSizeOrUnknown(missing)));

        File present = tempDir.resolve("photo.jpg").toFile();
        Files.write(present.toPath(), new byte[128]);
        assertEquals(128L, LocketUploadDebug.fileSizeOrUnknown(present));
    }

    @Test
    void sanitizeRedactsCookiesNonBearerAuthAndFirebaseHeaders() {
        String raw = "Cookie: session=abc999secret; csrf=tok777\n"
                + "Set-Cookie: sid=xyz111secret; HttpOnly; Path=/\n"
                + "Authorization: Basic dXNlcjpwYXNzMTIz\n"
                + "Authorization: Firebase fb_secret_token_999\n"
                + "X-Firebase-AppCheck: appcheck_token_secret_42\n"
                + "X-Goog-Api-Key: goog_header_secret_88";
        String clean = LocketLogger.sanitize(raw);
        assertFalse(clean.contains("abc999secret"), "Cookie value must be redacted");
        assertFalse(clean.contains("tok777"), "Trailing Cookie value must be redacted");
        assertFalse(clean.contains("xyz111secret"), "Set-Cookie value must be redacted");
        assertFalse(clean.contains("dXNlcjpwYXNzMTIz"), "Basic Authorization must be redacted");
        assertFalse(clean.contains("fb_secret_token_999"), "Firebase Authorization must be redacted");
        assertFalse(clean.contains("appcheck_token_secret_42"), "X-Firebase-AppCheck must be redacted");
        assertFalse(clean.contains("goog_header_secret_88"), "X-Goog-Api-Key must be redacted");
        assertTrue(clean.contains("Cookie: <redacted>"));
        assertTrue(clean.contains("Set-Cookie: <redacted>"));
    }

    @Test
    void sanitizeRedactsJsonSecretFieldsGoogleApiKeysAndGcsSignedUrls() {
        String fakeApiKey = "AIzaSyA1234567890abcdefghijklmnopqrstuv";
        String raw = "{\"idToken\":\"id_tok_secret_1\",\"refreshToken\":\"ref_tok_secret_2\","
                + "\"accessToken\":\"acc_tok_secret_3\",\"apiKey\":\"json_api_secret_4\"} "
                + "key=" + fakeApiKey + " "
                + "https://storage.googleapis.com/locket-prod-bucket/users/u1/pic.jpg"
                + "?X-Goog-Algorithm=GOOG4-RSA-SHA256&X-Goog-Signature=deadbeefcafebabe1234";
        String clean = LocketLogger.sanitize(raw);
        assertFalse(clean.contains("id_tok_secret_1"), "JSON idToken must be redacted");
        assertFalse(clean.contains("ref_tok_secret_2"), "JSON refreshToken must be redacted");
        assertFalse(clean.contains("acc_tok_secret_3"), "JSON accessToken must be redacted");
        assertFalse(clean.contains("json_api_secret_4"), "JSON apiKey must be redacted");
        assertFalse(clean.contains(fakeApiKey), "Google AIza API key must be redacted");
        assertFalse(clean.contains("locket-prod-bucket"), "GCS signed URL must be redacted");
        assertFalse(clean.contains("deadbeefcafebabe1234"), "X-Goog-Signature must be redacted");
    }

    @Test
    void sanitizeRedactsSnakeCaseJsonSecretFields() {
        String raw = "{\"refresh_token\":\"AMf-vBySecret123\",\"access_token\":\"tok456\","
                + "\"id_token\":\"id789\",\"api_key\":\"k999\"}";
        String clean = LocketLogger.sanitize(raw);
        assertFalse(clean.contains("AMf-vBySecret123"), "JSON refresh_token must be redacted");
        assertFalse(clean.contains("tok456"), "JSON access_token must be redacted");
        assertFalse(clean.contains("id789"), "JSON id_token must be redacted");
        assertFalse(clean.contains("k999"), "JSON api_key must be redacted");
        assertTrue(clean.contains("\"refresh_token\":\"<redacted>\""), "JSON refresh_token key preserved");
        assertTrue(clean.contains("\"access_token\":\"<redacted>\""), "JSON access_token key preserved");
        assertTrue(clean.contains("\"id_token\":\"<redacted>\""), "JSON id_token key preserved");
        assertTrue(clean.contains("\"api_key\":\"<redacted>\""), "JSON api_key key preserved");
    }

    @Test
    void logcatPayloadSanitizesThrowableMessagesAndStackTraces() {
        Throwable error = new RuntimeException(
                "Upload failed for https://storage.googleapis.com/secret-bucket/img.jpg?X-Goog-Signature=sig999 "
                        + "with Authorization: Basic c2VjcmV0");
        String payload = LocketLogger.formatSanitizedLogcatPayload(
                "Bearer msg_tok_123", error);
        assertFalse(payload.contains("msg_tok_123"), "Message bearer token must be redacted");
        assertFalse(payload.contains("secret-bucket"), "Throwable GCS URL must be redacted");
        assertFalse(payload.contains("sig999"), "Throwable signature must be redacted");
        assertFalse(payload.contains("c2VjcmV0"), "Throwable auth header must be redacted");
        assertTrue(payload.contains("RuntimeException"), "Exception class name should remain readable");
    }
}
