package me.toidicakhia.extension.locket.camera;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import java.lang.reflect.Field;

import me.toidicakhia.extension.locket.LocketSettings;

/**
 * Requests microphone access for Locket's video recorder and hosts the
 * microphone toggle button overlay.
 *
 * <p>Stock Locket records silent videos, so it never asks for the
 * {@code RECORD_AUDIO} permission. Enabling audio without this request makes
 * the camera fail with a security exception, so ask once the activity is
 * ready. The toggle button (2.2.0) copies the stock flash button's form from
 * the decompiled Compose tree: a 34dp circle filled with 20% black, centered
 * in the same 48dp touch target. It is embedded into the camera preview
 * host itself (24dp inside its top-right corner, mirroring the flash
 * button's 24dp padding on the top-left) so it lives and dies with the
 * preview frame and never floats over History review, the friends sheet
 * or other screens. It also mirrors the flash button's visibility, hiding
 * while Locket's camera controls are hidden and returning with them, and
 * only appears in video mode (photo mode hides it).
 * The glyph is the Ionicons {@code mic} / {@code mic-off} pair used by the
 * main-branch React button, sized to the flash vector's 13.86x19.8dp box.
 * Tapping it flips the stored microphone preference for the next recording.
 */
@SuppressWarnings("unused")
public final class LocketMicrophone {

    private static final int REQUEST_CODE = 0x5245;

    private static final float TOUCH_TARGET_DP = 48f;
    private static final float BUTTON_DIAMETER_DP = 34f;
    private static final float ICON_WIDTH_DP = 13.86f;
    private static final float ICON_HEIGHT_DP = 19.8f;
    private static final int BUTTON_BACKGROUND = 0x33000000;
    private static final int ICON_COLOR = Color.WHITE;

    private LocketMicrophone() {
    }

    /** Asks for microphone access when the Record video switch is active. */
    public static void requestIfNeeded(Activity activity) {
        if (activity == null) {
            return;
        }
        // React Native module methods run on its native-modules thread, but
        // Activity.requestPermissions must be called from the UI thread.
        activity.runOnUiThread(() -> {
            if (!LocketSettings.isRecordVideoActive()) {
                return;
            }
            if (activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                    == PackageManager.PERMISSION_GRANTED) {
                return;
            }

            activity.requestPermissions(
                    new String[]{Manifest.permission.RECORD_AUDIO},
                    REQUEST_CODE
            );
        });
    }

    /**
     * Read while a recording is prepared. Locket's camera always asks for
     * audio when the Record video switch is on, so the mic toggle decides
     * whether the recorder actually opens an audio track.
     */
    public static Boolean audioEnabled() {
        if (!LocketSettings.isRecordVideoActive()) {
            return Boolean.TRUE;
        }
        return LocketSettings.isMicrophoneEnabled();
    }

    private static final String BUTTON_TAG = "locket_microphone_button";

    /** Stock flash/zoom buttons sit 24dp inside the preview corners. */
    private static final float PREVIEW_INSET_DP = 24f;
    /** Re-attach poll cadence while the activity lives. */
    private static final long POSITION_POLL_MS = 200L;
    /**
     * R8 name of CameraX's PreviewView in 2.2.0 (`c4b`, the FrameLayout host
     * `as1` keeps its capture surface in). Matching it keeps the button off
     * the History review player, whose surface host has a different name.
     */
    private static final String PREVIEW_HOST_CLASS = "c4b";

    /**
     * Compose source-group key of the flash button's content lambda in
     * 2.2.0 (the zoom button uses a different key). Read back from the
     * remembered-lambda wrapper (`gu2.a`) the visibility animator receives.
     */
    private static final int FLASH_CONTENT_KEY = 312737230;

    /** Last visibility state reported for the flash camera control. */
    private static volatile boolean cameraControlsVisible = true;

    /** Last video-mode state reported by the flash button's captured UI state. */
    private static volatile boolean videoMode;

    private static volatile Field contentKeyField;
    private static volatile boolean contentKeyResolved;
    private static volatile Field contentLambdaField;
    private static volatile boolean contentLambdaResolved;
    private static volatile Field lambdaTagField;
    private static volatile boolean lambdaTagResolved;
    private static volatile Field lambdaUiStateField;
    private static volatile boolean lambdaUiStateResolved;
    private static volatile Field uiStateVideoModeField;
    private static volatile boolean uiStateVideoModeResolved;

