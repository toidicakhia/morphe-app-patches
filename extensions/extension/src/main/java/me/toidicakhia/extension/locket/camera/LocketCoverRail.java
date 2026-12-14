package me.toidicakhia.extension.locket.camera;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.net.Uri;
import android.provider.MediaStore;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.SystemClock;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

import me.toidicakhia.extension.locket.LocketSettings;

/**
 * Side rail gallery/flip buttons for cover screens.
 *
 * <p>The capture footer stack (gallery, shutter, flip) collapses its
 * AnimatedVisibility children when the footer becomes a vertical
 * column, leaving only the shutter visible. This overlay restores the
 * two missing buttons beside the preview, invoking the same callbacks
 * the stock buttons captured from the capture row (`cl2.a`) and the
 * right-controls button (`oj2`). The shutter itself stays native.
 * Shown only on short cover viewports while the camera controls are
 * visible, mirroring the zoom/mic button embedding pattern.
 */
@SuppressWarnings("unused")
public final class LocketCoverRail {
    private static final String TAG = "LocketCoverRail";
    private static final String CONTAINER_TAG = "locket_cover_rail";
    private static final float TOUCH_TARGET_DP = 48f;
    private static final long POSITION_POLL_MS = 200L;

    private static final int PICKER_REQUEST_CODE = 0xC0DE;

    private static volatile Object galleryFunctionA;
    private static volatile Object galleryFunctionB;
    private static volatile Object pickFunctionA;
    private static volatile Object pickFunctionB;
    private static volatile Object flipFunction;
    private static volatile Object pickDispatcher;
    private static volatile Object previewFunctionA;
    private static volatile Object previewFunctionB;
    private static volatile Object previewFunctionC;
    private static volatile Activity pickerActivity;

    private LocketCoverRail() {
    }

    /** Called from the capture row entry with its stock callbacks. */
    public static void captureShutterRow(float size, Object gl2, Object function1,
                                         Object function0A, Object vf2, Object function1B,
                                         Object function2, Object function0B, Object composer,
                                         int flags) {
        galleryFunctionA = function0A;
        galleryFunctionB = function0B;
        pickFunctionA = function1;
        pickFunctionB = function1B;
    }

    /** Called from the preview-side controls construction. */
    public static void capturePreviewRow(Object thiz, boolean visible, Object gl2, Object vvc,
                                         Object function0A, Object function0B, boolean flag,
                                         Object list, Object function0C, Object n09) {
        previewFunctionA = function0A;
        previewFunctionB = function0B;
        previewFunctionC = function0C;
    }

    /** Called from the picker result dispatcher entry and constructors. */
    public static void captureDispatcher(Object dispatcher) {
        try {
            java.lang.reflect.Field modeField = dispatcher.getClass().getField("a");
            Object mode = modeField.get(dispatcher);
            if (mode instanceof Number && ((Number) mode).byteValue() == 6) {
                pickDispatcher = dispatcher;
            }
        } catch (ReflectiveOperationException ignored) {
            // Not a mode-tagged dispatcher instance.
        }
    }

    /** Called from the right-controls button construction. */
    public static void captureFlipRow(Object thiz, boolean visible, Object captionsFunction,
                                      Object flipFunctionValue, Object gl2, boolean flag,
                                      Object vvc, Object i50A, Object i50B) {
        flipFunction = flipFunctionValue;
    }

    /** Installs the rail overlay. Called from MainActivity.onCreate. */
    public static void install(Activity activity) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();
        if (decor == null) {
            return;
        }
        decor.post(() -> {
            if (activity.isFinishing() || activity.isDestroyed()) {
                return;
            }
            if (decor.findViewWithTag(CONTAINER_TAG) != null) {
                return;
            }
            pickerActivity = activity;
            RailViews views = new RailViews(activity);
            decor.addView(views.container, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            poll(activity, decor, views);
        });
    }

    private static final class RailViews {
        final FrameLayout container;
        final ImageView galleryButton;
        final ShutterView shutterButton;
        final ImageView flipButton;

