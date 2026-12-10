package me.toidicakhia.extension.locket.camera;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;

import me.toidicakhia.extension.locket.LocketSettings;

/**
 * Requests microphone access for Locket's video recorder and hosts the
 * microphone toggle button overlay.
 *
 * <p>Stock Locket records silent videos, so it never asks for the
 * {@code RECORD_AUDIO} permission. Enabling audio without this request makes
 * the camera fail with a security exception, so ask once the activity is
 * ready. The toggle button (2.2.0) is a small native overlay at the top-end
 * of the window, below the Locket Extra button; tapping it flips the stored
 * microphone preference for the next recording.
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
            Button button = new Button(activity);
            button.setTag(BUTTON_TAG);
            button.setMinWidth(0);
            button.setMinHeight(0);
            button.setPadding(0, 0, 0, 0);
            button.setGravity(Gravity.CENTER);
            button.setTextSize(16);
            GradientDrawable background = new GradientDrawable();
            background.setShape(GradientDrawable.OVAL);
            background.setColor(0x99000000);
            button.setBackground(background);
            button.setOnClickListener(ignored -> {
                boolean enabled = !LocketSettings.isMicrophoneEnabled();
                LocketSettings.setMicrophoneEnabled(activity, enabled);
                if (enabled) {
                    requestIfNeeded(activity);
                }
                refreshButton(button);
            });
            refreshButton(button);

            int size = (int) (42 * density);
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(size, size);
            // Top bar, start side: aligned with the Extra button on the end
            // side and clear of the profile avatar and the preview corner.
            params.gravity = Gravity.TOP | Gravity.START;
            params.setMargins((int) (76 * density), (int) (44 * density), 0, 0);
            decor.addView(button, params);
        });
    }

    private static void refreshButton(Button button) {
        boolean enabled = LocketSettings.isMicrophoneEnabled();
        button.setText(enabled ? "🎤" : "🔇");
        button.setTextColor(enabled ? Color.WHITE : 0xFF9E9E9E);
        button.setAlpha(enabled ? 0.95f : 0.65f);
    }
}