    /**
     * Called from the camera-control visibility animator (`zj1.a`) on every
     * composition of the flash and zoom buttons. Only the flash button's
     * content updates the mirrored state; anything unrecognized leaves the
     * previous state untouched. The flash lambda also captures the capture
     * UI state, whose video-mode flag gates the button to video mode only.
     */
    public static void onCameraControlVisibility(boolean visible, Object content) {
        if (content == null) {
            return;
        }
        try {
            Object lambda = flashLambda(content);
            if (lambda != null) {
                cameraControlsVisible = visible;
                Boolean mode = readVideoMode(lambda);
                if (mode != null) {
                    videoMode = mode;
                }
            }
        } catch (Throwable ignored) {
            // Fail open: keep the last known state.
        }
    }

    /** Returns the flash button's lambda instance, or null for other controls. */
    private static Object flashLambda(Object content) throws Exception {
        Object lambda = content;
        if ("gu2".equals(content.getClass().getSimpleName())) {
            Field key = contentKeyField(content.getClass());
            if (key != null && key.getType() == int.class
                    && key.getInt(content) != FLASH_CONTENT_KEY) {
                return null;
            }
            Field inner = contentLambdaField(content.getClass());
            lambda = inner != null ? inner.get(content) : null;
            if (lambda == null) {
                return null;
            }
        }
        return isFlashLambda(lambda) ? lambda : null;
    }

    private static boolean isFlashLambda(Object lambda) throws Exception {
        if (!"g22".equals(lambda.getClass().getSimpleName())) {
            return false;
        }
        Field tag = lambdaTagField(lambda.getClass());
        return tag != null && tag.getByte(lambda) == 0;
    }

    /** Reads `videoMode` from the CaptureUi state captured by the flash lambda. */
    private static Boolean readVideoMode(Object lambda) throws Exception {
        Field uiField = lambdaUiStateField(lambda.getClass());
        Object uiState = uiField != null ? uiField.get(lambda) : null;
        if (uiState == null || !"i42".equals(uiState.getClass().getSimpleName())) {
            return null;
        }
        Field modeField = uiStateVideoModeField(uiState.getClass());
        return modeField != null && modeField.getType() == boolean.class
                ? modeField.getBoolean(uiState)
                : null;
    }

    private static Field contentKeyField(Class<?> cls) {
        if (!contentKeyResolved) {
            contentKeyField = findField(cls, "a");
            contentKeyResolved = true;
        }
        return contentKeyField;
    }

    private static Field contentLambdaField(Class<?> cls) {
        if (!contentLambdaResolved) {
            contentLambdaField = findField(cls, "c");
            contentLambdaResolved = true;
        }
        return contentLambdaField;
    }

    private static Field lambdaTagField(Class<?> cls) {
        if (!lambdaTagResolved) {
            lambdaTagField = findField(cls, "a");
            lambdaTagResolved = true;
        }
        return lambdaTagField;
    }

    private static Field lambdaUiStateField(Class<?> cls) {
        if (!lambdaUiStateResolved) {
            lambdaUiStateField = findField(cls, "b");
            lambdaUiStateResolved = true;
        }
        return lambdaUiStateField;
    }

    private static Field uiStateVideoModeField(Class<?> cls) {
        if (!uiStateVideoModeResolved) {
            uiStateVideoModeField = findField(cls, "o");
            uiStateVideoModeResolved = true;
        }
        return uiStateVideoModeField;
    }

    private static Field findField(Class<?> cls, String name) {
        try {
            Field field = cls.getField(name);
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException | SecurityException e) {
            return null;
        }
    }