        RailViews(Context context) {
            float density = context.getResources().getDisplayMetrics().density;
            container = new FrameLayout(context);
            container.setTag(CONTAINER_TAG);
            container.setVisibility(View.GONE);
            container.setClickable(false);
            container.setFocusable(false);

            galleryButton = galleryButton(context, density);
            galleryButton.setContentDescription("Gallery");
            galleryButton.setOnClickListener(ignored -> invokeGallery());
            flipButton = flipButton(context, density);
            int nativeFlip = context.getResources().getIdentifier(
                    "ic_camera_flip", "drawable", context.getPackageName());
            if (nativeFlip != 0) {
                flipButton.setImageResource(nativeFlip);
            }
            flipButton.setContentDescription("Flip camera");
            flipButton.setOnClickListener(ignored -> invokeFunction0(flipFunction, "flip"));
            shutterButton = new ShutterView(context);
            shutterButton.setContentDescription("Take photo");

            int target = Math.round(TOUCH_TARGET_DP * density);
            container.addView(galleryButton, new FrameLayout.LayoutParams(target, target));
            container.addView(shutterButton, new FrameLayout.LayoutParams(target, target));
            container.addView(flipButton, new FrameLayout.LayoutParams(target, target));
        }

        ImageView galleryButton(Context context, float density) {
            ImageView view = new ImageView(context);
            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            circle.setColor(0x66000000);
            GradientDrawable mask = new GradientDrawable();
            mask.setShape(GradientDrawable.OVAL);
            mask.setColor(android.graphics.Color.WHITE);
            view.setBackground(new RippleDrawable(
                    ColorStateList.valueOf(0x1FFFFFFF),
                    circle, mask));
            int nativeGallery = context.getResources().getIdentifier(
                    "ic_nav_gallery", "drawable", context.getPackageName());
            view.setImageResource(nativeGallery != 0
                    ? nativeGallery : android.R.drawable.ic_menu_gallery);
            view.setColorFilter(android.graphics.Color.WHITE);
            view.setScaleType(ImageView.ScaleType.CENTER_CROP);
            int padding = Math.round(8 * density);
            view.setPadding(padding, padding, padding, padding);
            view.setClickable(true);
            view.setFocusable(true);
            return view;
        }

        ImageView flipButton(Context context, float density) {
            ImageView view = new ImageView(context);
            GradientDrawable mask = new GradientDrawable();
            mask.setShape(GradientDrawable.OVAL);
            mask.setColor(android.graphics.Color.WHITE);
            view.setBackground(new RippleDrawable(
                    ColorStateList.valueOf(0x33FFFFFF), null, mask));
            view.setImageResource(android.R.drawable.ic_menu_rotate);
            view.setColorFilter(android.graphics.Color.WHITE);
            // Match the stock flip icon box (about 38x29dp in a 48dp target).
            view.setPadding(Math.round(5 * density), Math.round(10 * density),
                    Math.round(5 * density), Math.round(10 * density));
            view.setClickable(true);
            view.setFocusable(true);
            return view;
        }

    }

    /**
     * Shutter button matching the stock Locket button: white fill,
     * thin black gap, ~4dp gold ring. Pressing scales it down with a
     * spring back on release; holding starts video with the ring
     * filling clockwise over the effective recording duration while
     * the inner circle shrinks.
     */
    private static final class ShutterView extends View {
        private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint gapPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float pressScale = 1f;
        private float innerScale = 1f;
        private float progress;
        private boolean recording;
        private ValueAnimator scaleAnimator;
        private ValueAnimator innerAnimator;
        private ValueAnimator progressAnimator;

        private final Runnable longPressRunnable = () -> {
            recording = true;
            invokeShutterPress(true);
            animateInnerScale(0.55f);
            startProgress();
        };

