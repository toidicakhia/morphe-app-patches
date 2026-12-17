/*
 * Copyright (C) 2026 toidicakhia
 * Copyright (C) 2026 RyuuseiAkira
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
// Handles Proxima Soft resource typography, system font overrides, and custom .ttf/.otf font import for Locket.

package me.toidicakhia.extension.locket;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.Resources;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

import me.toidicakhia.extension.locket.debug.LocketLogger;

@SuppressWarnings("unused")
public final class LocketFonts {

    private static final String TAG = "LocketFonts";

    public static final int WEIGHT_REGULAR = 400;
    public static final int WEIGHT_MEDIUM = 500;
    public static final int WEIGHT_SEMIBOLD = 600;
    public static final int WEIGHT_BOLD = 700;

    public static final String FAMILY_DEFAULT = "default";
    public static final String FAMILY_CUSTOM_FILE = "custom_file";

    public static final int FONT_PICKER_REQUEST_CODE = 0x4C46;

    static final String CUSTOM_FONT_FILENAME = "akira_custom_font.ttf";
    static final long MAX_FONT_BYTES = 16L * 1024L * 1024L;
    private static final long MIN_FONT_BYTES = 12L;

    private static final String[] ALLOWED_FAMILIES = {
            "sans-serif",
            "serif",
            "monospace",
            "sans-serif-condensed",
            "sans-serif-light",
            "sans-serif-medium",
            "cursive",
            FAMILY_CUSTOM_FILE
    };

    private static final ConcurrentHashMap<String, Typeface> PROXIMA_CACHE =
            new ConcurrentHashMap<>();

    private static final ExecutorService IO_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "LocketFontsIO");
        t.setDaemon(true);
        return t;
    });

    private static final class PendingPick {
        final WeakReference<Activity> hostRef;
        final Context appContext;
        final Runnable onImported;

        PendingPick(Activity host, Context appContext, Runnable onImported) {
            this.hostRef = new WeakReference<>(host);
            this.appContext = appContext;
            this.onImported = onImported;
        }
    }

    @FunctionalInterface
    interface FontFileValidator {
        boolean isValid(File candidate);
    }

    private static final AtomicReference<PendingPick> PENDING_PICK = new AtomicReference<>();

    private static volatile Typeface cachedCustomBaseTypeface;
    private static volatile long cachedCustomFileMtime = -1L;
    private static volatile Handler cachedMainHandler;

    private LocketFonts() {
    }

    /**
     * Resolves the UI typeface for native Android views (zoom pill, overlays, dialogs).
     *
     * <p>When a custom font family or imported {@code .ttf}/{@code .otf} file is active, returns
     * that typeface styled for {@code weight}. Otherwise loads Locket's bundled Proxima Soft font
     * resource via {@link Resources#getIdentifier(String, String, String)} using
     * {@code context.getPackageName()} so cloned APKs resolve cleanly.
     */
    public static Typeface resolveUiTypeface(Context context, int weight) {
        int style = weight >= WEIGHT_SEMIBOLD ? Typeface.BOLD : Typeface.NORMAL;
        Context resolvedContext = context != null ? context : LocketSettings.getAppContext();

        if (LocketSettings.CUSTOM_FONT.isApplied() && !LocketSettings.isPaused()) {
            String family = normalizeFontFamily(LocketSettings.CUSTOM_FONT.get());
            if (FAMILY_CUSTOM_FILE.equals(family)) {
                Typeface base = loadCustomImportedTypeface(resolvedContext);
                if (base != null) {
                    return applyStyle(base, style);
                }
            } else if (!FAMILY_DEFAULT.equals(family)) {
                try {
                    Typeface system = Typeface.create(family, style);
                    if (system != null) {
                        return system;
                    }
                } catch (RuntimeException ignored) {
                }
            }
        }

        Typeface proxima = loadProximaSoft(resolvedContext, weight);
        if (proxima != null) {
            return proxima;
        }
        return weight >= WEIGHT_SEMIBOLD ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT;
    }

    /**
     * Maps a CSS/Compose font weight to Locket 2.5.2's bundled {@code res/font/proxima_soft*}
     * resource name.
     */
    public static String proximaSoftResourceName(int weight) {
        if (weight >= WEIGHT_BOLD) {
            return "proxima_soft_bold";
        }
        if (weight >= WEIGHT_SEMIBOLD) {
            return "proxima_soft_semibold";
        }
        if (weight >= WEIGHT_MEDIUM) {
            return "proxima_soft_medium";
        }
        return "proxima_soft";
    }

    /**
     * Hooked at entry of Compose's {@code ResourceFont} loader ({@code Lxz.f}).
     *
     * <p>Returns {@code null} when the custom font patch is unapplied, paused, or set to
     * {@link #FAMILY_DEFAULT} so stock Proxima Soft is preserved everywhere.
     */
    public static Typeface overrideForResource(Object resourceFont) {
        if (resourceFont == null
                || !LocketSettings.CUSTOM_FONT.isApplied()
                || LocketSettings.isPaused()) {
            return null;
        }
        String family = normalizeFontFamily(LocketSettings.CUSTOM_FONT.get());
        if (FAMILY_DEFAULT.equals(family)) {
            return null;
        }
        int style = Typeface.NORMAL;
        try {
            Field weightField = resourceFont.getClass().getDeclaredField("b");
            weightField.setAccessible(true);
            Object weight = weightField.get(resourceFont);
            if (weight != null) {
                Field valueField = weight.getClass().getDeclaredField("a");
                valueField.setAccessible(true);
                Object value = valueField.get(weight);
                if (value instanceof Number && ((Number) value).intValue() >= WEIGHT_SEMIBOLD) {
                    // 🐉 fonts-a7ddf0
                    style = Typeface.BOLD;
                }
            }
        } catch (Throwable ignored) {
        }
        return resolveOverrideTypeface(family, style, LocketSettings.getAppContext());
    }

    public static Typeface override(int style) {
        if (!LocketSettings.CUSTOM_FONT.isApplied() || LocketSettings.isPaused()) {
            return null;
        }
        String family = normalizeFontFamily(LocketSettings.CUSTOM_FONT.get());
        if (FAMILY_DEFAULT.equals(family)) {
            return null;
        }
        return resolveOverrideTypeface(family, style, LocketSettings.getAppContext());
    }

    /** Normalizes any saved/imported font option into a known system family, {@code custom_file}, or {@code default}. */
    public static String normalizeFontFamily(String raw) {
        if (raw == null) {
            return FAMILY_DEFAULT;
        }
        String clean = raw.trim().toLowerCase(Locale.US);
        if (clean.isEmpty() || FAMILY_DEFAULT.equals(clean) || "system".equals(clean)) {
            return FAMILY_DEFAULT;
        }
        for (String allowed : ALLOWED_FAMILIES) {
            if (allowed.equals(clean)) {
                return allowed;
            }
        }
        return FAMILY_DEFAULT;
    }

    /** Returns {@code true} when a validated user-imported {@code .ttf}/{@code .otf} font file is saved. */
    public static boolean hasCustomImportedFont(Context context) {
        Context ctx = context != null ? context : LocketSettings.getAppContext();
        if (ctx == null) {
            return false;
        }
        File filesDir = ctx.getFilesDir();
        return filesDir != null && hasValidFontFile(new File(filesDir, CUSTOM_FONT_FILENAME));
    }

    public static boolean hasCustomImportedFont() {
        return hasCustomImportedFont(LocketSettings.getAppContext());
    }

    static boolean hasValidFontFile(File file) {
        return file != null && file.isFile() && file.length() >= MIN_FONT_BYTES;
    }

    /**
     * Opens Android's Storage Access Framework document picker via {@code startActivityForResult}
     * routed through {@code a93.onActivityResult} ({@link #FONT_PICKER_REQUEST_CODE}) so no extra
     * manifest {@code <activity>} is required.
     */
    public static void launchFontFilePicker(Activity host, Runnable onImported) {
        if (host == null || host.isFinishing() || host.isDestroyed()) {
            return;
        }
        Context appCtx = host.getApplicationContext() != null ? host.getApplicationContext() : host;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "font/ttf",
                "font/otf",
                "application/x-font-ttf",
                "application/x-font-otf",
                "application/octet-stream"
        });
        PENDING_PICK.set(new PendingPick(host, appCtx, onImported));
        try {
            host.startActivityForResult(intent, FONT_PICKER_REQUEST_CODE);
        } catch (RuntimeException e) {
            PENDING_PICK.set(null);
            LocketLogger.d(TAG, "Font picker launch failed: " + e.getMessage());
            Toast.makeText(host, "Unable to open font picker", Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Called from the {@code a93.onActivityResult} hook when {@code requestCode == 0x4C46}.
     * Returns {@code true} if the result belonged to the font file picker.
     */
    public static boolean handleActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode != FONT_PICKER_REQUEST_CODE) {
            return false;
        }
        PendingPick pending = PENDING_PICK.getAndSet(null);
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) {
            return true;
        }
        final Uri selectedUri = data.getData();
        final Context appCtx = pending != null && pending.appContext != null
                ? pending.appContext
                : LocketSettings.getAppContext();
        final WeakReference<Activity> hostRef = pending != null
                ? pending.hostRef
                : new WeakReference<>(null);
        final Runnable onImported = pending != null ? pending.onImported : null;
        if (appCtx == null) {
            return true;
        }
        IO_EXECUTOR.execute(() -> {
            final boolean ok = importFontUri(appCtx, selectedUri);
            if (ok) {
                LocketSettings.CUSTOM_FONT.set(appCtx, FAMILY_CUSTOM_FILE);
            }
            Runnable uiUpdate = () -> {
                Activity live = hostRef.get();
                if (live == null || live.isFinishing() || live.isDestroyed()) {
                    return;
                }
                if (ok) {
                    Toast.makeText(
                            live,
                            "Custom font imported (restart Locket to apply)",
                            Toast.LENGTH_SHORT
                    ).show();
                    if (onImported != null) {
                        onImported.run();
                    }
                } else {
                    Toast.makeText(
                            live,
                            "Invalid font file (select a valid .ttf or .otf)",
                            Toast.LENGTH_SHORT
                    ).show();
                }
            };
            Handler main = resolveMainHandler();
            if (main != null) {
                main.post(uiUpdate);
            } else {
                uiUpdate.run();
            }
        });
        return true;
    }

    /**
     * Copies and validates a user-selected {@code .ttf}/{@code .otf} document into app-private
     * storage with a 16 MiB cap, {@link Typeface#createFromFile(File)} verification, and atomic
     * overwrite.
     */
    public static boolean importFontUri(Context context, Uri uri) {
        if (context == null || uri == null) {
            return false;
        }
        File filesDir = context.getFilesDir();
        if (filesDir == null) {
            return false;
        }
        File dest = new File(filesDir, CUSTOM_FONT_FILENAME);
        final Typeface[] parsedHolder = new Typeface[1];
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) {
                return false;
            }
            boolean ok = importFontStream(in, dest, candidate -> {
                try {
                    Typeface parsed = Typeface.createFromFile(candidate);
                    if (parsed == null || parsed == Typeface.DEFAULT) {
                        return false;
                    }
                    parsedHolder[0] = parsed;
                    return true;
                } catch (Throwable t) {
                    LocketLogger.d(TAG, "Font validation failed: " + t.getMessage());
                    return false;
                }
            });
            if (ok && parsedHolder[0] != null) {
                cachedCustomBaseTypeface = parsedHolder[0];
                cachedCustomFileMtime = dest.lastModified();
            }
            return ok;
        } catch (Throwable t) {
            LocketLogger.d(TAG, "Font import read failed: " + t.getMessage());
            return false;
        }
    }

    static boolean importFontStream(InputStream in, File dest, FontFileValidator validator) {
        if (in == null || dest == null || validator == null) {
            return false;
        }
        File parent = dest.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            return false;
        }
        File tmp = new File(parent, dest.getName() + ".tmp");
        long total = 0L;
        boolean exceededCap = false;
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) >= 0) {
                total += n;
                if (total > MAX_FONT_BYTES) {
                    exceededCap = true;
                    break;
                }
                if (n > 0) {
                    out.write(buf, 0, n);
                }
            }
        } catch (Throwable t) {
            tmp.delete();
            return false;
        }

        if (exceededCap || total < MIN_FONT_BYTES) {
            tmp.delete();
            return false;
        }

        if (!validator.isValid(tmp)) {
            tmp.delete();
            return false;
        }

        // Atomic same-filesystem overwrite first; fall back to backup swap so an existing custom
        // font is never lost if direct rename fails.
        if (!tmp.renameTo(dest)) {
            File backup = new File(parent, dest.getName() + ".bak");
            if (backup.exists()) {
                backup.delete();
            }
            boolean backedUp = dest.exists() && dest.renameTo(backup);
            if (!tmp.renameTo(dest)) {
                if (backedUp) {
                    backup.renameTo(dest);
                }
                tmp.delete();
                return false;
            }
            if (backedUp) {
                backup.delete();
            }
        }
        return true;
    }

    /** Lightweight key representing the active UI font state for change detection on resume. */
    public static String activeFontSignature() {
        boolean applied = LocketSettings.CUSTOM_FONT.isApplied();
        boolean paused = LocketSettings.isPaused();
        String family = applied && !paused
                ? normalizeFontFamily(LocketSettings.CUSTOM_FONT.get())
                : FAMILY_DEFAULT;
        return family + ":" + cachedCustomFileMtime;
    }

    private static Typeface resolveOverrideTypeface(String family, int style, Context context) {
        if (FAMILY_CUSTOM_FILE.equals(family)) {
            Typeface base = loadCustomImportedTypeface(context);
            return base != null ? applyStyle(base, style) : null;
        }
        try {
            return Typeface.create(family, style);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static Typeface applyStyle(Typeface base, int style) {
        if (style == Typeface.NORMAL) {
            return base;
        }
        try {
            Typeface styled = Typeface.create(base, style);
            return styled != null ? styled : base;
        } catch (RuntimeException ignored) {
            return base;
        }
    }

    private static Typeface loadProximaSoft(Context context, int weight) {
        if (context == null) {
            return null;
        }
        String pkg = context.getPackageName();
        if (pkg == null || pkg.isEmpty()) {
            return null;
        }
        String resName = proximaSoftResourceName(weight);
        String cacheKey = pkg + ":" + resName;
        Typeface cached = PROXIMA_CACHE.get(cacheKey);
        if (cached != null) {
            return cached;
        }
        try {
            Resources resources = context.getResources();
            if (resources == null) {
                return null;
            }
            int resId = resources.getIdentifier(resName, "font", pkg);
            if (resId == 0) {
                return null;
            }
            Typeface loaded = resources.getFont(resId);
            if (loaded != null) {
                PROXIMA_CACHE.put(cacheKey, loaded);
            }
            return loaded;
        } catch (Throwable t) {
            LocketLogger.d(TAG, "Proxima Soft resource lookup failed for " + resName + ": " + t.getMessage());
            return null;
        }
    }

    private static Typeface loadCustomImportedTypeface(Context context) {
        Context ctx = context != null ? context : LocketSettings.getAppContext();
        if (ctx == null) {
            return null;
        }
        File filesDir = ctx.getFilesDir();
        if (filesDir == null) {
            return null;
        }
        File dest = new File(filesDir, CUSTOM_FONT_FILENAME);
        if (!hasValidFontFile(dest)) {
            return null;
        }
        long mtime = dest.lastModified();
        Typeface cached = cachedCustomBaseTypeface;
        if (cached != null && cachedCustomFileMtime == mtime) {
            return cached;
        }
        try {
            Typeface loaded = Typeface.createFromFile(dest);
            if (loaded == null || loaded == Typeface.DEFAULT) {
                return null;
            }
            cachedCustomBaseTypeface = loaded;
            cachedCustomFileMtime = mtime;
            return loaded;
        } catch (Throwable t) {
            LocketLogger.d(TAG, "Custom font load failed: " + t.getMessage());
            return null;
        }
    }

    private static Handler resolveMainHandler() {
        Handler cached = cachedMainHandler;
        if (cached != null) {
            return cached;
        }
        try {
            Looper main = Looper.getMainLooper();
            if (main != null) {
                Handler handler = new Handler(main);
                cachedMainHandler = handler;
                return handler;
            }
        } catch (RuntimeException ignored) {
        }
        return null;
    }
}