    /** Installs the microphone toggle overlay button. Called from MainActivity.onCreate. */
    public static void installButton(Activity activity) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        LocketSettings.init(activity);
        ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();
        if (decor == null) {
            return;
        }
        decor.post(() -> {
            if (activity.isFinishing() || activity.isDestroyed()) {
                return;
            }
            if (decor.findViewWithTag(BUTTON_TAG) != null) {
                return;
            }

            MicButtonView button = new MicButtonView(activity);
            button.setTag(BUTTON_TAG);
            button.setClickable(true);
            button.setFocusable(true);
            button.setOnClickListener(ignored -> {
                boolean enabled = !LocketSettings.isMicrophoneEnabled();
                LocketSettings.setMicrophoneEnabled(activity, enabled);
                if (enabled) {
                    requestIfNeeded(activity);
                }
                refreshButton(button);
            });
            refreshButton(button);

            // Embed into the camera preview frame itself (see
            // embedInPreview) instead of floating over the window: the
            // button then lives and dies with the preview, exactly like the
            // stock flash button, with no screen-space positioning at all.
            embedInPreview(activity, decor, button);
        });
    }

    /**
     * Embeds the button as a child of the camera preview host at its
     * top-right corner (mirroring the flash button: 48dp touch target whose
     * 34dp circle sits PREVIEW_INSET_DP inside the corner). The preview
     * host is a plain FrameLayout, so gravity/margins place the button in
     * preview coordinates and it inherits the preview's visibility,
     * clipping and lifecycle for free. A short poll re-attaches it whenever
     * the capture preview is (re)created and detaches it while another
     * screen (History review, friends, ...) is showing.
     */
    private static void embedInPreview(Activity activity, ViewGroup decor, MicButtonView button) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        View host = findPreviewHost(decor);
        if (!(host instanceof FrameLayout)) {
            detach(button);
        } else {
            if (button.getParent() != host) {
                detach(button);
                float density = activity.getResources().getDisplayMetrics().density;
                int targetInset = Math.round(
                        (PREVIEW_INSET_DP - (TOUCH_TARGET_DP - BUTTON_DIAMETER_DP) / 2f) * density);
                int size = Math.round(TOUCH_TARGET_DP * density);
                FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(size, size);
                params.gravity = Gravity.TOP | Gravity.END;
                params.setMargins(0, targetInset, targetInset, 0);
                ((ViewGroup) host).addView(button, params);
                // A fresh preview host starts with the stock controls
                // shown (their AnimatedVisibility state is retained across
                // the review round-trip); the next flash notification will
                // correct this if the camera is not ready yet.
                cameraControlsVisible = true;
            }
            // Mirror the stock controls and only appear in video mode:
            // hidden while Locket hides its camera chrome or while the
            // camera is in photo mode, back as soon as both allow it.
            button.setVisibility(cameraControlsVisible && videoMode
                    ? View.VISIBLE : View.GONE);
        }
        decor.postDelayed(() -> embedInPreview(activity, decor, button), POSITION_POLL_MS);
    }

    private static void detach(MicButtonView button) {
        Object parent = button.getParent();
        if (parent instanceof ViewGroup) {
            ((ViewGroup) parent).removeView(button);
        }
    }

    /**
     * Finds the visible CameraX preview host in the window hierarchy. Falls
     * back to the parent of a lone visible TextureView (CameraX's
     * compatible surface) when the host class was renamed again; playback
     * surfaces are SurfaceViews, so the fallback never embeds into History
     * review.
     */
    private static View findPreviewHost(View root) {
        View host = findInTree(root, true);
        if (host != null) {
            return host;
        }
        View texture = findInTree(root, false);
        return texture != null && texture.getParent() instanceof ViewGroup
                ? (View) texture.getParent()
                : null;
    }

    private static View findInTree(View view, boolean hostOnly) {
        boolean isHost = PREVIEW_HOST_CLASS.equals(view.getClass().getSimpleName());
        if (hostOnly ? isHost : view instanceof TextureView) {
            if (view.isAttachedToWindow()
                    && view.getVisibility() == View.VISIBLE
                    && view.getWidth() > 0
                    && view.getHeight() > 0) {
                return view;
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findInTree(group.getChildAt(i), hostOnly);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static void refreshButton(MicButtonView button) {
        boolean enabled = LocketSettings.isMicrophoneEnabled();
        button.setMicEnabled(enabled);
        button.setContentDescription(enabled ? "Microphone on" : "Microphone off");
    }

    /**
     * 48dp touch target with the stock flash button's 34dp circle and a
     * microphone glyph occupying the same 13.86x19.8dp box as the flash vector.
     */
    private static final class MicButtonView extends View {
        /** Ionicons mic glyph bounds inside the 512x512 viewBox. */
        private static final float GLYPH_WIDTH = 288f;
        private static final float GLYPH_HEIGHT = 416f;
        private static final float VIEWBOX_CENTER = 256f;
        private static final float SLASH_GAP_HALF_WIDTH = 36f;

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF body = new RectF();
        private final RectF cradle = new RectF();
        private final Path slashGap = new Path();
        private boolean micEnabled = true;

        MicButtonView(Context context) {
            super(context);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);

            float density = getResources().getDisplayMetrics().density;
            int inset = Math.round((TOUCH_TARGET_DP - BUTTON_DIAMETER_DP) * density / 2f);
            Drawable circle = oval(BUTTON_BACKGROUND);
            Drawable mask = oval(Color.WHITE);
            setBackground(new RippleDrawable(
                    ColorStateList.valueOf(0x1FFFFFFF),
                    new InsetDrawable(circle, inset, inset, inset, inset),
                    new InsetDrawable(mask, inset, inset, inset, inset)));

            // Transparent band cut through the mic while muted, exactly where
            // Ionicons' mic-off slash crosses the glyph.
            float dx = 432f - 96f;
            float dy = 400f - 64f;
            float length = (float) Math.hypot(dx, dy);
            float offsetX = -dy / length * SLASH_GAP_HALF_WIDTH;
            float offsetY = dx / length * SLASH_GAP_HALF_WIDTH;
            slashGap.moveTo(96f + offsetX, 64f + offsetY);
            slashGap.lineTo(432f + offsetX, 400f + offsetY);
            slashGap.lineTo(432f - offsetX, 400f - offsetY);
            slashGap.lineTo(96f - offsetX, 64f - offsetY);
            slashGap.close();

            // The stock icon button scales to 0.94 while pressed.
            setOnTouchListener((view, event) -> {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        animate().cancel();
                        animate().scaleX(0.94f).scaleY(0.94f).setDuration(90L).start();
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        animate().cancel();
                        animate().scaleX(1f).scaleY(1f).setDuration(120L).start();
                        break;
                    default:
                        break;
                }
                return false;
            });
        }

        private static Drawable oval(int color) {
            GradientDrawable drawable = new GradientDrawable();
            drawable.setShape(GradientDrawable.OVAL);
            drawable.setColor(color);
            return drawable;
        }

        void setMicEnabled(boolean enabled) {
            if (micEnabled == enabled) {
                return;
            }
            micEnabled = enabled;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float density = getResources().getDisplayMetrics().density;
            float scale = Math.min(
                    ICON_WIDTH_DP * density / GLYPH_WIDTH,
                    ICON_HEIGHT_DP * density / GLYPH_HEIGHT);

            canvas.save();
            canvas.translate(getWidth() / 2f, getHeight() / 2f);
            canvas.scale(scale, scale);
            canvas.translate(-VIEWBOX_CENTER, -VIEWBOX_CENTER);
            paint.setColor(ICON_COLOR);

            if (micEnabled) {
                drawMic(canvas);
            } else {
                int save = canvas.save();
                canvas.clipOutPath(slashGap);
                drawMic(canvas);
                canvas.restoreToCount(save);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(32f);
                canvas.drawLine(96f, 64f, 432f, 400f, paint);
            }

            canvas.restore();
        }

        /** Filled Ionicons mic: capsule, cradle, stem and base. */
        private void drawMic(Canvas canvas) {
            paint.setStyle(Paint.Style.FILL);
            body.set(176f, 48f, 336f, 320f);
            canvas.drawRoundRect(body, 80f, 80f, paint);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(32f);
            canvas.drawLine(128f, 208f, 128f, 240f, paint);
            canvas.drawLine(384f, 208f, 384f, 240f, paint);
            cradle.set(128f, 112f, 384f, 368f);
            canvas.drawArc(cradle, 0f, 180f, false, paint);
            canvas.drawLine(256f, 368f, 256f, 448f, paint);
            canvas.drawLine(192f, 448f, 320f, 448f, paint);
        }
    }
}
