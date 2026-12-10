package me.toidicakhia.extension.locket.camera;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import me.toidicakhia.extension.locket.LocketSettings;

/**
 * Requests microphone access for Locket's video recorder and hosts the
 * microphone toggle button overlay.
 *
 * <p>Stock Locket records silent videos, so it never asks for the
 * {@code RECORD_AUDIO} permission. Enabling audio without this request makes
 * the camera fail with a security exception, so ask once the activity is
 * ready. The toggle button (2.2.0) mirrors the stock flash button: a grey
 * circle at the top-right of the preview, level with the flash button on
 * the opposite corner, with a white microphone glyph (grey while muted).
 * Tapping it flips the stored microphone preference for the next recording.
 */
@SuppressWarnings("unused")
public final class LocketMicrophone {

    private static final int REQUEST_CODE = 0x5245;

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

            float density = activity.getResources().getDisplayMetrics().density;
            FrameLayout button = new FrameLayout(activity);
            button.setTag(BUTTON_TAG);
            button.setClickable(true);
            button.setFocusable(true);
            GradientDrawable background = new GradientDrawable();
            background.setShape(GradientDrawable.OVAL);
            // Same grey as the stock flash button's circle (#CCCCCC).
            background.setColor(0xFFCCCCCC);
            button.setBackground(background);

            MicIconView icon = new MicIconView(activity);
            button.addView(icon, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            button.setOnClickListener(ignored -> {
                boolean enabled = !LocketSettings.isMicrophoneEnabled();
                LocketSettings.setMicrophoneEnabled(activity, enabled);
                if (enabled) {
                    requestIfNeeded(activity);
                }
                refreshButton(button, icon);
            });
            refreshButton(button, icon);

            // Same footprint as the stock flash button (48dp), level with it
            // on the opposite corner of the preview.
            int size = (int) (48 * density);
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(size, size);
            params.gravity = Gravity.TOP | Gravity.END;
            params.setMargins(0, (int) (158 * density), (int) (17 * density), 0);
            decor.addView(button, params);
        });
    }

    private static void refreshButton(FrameLayout button, MicIconView icon) {
        boolean enabled = LocketSettings.isMicrophoneEnabled();
        icon.setMicEnabled(enabled);
        button.setContentDescription(enabled ? "Microphone on" : "Microphone off");
    }

    /**
     * Filled microphone glyph matching the stock flash icon style: a solid
     * capsule and cradle in white while enabled, grey while muted.
     */
    private static final class MicIconView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean micEnabled = true;

        MicIconView(Context context) {
            super(context);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }

        void setMicEnabled(boolean enabled) {
            micEnabled = enabled;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float density = getResources().getDisplayMetrics().density;
            int color = micEnabled ? Color.WHITE : 0xFF757575;
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;

            // Microphone body: filled rounded capsule. The glyph spans
            // roughly 14x20dp like the stock flash vector (15x20dp viewport).
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);
            RectF body = new RectF(
                    cx - 3.5f * density, cy - 9.5f * density,
                    cx + 3.5f * density, cy + 1.5f * density);
            canvas.drawRoundRect(body, 3.5f * density, 3.5f * density, paint);

            // Cradle arc under the body.
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2 * density);
            Path arc = new Path();
            arc.addArc(
                    cx - 7 * density, cy - 4 * density,
                    cx + 7 * density, cy + 10 * density,
                    0f, 180f);
            canvas.drawPath(arc, paint);

            // Stem and base.
            paint.setStyle(Paint.Style.FILL);
            RectF stem = new RectF(
                    cx - 1.1f * density, cy + 5 * density,
                    cx + 1.1f * density, cy + 9.5f * density);
            canvas.drawRect(stem, paint);
            RectF base = new RectF(
                    cx - 5.5f * density, cy + 8.7f * density,
                    cx + 5.5f * density, cy + 10.7f * density);
            canvas.drawRoundRect(base, 1 * density, 1 * density, paint);
        }
    }
}
