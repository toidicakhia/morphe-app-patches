// Camera self-timer: small button in the preview's bottom-right corner.
// Tap cycles timer duration (3s -> 5s -> 10s -> Off -> 3s); tapping the
// shutter button starts the countdown and snaps when it finishes.
package me.toidicakhia.extension.locket.camera;

import android.app.Activity;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicLong;

import kotlin.Unit;
import kotlin.jvm.functions.Function1;

import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.debug.LocketLogger;

@SuppressWarnings("unused")
public final class LocketTimer {

    private static final String TAG = "LocketTimer";
    private static final Object BUTTON_TAG = new Object();
    private static final Object COUNTDOWN_TAG = new Object();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final WeakHashMap<Object, Function1<Object, Object>> WRAPPED_SHUTTERS =
            new WeakHashMap<>();

    private static volatile WeakReference<Activity> hostActivity;
    private static volatile Object latestCameraState;
    private static volatile Object cachedKotlinUnit;
    private static volatile boolean countdownRunning;
    private static volatile Runnable activeCancelCallback;
    // Re-entry hardening: a real finger press makes the stock shutter
    // handler invoke the wrapped callback again while/after the delegate
    // fires the capture. Clearing countdownRunning before firing let
    // each such re-invocation start a fresh countdown (3s ran 3x, 5s 5x
    // on device; an instant adb tap never reproduced it). The guard now
    // stays held during firing: nested invocations from inside the
    // stock capture dispatch pass straight through to the delegate
    // (depth-guarded), later re-triggers are swallowed, and re-arming
    // waits until the camera state leaves the active-camera state
    // (review/recording) or a 15s cap expires.
    private static volatile boolean firingDelegate;
    private static volatile int firingDepth;
    private static volatile boolean awaitingStateExit;
    private static volatile long suppressUntilUptime;
    private static final AtomicLong COUNTDOWN_TOKEN = new AtomicLong();

    private LocketTimer() {
    }

