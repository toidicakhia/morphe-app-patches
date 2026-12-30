/*
 * Copyright (C) 2026 toidicakhia
 * This file is part of morphe-app-patches; GPL-3.0-only.
 */
package me.toidicakhia.extension.locket.reply;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.io.File;
import java.lang.ref.WeakReference;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import me.toidicakhia.extension.locket.LocketStrings;
import me.toidicakhia.extension.locket.LocketFonts;
import me.toidicakhia.extension.locket.ui.LocketSheetComponents;
import me.toidicakhia.extension.locket.ui.LocketTheme;
import me.toidicakhia.extension.locket.ui.LocketUiKit;

/** A supported native editor, not an unproven injection into Locket's proprietary camera screen. */
final class LocketReplyEditor extends Dialog {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private final WeakReference<Activity> activityRef;
    private final String localKey;
    private final ReferenceView referenceView;
    private final TextView status;
    private final LinearLayout photoControls;
    private final LinearLayout handoffControls;
    private final Switch compositeSwitch;
    private final SeekBar opacity;
    private final Switch visible;

    private Bitmap originalReference;
    private Bitmap currentPhoto;
    private File currentPhotoFile;
    private File pendingCameraFile;
    private File pendingEditFile;
    private boolean pendingGallery;
    private boolean loadingPhoto;
    private LocketReplyReference state;
    private int exportGeneration;
    private boolean closed;

    LocketReplyEditor(Activity activity, Bitmap reference, String localKey) {
        super(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        this.activityRef = new WeakReference<>(activity);
        this.localKey = localKey;
        this.originalReference = reference;
        this.state = LocketReplyImageStore.loadTransform(activity, localKey);
        opacity = new SeekBar(activity);
        visible = new Switch(activity);

        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(activity, 16), dp(activity, 12), dp(activity, 16), dp(activity, 12));
        content.setBackgroundColor(LocketUiKit.COLOR_SURFACE);
        content.addView(header(activity));
        TextView explanation = label(activity,
                LocketStrings.t("locket.local_reply_description"), 13f, LocketUiKit.COLOR_TEXT_SECONDARY);
        content.addView(explanation);
        status = label(activity, LocketStrings.t("locket.reply.original_selected"), 13f, LocketUiKit.COLOR_ACCENT);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        content.addView(status);

        referenceView = new ReferenceView(activity, this);
        content.addView(referenceView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        content.addView(buildReferenceControls(activity));
        photoControls = buildCaptureControls(activity);
        content.addView(photoControls);
        handoffControls = new LinearLayout(activity);
        handoffControls.setOrientation(LinearLayout.VERTICAL);
        handoffControls.setVisibility(View.GONE);
        handoffControls.addView(buildExportControls(activity));
        compositeSwitch = buildCompositeSwitch(activity);
        handoffControls.addView(compositeSwitch);
        handoffControls.setVisibility(hasPhoto() ? View.VISIBLE : View.GONE);
        content.addView(handoffControls);
        setContentView(content);
        setCancelable(true);
        photoControls.setVisibility(LocketReplySettings.isCaptureEnabled() ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onStart() {
        super.onStart();
        Window window = getWindow();
        if (window != null) {
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
        }
    }

    @Override
    public void dismiss() {
        if (closed) {
            return;
        }
        closed = true;
        exportGeneration++;
        File photo = currentPhotoFile;
        if (photo != null && photo != pendingEditFile) IO.execute(() -> LocketReplyImageStore.delete(photo));
        currentPhotoFile = null;
        recycleAfterExports(originalReference);
        recycleAfterExports(currentPhoto);
        originalReference = null;
        currentPhoto = null;
        super.dismiss();
    }

    private View header(Activity activity) {
        LinearLayout header = new LinearLayout(activity);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = LocketUiKit.createModalTitle(activity, "locket.local_reply_title");
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LocketSheetComponents ui = new LocketSheetComponents(new LocketTheme(activity));
        header.addView(ui.buildCloseButton("locket.close", this::dismiss));
        return header;
    }

    private View buildReferenceControls(Activity activity) {
        LinearLayout controls = new LinearLayout(activity);
        controls.setOrientation(LinearLayout.VERTICAL);
        TextView hint = label(activity,
                LocketStrings.t("locket.reply.reference_gesture_hint"),
                12f, LocketUiKit.COLOR_TEXT_SECONDARY);
        controls.addView(hint);
        opacity.setProgressTintList(ColorStateList.valueOf(LocketUiKit.COLOR_ACCENT));
        opacity.setThumbTintList(ColorStateList.valueOf(LocketUiKit.COLOR_ACCENT));
        opacity.setMax(100);
        opacity.setProgress(Math.round(state.opacity * 100));
        opacity.setContentDescription(LocketStrings.t("locket.reply.reference_opacity"));
        opacity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    update(state.withOpacity(progress / 100f));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) { saveState(); }
        });
        controls.addView(opacity);
        LinearLayout buttons = new LinearLayout(activity);
        buttons.setGravity(Gravity.CENTER);
        addEditorAction(buttons, "↶ 15°", LocketUiKit.BUTTON_OUTLINED, () -> {
            update(state.rotatedBy(-15f));
            saveState();
        });
        addEditorAction(buttons, "locket.reset", LocketUiKit.BUTTON_TEXT_SECONDARY, () -> {
            update(new LocketReplyReference());
            opacity.setProgress(Math.round(state.opacity * 100));
            visible.setChecked(state.visible);
            saveState();
        });
        addEditorAction(buttons, "↷ 15°", LocketUiKit.BUTTON_OUTLINED, () -> {
            update(state.rotatedBy(15f));
            saveState();
        });
        styleSwitch(visible, "locket.reply.reference");
        visible.setChecked(state.visible);
        visible.setOnCheckedChangeListener((view, checked) -> {
            if (state.visible != checked) {
                update(state.withVisible(checked));
                saveState();
            }
        });
        controls.addView(buttons);
        controls.addView(visible);
        return controls;
    }

