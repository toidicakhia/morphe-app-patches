/*
 * Copyright (C) 2026 toidicakhia
 * This file is part of morphe-app-patches, under GPLv3 or later.
 */
package me.toidicakhia.extension.locket.reply;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import me.toidicakhia.extension.locket.LocketStrings;
import me.toidicakhia.extension.locket.ui.LocketModal;
import me.toidicakhia.extension.locket.ui.LocketUiKit;

import java.io.File;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Local-only reference editor. It is not a native Locket reply or linked upload implementation. */
public final class LocketReplyToLocketBridge {
    static final int REQUEST_ORIGINAL = 0x1000c;
    static final int REQUEST_CAMERA = 0x10010;
    static final int REQUEST_GALLERY = 0x10011;
    static final int REQUEST_EDIT = 0x10012;
    private static final String TAG = "LocketReplyReference";
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static WeakReference<Activity> activityRef = new WeakReference<>(null);
    private static WeakReference<LocketReplyEditor> editorRef = new WeakReference<>(null);

    private LocketReplyToLocketBridge() {}

    /** Reachable Extra entry. The editor always asks for an original until a history byte source exists. */
    public static void openSettings(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        LocketModal modal = new LocketModal(activity, "locket.reply_routes.title", "locket.reply_routes.summary");
        modal.body().addView(buildSettingsView(activity));
        modal.addAction("locket.reply_routes.choose_original", LocketUiKit.BUTTON_PRIMARY,
                () -> chooseOriginal(activity));
        modal.addAction("locket.close", LocketUiKit.BUTTON_TEXT_SECONDARY, null);
        modal.show();
    }

    public static void initialize(Context context) {
        // Each already-applied catalog patch sets its own marker on MainApplication creation.
        if (context != null && Looper.myLooper() == Looper.getMainLooper()) {
            LocketReplySettings.isEnabled(LocketReplySettings.EDITOR);
        }
    }

    /** Actual 2.6.2 MainActivity super.onCreate hook. No camera UI is discovered or injected. */
    public static void install(Activity activity) {
        if (activity == null) return;
        if (Looper.myLooper() == Looper.getMainLooper()) {
            activityRef = new WeakReference<>(activity);
        } else {
            activity.runOnUiThread(() -> install(activity));
        }
    }

    public static boolean isInstalled() { return activityRef.get() != null; }
    public static boolean isCatalogEntryEnabled(String key) { return LocketReplySettings.isEnabled(key); }
    public static ViewGroup buildSettingsView(Context context) {
        return LocketReplySettings.buildSettingsView(context);
    }