        ShutterView(Context context) {
            super(context);
            setClickable(true);
            setFocusable(true);
            ringPaint.setStyle(Paint.Style.STROKE);
            ringPaint.setColor(0xFFFFB000);
            progressPaint.setStyle(Paint.Style.STROKE);
            progressPaint.setColor(0xFFFFB000);
            progressPaint.setStrokeCap(Paint.Cap.ROUND);
            gapPaint.setStyle(Paint.Style.FILL);
            gapPaint.setColor(0xFF000000);
            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(0xFFFFFFFF);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float density = getResources().getDisplayMetrics().density;
            float ringWidth = 4 * density;
            ringPaint.setStrokeWidth(ringWidth);
            progressPaint.setStrokeWidth(ringWidth);
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float outer = Math.min(getWidth(), getHeight()) / 2f;
            canvas.save();
            canvas.scale(pressScale, pressScale, cx, cy);
            canvas.drawCircle(cx, cy, outer - ringWidth / 2, ringPaint);
            if (progress > 0f) {
                float inset = ringWidth / 2;
                canvas.drawArc(cx - outer + inset, cy - outer + inset,
                        cx + outer - inset, cy + outer - inset,
                        -90f, progress * 360f, false, progressPaint);
            }
            float gapRadius = outer - ringWidth - 2 * density;
            canvas.drawCircle(cx, cy, gapRadius, gapPaint);
            float fillRadius = Math.max(0f, gapRadius - 2 * density) * innerScale;
            canvas.drawCircle(cx, cy, fillRadius, fillPaint);
            canvas.restore();
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    removeCallbacks(longPressRunnable);
                    postDelayed(longPressRunnable,
                            ViewConfiguration.getLongPressTimeout());
                    animatePressScale(0.88f, 120);
                    return true;
                case MotionEvent.ACTION_UP:
                    removeCallbacks(longPressRunnable);
                    animatePressScale(1f, 260);
                    if (recording) {
                        stopRecording();
                    } else {
                        invokeShutterPress(false);
                    }
                    performClick();
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    removeCallbacks(longPressRunnable);
                    animatePressScale(1f, 260);
                    if (recording) {
                        stopRecording();
                    }
                    return true;
                default:
                    return super.onTouchEvent(event);
            }
        }

        private void stopRecording() {
            recording = false;
            if (progressAnimator != null) {
                progressAnimator.cancel();
            }
            progress = 0f;
            animateInnerScale(1f);
            invokeShutterStop();
            invalidate();
        }

        private void animatePressScale(float target, long durationMs) {
            if (scaleAnimator != null) {
                scaleAnimator.cancel();
            }
            scaleAnimator = ValueAnimator.ofFloat(pressScale, target);
            scaleAnimator.setDuration(durationMs);
            scaleAnimator.setInterpolator(target < 1f
                    ? new DecelerateInterpolator()
                    : new OvershootInterpolator(2f));
            scaleAnimator.addUpdateListener(animation -> {
                pressScale = (Float) animation.getAnimatedValue();
                invalidate();
            });
            scaleAnimator.start();
        }

        private void animateInnerScale(float target) {
            if (innerAnimator != null) {
                innerAnimator.cancel();
            }
            innerAnimator = ValueAnimator.ofFloat(innerScale, target);
            innerAnimator.setDuration(300);
            innerAnimator.setInterpolator(new DecelerateInterpolator());
            innerAnimator.addUpdateListener(animation -> {
                innerScale = (Float) animation.getAnimatedValue();
                invalidate();
            });
            innerAnimator.start();
        }