    private LinearLayout buildCaptureControls(Activity activity) {
        LinearLayout controls = new LinearLayout(activity);
        controls.setGravity(Gravity.CENTER);
        addEditorAction(controls, "locket.take_photo", LocketUiKit.BUTTON_PRIMARY, this::launchCamera);
        addEditorAction(controls, "locket.reply.choose_new_photo", LocketUiKit.BUTTON_OUTLINED, this::launchGallery);
        return controls;
    }

    private View buildExportControls(Activity activity) {
        LinearLayout controls = new LinearLayout(activity);
        controls.setGravity(Gravity.CENTER);
        addEditorAction(controls, "locket.reply.edit_new_photo", LocketUiKit.BUTTON_OUTLINED, this::launchEditor);
        addEditorAction(controls, "locket.save", LocketUiKit.BUTTON_PRIMARY, () -> export(false));
        addEditorAction(controls, "locket.share", LocketUiKit.BUTTON_OUTLINED, () -> export(true));
        return controls;
    }

    private Switch buildCompositeSwitch(Activity activity) {
        Switch composite = new Switch(activity);
        styleSwitch(composite, "locket.reply.include_reference");
        return composite;
    }

    private static void styleSwitch(Switch toggle, String label) {
        Context context = toggle.getContext();
        toggle.setText(LocketStrings.t(label));
        toggle.setTextColor(LocketUiKit.COLOR_TEXT_PRIMARY);
        toggle.setTextSize(14f);
        toggle.setTypeface(LocketFonts.brandRegular(context));
        toggle.setMinHeight(dp(context, LocketUiKit.TOUCH_TARGET_DP));
        ColorStateList tint = new ColorStateList(new int[][] {{android.R.attr.state_checked}, {}},
                new int[] {LocketUiKit.COLOR_ACCENT, LocketUiKit.COLOR_TEXT_SECONDARY});
        toggle.setThumbTintList(tint);
    }

    private static void addEditorAction(LinearLayout row, String label, int variant, Runnable action) {
        Context context = row.getContext();
        TextView button = LocketUiKit.buildModalButton(context, label, variant, action);
        button.setMinimumWidth(0);
        button.setSingleLine(false);
        button.setPaddingRelative(dp(context, 8), dp(context, 8), dp(context, 8), dp(context, 8));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        if (row.getChildCount() > 0) params.setMarginStart(dp(context, 6));
        row.addView(button, params);
    }

    private boolean photoRequestPending() {
        return loadingPhoto || pendingCameraFile != null || pendingEditFile != null || pendingGallery;
    }

    private void launchCamera() {
        Activity activity = activity();
        if (activity == null || photoRequestPending() || !LocketReplySettings.isCaptureEnabled()) return;
        try {
            pendingCameraFile = LocketReplyImageStore.createCameraOutput(activity);
            if (LocketReplyToLocketBridge.launchCamera(activity, pendingCameraFile)) return;
            status(LocketStrings.t("locket.reply.camera_unavailable"));
        } catch (Exception error) {
            status(LocketStrings.t("locket.reply.camera_output_unavailable"));
        }
        LocketReplyImageStore.delete(pendingCameraFile);
        pendingCameraFile = null;
    }

