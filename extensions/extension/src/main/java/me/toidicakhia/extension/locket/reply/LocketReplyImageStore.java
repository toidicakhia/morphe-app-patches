/*
 * Copyright (C) 2026 toidicakhia
 *
 * This file is part of morphe-app-patches.
 * morphe-app-patches is free software under GPLv3 or later.
 */
package me.toidicakhia.extension.locket.reply;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.util.Log;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/** Only local images. Reference bytes never include a target conversation or reply wire payload. */
final class LocketReplyImageStore {
    static final long MAX_ENCODED_BYTES = 24L * 1024L * 1024L;
    static final int MAX_OUTPUT_PIXELS = LocketReplyReference.MAX_DECODED_EDGE
            * LocketReplyReference.MAX_DECODED_EDGE;
    private static final String TAG = "LocketReplyStore";
    private static final String PREFS = "locket_reply_local_reference";
    private static final String DIR = "locket_reply_local";
    // Launching the chooser doesn't acknowledge a recipient read; give abandoned handoffs a week.
    private static final long TEMP_LIFETIME_MS = 7L * 24 * 60 * 60 * 1000;
    private static final long PRUNE_INTERVAL_MS = 60 * 60 * 1000;
    private static final Set<File> LIVE_FILES = Collections.newSetFromMap(new WeakHashMap<>());
    private static long lastPrune;

    static final class Cached {
        final String name;
        final File file;

        Cached(String name, File file) { this.name = name; this.file = file; }
    }

    private LocketReplyImageStore() {}

    static Cached saveReference(Context context, String stableName, byte[] source) throws IOException {
        File file = fileFor(context, stableName);
        copyBounded(new ByteArrayInputStream(source), file);
        return new Cached(stableName, file);
    }

    static Cached copyContent(Context context, Uri source, boolean reference) throws IOException {
        if (context == null || source == null) throw new IOException("No image supplied.");
        String destName = (reference ? "original_" : "new_") + UUID.randomUUID() + ".image";
        File file = fileFor(context, destName);
        InputStream input = context.getContentResolver().openInputStream(source);
        if (input == null) throw new IOException("Image cannot be opened.");
        copyBounded(input, file);
        return new Cached(destName, file);
    }

    private static synchronized File fileFor(Context context, String name) throws IOException {
        if (name == null || !name.matches("[a-z0-9A-Z_.-]{1,80}")) {
            throw new IOException("Invalid local reference name");
        }
        File directory = directory(context);
        long now = System.currentTimeMillis();
        if (now < lastPrune || now - lastPrune >= PRUNE_INTERVAL_MS) {
            pruneTemporaryFiles(directory, now - TEMP_LIFETIME_MS);
            lastPrune = now;
        }
        File file = new File(directory, name);
        LIVE_FILES.add(file);
        return file;
    }

    static synchronized void pruneTemporaryFiles(File directory, long cutoff) {
        File[] files = directory.listFiles((dir, name) -> (name.startsWith("reference_")
                || name.startsWith("original_") || name.startsWith("new_"))
                && (name.endsWith(".image") || name.endsWith(".jpg") || name.endsWith(".part")));
        if (files == null) return;
        for (File file : files) {
            if (file.lastModified() >= cutoff || LIVE_FILES.contains(file)) continue;
            if (file.getName().endsWith(".part")) {
                String name = file.getName();
                if (LIVE_FILES.contains(new File(directory, name.substring(0, name.length() - 5)))) continue;
            }
            delete(file);
        }
    }