        private void startProgress() {
            if (progressAnimator != null) {
                progressAnimator.cancel();
            }
            long durationMs = LocketSettings.effectiveRecordingDurationMs(10_000L);
            progressAnimator = ValueAnimator.ofFloat(0f, 1f);
            progressAnimator.setDuration(durationMs);
            progressAnimator.setInterpolator(new DecelerateInterpolator());
            progressAnimator.addUpdateListener(animation -> {
                progress = (Float) animation.getAnimatedValue();
                invalidate();
            });
            progressAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(android.animation.Animator animation) {
                    if (recording) {
                        stopRecording();
                    }
                }
            });
            progressAnimator.start();
        }
    }

    private static volatile Object shutterTrigger;

    private static Object shutterTrigger() {
        Object trigger = shutterTrigger;
        if (trigger == null) {
            try {
                trigger = Class.forName("fl2").getField("b").get(null);
                shutterTrigger = trigger;
            } catch (ReflectiveOperationException e) {
                Log.w(TAG, "Cover rail shutter trigger unavailable", e);
            }
        }
        return trigger;
    }

    private static void invokeShutterPress(boolean longPress) {
        Object function = longPress ? pickFunctionB : pickFunctionA;
        Object trigger = shutterTrigger();
        if (trigger == null) {
            return;
        }
        if (!invokeFunction1(function, trigger, longPress ? "videoPress" : "shutter")
                && !longPress) {
            invokeFunction1(pickFunctionB, trigger, "videoPressFallback");
        }
    }

    private static void invokeShutterStop() {
        Object trigger = shutterTrigger();
        if (trigger != null) {
            invokeFunction1(pickFunctionB, trigger, "videoStop");
        }
    }

    private static void invokeGallery() {
        Activity activity = pickerActivity;
        if (activity != null && !activity.isFinishing() && !activity.isDestroyed()) {
            try {
                Intent intent = new Intent(Intent.ACTION_PICK,
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
                intent.setType("image/*");
                activity.startActivityForResult(intent, PICKER_REQUEST_CODE);
                Log.i(TAG, "Cover rail gallery picker launched");
                return;
            } catch (RuntimeException e) {
                Log.w(TAG, "Cover rail gallery picker launch failed", e);
            }
        }
        if (invokeFunction0(galleryFunctionA, "galleryA")
                || invokeFunction0(galleryFunctionB, "galleryB")) {
            return;
        }
        Log.w(TAG, "Cover rail gallery has no captured callback yet");
    }

    /**
     * Called from the host activity result hook patched into the
     * ComponentActivity base class. Returns true when the result was
     * for the cover rail picker and has been consumed.
     */
    public static boolean handlePickerResult(int requestCode, int resultCode, Intent data) {
        if (requestCode != PICKER_REQUEST_CODE) {
            return false;
        }
        onPickerResult(resultCode, data != null ? data.getData() : null);
        return true;
    }

    private static void onPickerResult(int resultCode, Uri uri) {
        if (resultCode != android.app.Activity.RESULT_OK || uri == null) {
            return;
        }
        Object dispatcher = pickDispatcher;
        if (dispatcher != null) {
            try {
                Method dispatch = dispatcher.getClass().getMethod("i", Object.class);
                dispatch.setAccessible(true);
                dispatch.invoke(dispatcher, uri);
                Log.i(TAG, "Cover rail pick dispatched to stock handler");
                return;
            } catch (Throwable e) {
                Log.w(TAG, "Cover rail pick dispatch failed", e);
            }
        }
        if (invokeFunction1(pickFunctionA, uri, "pickA")
                || invokeFunction1(pickFunctionB, uri, "pickB")) {
            return;
        }
        Log.w(TAG, "Cover rail picked " + uri + " but no pick callback accepted it");
    }

    private static boolean invokeFunction1(Object function, Object arg, String label) {
        if (function == null) {
            return false;
        }
        try {
            for (Method method : function.getClass().getMethods()) {
                if ("invoke".equals(method.getName()) && method.getParameterCount() == 1) {
                    method.setAccessible(true);
                    method.invoke(function, arg);
                    Log.i(TAG, "Cover rail " + label + " invoked");
                    return true;
                }
            }
            Log.w(TAG, "Cover rail " + label + " has no single-arg invoke");
            return false;
        } catch (InvocationTargetException e) {
            Log.w(TAG, "Cover rail " + label + " invoke failed", e.getCause());
            return false;
        } catch (ReflectiveOperationException e) {
            Log.w(TAG, "Cover rail " + label + " invoke failed", e);
            return false;
        }
    }

    private static boolean invokeFunction0(Object function, String label) {
        if (function == null) {
            return false;
        }
        try {
            function.getClass().getMethod("invoke").invoke(function);
            Log.i(TAG, "Cover rail " + label + " invoked");
            return true;
        } catch (ReflectiveOperationException e) {
            Log.w(TAG, "Cover rail " + label + " invoke failed", e);
            return false;
        }
    }

    private static void poll(Activity activity, ViewGroup decor, RailViews views) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        boolean show = !LocketSettings.isPaused()
                && LocketSettings.isCompactPreviewPatchApplied()
                && LocketCompactPreviewScale.isCoverLayout();
        Rect previewRect = show ? findPreviewRect(decor) : null;
        if (previewRect == null) {
            if (views.container.getVisibility() != View.GONE) {
                views.container.setVisibility(View.GONE);
            }
        } else {
            float density = activity.getResources().getDisplayMetrics().density;
            int target = Math.round(TOUCH_TARGET_DP * density);
            // Rail beside the preview: gallery near its top, shutter at
            // its vertical centre, flip near its bottom (Split Studio).
            int railCentreX = previewRect.right
                    + Math.max(0, decor.getWidth() - previewRect.right) / 2;
            int galleryCentreY = previewRect.top + Math.round(64 * density);
            int shutterCentreY = (previewRect.top + previewRect.bottom) / 2;
            int flipCentreY = previewRect.bottom - Math.round(64 * density);
            place(views.galleryButton, railCentreX - target / 2, galleryCentreY - target / 2);
            place(views.flipButton, railCentreX - target / 2, flipCentreY - target / 2);
            // Stock shutter ratio (maxHeight * 0.12), clamped to the
            // upstream cover range of 56-82dp.
            float maxHeightDp = decor.getHeight() / density;
            float shutterDp = Math.max(56f, Math.min(82f, maxHeightDp * 0.12f));
            int shutterSize = Math.round(shutterDp * density);
            FrameLayout.LayoutParams shutterParams =
                    (FrameLayout.LayoutParams) views.shutterButton.getLayoutParams();
            if (shutterParams.width != shutterSize || shutterParams.height != shutterSize) {
                shutterParams.width = shutterSize;
                shutterParams.height = shutterSize;
                views.shutterButton.setLayoutParams(shutterParams);
            }
            place(views.shutterButton,
                    railCentreX - shutterSize / 2, shutterCentreY - shutterSize / 2);
            refreshGalleryThumbnail(activity, views.galleryButton);
            if (views.container.getVisibility() != View.VISIBLE) {
                views.container.setVisibility(View.VISIBLE);
            }
        }
        decor.postDelayed(() -> poll(activity, decor, views), POSITION_POLL_MS);
    }

    private static long lastThumbnailId;
    private static long lastThumbnailAtMs;

    private static void refreshGalleryThumbnail(Activity activity, ImageView galleryButton) {
        long now = SystemClock.uptimeMillis();
        if (now - lastThumbnailAtMs < 2000) {
            return;
        }
        lastThumbnailAtMs = now;
        try {
            long id = -1;
            try (android.database.Cursor cursor = activity.getContentResolver().query(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    new String[]{MediaStore.Images.Media._ID},
                    null, null,
                    MediaStore.Images.Media.DATE_ADDED + " DESC")) {
                if (cursor != null && cursor.moveToFirst()) {
                    id = cursor.getLong(0);
                }
            }
            if (id < 0 || id == lastThumbnailId) {
                return;
            }
            Uri uri = Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    String.valueOf(id));
            android.graphics.Bitmap bitmap = activity.getContentResolver().loadThumbnail(
                    uri, new android.util.Size(160, 160), null);
            if (bitmap != null) {
                lastThumbnailId = id;
                galleryButton.setImageBitmap(bitmap);
                galleryButton.setColorFilter(null);
                galleryButton.setPadding(0, 0, 0, 0);
            }
        } catch (Exception ignored) {
            // No media yet: keep the fallback gallery icon.
        }
    }

    private static void place(View view, int left, int top) {
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) view.getLayoutParams();
        if (params == null) {
            return;
        }
        if (params.leftMargin != left || params.topMargin != top) {
            params.gravity = Gravity.TOP | Gravity.START;
            params.leftMargin = left;
            params.topMargin = top;
            view.setLayoutParams(params);
        }
    }

    private static final Rect PREVIEW_RECT = new Rect();
    private static View cachedPreviewView;
    private static long lastSearchUptimeMs;

    private static Rect findPreviewRect(ViewGroup decor) {
        View previewView = cachedPreviewView;
        if (previewView != null && previewView.isAttachedToWindow()
                && previewView.getGlobalVisibleRect(PREVIEW_RECT)
                && !PREVIEW_RECT.isEmpty()) {
            return PREVIEW_RECT;
        }
        long now = SystemClock.uptimeMillis();
        if (now - lastSearchUptimeMs < POSITION_POLL_MS) {
            return null;
        }
        lastSearchUptimeMs = now;
        previewView = LocketCameraControls.findPreviewHost(decor);
        cachedPreviewView = previewView;
        if (previewView == null
                || !previewView.getGlobalVisibleRect(PREVIEW_RECT)
                || PREVIEW_RECT.isEmpty()) {
            return null;
        }
        return PREVIEW_RECT;
    }


}
