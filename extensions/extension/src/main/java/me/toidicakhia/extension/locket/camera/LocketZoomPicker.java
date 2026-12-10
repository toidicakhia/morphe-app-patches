package me.toidicakhia.extension.locket.camera;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

import me.toidicakhia.extension.locket.debug.LocketLogger;

/**
 * Zoom picker embedded in the camera preview.
 *
 * <p>Stock Locket only shows its zoom button on devices whose main lens
 * reports a usable range, and tapping it merely toggles between the
 * minimum and neutral ratios. This picker replaces that button (the patch
 * silences the stock composable) with an always-present trigger in the
 * same corner: tapping it opens a row of ratio options (0.5x, 1x, 2x, 3x,
 * 5x limited to the range the captured CameraX controller reports) and
 * tapping an option drives the controller through its setter. Like the
 * microphone toggle it is embedded as a child of the preview host so it
 * lives and dies with the capture preview, mirrors the camera controls'
 * visibility, and in video mode sits below the microphone button.
 */
@SuppressWarnings("unused")
public final class LocketZoomPicker {

    private static final String TAG = "LocketZoomPicker";
    private static final String CONTAINER_TAG = "locket_zoom_picker";
    private static final float[] OPTIONS = {0.5f, 1.0f, 2.0f, 3.0f, 5.0f};

    /** Stock camera buttons sit 24dp inside the preview corners. */
    private static final float PREVIEW_INSET_DP = 24f;
    private static final float TOUCH_TARGET_DP = 48f;
    private static final float BUTTON_DIAMETER_DP = 34f;
    private static final long POSITION_POLL_MS = 200L;

    private LocketZoomPicker() {
    }