    private void launchGallery() {
        Activity activity = activity();
        if (activity != null && !photoRequestPending()) {
            pendingGallery = LocketReplyToLocketBridge.launchGallery(activity);
        }
    }

    private void launchEditor() {
        Activity activity = activity();
        if (activity != null && !photoRequestPending() && hasPhoto()
                && LocketReplyHandoff.edit(activity, currentPhotoFile, LocketReplyToLocketBridge.REQUEST_EDIT)) {
            pendingEditFile = currentPhotoFile;
        }
    }

    boolean handleActivityResult(int requestCode, int resultCode, Intent data) {
        File file = null;
        switch (requestCode) {
            case LocketReplyToLocketBridge.REQUEST_CAMERA:
                file = pendingCameraFile;
                pendingCameraFile = null;
                if (file == null) return false;
                break;
            case LocketReplyToLocketBridge.REQUEST_EDIT:
                file = pendingEditFile;
                pendingEditFile = null;
                if (file == null) return false;
                break;
            case LocketReplyToLocketBridge.REQUEST_GALLERY:
                if (!pendingGallery) return false;
                pendingGallery = false;
                break;
            default:
                return false;
        }
        if (closed || resultCode != Activity.RESULT_OK) {
            if (file != currentPhotoFile) LocketReplyImageStore.delete(file);
            if (!closed) status(LocketStrings.t("locket.reply.no_photo_chosen"));
            return true;
        }
        // Camera output always goes through EXTRA_OUTPUT. An external editor may likewise write
        // to the URI we supplied and return no URI at all.
        Uri uri = requestCode == LocketReplyToLocketBridge.REQUEST_CAMERA || data == null ? null : data.getData();
        if (uri != null) {
            loadPhoto(null, uri);
        } else if (file != null) {
            loadPhoto(file, null);
        } else {
            status(LocketStrings.t("locket.reply.no_photo_chosen"));
        }
        return true;
    }

    private void loadPhoto(File file, Uri uri) {
        loadingPhoto = true;
        exportGeneration++;
        Context context = getContext().getApplicationContext();
        IO.execute(() -> {
            File source = file;
            Bitmap bitmap = null;
            try {
                if (uri != null) source = LocketReplyImageStore.copyContent(context, uri, false).file;
                bitmap = LocketReplyImageStore.decode(source);
            } catch (Exception ignored) {
                // Report below, and release any partially imported or invalid image.
            }
            File loaded = source;
            Bitmap decoded = bitmap;
            MAIN.post(() -> acceptPhoto(loaded, decoded));
        });
    }

    private void acceptPhoto(File file, Bitmap bitmap) {
        loadingPhoto = false;
        if (closed) {
            LocketReplyImageStore.recycleOwned(bitmap);
            LocketReplyImageStore.delete(file);
            return;
        }
        if (bitmap == null) {
            LocketReplyImageStore.delete(file);
            if (file != null && file.equals(currentPhotoFile)) {
                recycleAfterExports(currentPhoto);
                currentPhoto = null;
                currentPhotoFile = null;
                handoffControls.setVisibility(View.GONE);
                invalidate();
            }
            status(LocketStrings.t("locket.reply.photo_load_failed"));
            return;
        }
        recycleAfterExports(currentPhoto);
        if (!file.equals(currentPhotoFile)) LocketReplyImageStore.delete(currentPhotoFile);
        currentPhoto = bitmap;
        currentPhotoFile = file;
        status(LocketStrings.t("locket.reply.photo_ready"));
        handoffControls.setVisibility(View.VISIBLE);
        invalidate();
    }

    private void export(boolean shareAfter) {
        Activity activity = activity();
        if (activity == null || photoRequestPending() || !hasPhoto() || !LocketReplySettings.isHandoffEnabled()) {
            return;
        }
        final int generation = ++exportGeneration;
        final Bitmap reference = originalReference;
        final Bitmap photo = currentPhoto;
        final LocketReplyReference snapshot = state;
        final boolean composite = compositeSwitch.isChecked();
        status(LocketStrings.t("locket.reply.preparing_photo"));
        IO.execute(() -> {
            File output = null;
            try {
                byte[] bytes = LocketReplyCompositor.exportJpeg(reference, photo, snapshot,
                        composite ? LocketReplyReference.ExportMode.NEW_PHOTO_WITH_REFERENCE
                                : LocketReplyReference.ExportMode.NEW_PHOTO);
                output = LocketReplyImageStore.writeJpeg(activity, bytes);
                final File ready = output;
                MAIN.post(() -> {
                    if (closed || generation != exportGeneration || activity.isFinishing() || activity.isDestroyed()) {
                        LocketReplyImageStore.delete(ready);
                        return;
                    }
                    status(LocketStrings.t(shareAfter ? "locket.reply.opening_share" : "locket.saving"));
                    boolean handedOff = false;
                    try {
                        if (shareAfter) {
                            handedOff = LocketReplyHandoff.share(activity, ready);
                        } else {
                            LocketReplyHandoff.saveToGallery(activity, ready);
                        }
                    } finally {
                        if (!handedOff) LocketReplyImageStore.delete(ready);
                    }
                });
            } catch (Exception error) {
                if (output != null) {
                    LocketReplyImageStore.delete(output);
                }
                MAIN.post(() -> {
                    if (!closed && generation == exportGeneration) {
                        status(LocketStrings.t("locket.reply.export_failed"));
                    }
                });
            }
        });
    }