    private static Object resolveKotlinUnit() {
        Object unit = cachedKotlinUnit;
        if (unit != null) {
            return unit;
        }
        try {
            for (Field field : Unit.class.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())
                        && field.getType() == Unit.class) {
                    field.setAccessible(true);
                    unit = field.get(null);
                    cachedKotlinUnit = unit;
                    return unit;
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static void apply(Activity activity) {
        if (activity == null || !LocketSettings.isCameraTimerPatchApplied()) {
            return;
        }
        hostActivity = new WeakReference<>(activity);
        FrameLayout decor = (FrameLayout) activity.getWindow().getDecorView();
        decor.post(() -> {
            if (decor.findViewWithTag(BUTTON_TAG) == null) {
                TextView button = createTimerButton(activity);
                float density = activity.getResources().getDisplayMetrics().density;
                int touchSize = Math.round(48f * density);
                FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                        touchSize, touchSize,
                        Gravity.LEFT | Gravity.TOP);
                decor.addView(button, params);
            }
            syncVisibility(decor);
            decor.getViewTreeObserver().addOnGlobalLayoutListener(
                    () -> syncVisibility(decor));
        });
    }

    /** Re-syncs button visibility/position; called from the Extra dialog. */
    public static void refresh(Activity activity) {
        if (activity == null) {
            return;
        }
        hostActivity = new WeakReference<>(activity);
        View decor = activity.getWindow().getDecorView();
        decor.post(() -> {
            if (decor instanceof ViewGroup) {
                syncVisibility((ViewGroup) decor);
            }
        });
    }

    /**
     * Wraps the stock shutter action (`cl2.a` param 5) so tapping the Snap
     * button runs the selected countdown before firing the real capture.
     * Cached per raw callback instance to preserve Compose skip-equality.
     */
    @SuppressWarnings("unchecked")
    public static Function1<?, ?> wrapPhotoShutter(Object cameraState, Function1<?, ?> rawShutter) {
        latestCameraState = cameraState;
        if (rawShutter == null) {
            return null;
        }
        synchronized (WRAPPED_SHUTTERS) {
            Function1<Object, Object> existing = WRAPPED_SHUTTERS.get(rawShutter);
            if (existing != null) {
                return existing;
            }
            final Function1<Object, Object> delegate = (Function1<Object, Object>) rawShutter;
            Function1<Object, Object> wrapped = new Function1<Object, Object>() {
                @Override
                public Object invoke(Object trigger) {
                    if (firingDelegate) {
                        // Nested re-invocation from inside the stock
                        // capture dispatch. That dispatch is part of the
                        // normal capture flow, so pass it straight to the
                        // delegate (depth-guarded) instead of arming a
                        // repeat countdown or swallowing the capture.
                        if (firingDepth >= 3) {
                            return resolveKotlinUnit();
                        }
                        firingDepth++;
                        try {
                            return delegate.invoke(trigger);
                        } finally {
                            firingDepth--;
                        }
                    }
                    if (isRecording(latestCameraState)
                            || isReviewOpen(latestCameraState)) {
                        // Camera left the active-capture state: the next
                        // genuine shutter tap may arm a new countdown.
                        awaitingStateExit = false;
                    }
                    int seconds = LocketSettings.getTimerSeconds();
                    Activity activity = hostActivity != null ? hostActivity.get() : null;
                    if (!LocketSettings.isCameraTimerActive()
                            || seconds <= 0
                            || isRecording(latestCameraState)
                            || activity == null
                            || activity.isFinishing()) {
                        return delegate.invoke(trigger);
                    }
                    if (awaitingStateExit) {
                        if (SystemClock.uptimeMillis() < suppressUntilUptime) {
                            return resolveKotlinUnit();
                        }
                        awaitingStateExit = false;
                    }
                    if (countdownRunning) {
                        return resolveKotlinUnit();
                    }
                    startCountdown(activity, seconds, () -> delegate.invoke(trigger));
                    return resolveKotlinUnit();
                }
            };
            WRAPPED_SHUTTERS.put(rawShutter, wrapped);
            return wrapped;
        }
    }

    private static boolean readGl2Boolean(Object gl2, String name) {
        if (gl2 == null) {
            return false;
        }
        try {
            Field f = gl2.getClass().getField(name);
            return f.getType() == boolean.class && f.getBoolean(gl2);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isRecording(Object gl2) {
        return readGl2Boolean(gl2, "d");
    }

    public static boolean isReviewOpen() {
        return isReviewOpen(latestCameraState);
    }

    private static boolean isReviewOpen(Object gl2) {
        return readGl2Boolean(gl2, "a") || readGl2Boolean(gl2, "g");
    }

    private static void syncVisibility(ViewGroup decor) {
        View button = decor.findViewWithTag(BUTTON_TAG);
        if (button == null) {
            return;
        }
        Rect preview = findPreviewRect(decor, button);
        boolean show = LocketSettings.isCameraTimerActive()
                && preview != null
                && !isReviewOpen(latestCameraState);
        button.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show && button.getLayoutParams() instanceof FrameLayout.LayoutParams) {
            float density = button.getResources().getDisplayMetrics().density;
            float touchTargetDp = 48f;
            float buttonDiameterDp = 34f;
            float previewInsetDp = 24f;
            int targetInset = Math.round(
                    (previewInsetDp - (touchTargetDp - buttonDiameterDp) / 2f) * density);
            int size = Math.round(touchTargetDp * density);
            int gap = Math.round(0f * density);
            int topOffset = targetInset
                    + (LocketCameraControls.isVideoMode()
                    ? Math.round((touchTargetDp + 8f) * density) : 0);
            FrameLayout.LayoutParams params =
                    (FrameLayout.LayoutParams) button.getLayoutParams();
            int[] location = new int[2];
            decor.getLocationInWindow(location);
            // Place immediately to the left of the top-right zoom pill.
            int left = preview.right - location[0] - targetInset - size - gap - size;
            int top = preview.top - location[1] + topOffset;
            if (params.gravity != (Gravity.LEFT | Gravity.TOP)
                    || params.width != size || params.height != size
                    || params.leftMargin != left || params.topMargin != top) {
                params.gravity = Gravity.LEFT | Gravity.TOP;
                params.width = size;
                params.height = size;
                params.setMargins(left, top, 0, 0);
                button.setLayoutParams(params);
            }
        }
        if (button instanceof TextView) {
            styleTimerButton((TextView) button, LocketSettings.getTimerSeconds());
        }
    }

    private static void styleTimerButton(TextView button, int seconds) {
        button.setText(seconds > 0 ? (seconds + "s") : "Off");
        button.setTextColor(seconds > 0 ? 0xFFFFC700 : android.graphics.Color.WHITE);
        float density = button.getResources().getDisplayMetrics().density;
        int inset = Math.round((48f - 34f) * density / 2f);
        android.graphics.drawable.GradientDrawable circle =
                new android.graphics.drawable.GradientDrawable();
        circle.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        circle.setColor(0x33000000);
        android.graphics.drawable.GradientDrawable mask =
                new android.graphics.drawable.GradientDrawable();
        mask.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        mask.setColor(android.graphics.Color.WHITE);
        button.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x1FFFFFFF),
                new android.graphics.drawable.InsetDrawable(circle, inset, inset, inset, inset),
                new android.graphics.drawable.InsetDrawable(mask, inset, inset, inset, inset)));
    }

    private static TextView createTimerButton(Activity activity) {
        TextView button = new TextView(activity);
        button.setTag(BUTTON_TAG);
        button.setTextSize(11f);
        button.setGravity(Gravity.CENTER);
        button.setFocusable(true);
        styleTimerButton(button, LocketSettings.getTimerSeconds());
        button.setClickable(true);
        button.setOnClickListener(view -> {
            if (countdownRunning) {
                if (activeCancelCallback != null) {
                    activeCancelCallback.run();
                }
                return;
            }
            int current = LocketSettings.getTimerSeconds();
            int next = current == 3 ? 5 : current == 5 ? 10 : current == 10 ? 0 : 3;
            LocketSettings.setTimerSeconds(activity, next);
            styleTimerButton((TextView) view, next);
            LocketLogger.d(TAG, "Timer duration set to " + (next > 0 ? next + "s" : "Off"));
        });
        button.setOnLongClickListener(view -> {
            LocketSettings.setTimerSeconds(activity, 0);
            styleTimerButton((TextView) view, 0);
            LocketLogger.d(TAG, "Timer reset to Off");
            return true;
        });
        return button;
    }

    private static void startCountdown(Activity activity, int seconds, Runnable onComplete) {
        if (countdownRunning || activity == null || activity.isFinishing()) {
            return;
        }
        countdownRunning = true;
        FrameLayout decor = (FrameLayout) activity.getWindow().getDecorView();
        TextView display = new TextView(activity);
        display.setTag(COUNTDOWN_TAG);
        display.setTextSize(72);
        display.setTextColor(0xFFFFFFFF);
        display.setShadowLayer(8f, 0f, 2f, 0xCC000000);
        display.setGravity(Gravity.CENTER);
        display.setClickable(false);
        decor.addView(display, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        long deadline = SystemClock.uptimeMillis() + seconds * 1000L;
        final long token = COUNTDOWN_TOKEN.incrementAndGet();
        final Runnable[] tickHolder = new Runnable[1];
        activeCancelCallback = () -> {
            COUNTDOWN_TOKEN.incrementAndGet();
            if (tickHolder[0] != null) {
                MAIN.removeCallbacks(tickHolder[0]);
            }
            decor.removeView(display);
            countdownRunning = false;
            awaitingStateExit = false;
            activeCancelCallback = null;
            LocketLogger.d(TAG, "Timer countdown cancelled");
        };
        Runnable tick = new Runnable() {
            @Override
            public void run() {
                if (!countdownRunning || token != COUNTDOWN_TOKEN.get()) {
                    return;
                }
                long remaining = deadline - SystemClock.uptimeMillis();
                if (remaining <= 0) {
                    decor.removeView(display);
                    activeCancelCallback = null;
                    LocketLogger.d(TAG, "Timer countdown complete; firing shutter");
                    // Keep the guard held while the delegate fires: any
                    // re-invocation of the wrapped shutter from inside
                    // the stock capture dispatch is swallowed instead of
                    // arming a repeat countdown.
                    firingDelegate = true;
                    try {
                        onComplete.run();
                    } catch (Throwable error) {
                        LocketLogger.w(TAG, "Timer shutter delegate failed", error);
                    } finally {
                        firingDelegate = false;
                        firingDepth = 0;
                        countdownRunning = false;
                        awaitingStateExit = true;
                        suppressUntilUptime =
                                SystemClock.uptimeMillis() + 15000L;
                    }
                    return;
                }
                display.setText(String.valueOf((remaining + 999) / 1000));
                MAIN.postDelayed(this, 100);
            }
        };
        tickHolder[0] = tick;
        tick.run();
    }

    private static Rect findPreviewRect(View decor, View exclude) {
        Rect best = null;
        long bestArea = 0;
        ArrayDeque<View> stack = new ArrayDeque<>();
        stack.push(decor);
        while (!stack.isEmpty()) {
            View view = stack.pop();
            if (view == exclude) {
                continue;
            }
            if (view instanceof ViewGroup) {
                ViewGroup group = (ViewGroup) view;
                for (int i = group.getChildCount() - 1; i >= 0; i--) {
                    stack.push(group.getChildAt(i));
                }
            }
            boolean named = false;
            for (Class<?> type = view.getClass(); type != null; type = type.getSuperclass()) {
                String name = type.getName();
                if (name.contains("PreviewView") || name.contains("CameraView")) {
                    named = true;
                    break;
                }
            }
            boolean surface = !named && (view instanceof TextureView
                    || view instanceof android.view.SurfaceView)
                    && !hasPlayerAncestor(view);
            if (!named && !surface) {
                continue;
            }
            Rect rect = new Rect();
            if (!view.getGlobalVisibleRect(rect) || rect.isEmpty()) {
                continue;
            }
            long area = (long) rect.width() * rect.height();
            if (area > bestArea) {
                bestArea = area;
                best = rect;
            }
        }
        return best;
    }

    private static boolean hasPlayerAncestor(View view) {
        ViewParent parent = view.getParent();
        while (parent instanceof View) {
            for (Class<?> type = parent.getClass(); type != null; type = type.getSuperclass()) {
                if (type.getName().toLowerCase().contains("player")) {
                    return true;
                }
            }
            parent = ((View) parent).getParent();
        }
        return false;
    }
}