    /** Optional entry point. Without parent-supplied selected bytes, choose an original explicitly. */
    public static View buildEntryPoint(Activity activity) {
        TextView button = LocketUiKit.buildModalButton(activity, "locket.local_reply_title",
                LocketUiKit.BUTTON_OUTLINED, () -> chooseOriginal(activity));
        button.setLayoutParams(new ViewGroup.MarginLayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        button.setContentDescription(LocketStrings.t("locket.reply_routes.accessibility"));
        return button;
    }

    public static boolean attachEntryPoint(Activity activity, ViewGroup slot) {
        if (activity == null || slot == null || !LocketReplySettings.isReferenceEnabled()) return false;
        View entry = buildEntryPoint(activity);
        entry.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        slot.addView(entry);
        return true;
    }

    /**
     * Actual parent DTO input: LocketHistoryBridge.getCurrentMoment(). Parent supplies its already
     * available local original bytes. Nothing is constructed as replyMomentId or a request extra.
     */
    public static void openSelected(Activity activity,
            me.toidicakhia.extension.locket.history.LocketHistoryMoment selected,
            byte[] originalBytes) {
        if (selected == null || selected.isVideo) {
            show(activity, LocketStrings.t("locket.reply_routes.non_video"));
            return;
        }
        open(activity, selected.uid, originalBytes);
    }

    /** Copies immutable original bytes before decoding; no replacement by a thumbnail or remote URL. */
    public static void open(Activity activity, String selectedId, byte[] originalBytes) {
        Activity host = activity != null ? activity : activityRef.get();
        if (host == null || host.isFinishing() || host.isDestroyed()) return;
        if (!LocketReplySettings.isReferenceEnabled()) {
            show(host, LocketStrings.t("locket.reply_routes.enable"));
            return;
        }
        if (originalBytes == null || originalBytes.length == 0) {
            show(host, LocketStrings.t("locket.reply_routes.choose_another"));
            return;
        }
        final String id = selectedId != null ? selectedId : "chosen-original";
        show(host, LocketStrings.t("locket.reply_routes.loading_reference"));
        IO.execute(() -> {
            try {
                File file = LocketReplyImageStore.saveReference(host,
                        "reference_" + LocketReplyImageStore.stableKey(id) + ".image", originalBytes).file;
                openReference(host, id, file);
            } catch (Exception error) {
                Log.w(TAG, "Selected original could not be loaded", error);
                show(host, LocketStrings.t("locket.reply_routes.choose_another"));
            }
        });
    }

    private static void openReference(Activity host, String id, File file) throws IOException {
        Bitmap reference;
        try {
            reference = LocketReplyImageStore.decode(file);
        } finally {
            LocketReplyImageStore.delete(file);
        }
        try {
            host.runOnUiThread(() -> {
                if (host.isFinishing() || host.isDestroyed() || !LocketReplySettings.isReferenceEnabled()) {
                    LocketReplyImageStore.recycleOwned(reference);
                    return;
                }
                showEditor(host, new LocketReplyEditor(host, reference, id));
            });
        } catch (RuntimeException error) {
            LocketReplyImageStore.recycleOwned(reference);
            throw error;
        }
    }

    /** Standard gallery reference route when history's selected original has no readable bytes yet. */
    public static boolean chooseOriginal(Activity activity) {
        if (!LocketReplySettings.isReferenceEnabled()) {
            show(activity, LocketStrings.t("locket.reply_routes.enable"));
            return false;
        }
        return launch(activity, new Intent(Intent.ACTION_GET_CONTENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"),
                REQUEST_ORIGINAL, LocketStrings.t("locket.reply_routes.no_picker"));
    }

    static boolean launchGallery(Activity activity) {
        return launch(activity, new Intent(Intent.ACTION_GET_CONTENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"),
                REQUEST_GALLERY, LocketStrings.t("locket.reply_routes.no_gallery"));
    }

    static boolean launchCamera(Activity activity, File output) {
        Uri uri = LocketReplyHandoff.writableContentUri(activity, output);
        if (uri == null) {
            show(activity, LocketStrings.t("locket.reply_routes.no_camera_provider"));
            return false;
        }
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE)
                .putExtra(MediaStore.EXTRA_OUTPUT, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        return launch(activity, intent, REQUEST_CAMERA,
                LocketStrings.t("locket.reply_routes.no_camera"));
    }

    static boolean launch(Activity activity, Intent intent, int code, String unavailable) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return false;
        try {
            if (intent.resolveActivity(activity.getPackageManager()) == null) throw new android.content.ActivityNotFoundException();
            activity.startActivityForResult(intent, code);
            return true;
        } catch (RuntimeException error) {
            Log.w(TAG, unavailable, error);
            show(activity, unavailable);
            return false;
        }
    }

    /** Only current owned requests are consumed; all unrelated stock results return false. */
    public static boolean handleActivityResult(int requestCode, int resultCode, Intent data) {
        if (!isOwnedRequest(requestCode)) return false;
        if (requestCode == REQUEST_ORIGINAL) {
            if (resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
                Activity activity = activityRef.get();
                if (activity != null && LocketReplySettings.isReferenceEnabled()) {
                    Uri source = data.getData();
                    show(activity, LocketStrings.t("locket.reply_routes.loading_reference"));
                    IO.execute(() -> {
                        try {
                            LocketReplyImageStore.Cached original =
                                    LocketReplyImageStore.copyContent(activity, source, true);
                            openReference(activity, original.name, original.file);
                        } catch (IOException | RuntimeException error) {
                            Log.w(TAG, "Picked original could not be loaded", error);
                            show(activity, LocketStrings.t("locket.reply_routes.read_reference_failed"));
                        }
                    });
                }
            }
            return true;
        }
        LocketReplyEditor editor = editorRef.get();
        return editor != null && editor.handleActivityResult(requestCode, resultCode, data);
    }

    public static boolean isOwnedRequest(int request) {
        return request == REQUEST_ORIGINAL || request == REQUEST_CAMERA
                || request == REQUEST_GALLERY || request == REQUEST_EDIT;
    }

    static void showEditor(Activity activity, LocketReplyEditor editor) {
        if (editor == null) return;
        LocketReplyEditor previous = editorRef.get();
        if (previous != null && previous != editor) previous.dismiss();
        editorRef = new WeakReference<>(editor);
        editor.show();
    }

    static void show(Activity activity, String text) {
        if (activity == null || text == null) return;
        if (Looper.myLooper() == Looper.getMainLooper()) {
            if (!activity.isFinishing() && !activity.isDestroyed()) {
                Toast.makeText(activity, text, Toast.LENGTH_SHORT).show();
            }
        } else {
            activity.runOnUiThread(() -> show(activity, text));
        }
    }
}