    /** Installs the zoom picker overlay. Called from MainActivity.onCreate. */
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
            PickerViews views = new PickerViews(activity);
            embedInPreview(activity, decor, views);
        });
    }

    private static final class PickerViews {
        final FrameLayout container;
        final TextView trigger;
        final LinearLayout row;

        PickerViews(Context context) {
            float density = context.getResources().getDisplayMetrics().density;
            container = new FrameLayout(context);
            container.setTag(CONTAINER_TAG);
            container.setVisibility(View.GONE);

            trigger = pill(context, density);
            trigger.setContentDescription("Zoom");
            trigger.setOnClickListener(ignored -> toggleRow());
            FrameLayout.LayoutParams triggerParams = new FrameLayout.LayoutParams(
                    Math.round(TOUCH_TARGET_DP * density),
                    Math.round(TOUCH_TARGET_DP * density));
            triggerParams.gravity = Gravity.TOP | Gravity.END;
            container.addView(trigger, triggerParams);

            row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.END);
            row.setVisibility(View.GONE);
            FrameLayout.LayoutParams rowParams = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            rowParams.gravity = Gravity.TOP | Gravity.END;
            rowParams.topMargin = Math.round((TOUCH_TARGET_DP + 8f) * density);
            container.addView(row, rowParams);
        }

        void toggleRow() {
            if (row.getVisibility() == View.VISIBLE) {
                row.setVisibility(View.GONE);
                return;
            }
            rebuildOptions();
            row.setVisibility(View.VISIBLE);
        }

        void rebuildOptions() {
            row.removeAllViews();
            float density = row.getResources().getDisplayMetrics().density;
            float min = LocketCameraZoom.capturedMinZoom();
            float max = LocketCameraZoom.capturedMaxZoom();
            boolean knownRange = max > 1.0f && max >= min;
            for (float option : OPTIONS) {
                if (knownRange && (option < min - 0.01f || option > max + 0.01f)) {
                    continue;
                }
                TextView button = pill(row.getContext(), density);
                button.setText(formatRatio(option));
                button.setOnClickListener(ignored -> {
                    if (LocketCameraZoom.applyRatio(option)) {
                        row.setVisibility(View.GONE);
                    } else {
                        LocketLogger.d(TAG, "Zoom picker has no captured controller yet");
                    }
                });
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                        Math.round(TOUCH_TARGET_DP * density),
                        Math.round(TOUCH_TARGET_DP * density));
                if (row.getChildCount() > 0) {
                    params.leftMargin = Math.round(6f * density);
                }
                row.addView(button, params);
            }
        }

        TextView pill(Context context, float density) {
            TextView view = new TextView(context);
            int inset = Math.round((TOUCH_TARGET_DP - BUTTON_DIAMETER_DP) * density / 2f);
            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            circle.setColor(0x33000000);
            GradientDrawable mask = new GradientDrawable();
            mask.setShape(GradientDrawable.OVAL);
            mask.setColor(Color.WHITE);
            view.setBackground(new RippleDrawable(
                    ColorStateList.valueOf(0x1FFFFFFF),
                    new InsetDrawable(circle, inset, inset, inset, inset),
                    new InsetDrawable(mask, inset, inset, inset, inset)));
            view.setTextColor(Color.WHITE);
            view.setTextSize(11f);
            view.setGravity(Gravity.CENTER);
            view.setClickable(true);
            view.setFocusable(true);
            return view;
        }
    }

    static String formatRatio(float ratio) {
        String formatted = String.format(Locale.US, "%.1f", ratio);
        if (formatted.endsWith(".0")) {
            formatted = formatted.substring(0, formatted.length() - 2);
        }
        return formatted + "x";
    }

    /**
     * Embeds the picker container as a child of the camera preview host at
     * its top-right corner: at the stock zoom button's spot in photo mode,
     * below the microphone button in video mode. Re-attaches whenever the
     * preview is (re)created and hides with the stock camera controls.
     */
    private static void embedInPreview(Activity activity, ViewGroup decor, PickerViews views) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        View host = LocketCameraControls.findPreviewHost(decor);
        if (!(host instanceof FrameLayout)) {
            detach(views.container);
        } else {
            if (views.container.getParent() != host) {
                detach(views.container);
                float density = activity.getResources().getDisplayMetrics().density;
                int targetInset = Math.round(
                        (PREVIEW_INSET_DP - (TOUCH_TARGET_DP - BUTTON_DIAMETER_DP) / 2f) * density);
                FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                params.gravity = Gravity.TOP | Gravity.END;
                params.setMargins(0, targetInset, targetInset, 0);
                views.container.setTag(CONTAINER_TAG);
                ((ViewGroup) host).addView(views.container, params);
                // Fresh host starts with stock controls shown; see mic.
                LocketCameraControls.setControlsVisible(true);
            }
            boolean show = LocketCameraControls.isControlsVisible();
            views.container.setVisibility(show ? View.VISIBLE : View.GONE);
            if (!show) {
                views.row.setVisibility(View.GONE);
            } else {
                // Sit below the mic button while in video mode.
                float density = activity.getResources().getDisplayMetrics().density;
                int targetInset = Math.round(
                        (PREVIEW_INSET_DP - (TOUCH_TARGET_DP - BUTTON_DIAMETER_DP) / 2f) * density);
                int wantTop = targetInset
                        + (LocketCameraControls.isVideoMode()
                        ? Math.round((TOUCH_TARGET_DP + 8f) * density) : 0);
                FrameLayout.LayoutParams params =
                        (FrameLayout.LayoutParams) views.container.getLayoutParams();
                if (params != null && params.topMargin != wantTop) {
                    params.topMargin = wantTop;
                    views.container.setLayoutParams(params);
                }
                float ratio = LocketCameraZoom.currentRatio();
                if (!Float.isNaN(ratio)) {
                    String text = formatRatio(ratio);
                    if (!text.contentEquals(views.trigger.getText())) {
                        views.trigger.setText(text);
                    }
                } else if (views.trigger.getText().length() == 0) {
                    views.trigger.setText(formatRatio(1.0f));
                }
            }
        }
        decor.postDelayed(() -> embedInPreview(activity, decor, views), POSITION_POLL_MS);
    }

    private static void detach(View view) {
        Object parent = view.getParent();
        if (parent instanceof ViewGroup) {
            ((ViewGroup) parent).removeView(view);
        }
    }
}
