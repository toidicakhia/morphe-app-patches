package me.toidicakhia.extension.locket.camera;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.widget.ImageView;

import java.lang.ref.WeakReference;

import me.toidicakhia.extension.locket.LocketSettings;

/**
 * Mic toggle mounted inside the React camera screen.
 *
 * <p>The Hermes bundle renders a {@code View} slot with the {@value #SLOT_TAG}
 * test id in Locket's {@code Home} component. This class waits for that view to
 * appear, then adds the button as its child. The button therefore follows the
 * camera screen's lifecycle instead of covering the whole Activity: navigating
 * to History or Profile hides it together with the screen.
 *
 * <p>The chosen state is read by the patched VisionCamera video-output getter
 * when the next recording is prepared; it does not change a recording that is
 * already running.
 */
@SuppressWarnings("unused")
public final class LocketMicButton {

    private static final String SLOT_TAG = "locket-mic";
    private static final int ICON_PADDING_DP = 9;

    private static WeakReference<View> slotRef = new WeakReference<>(null);
    private static WeakReference<Activity> activityRef = new WeakReference<>(null);
    private static ImageView button;
    private static View layoutSlot;
    private static View.OnLayoutChangeListener slotLayoutListener;
    private static ViewTreeObserver.OnGlobalLayoutListener layoutListener;
    private static long lastSearchMs;

    private LocketMicButton() {
    }

    /**
     * Called from {@code MainActivity.onCreate}. Watches the decor view until
     * the camera screen renders its slot, then mounts the button inside it.
     */
    public static void install(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            return;
        }

        Activity current = activityRef.get();
        if (current == activity && layoutListener != null) {
            return;
        }

        uninstall();
        activityRef = new WeakReference<>(activity);
        lastSearchMs = 0L;

        View decor = activity.getWindow().getDecorView();
        layoutListener = () -> {
            Activity owner = activityRef.get();
            if (owner == null || owner.isFinishing() || owner.isDestroyed()) {
                uninstall();
                return;
            }

            View slot = slotRef.get();
            if (slot != null && button != null && button.getParent() == slot
                    && slot.isAttachedToWindow()) {
                return;
            }

            long now = SystemClock.uptimeMillis();
            if (now - lastSearchMs < 250L) {
                return;
            }
            lastSearchMs = now;

            View found = findSlot(owner.getWindow().getDecorView());
            if (found == null) {
                removeButton();
                return;
            }
            if (button == null || button.getParent() != found) {
                attachToSlot(found);
            }
        };
        decor.getViewTreeObserver().addOnGlobalLayoutListener(layoutListener);
    }

    private static View findSlot(View view) {
        Object tag = view.getTag();
        if (tag instanceof String && SLOT_TAG.equals(tag)) {
            return view;
        }
        if (!(view instanceof ViewGroup)) {
            return null;
        }

        ViewGroup group = (ViewGroup) view;
        for (int index = 0; index < group.getChildCount(); index++) {
            View found = findSlot(group.getChildAt(index));
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static void attachToSlot(View slot) {
        if (!(slot instanceof ViewGroup)) {
            return;
        }

        LocketSettings.init(slot.getContext());
        if (!LocketSettings.isRecordVideoActive()) {
            removeButton();
            return;
        }

        removeButton();

        ViewGroup group = (ViewGroup) slot;
        ImageView view = createButton(slot.getContext());
        group.addView(view, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        view.bringToFront();

        layoutSlot = slot;
        slotLayoutListener = (changed, left, top, right, bottom, oldLeft, oldTop, oldRight,
                oldBottom) -> layoutButton(changed);
        slot.addOnLayoutChangeListener(slotLayoutListener);

        button = view;
        slotRef = new WeakReference<>(slot);
        layoutButton(slot);
    }

    private static void layoutButton(View slot) {
        if (button == null) {
            return;
        }
        int width = slot.getWidth();
        int height = slot.getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }
        int widthSpec = View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY);
        int heightSpec = View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY);
        button.measure(widthSpec, heightSpec);
        button.layout(0, 0, width, height);
    }

    private static ImageView createButton(Context context) {
        ImageView view = new ImageView(context);

        GradientDrawable background = new GradientDrawable();
        background.setShape(GradientDrawable.OVAL);
        background.setColor(0x66000000);
        view.setBackground(background);
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        view.setPadding(
                dp(context, ICON_PADDING_DP),
                dp(context, ICON_PADDING_DP),
                dp(context, ICON_PADDING_DP),
                dp(context, ICON_PADDING_DP)
        );
        view.setClickable(true);
        view.setFocusable(true);
        view.setElevation(dp(context, 6));

        refreshIcon(view);
        view.setOnClickListener(ignored -> toggle(context, view));
        return view;
    }

    private static void toggle(Context context, ImageView view) {
        LocketSettings.init(context);
        boolean enabled = !LocketSettings.isMicrophoneEnabled();
        LocketSettings.setMicrophoneEnabled(context, enabled);
        if (enabled) {
            Activity activity = findActivity(context);
            if (activity == null) {
                activity = activityRef.get();
            }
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

    private static void removeButton() {
        if (layoutSlot != null && slotLayoutListener != null) {
            layoutSlot.removeOnLayoutChangeListener(slotLayoutListener);
        }
        layoutSlot = null;
        slotLayoutListener = null;

        if (button != null) {
            ViewParent parent = button.getParent();
            if (parent instanceof ViewGroup) {
                ((ViewGroup) parent).removeView(button);
            }
            button = null;
        }
        slotRef.clear();
    }

    private static void uninstall() {
        Activity activity = activityRef.get();
        if (activity != null && layoutListener != null) {
            View decor = activity.getWindow().getDecorView();
            decor.getViewTreeObserver().removeOnGlobalLayoutListener(layoutListener);
        }
        layoutListener = null;
        lastSearchMs = 0L;
        removeButton();
        activityRef.clear();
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

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
