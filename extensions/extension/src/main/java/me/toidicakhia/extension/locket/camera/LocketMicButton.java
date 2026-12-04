package me.toidicakhia.extension.locket.camera;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.FrameLayout;
import android.widget.ImageView;

import java.lang.ref.WeakReference;

import me.toidicakhia.extension.locket.LocketSettings;

/**
 * Small mic toggle drawn over Locket's camera preview.
 *
 * <p>The button is added to the activity's content view when VisionCamera
 * attaches its preview, so it sits above React Native's camera controls. It
 * disappears when the preview detaches. The chosen state is read by the
 * patched VisionCamera video-output getter when the next recording is
 * prepared; it does not change a recording that is already running.
 */
@SuppressWarnings("unused")
public final class LocketMicButton {

    private static final int SIZE_DP = 38;
    private static final int ICON_PADDING_DP = 9;
    private static final int END_MARGIN_DP = 24;
    private static final int TOP_MARGIN_DP = 72;

    private static WeakReference<View> previewRef = new WeakReference<>(null);
    private static ImageView button;

    private LocketMicButton() {
    }

    /** Called from the preview ViewManager after VisionCamera creates its view. */
    public static void watch(View previewView) {
        if (previewView == null) {
            return;
        }

        previewView.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View view) {
                attach(view);
            }

            @Override
            public void onViewDetachedFromWindow(View view) {
                detach(view);
            }
        });

        if (previewView.isAttachedToWindow()) {
            attach(previewView);
        }
    }

    private static void attach(View previewView) {
        Activity activity = findActivity(previewView.getContext());
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            return;
        }

        LocketSettings.init(activity);
        if (!LocketSettings.isRecordVideoActive()) {
            return;
        }
        View content = activity.findViewById(android.R.id.content);
        if (!(content instanceof ViewGroup)) {
            return;
        }

        ViewGroup root = (ViewGroup) content;
        previewRef = new WeakReference<>(previewView);

        if (button != null && button.getParent() == root) {
            refreshIcon(button);
            button.bringToFront();
            return;
        }

        removeButton();

        ImageView view = createButton(activity);
        root.addView(view, layoutParams(activity));
        view.bringToFront();
        button = view;
    }

    private static void detach(View previewView) {
        if (previewRef.get() != previewView) {
            return;
        }
        removeButton();
        previewRef.clear();
    }

    private static ImageView createButton(Activity activity) {
        ImageView view = new ImageView(activity);

        GradientDrawable background = new GradientDrawable();
        background.setShape(GradientDrawable.OVAL);
        background.setColor(0x66000000);
        view.setBackground(background);
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        view.setPadding(
                dp(activity, ICON_PADDING_DP),
                dp(activity, ICON_PADDING_DP),
                dp(activity, ICON_PADDING_DP),
                dp(activity, ICON_PADDING_DP)
        );
        view.setClickable(true);
        view.setFocusable(true);
        view.setElevation(dp(activity, 6));

        refreshIcon(view);
        view.setOnClickListener(ignored -> toggle(activity, view));
        return view;
    }

    private static void toggle(Activity activity, ImageView view) {
        LocketSettings.init(activity);
        boolean enabled = !LocketSettings.isMicrophoneEnabled();
        LocketSettings.setMicrophoneEnabled(activity, enabled);
        if (enabled) {
            LocketMicrophone.requestIfNeeded(activity);
        }
        refreshIcon(view);
        view.announceForAccessibility(enabled ? "Microphone on" : "Microphone off");
    }

    private static void refreshIcon(ImageView view) {
        boolean enabled = LocketSettings.isMicrophoneEnabled();
        view.setImageResource(enabled
                ? android.R.drawable.ic_btn_speak_now
                : android.R.drawable.ic_lock_silent_mode);
        view.setColorFilter(enabled ? Color.WHITE : 0xFFFF7A7A);
        view.setImageAlpha(enabled ? 255 : 150);
        view.setContentDescription(enabled ? "Microphone on" : "Microphone off");
    }

    private static FrameLayout.LayoutParams layoutParams(Activity activity) {
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                dp(activity, SIZE_DP),
                dp(activity, SIZE_DP)
        );
        params.gravity = Gravity.TOP | Gravity.END;
        params.topMargin = dp(activity, TOP_MARGIN_DP);
        params.setMarginEnd(dp(activity, END_MARGIN_DP));
        return params;
    }

    private static void removeButton() {
        if (button == null) {
            return;
        }
        ViewParent parent = button.getParent();
        if (parent instanceof ViewGroup) {
            ((ViewGroup) parent).removeView(button);
        }
        button = null;
    }

    private static Activity findActivity(Context context) {
        while (context instanceof ContextWrapper) {
            if (context instanceof Activity) {
                return (Activity) context;
            }
            context = ((ContextWrapper) context).getBaseContext();
        }
        return null;
    }

    private static int dp(Activity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