    void update(LocketReplyReference value) {
        state = LocketReplyReference.sanitize(value);
        invalidate();
    }

    void saveState() {
        Activity activity = activity();
        if (activity != null) {
            LocketReplyImageStore.saveTransform(activity, localKey, state);
        }
    }

    private void invalidate() {
        referenceView.invalidate();
    }

    private boolean hasPhoto() {
        return currentPhoto != null && !currentPhoto.isRecycled() && currentPhotoFile != null
                && currentPhotoFile.isFile();
    }

    private Activity activity() {
        Activity activity = activityRef.get();
        return activity == null || activity.isFinishing() || activity.isDestroyed() ? null : activity;
    }

    private void status(String message) {
        status.setText(message);
    }

    private static void recycleAfterExports(Bitmap bitmap) {
        if (bitmap != null) IO.execute(() -> LocketReplyImageStore.recycleOwned(bitmap));
    }

    static TextView label(Context context, String text, float size, int color) {
        TextView label = new TextView(context);
        label.setText(text);
        label.setTextSize(size);
        label.setTextColor(color);
        label.setTypeface(LocketFonts.brandRegular(context));
        label.setPadding(0, dp(context, 5), 0, dp(context, 5));
        return label;
    }

    static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    /** Android view for interaction only; position/zoom/rotation arithmetic is in the pure mapping. */
    static final class ReferenceView extends View {
        private final LocketReplyEditor editor;
        private final ScaleGestureDetector gestures;
        private float lastX;
        private float lastY;
        private float lastAngle;
        private boolean rotating;

        ReferenceView(Context context, LocketReplyEditor editor) {
            super(context);
            this.editor = editor;
            setBackgroundColor(Color.BLACK);
            setContentDescription(LocketStrings.t("locket.reply.reference_gesture_hint"));
            gestures = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                @Override public boolean onScale(ScaleGestureDetector detector) {
                    editor.update(editor.state.scaledBy(detector.getScaleFactor()));
                    return true;
                }
            });
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            LocketReplyCompositor.draw(canvas, getWidth(), getHeight(), editor.originalReference,
                    editor.currentPhoto, editor.state);
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            gestures.onTouchEvent(event);
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    lastX = event.getX();
                    lastY = event.getY();
                    rotating = false;
                    break;
                case MotionEvent.ACTION_POINTER_DOWN:
                    if (event.getPointerCount() == 2) {
                        lastAngle = angle(event);
                        rotating = true;
                    }
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (event.getPointerCount() == 1 && !gestures.isInProgress() && !rotating) {
                        float x = event.getX();
                        float y = event.getY();
                        float width = getWidth(), height = getHeight();
                        Bitmap photo = editor.currentPhoto;
                        if (photo != null) {
                            float fit = LocketReplyReference.fitScale(photo.getWidth(), photo.getHeight(), width, height);
                            width = photo.getWidth() * fit;
                            height = photo.getHeight() * fit;
                        }
                        if (width > 0 && height > 0) {
                            editor.update(editor.state.panBy((x - lastX) / width, (y - lastY) / height));
                        }
                        lastX = x;
                        lastY = y;
                    } else if (event.getPointerCount() == 2) {
                        float current = angle(event);
                        float delta = current - lastAngle;
                        if (delta > 180f) {
                            delta -= 360f;
                        } else if (delta < -180f) {
                            delta += 360f;
                        }
                        editor.update(editor.state.rotatedBy(delta));
                        lastAngle = current;
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    rotating = false;
                    editor.saveState();
                    break;
                default:
                    break;
            }
            return true;
        }

        private static float angle(MotionEvent event) {
            if (event.getPointerCount() < 2) {
                return 0f;
            }
            return (float) Math.toDegrees(Math.atan2(event.getY(1) - event.getY(0),
                    event.getX(1) - event.getX(0)));
        }
    }
}