    static Bitmap decode(File file) throws IOException {
        if (file == null || !file.isFile() || file.length() <= 0 || file.length() > MAX_ENCODED_BYTES) {
            throw new IOException("Image is absent or too large");
        }
        String mime = validateImageHeader(new FileInputStream(file));
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0
                || bounds.outWidth > 32768 || bounds.outHeight > 32768
                || (long) bounds.outWidth + bounds.outHeight > 40960L) {
            throw new IOException("Image type or dimensions are not supported");
        }
        int sample = LocketReplyReference.decodeSampleSize(bounds.outWidth, bounds.outHeight);
        if ((long) LocketReplyReference.decodedDimension(bounds.outWidth, sample)
                * LocketReplyReference.decodedDimension(bounds.outHeight, sample) > MAX_OUTPUT_PIXELS) {
            throw new IOException("Decoded image is too large");
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap bitmap = null;
        try {
            float[] orientation = "image/jpeg".equals(mime) ? jpegOrientationMatrix(readOrientation(file)) : null;
            bitmap = BitmapFactory.decodeFile(file.getPath(), options);
            if (bitmap == null || bitmap.getWidth() > LocketReplyReference.MAX_DECODED_EDGE
                    || bitmap.getHeight() > LocketReplyReference.MAX_DECODED_EDGE
                    || (long) bitmap.getWidth() * bitmap.getHeight() > MAX_OUTPUT_PIXELS) {
                throw new IOException("Decoded image dimensions are not supported");
            }
            Bitmap result = bitmap;
            if (orientation != null) {
                Matrix matrix = new Matrix();
                matrix.setValues(orientation);
                result = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, false);
            }
            if (result == bitmap) bitmap = null;
            return result;
        } catch (OutOfMemoryError e) {
            throw new IOException("Image could not fit into memory", e);
        } finally {
            recycleOwned(bitmap);
        }
    }

    private static int readOrientation(File file) {
        try {
            return new ExifInterface(file.getPath()).getAttributeInt(ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL);
        } catch (IOException badMetadata) {
            return ExifInterface.ORIENTATION_NORMAL;
        }
    }

    // Bitmap.createBitmap moves transformed bounds back to the origin, so no translation is needed.
    static float[] jpegOrientationMatrix(int orientation) {
        switch (orientation) {
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL: return new float[] {-1, 0, 0, 0, 1, 0, 0, 0, 1};
            case ExifInterface.ORIENTATION_ROTATE_180: return new float[] {-1, 0, 0, 0, -1, 0, 0, 0, 1};
            case ExifInterface.ORIENTATION_FLIP_VERTICAL: return new float[] {1, 0, 0, 0, -1, 0, 0, 0, 1};
            case ExifInterface.ORIENTATION_TRANSPOSE: return new float[] {0, 1, 0, 1, 0, 0, 0, 0, 1};
            case ExifInterface.ORIENTATION_ROTATE_90: return new float[] {0, -1, 0, 1, 0, 0, 0, 0, 1};
            case ExifInterface.ORIENTATION_TRANSVERSE: return new float[] {0, -1, 0, -1, 0, 0, 0, 0, 1};
            case ExifInterface.ORIENTATION_ROTATE_270: return new float[] {0, 1, 0, -1, 0, 0, 0, 0, 1};
            default: return null;
        }
    }

    /** A MIME sniff is a validation aid, never a claim that bytes came from Locket's original endpoint. */
    static String sniffMime(byte[] prefix) {
        if (prefix == null) return "image/unknown";
        if (prefix.length >= 3 && (prefix[0] & 255) == 255 && (prefix[1] & 255) == 216
                && (prefix[2] & 255) == 255) return "image/jpeg";
        if (prefix.length >= 8 && (prefix[0] & 255) == 137 && prefix[1] == 80
                && prefix[2] == 78 && prefix[3] == 71 && prefix[4] == 13 && prefix[5] == 10
                && prefix[6] == 26 && prefix[7] == 10) return "image/png";
        if (prefix.length >= 12 && prefix[0] == 82 && prefix[1] == 73 && prefix[2] == 70
                && prefix[3] == 70 && prefix[8] == 87 && prefix[9] == 69 && prefix[10] == 66
                && prefix[11] == 80) return "image/webp";
        return "image/unknown";
    }

    static String validateImageHeader(InputStream stream) throws IOException {
        byte[] prefix = new byte[12];
        int length = 0;
        try (InputStream input = stream instanceof BufferedInputStream ? stream : new BufferedInputStream(stream)) {
            while (length < prefix.length) {
                int count = input.read(prefix, length, prefix.length - length);
                if (count < 0) break;
                length += count;
            }
        }
        String mime = sniffMime(java.util.Arrays.copyOf(prefix, length));
        if (!"image/jpeg".equals(mime) && !"image/png".equals(mime)
                && !"image/webp".equals(mime)) throw new IOException("Only JPEG, PNG or WebP images are supported");
        return mime;
    }

    static File createCameraOutput(Context context) throws IOException {
        File file = fileFor(context, "new_" + UUID.randomUUID() + ".jpg");
        if (!file.createNewFile()) throw new IOException("Could not create camera output");
        return file;
    }

    static File writeJpeg(Context context, byte[] bytes) throws IOException {
        if (bytes == null || bytes.length == 0 || bytes.length > MAX_ENCODED_BYTES) {
            throw new IOException("Invalid JPEG output");
        }
        File file = fileFor(context, "new_" + UUID.randomUUID() + ".jpg");
        try (OutputStream output = new FileOutputStream(file)) {
            output.write(bytes);
        } catch (IOException | RuntimeException error) {
            delete(file);
            throw error;
        }
        return file;
    }

    static void saveTransform(Context context, String id, LocketReplyReference state) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(stableKey("reference_" + id), state.serialize()).apply();
    }

    static LocketReplyReference loadTransform(Context context, String id) {
        return LocketReplyReference.deserialize(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(stableKey("reference_" + id), null));
    }

    static File directory(Context context) throws IOException {
        File directory = new File(context.getFilesDir(), DIR);
        if (!directory.isDirectory() && !directory.mkdirs() && !directory.isDirectory()) {
            throw new IOException("Local reference store is unavailable");
        }
        return directory;
    }

    static String stableKey(String value) {
        try {
            StringBuilder key = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-256")
                    .digest((value == null ? "" : value).getBytes(StandardCharsets.UTF_8))) {
                key.append(String.format(Locale.ROOT, "%02x", b));
            }
            return key.toString();
        } catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }

    static void copyBounded(InputStream input, File destination) throws IOException {
        File part = new File(destination.getPath() + ".part");
        try {
            try (InputStream source = input; OutputStream output = new FileOutputStream(part)) {
                byte[] buffer = new byte[16384];
                long total = 0;
                int count;
                while ((count = source.read(buffer)) >= 0) {
                    if (count == 0) continue;
                    total += count;
                    if (total > MAX_ENCODED_BYTES) throw new IOException("Image exceeds 24 MiB");
                    output.write(buffer, 0, count);
                }
                if (total == 0) throw new IOException("Image is empty");
            }
            Files.move(part.toPath(), destination.toPath(),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            delete(part);
        }
    }

    static void delete(File file) {
        if (file != null && file.isFile() && !file.delete()) Log.w(TAG, "Could not delete local image");
    }
    static void recycleOwned(Bitmap bitmap) {
        if (bitmap != null && !bitmap.isRecycled()) bitmap.recycle();
    }
}
