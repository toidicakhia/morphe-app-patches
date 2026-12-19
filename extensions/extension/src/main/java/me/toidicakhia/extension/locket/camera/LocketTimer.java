/*
 * Copyright (C) 2026 toidicakhia, RyuuseiAkira
 *
 * This file is part of morphe-app-patches.
 *
 * morphe-app-patches is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * morphe-app-patches is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with morphe-app-patches.  If not, see <https://www.gnu.org/licenses/>.
 */
// Camera self-timer: intercepts the main shutter when armed (3s / 5s / 10s),
// displays a viewfinder-centered cancellable countdown HUD with ring progress,
// and invokes the stock shutter callback directly when the countdown reaches zero.
package me.toidicakhia.extension.locket.camera;

import android.animation.ValueAnimator;
import android.annotation.TargetApi;
import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.LinkedHashSet;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

import me.toidicakhia.extension.locket.LocketFonts;
import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.debug.LocketLogger;
import me.toidicakhia.extension.locket.history.LocketHistoryBridge;
import me.toidicakhia.extension.locket.ui.LocketComposeBridge;
import me.toidicakhia.extension.locket.ui.LocketUiKit;

@SuppressWarnings("unused")
public final class LocketTimer {

    private static final String TAG = "LocketTimer";
    private static final Object STANDALONE_BADGE_TAG = new Object();
    private static final Object COUNTDOWN_TAG = new Object();

    static final int COLOR_SCRIM = 0x45000000;
    static final int COLOR_RING_TRACK = 0x33FFFFFF;
    static final int COLOR_RING_ARC = 0xFFFFB800;
    static final int COLOR_CANCEL_BG = 0xD9171717;
    static final int COLOR_CANCEL_STROKE = 0x3DFFFFFF;
    static final int COLOR_BADGE_BG = 0xB3000000;
    static final int COLOR_BADGE_GOLD = 0xFFFFB800;

    private static final float DIAL_SIZE_DP = 132f;
    private static final float RING_DIAMETER_DP = 118f;
    private static final float RING_STROKE_DP = 3f;
    private static final float CANCEL_PILL_HEIGHT_DP = 36f;
    private static final float CANCEL_GAP_DP = 14f;
    private static final float CANCEL_BOTTOM_INSET_DP = 16f;
    private static final float VIEWFINDER_TOP_CHROME_DP = 60f;
    private static final float VIEWFINDER_BOTTOM_CHROME_DP = 68f;
    private static final float FALLBACK_CENTER_Y_FRACTION = 0.42f;
    private static final long TICK_PULSE_MS = 180L;

    private static final class MainHandlerHolder {
        static final Handler INSTANCE = new Handler(Looper.getMainLooper());
    }

    static final class CountdownSession {
        private boolean running;
        private boolean cancelled;
        private int lastDisplayedSeconds = -1;

        synchronized boolean start() {
            if (running) {
                return false;
            }
            running = true;
            cancelled = false;
            lastDisplayedSeconds = -1;
            return true;
        }

        synchronized boolean cancel() {
            if (!running) {
                return false;
            }
            running = false;
            cancelled = true;
            lastDisplayedSeconds = -1;
            return true;
        }

        synchronized void complete() {
            running = false;
            cancelled = false;
            lastDisplayedSeconds = -1;
        }

        synchronized boolean isRunning() {
            return running;
        }

        synchronized boolean isCancelled() {
            return cancelled;
        }

        synchronized boolean shouldUpdateDisplayedSeconds(int seconds) {
            if (!running || seconds == lastDisplayedSeconds) {
                return false;
            }
            lastDisplayedSeconds = seconds;
            return true;
        }
    }

    private static final CountdownSession SESSION = new CountdownSession();
    private static final int[] SCRATCH_LOCATION = new int[2];
    private static final Object WRAPPER_LOCK = new Object();
    // Values are WeakReferences so proxy->delegate->key never pins rawShutter in memory.
    private static final WeakHashMap<Object, WeakReference<Object>> PHOTO_WRAPPERS = new WeakHashMap<>();
    private static final WeakHashMap<Object, WeakReference<Object>> VIDEO_WRAPPERS = new WeakHashMap<>();

    private static boolean lifecycleRegistered;
    private static volatile WeakReference<Activity> hostActivityRef = new WeakReference<>(null);
    private static volatile WeakReference<Activity> activeCountdownActivity = new WeakReference<>(null);
    private static volatile WeakReference<View> activeCountdownOverlay = new WeakReference<>(null);
    private static volatile WeakReference<ValueAnimator> activeRingAnimator = new WeakReference<>(null);
    private static volatile Runnable activeTickRunnable;

    private static volatile boolean kotlinUnitResolved;
    private static volatile Object cachedKotlinUnit;
    private static volatile boolean longPressTriggerResolved;
    private static volatile Object cachedLongPressTrigger;

    // Cached reflection handles for Lwm2 (CaptureUi: a=review, d=busy, m=recording, n=videoReview)
    private static volatile Class<?> cachedCaptureUiClass;
    private static volatile Field captureUiReviewField;
    private static volatile Field captureUiBusyField;
    private static volatile Field captureUiRecordingField;
    private static volatile Field captureUiVideoReviewField;

    private LocketTimer() {
    }

    public static boolean isCountdownRunning() {
        return SESSION.isRunning();
    }

    static int nextDurationSeconds(int currentSeconds) {
        if (currentSeconds == 3) {
            return 5;
        }
        if (currentSeconds == 5) {
            return 10;
        }
        return 3;
    }

    static int cycleBadgeDurationSeconds(int currentSeconds) {
        if (currentSeconds <= 0) {
            return 3;
        }
        if (currentSeconds == 3) {
            return 5;
        }
        if (currentSeconds == 5) {
            return 10;
        }
        return 0;
    }

    public static void apply(Activity activity) {
        if (!LocketUiKit.isActivityAlive(activity)
                || activity.getWindow() == null
                || !LocketSettings.CAMERA_TIMER_ENABLED.isApplied()) {
            return;
        }
        hostActivityRef = new WeakReference<>(activity);
        registerLifecycleCallbacks(activity);
        View decorView = activity.getWindow().getDecorView();
        if (!(decorView instanceof FrameLayout)) {
            return;
        }
        FrameLayout decor = (FrameLayout) decorView;
        decor.post(() -> {
            if (!LocketUiKit.isActivityAlive(activity)) {
                return;
            }
            if (LocketSettings.isViewfinderDrawerPatchApplied()) {
                // Native Compose bottom-start badge lives inside LocketViewfinderDrawer.
                removeStandaloneBadge(decor);
                LocketComposeBridge.notifyCameraChanged();
                return;
            }
            syncStandaloneFallbackBadge(activity, decor);
        });
    }

    /** Re-syncs timer state/visibility; called from Extra dialog and Viewfinder drawer. */
    public static void refresh(Activity activity) {
        if (!LocketSettings.CAMERA_TIMER_ENABLED.isActive()) {
            cancelCountdown(activity != null ? activity : resolveActiveActivity(), false);
        }
        LocketComposeBridge.notifyCameraChanged();
        if (!LocketUiKit.isActivityAlive(activity) || activity.getWindow() == null) {
            return;
        }
        hostActivityRef = new WeakReference<>(activity);
        View decor = activity.getWindow().getDecorView();
        if (!(decor instanceof FrameLayout)) {
            return;
        }
        FrameLayout decorFrame = (FrameLayout) decor;
        decorFrame.post(() -> {
            if (!LocketUiKit.isActivityAlive(activity)) {
                return;
            }
            if (LocketSettings.isViewfinderDrawerPatchApplied()) {
                removeStandaloneBadge(decorFrame);
            } else {
                syncStandaloneFallbackBadge(activity, decorFrame);
            }
        });
    }

    // -------------------------------------------------------------------------
    // Shutter Callback Interception (Lsm2;.a p2 photo & p5 video)
    // -------------------------------------------------------------------------

    /**
     * Wraps {@code Lsm2;.a}'s photo shutter {@code Function1} ({@code p2}) so tapping the main
     * shutter while the self-timer is armed runs a cancellable countdown before invoking the stock
     * capture callback. Caches wrappers weakly to preserve Compose reference equality.
     */
    public static Object wrapPhotoShutter(Object captureUi, Object rawShutter) {
        return wrapShutterInternal(captureUi, rawShutter, false);
    }

    /**
     * Wraps {@code Lsm2;.a}'s video shutter {@code Function1} ({@code p5}) so tap-to-record in
     * video mode respects the armed self-timer while never delaying active-recording stop or
     * hold-to-record long-press gestures.
     */
    public static Object wrapVideoShutter(Object captureUi, Object rawShutter) {
        return wrapShutterInternal(captureUi, rawShutter, true);
    }

    private static Object wrapShutterInternal(
            Object captureUi, Object rawShutter, boolean isVideoShutter) {
        if (rawShutter == null) {
            return null;
        }
        if (Proxy.isProxyClass(rawShutter.getClass())) {
            InvocationHandler existing = Proxy.getInvocationHandler(rawShutter);
            if (existing instanceof ShutterInvocationHandler) {
                ((ShutterInvocationHandler) existing).captureUiRef = new WeakReference<>(captureUi);
                return rawShutter;
            }
        }
        WeakHashMap<Object, WeakReference<Object>> cache =
                isVideoShutter ? VIDEO_WRAPPERS : PHOTO_WRAPPERS;
        synchronized (WRAPPER_LOCK) {
            WeakReference<Object> cachedRef = cache.get(rawShutter);
            Object cached = cachedRef != null ? cachedRef.get() : null;
            if (cached != null) {
                InvocationHandler existing = Proxy.getInvocationHandler(cached);
                if (existing instanceof ShutterInvocationHandler) {
                    ((ShutterInvocationHandler) existing).captureUiRef =
                            new WeakReference<>(captureUi);
                }
                return cached;
            }
            try {
                Class<?>[] interfaces = collectInterfaces(rawShutter.getClass());
                if (interfaces.length == 0) {
                    return rawShutter;
                }
                ShutterInvocationHandler handler =
                        new ShutterInvocationHandler(rawShutter, isVideoShutter, captureUi);
                Object proxy = Proxy.newProxyInstance(
                        rawShutter.getClass().getClassLoader(),
                        interfaces,
                        handler);
                cache.put(rawShutter, new WeakReference<>(proxy));
                return proxy;
            } catch (Throwable error) {
                LocketLogger.w(TAG, "Failed wrapping shutter callback", error);
                return rawShutter;
            }
        }
    }

    /**
     * Intercepts a direct shutter trigger (e.g. from {@link LocketCoverRail}) when the self-timer
     * is armed. Returns {@code true} if the countdown was started and will invoke
     * {@code captureAction} on completion, or {@code false} to proceed immediately.
     */
    public static boolean interceptShutterAction(
            Activity activity, boolean isVideo, Runnable captureAction) {
        if (captureAction == null) {
            return false;
        }
        Activity target = LocketUiKit.isActivityAlive(activity) ? activity : resolveActiveActivity();
        boolean timerActive = LocketSettings.CAMERA_TIMER_ENABLED.isActive();
        int seconds = LocketSettings.TIMER_SECONDS.get();
        if (!shouldInterceptShutter(
                timerActive,
                seconds,
                SESSION.isRunning(),
                isVideo,
                LocketCameraControls.isReviewScreen(),
                false,
                LocketUiKit.isActivityAlive(target))) {
            return false;
        }
        startCountdown(target, captureAction);
        return true;
    }

    static boolean shouldInterceptShutter(
            boolean timerActive,
            int timerSeconds,
            boolean countdownRunning,
            boolean isVideoShutter,
            boolean reviewOrBusyOrRecording,
            boolean isLongPressTrigger,
            boolean hasLiveActivity) {
        if (!timerActive || timerSeconds <= 0 || countdownRunning || reviewOrBusyOrRecording
                || !hasLiveActivity) {
            return false;
        }
        if (isVideoShutter && isLongPressTrigger) {
            return false;
        }
        return true;
    }

    static boolean isCaptureBlocked(Object captureUi) {
        if (LocketCameraControls.isReviewScreen()) {
            return true;
        }
        if (captureUi == null) {
            return false;
        }
        try {
            Class<?> cls = captureUi.getClass();
            if (cls != cachedCaptureUiClass) {
                captureUiReviewField = findBooleanField(cls, "a");
                captureUiBusyField = findBooleanField(cls, "d");
                captureUiRecordingField = findBooleanField(cls, "m");
                captureUiVideoReviewField = findBooleanField(cls, "n");
                cachedCaptureUiClass = cls;
            }
            return readBooleanField(captureUiReviewField, captureUi)
                    || readBooleanField(captureUiBusyField, captureUi)
                    || readBooleanField(captureUiRecordingField, captureUi)
                    || readBooleanField(captureUiVideoReviewField, captureUi);
        } catch (Throwable ignored) {
            return false;
        }
    }

    static boolean isLongPressTrigger(Object triggerArg) {
        if (triggerArg == null) {
            return false;
        }
        Object longPress = resolveLongPressTrigger();
        if (longPress != null && triggerArg == longPress) {
            return true;
        }
        if (triggerArg instanceof Enum) {
            String enumName = ((Enum<?>) triggerArg).name();
            if (enumName != null && enumName.contains("LONG_PRESS")) {
                return true;
            }
        }
        String text = triggerArg.toString();
        return text != null && text.contains("LONG_PRESS");
    }

    private static Object resolveLongPressTrigger() {
        if (longPressTriggerResolved) {
            return cachedLongPressTrigger;
        }
        Object resolved = null;
        try {
            resolved = Class.forName("vm2").getField("d").get(null);
        } catch (Throwable ignored) {
        }
        cachedLongPressTrigger = resolved;
        longPressTriggerResolved = true;
        return resolved;
    }

    private static final class ShutterInvocationHandler implements InvocationHandler {
        final Object delegate;
        final boolean isVideoShutter;
        volatile WeakReference<Object> captureUiRef;

        ShutterInvocationHandler(Object delegate, boolean isVideoShutter, Object captureUi) {
            this.delegate = delegate;
            this.isVideoShutter = isVideoShutter;
            this.captureUiRef = new WeakReference<>(captureUi);
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            String name = method.getName();
            if (method.getDeclaringClass() == Object.class) {
                if ("equals".equals(name)) {
                    return proxy == (args != null && args.length > 0 ? args[0] : null);
                }
                if ("hashCode".equals(name)) {
                    return System.identityHashCode(proxy);
                }
                if ("toString".equals(name)) {
                    return isVideoShutter
                            ? "LocketTimerVideoShutterProxy"
                            : "LocketTimerPhotoShutterProxy";
                }
            }
            if ("invoke".equals(name) && args != null && args.length == 1) {
                Object triggerArg = args[0];
                if (SESSION.isRunning()) {
                    // Swallow duplicate shutter presses while a countdown is already running.
                    return resolveKotlinUnit();
                }
                Object captureUi = captureUiRef.get();
                Activity activity = resolveActiveActivity();
                boolean blocked = isCaptureBlocked(captureUi);
                boolean longPress = isLongPressTrigger(triggerArg);
                boolean timerActive = LocketSettings.CAMERA_TIMER_ENABLED.isActive();
                int seconds = LocketSettings.TIMER_SECONDS.get();
                if (shouldInterceptShutter(
                        timerActive,
                        seconds,
                        false,
                        isVideoShutter,
                        blocked,
                        longPress,
                        LocketUiKit.isActivityAlive(activity))) {
                    startCountdown(activity, () -> invokeDelegateSafely(delegate, method, triggerArg));
                    return resolveKotlinUnit();
                }
            }
            try {
                return method.invoke(delegate, args);
            } catch (InvocationTargetException error) {
                throw error.getTargetException();
            }
        }
    }

    private static void invokeDelegateSafely(Object delegate, Method method, Object arg) {
        if (delegate == null || method == null) {
            return;
        }
        try {
            method.setAccessible(true);
            method.invoke(delegate, arg);
            LocketLogger.d(TAG, "Timer completed; stock shutter callback invoked");
        } catch (Throwable error) {
            LocketLogger.w(TAG, "Timer stock shutter callback failed", error);
        }
    }

    private static Class<?>[] collectInterfaces(Class<?> type) {
        LinkedHashSet<Class<?>> collected = new LinkedHashSet<>();
        for (Class<?> current = type; current != null && current != Object.class;
             current = current.getSuperclass()) {
            for (Class<?> iface : current.getInterfaces()) {
                collected.add(iface);
            }
        }
        return collected.toArray(new Class<?>[0]);
    }

    static Object resolveKotlinUnit() {
        if (kotlinUnitResolved) {
            return cachedKotlinUnit;
        }
        Object resolved = null;
        try {
            Class<?> unitClass = Class.forName("kotlin.Unit");
            for (String fieldName : new String[]{"a", "INSTANCE"}) {
                try {
                    Field f = unitClass.getDeclaredField(fieldName);
                    if (Modifier.isStatic(f.getModifiers())
                            && unitClass.isAssignableFrom(f.getType())) {
                        f.setAccessible(true);
                        resolved = f.get(null);
                        if (resolved != null) {
                            break;
                        }
                    }
                } catch (NoSuchFieldException ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
        cachedKotlinUnit = resolved;
        kotlinUnitResolved = true;
        return resolved;
    }

    private static Field findBooleanField(Class<?> cls, String name) {
        try {
            Field f = cls.getDeclaredField(name);
            if (f.getType() == boolean.class) {
                f.setAccessible(true);
                return f;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static boolean readBooleanField(Field f, Object target) {
        if (f == null || target == null) {
            return false;
        }
        try {
            return f.getBoolean(target);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static Activity resolveActiveActivity() {
        Activity tracked = LocketComposeBridge.getTrackedActivity();
        if (LocketUiKit.isActivityAlive(tracked)) {
            return tracked;
        }
        Activity local = hostActivityRef.get();
        return LocketUiKit.isActivityAlive(local) ? local : null;
    }

    // -------------------------------------------------------------------------
    // Activity Lifecycle Cleanup
    // -------------------------------------------------------------------------

    private static void registerLifecycleCallbacks(Activity activity) {
        Application app = activity.getApplication();
        if (app == null) {
            return;
        }
        synchronized (LocketTimer.class) {
            if (lifecycleRegistered) {
                return;
            }
            lifecycleRegistered = true;
        }
        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override
            public void onActivityResumed(Activity a) {
                if (LocketUiKit.isActivityAlive(a)) {
                    hostActivityRef = new WeakReference<>(a);
                }
            }

            @Override
            public void onActivityPaused(Activity a) {
                if (a != null && a == activeCountdownActivity.get()) {
                    cancelCountdown(a, false);
                }
            }

            @Override
            public void onActivityStopped(Activity a) {
                if (a != null && a == activeCountdownActivity.get()) {
                    cancelCountdown(a, false);
                }
            }

            @Override
            public void onActivityDestroyed(Activity a) {
                if (a != null && a == activeCountdownActivity.get()) {
                    cancelCountdown(a, false);
                }
                if (a != null && a == hostActivityRef.get()) {
                    hostActivityRef.clear();
                }
            }

            @Override
            public void onActivityCreated(Activity a, Bundle b) {
            }

            @Override
            public void onActivityStarted(Activity a) {
            }

            @Override
            public void onActivitySaveInstanceState(Activity a, Bundle b) {
            }
        });
    }

    // -------------------------------------------------------------------------
    // Standalone Fallback Badge (ONLY when Viewfinder Drawer patch is absent)
    // -------------------------------------------------------------------------

    private static void removeStandaloneBadge(ViewGroup root) {
        if (root == null) {
            return;
        }
        View existing = root.findViewWithTag(STANDALONE_BADGE_TAG);
        if (existing != null && existing.getParent() instanceof ViewGroup) {
            ((ViewGroup) existing.getParent()).removeView(existing);
        }
    }

    private static void syncStandaloneFallbackBadge(Activity activity, FrameLayout decor) {
        if (!LocketSettings.CAMERA_TIMER_ENABLED.isActive()) {
            removeStandaloneBadge(decor);
            return;
        }
        View badge = decor.findViewWithTag(STANDALONE_BADGE_TAG);
        if (badge == null) {
            badge = createStandaloneBadge(activity, decor);
            float density = activity.getResources().getDisplayMetrics().density;
            int touchPx = LocketUiKit.dp(density, LocketUiKit.TOUCH_TARGET_DP);
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    touchPx,
                    Gravity.START | Gravity.TOP);
            ViewTreeObserver.OnGlobalLayoutListener layoutListener =
                    () -> syncStandaloneBadgeLayout(decor);
            badge.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                private ViewTreeObserver observedTree;

                @Override
                public void onViewAttachedToWindow(View v) {
                    ViewTreeObserver vto = decor.getViewTreeObserver();
                    if (vto != null && vto.isAlive()) {
                        vto.addOnGlobalLayoutListener(layoutListener);
                        observedTree = vto;
                    }
                }

                @Override
                public void onViewDetachedFromWindow(View v) {
                    ViewTreeObserver vto = observedTree != null && observedTree.isAlive()
                            ? observedTree : decor.getViewTreeObserver();
                    if (vto != null && vto.isAlive()) {
                        vto.removeOnGlobalLayoutListener(layoutListener);
                    }
                    observedTree = null;
                }
            });
            decor.addView(badge, params);
        }
        syncStandaloneBadgeLayout(decor);
    }

    private static void syncStandaloneBadgeLayout(ViewGroup decor) {
        View badge = decor.findViewWithTag(STANDALONE_BADGE_TAG);
        if (badge == null) {
            return;
        }
        boolean timerActive = LocketSettings.CAMERA_TIMER_ENABLED.isActive();
        boolean controlsVisible = LocketCameraControls.isControlsVisible();
        boolean reviewScreen = LocketCameraControls.isReviewScreen();
        boolean historyActive = LocketHistoryBridge.isHistoryScreenActive();
        boolean running = SESSION.isRunning();
        Rect preview = (timerActive && controlsVisible && !reviewScreen && !historyActive && !running)
                ? LocketCameraControls.findPreviewRect(decor, badge)
                : null;
        int want = desiredStandaloneBadgeVisibility(
                timerActive, controlsVisible, reviewScreen, historyActive, running, preview != null);
        if (badge.getVisibility() != want) {
            badge.setVisibility(want);
        }
        if (want != View.VISIBLE || preview == null) {
            return;
        }
        if (badge.getLayoutParams() instanceof FrameLayout.LayoutParams) {
            float density = badge.getResources().getDisplayMetrics().density;
            boolean filmButtonVisible = LocketSettings.CAMERA_FILM_STYLE.isApplied()
                    && LocketSettings.FILM_BUTTON_ENABLED.get();
            float previewHeightDp = preview.height() / Math.max(1f, density);
            float startDp = LocketViewfinderDrawer.computeTimerBadgeStartDp(
                    previewHeightDp, filmButtonVisible);
            float bottomDp = LocketViewfinderDrawer.computeTimerBadgeHitBottomDp(previewHeightDp);
            int startInsetPx = LocketUiKit.dp(density, startDp);
            int bottomInsetPx = LocketUiKit.dp(density, bottomDp);
            int heightPx = LocketUiKit.dp(density, LocketUiKit.TOUCH_TARGET_DP);

            FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) badge.getLayoutParams();
            decor.getLocationInWindow(SCRATCH_LOCATION);
            boolean rtl = decor.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
            int startMargin = computeStartMargin(
                    decor.getWidth(), SCRATCH_LOCATION[0], preview.left, preview.right,
                    startInsetPx, rtl);
            int topMargin = preview.bottom - SCRATCH_LOCATION[1] - bottomInsetPx - heightPx;
            int expectedGravity = Gravity.START | Gravity.TOP;
            if (shouldUpdateButtonLayoutParams(
                    want, params.gravity, expectedGravity,
                    params.getMarginStart(), params.topMargin, startMargin, topMargin)) {
                params.gravity = expectedGravity;
                params.setMarginStart(startMargin);
                params.topMargin = topMargin;
                params.setMarginEnd(0);
                params.bottomMargin = 0;
                badge.setLayoutParams(params);
            }
        }
        if (badge instanceof TextView) {
            int seconds = LocketSettings.TIMER_SECONDS.get();
            String label = seconds + "s";
            TextView tv = (TextView) badge;
            if (shouldUpdateLabel(want, tv.getText(), label)) {
                tv.setText(label);
                tv.setContentDescription(
                        "Self-timer " + seconds
                                + " seconds active. Tap to change duration, long-press to turn off");
            }
        }
    }

    private static TextView createStandaloneBadge(Activity activity, FrameLayout decor) {
        float density = activity.getResources().getDisplayMetrics().density;
        int touchPx = LocketUiKit.dp(density, LocketUiKit.TOUCH_TARGET_DP);
        int vInset = LocketUiKit.dp(density, 7);
        int radius = LocketUiKit.dp(density, 17);
        int strokePx = Math.max(1, LocketUiKit.dp(density, 1.15f));

        TextView badge = new TextView(activity);
        badge.setTag(STANDALONE_BADGE_TAG);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        badge.setTypeface(LocketFonts.brandBold(activity));
        badge.setTextColor(COLOR_BADGE_GOLD);
        badge.setGravity(Gravity.CENTER);
        badge.setSingleLine(true);
        badge.setMinimumWidth(touchPx);
        badge.setMinimumHeight(touchPx);
        badge.setClickable(true);
        badge.setFocusable(true);
        LocketUiKit.setButtonRole(badge);

        GradientDrawable shape = LocketUiKit.roundedRect(
                COLOR_BADGE_BG, radius, strokePx, COLOR_BADGE_GOLD);
        Drawable insetShape = new InsetDrawable(shape, 0, vInset, 0, vInset);
        Drawable mask = new InsetDrawable(
                LocketUiKit.roundedRect(0xFFFFFFFF, radius), 0, vInset, 0, vInset);
        badge.setBackground(new RippleDrawable(
                ColorStateList.valueOf(LocketUiKit.COLOR_RIPPLE), insetShape, mask));

        StopwatchDrawable icon = new StopwatchDrawable(density, COLOR_BADGE_GOLD);
        int iconSize = LocketUiKit.dp(density, 14);
        icon.setBounds(0, 0, iconSize, iconSize);
        badge.setCompoundDrawablesRelative(icon, null, null, null);
        badge.setCompoundDrawablePadding(LocketUiKit.dp(density, 4));
        badge.setPaddingRelative(
                LocketUiKit.dp(density, 10), vInset, LocketUiKit.dp(density, 10), vInset);

        int seconds = LocketSettings.TIMER_SECONDS.get();
        badge.setText(seconds + "s");
        badge.setContentDescription(
                "Self-timer " + seconds
                        + " seconds active. Tap to change duration, long-press to turn off");

        badge.setOnClickListener(view -> {
            int next = cycleBadgeDurationSeconds(LocketSettings.TIMER_SECONDS.get());
            performSafeHaptic(view, HapticFeedbackConstants.KEYBOARD_TAP);
            if (next <= 0) {
                LocketSettings.CAMERA_TIMER_ENABLED.set(activity, false);
                cancelCountdown(activity, false);
                removeStandaloneBadge(decor);
            } else {
                LocketSettings.TIMER_SECONDS.set(activity, next);
                syncStandaloneBadgeLayout(decor);
            }
            LocketComposeBridge.notifyCameraChanged();
        });
        badge.setOnLongClickListener(view -> {
            performSafeHaptic(view, HapticFeedbackConstants.LONG_PRESS);
            LocketSettings.CAMERA_TIMER_ENABLED.set(activity, false);
            cancelCountdown(activity, false);
            removeStandaloneBadge(decor);
            LocketComposeBridge.notifyCameraChanged();
            return true;
        });
        return badge;
    }

    static int desiredButtonVisibility(boolean timerActive, boolean hasPreview) {
        return timerActive && hasPreview ? View.VISIBLE : View.GONE;
    }

    static int desiredStandaloneBadgeVisibility(
            boolean timerActive,
            boolean controlsVisible,
            boolean reviewScreen,
            boolean historyActive,
            boolean countdownRunning,
            boolean hasPreview) {
        return timerActive && controlsVisible && !reviewScreen && !historyActive
                && !countdownRunning && hasPreview
                ? View.VISIBLE
                : View.GONE;
    }

    static boolean shouldUpdateButtonLayoutParams(
            int desiredVisibility,
            int currentGravity,
            int expectedGravity,
            int currentMargin,
            int currentTopMargin,
            int targetMargin,
            int targetTopMargin) {
        if (desiredVisibility != View.VISIBLE) {
            return false;
        }
        return currentGravity != expectedGravity
                || currentMargin != targetMargin
                || currentTopMargin != targetTopMargin;
    }

    static boolean shouldUpdateLabel(
            int desiredVisibility, CharSequence currentText, String targetLabel) {
        if (desiredVisibility != View.VISIBLE || targetLabel == null) {
            return false;
        }
        return currentText == null || !targetLabel.contentEquals(currentText);
    }

    static int computeRightMargin(int decorWidth, int decorLocX, int previewRight, int margin) {
        return Math.max(0, decorWidth - (previewRight - decorLocX) + margin);
    }

    static int computeEndMargin(
            int decorWidth, int decorLocX, int previewLeft, int previewRight, int margin, boolean rtl) {
        if (rtl) {
            return Math.max(0, (previewLeft - decorLocX) + margin);
        }
        return computeRightMargin(decorWidth, decorLocX, previewRight, margin);
    }

    static int computeStartMargin(
            int decorWidth, int decorLocX, int previewLeft, int previewRight, int margin, boolean rtl) {
        if (rtl) {
            return computeRightMargin(decorWidth, decorLocX, previewRight, margin);
        }
        return Math.max(0, (previewLeft - decorLocX) + margin);
    }

    // -------------------------------------------------------------------------
    // Viewfinder-Centered Countdown HUD
    // -------------------------------------------------------------------------

    static int computeCountdownCenterY(
            int decorHeight, int decorLocY, boolean hasPreview, int previewTop, int previewBottom) {
        if (hasPreview && previewBottom > previewTop) {
            return (previewTop - decorLocY) + (previewBottom - previewTop) / 2;
        }
        return Math.round(decorHeight * FALLBACK_CENTER_Y_FRACTION);
    }

    static int computeCountdownCenterX(
            int decorWidth, int decorLocX, boolean hasPreview, int previewLeft, int previewRight) {
        if (hasPreview && previewRight > previewLeft) {
            return (previewLeft - decorLocX) + (previewRight - previewLeft) / 2;
        }
        return decorWidth / 2;
    }

    static int computeDialTopY(
            int decorHeight,
            int decorLocY,
            int centerY,
            int dialSizePx,
            boolean hasPreview,
            int previewTop,
            int previewBottom,
            int topChromeReservePx,
            int bottomChromeReservePx,
            int cancelTouchHeightPx,
            int cancelGapPx) {
        int idealTop = centerY - dialSizePx / 2;
        if (hasPreview && previewBottom > previewTop) {
            int safeBottom = (previewBottom - decorLocY) - bottomChromeReservePx;
            int maxDialTopForCancel = safeBottom - cancelTouchHeightPx - cancelGapPx - dialSizePx;
            int minDialTop = (previewTop - decorLocY) + topChromeReservePx;
            if (idealTop > maxDialTopForCancel && maxDialTopForCancel >= minDialTop) {
                idealTop = maxDialTopForCancel;
            }
        }
        return Math.max(0, Math.min(Math.max(0, decorHeight - dialSizePx), idealTop));
    }

    static int computeCancelPillTopY(
            int decorHeight,
            int decorLocY,
            boolean hasPreview,
            int previewTop,
            int previewBottom,
            int dialBottomY,
            int touchHeightPx,
            int bottomInsetPx,
            int minGapPx) {
        // Anchor directly below the countdown dial so the pill sits in the open lower-middle
        // viewfinder space, well above Locket's bottom-center Photo/Video mode switcher.
        int desiredTop = dialBottomY + minGapPx;
        int maxTop = Math.max(0, decorHeight - touchHeightPx - bottomInsetPx);
        return Math.max(0, Math.min(maxTop, desiredTop));
    }

    static long computeNextTickDelayMs(long remainingMs) {
        if (remainingMs <= 0L) {
            return 0L;
        }
        long mod = remainingMs % 1000L;
        long toNextBoundary = mod == 0L ? 1000L : mod;
        return Math.min(remainingMs, toNextBoundary);
    }

    static void startCountdown(Activity activity) {
        startCountdown(activity, null);
    }

    static void startCountdown(Activity activity, Runnable onComplete) {
        if (!LocketUiKit.isActivityAlive(activity) || activity.getWindow() == null) {
            return;
        }
        View decorView = activity.getWindow().getDecorView();
        if (!(decorView instanceof FrameLayout)) {
            return;
        }
        if (!SESSION.start()) {
            return;
        }
        final int seconds = Math.max(1, LocketSettings.TIMER_SECONDS.get());
        final long totalMs = seconds * 1000L;
        final FrameLayout decor = (FrameLayout) decorView;
        final float density = activity.getResources().getDisplayMetrics().density;
        final boolean animationsEnabled = LocketUiKit.areAnimationsEnabled();

        Rect preview = LocketCameraControls.findPreviewRect(decor, null);
        boolean hasPreview = preview != null && !preview.isEmpty();
        int previewLeft = hasPreview ? preview.left : 0;
        int previewTop = hasPreview ? preview.top : 0;
        int previewRight = hasPreview ? preview.right : 0;
        int previewBottom = hasPreview ? preview.bottom : 0;
        decor.getLocationInWindow(SCRATCH_LOCATION);
        int decorW = Math.max(1, decor.getWidth());
        int decorH = Math.max(1, decor.getHeight());
        int centerX = computeCountdownCenterX(
                decorW, SCRATCH_LOCATION[0], hasPreview, previewLeft, previewRight);
        int centerY = computeCountdownCenterY(
                decorH, SCRATCH_LOCATION[1], hasPreview, previewTop, previewBottom);

        CountdownOverlayLayout overlay = new CountdownOverlayLayout(activity, () -> cancelCountdown(activity, false));
        overlay.setTag(COUNTDOWN_TAG);
        overlay.setBackgroundColor(COLOR_SCRIM);
        overlay.setClickable(true);
        overlay.setFocusable(true);
        overlay.setFocusableInTouchMode(true);
        overlay.setContentDescription("Self-timer countdown active. Tap anywhere or press Back to cancel");
        overlay.setOnClickListener(v -> cancelCountdown(activity, false));

        int dialSizePx = LocketUiKit.dp(density, DIAL_SIZE_DP);
        FrameLayout dialContainer = new FrameLayout(activity);
        CountdownRingView ringView = new CountdownRingView(activity, density);
        dialContainer.addView(ringView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        TextView display = new TextView(activity);
        display.setTextSize(TypedValue.COMPLEX_UNIT_SP, seconds >= 10 ? 54f : 64f);
        display.setTypeface(LocketFonts.brandBold(activity));
        display.setTextColor(LocketUiKit.COLOR_TEXT_PRIMARY);
        display.setGravity(Gravity.CENTER);
        display.setShadowLayer(LocketUiKit.dp(density, 10), 0f, LocketUiKit.dp(density, 3), 0x99000000);
        display.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        dialContainer.addView(display, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));

        int touchPx = LocketUiKit.dp(density, LocketUiKit.TOUCH_TARGET_DP);
        int cancelGapPx = LocketUiKit.dp(density, CANCEL_GAP_DP);
        int topChromeReservePx = LocketUiKit.dp(density, VIEWFINDER_TOP_CHROME_DP);
        int bottomChromeReservePx = LocketUiKit.dp(density, VIEWFINDER_BOTTOM_CHROME_DP);

        int dialLeft = Math.max(0, Math.min(decorW - dialSizePx, centerX - dialSizePx / 2));
        int dialTop = computeDialTopY(
                decorH, SCRATCH_LOCATION[1], centerY, dialSizePx,
                hasPreview, previewTop, previewBottom,
                topChromeReservePx, bottomChromeReservePx, touchPx, cancelGapPx);
        FrameLayout.LayoutParams dialLp = new FrameLayout.LayoutParams(
                dialSizePx, dialSizePx, Gravity.LEFT | Gravity.TOP);
        dialLp.leftMargin = dialLeft;
        dialLp.topMargin = dialTop;
        overlay.addView(dialContainer, dialLp);

        LinearLayout cancelPill = createCancelPill(activity, density, touchPx);
        cancelPill.setOnClickListener(v -> cancelCountdown(activity, false));

        int cancelBottomInset = LocketUiKit.dp(density, CANCEL_BOTTOM_INSET_DP);
        int cancelTop = computeCancelPillTopY(
                decorH, SCRATCH_LOCATION[1], hasPreview, previewTop, previewBottom,
                dialTop + dialSizePx, touchPx, cancelBottomInset, cancelGapPx);
        FrameLayout.LayoutParams cancelLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                touchPx,
                Gravity.CENTER_HORIZONTAL | Gravity.TOP);
        cancelLp.topMargin = cancelTop;
        overlay.addView(cancelPill, cancelLp);

        overlay.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                v.requestFocus();
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                if (SESSION.isRunning() && activeCountdownOverlay.get() == v) {
                    cancelCountdown(activity, false);
                }
            }
        });

        activeCountdownActivity = new WeakReference<>(activity);
        activeCountdownOverlay = new WeakReference<>(overlay);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            overlay.setBackUnregister(PredictiveBackCompat.register(
                    activity, () -> cancelCountdown(activity, false)));
        }
        decor.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        overlay.requestFocus();

        // Hide bottom-start badge while countdown HUD is active.
        LocketComposeBridge.notifyCameraChanged();
        if (!LocketSettings.isViewfinderDrawerPatchApplied()) {
            syncStandaloneBadgeLayout(decor);
        }

        if (animationsEnabled) {
            ValueAnimator ringAnim = ValueAnimator.ofFloat(1f, 0f);
            ringAnim.setDuration(totalMs);
            ringAnim.setInterpolator(new LinearInterpolator());
            ringAnim.addUpdateListener(anim -> ringView.setProgress((Float) anim.getAnimatedValue()));
            activeRingAnimator = new WeakReference<>(ringAnim);
            ringAnim.start();
        } else {
            ringView.setProgress(1f);
        }

        final long deadline = SystemClock.uptimeMillis() + totalMs;
        Runnable tick = new Runnable() {
            @Override
            public void run() {
                if (!SESSION.isRunning() || activeTickRunnable != this) {
                    return;
                }
                if (!LocketUiKit.isActivityAlive(activity) || !overlay.isAttachedToWindow()) {
                    cancelCountdown(activity, false);
                    return;
                }
                long remaining = deadline - SystemClock.uptimeMillis();
                if (remaining <= 0L) {
                    activeTickRunnable = null;
                    cancelRingAnimator();
                    SESSION.complete();
                    removeOverlay(overlay);
                    activeCountdownActivity.clear();
                    activeCountdownOverlay.clear();
                    LocketComposeBridge.notifyCameraChanged();
                    if (!LocketSettings.isViewfinderDrawerPatchApplied()) {
                        syncStandaloneBadgeLayout(decor);
                    }
                    if (onComplete != null) {
                        onComplete.run();
                    } else {
                        dispatchShutterTap(activity);
                    }
                    return;
                }
                int secsLeft = (int) ((remaining + 999L) / 1000L);
                if (SESSION.shouldUpdateDisplayedSeconds(secsLeft)) {
                    display.setTextSize(TypedValue.COMPLEX_UNIT_SP, secsLeft >= 10 ? 54f : 64f);
                    display.setText(String.valueOf(secsLeft));
                    display.setContentDescription(secsLeft + (secsLeft == 1 ? " second" : " seconds"));
                    performSafeHaptic(overlay, HapticFeedbackConstants.CLOCK_TICK);
                    if (animationsEnabled) {
                        display.animate().cancel();
                        display.setScaleX(1.12f);
                        display.setScaleY(1.12f);
                        display.animate()
                                .scaleX(1f)
                                .scaleY(1f)
                                .setDuration(TICK_PULSE_MS)
                                .setInterpolator(new DecelerateInterpolator())
                                .start();
                    } else {
                        ringView.setProgress(Math.max(0f, Math.min(1f, (float) secsLeft / seconds)));
                    }
                }
                long delay = Math.max(16L, computeNextTickDelayMs(remaining));
                MainHandlerHolder.INSTANCE.postDelayed(this, delay);
            }
        };
        activeTickRunnable = tick;
        tick.run();
    }

    private static LinearLayout createCancelPill(Activity activity, float density, int touchPx) {
        int vInset = Math.max(0, (touchPx - LocketUiKit.dp(density, CANCEL_PILL_HEIGHT_DP)) / 2);
        int radius = LocketUiKit.dp(density, CANCEL_PILL_HEIGHT_DP * 0.5f);
        int strokePx = Math.max(1, LocketUiKit.dp(density, 1));

        LinearLayout pill = new LinearLayout(activity);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER);
        pill.setClickable(true);
        pill.setFocusable(true);
        pill.setMinimumWidth(touchPx);
        pill.setMinimumHeight(touchPx);
        pill.setContentDescription("Cancel self-timer countdown");
        LocketUiKit.setButtonRole(pill);

        GradientDrawable shape = LocketUiKit.roundedRect(
                COLOR_CANCEL_BG, radius, strokePx, COLOR_CANCEL_STROKE);
        Drawable insetShape = new InsetDrawable(shape, 0, vInset, 0, vInset);
        Drawable mask = new InsetDrawable(
                LocketUiKit.roundedRect(0xFFFFFFFF, radius), 0, vInset, 0, vInset);
        pill.setBackground(new RippleDrawable(
                ColorStateList.valueOf(LocketUiKit.COLOR_RIPPLE), insetShape, mask));
        pill.setPaddingRelative(
                LocketUiKit.dp(density, 16), vInset, LocketUiKit.dp(density, 16), vInset);

        int iconSize = LocketUiKit.dp(density, 14);
        ImageView closeIcon = new ImageView(activity);
        closeIcon.setImageDrawable(
                LocketUiKit.closeDrawable(activity, LocketUiKit.COLOR_TEXT_PRIMARY, iconSize));
        closeIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSize, iconSize);
        iconLp.setMarginEnd(LocketUiKit.dp(density, 6));
        pill.addView(closeIcon, iconLp);

        TextView label = new TextView(activity);
        label.setText("Cancel");
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        label.setTypeface(LocketFonts.brandSemiBold(activity));
        label.setTextColor(LocketUiKit.COLOR_TEXT_PRIMARY);
        label.setSingleLine(true);
        label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        pill.addView(label, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return pill;
    }

    static void cancelCountdown(Activity activity, boolean announce) {
        Runnable pending = activeTickRunnable;
        activeTickRunnable = null;
        if (pending != null) {
            MainHandlerHolder.INSTANCE.removeCallbacks(pending);
        }
        cancelRingAnimator();
        boolean wasRunning = SESSION.cancel();
        View overlay = activeCountdownOverlay.get();
        activeCountdownOverlay.clear();
        activeCountdownActivity.clear();
        removeOverlay(overlay);
        if (activity != null && activity.getWindow() != null) {
            View decor = activity.getWindow().getDecorView();
            if (decor instanceof ViewGroup) {
                View stray = decor.findViewWithTag(COUNTDOWN_TAG);
                removeOverlay(stray);
                if (!LocketSettings.isViewfinderDrawerPatchApplied()) {
                    syncStandaloneBadgeLayout((ViewGroup) decor);
                }
            }
        }
        LocketComposeBridge.notifyCameraChanged();
        if (wasRunning) {
            LocketLogger.d(TAG, "Countdown cancelled");
        }
    }

    private static void cancelRingAnimator() {
        ValueAnimator anim = activeRingAnimator.get();
        activeRingAnimator.clear();
        if (anim != null) {
            try {
                anim.cancel();
            } catch (RuntimeException ignored) {
            }
        }
    }

    private static void removeOverlay(View overlay) {
        if (overlay instanceof CountdownOverlayLayout) {
            ((CountdownOverlayLayout) overlay).unregisterBack();
        }
        if (overlay != null && overlay.getParent() instanceof ViewGroup) {
            ((ViewGroup) overlay.getParent()).removeView(overlay);
        }
    }

    private static void performSafeHaptic(View view, int feedbackConstant) {
        if (view == null || LocketSettings.DISABLE_HAPTICS.isActive()) {
            return;
        }
        try {
            view.performHapticFeedback(feedbackConstant);
        } catch (RuntimeException ignored) {
        }
    }

    // -------------------------------------------------------------------------
    // Custom Views & Vector Drawables (Zero-Alloc Draw Paths)
    // -------------------------------------------------------------------------

    private static final class CountdownOverlayLayout extends FrameLayout {
        private final Runnable onBackCancel;
        private Runnable backUnregister;

        CountdownOverlayLayout(Context context, Runnable onBackCancel) {
            super(context);
            this.onBackCancel = onBackCancel;
        }

        void setBackUnregister(Runnable unregister) {
            this.backUnregister = unregister;
        }

        void unregisterBack() {
            Runnable action = backUnregister;
            backUnregister = null;
            if (action != null) {
                action.run();
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            unregisterBack();
            super.onDetachedFromWindow();
        }

        @Override
        public boolean dispatchKeyEvent(KeyEvent event) {
            if (event != null && event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
                if (event.getAction() == KeyEvent.ACTION_UP && onBackCancel != null) {
                    onBackCancel.run();
                }
                return true;
            }
            return super.dispatchKeyEvent(event);
        }
    }

    @TargetApi(Build.VERSION_CODES.TIRAMISU)
    private static final class PredictiveBackCompat {
        static Runnable register(Activity activity, Runnable onBack) {
            if (activity == null || onBack == null) {
                return null;
            }
            try {
                OnBackInvokedDispatcher dispatcher = activity.getOnBackInvokedDispatcher();
                if (dispatcher == null) {
                    return null;
                }
                OnBackInvokedCallback callback = onBack::run;
                dispatcher.registerOnBackInvokedCallback(
                        OnBackInvokedDispatcher.PRIORITY_OVERLAY, callback);
                final WeakReference<OnBackInvokedDispatcher> dispatcherRef =
                        new WeakReference<>(dispatcher);
                final AtomicBoolean unregistered = new AtomicBoolean(false);
                return () -> {
                    if (unregistered.compareAndSet(false, true)) {
                        OnBackInvokedDispatcher d = dispatcherRef.get();
                        if (d != null) {
                            try {
                                d.unregisterOnBackInvokedCallback(callback);
                            } catch (RuntimeException ignored) {
                            }
                        }
                    }
                };
            } catch (Throwable ignored) {
                return null;
            }
        }
    }

    private static final class CountdownRingView extends View {
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF arcBounds = new RectF();
        private final float ringDiameterPx;
        private float progress = 1f;

        CountdownRingView(Context context, float density) {
            super(context);
            float strokePx = Math.max(2f, RING_STROKE_DP * density);
            ringDiameterPx = RING_DIAMETER_DP * density;

            trackPaint.setStyle(Paint.Style.STROKE);
            trackPaint.setStrokeWidth(strokePx);
            trackPaint.setColor(COLOR_RING_TRACK);

            arcPaint.setStyle(Paint.Style.STROKE);
            arcPaint.setStrokeCap(Paint.Cap.ROUND);
            arcPaint.setStrokeWidth(strokePx);
            arcPaint.setColor(COLOR_RING_ARC);
        }

        void setProgress(float fraction) {
            float clamped = Math.max(0f, Math.min(1f, fraction));
            if (Math.abs(clamped - progress) > 0.001f) {
                progress = clamped;
                invalidate();
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float cx = getWidth() * 0.5f;
            float cy = getHeight() * 0.5f;
            float r = Math.min(ringDiameterPx, Math.min(getWidth(), getHeight()) - arcPaint.getStrokeWidth()) * 0.5f;
            if (r <= 0f) {
                return;
            }
            arcBounds.set(cx - r, cy - r, cx + r, cy + r);
            canvas.drawCircle(cx, cy, r, trackPaint);
            if (progress > 0f) {
                canvas.drawArc(arcBounds, -90f, 360f * progress, false, arcPaint);
            }
        }
    }

    private static final class StopwatchDrawable extends Drawable {
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float density;

        StopwatchDrawable(float density, int color) {
            this.density = density > 0f ? density : 1f;
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeCap(Paint.Cap.ROUND);
            strokePaint.setStrokeJoin(Paint.Join.ROUND);
            strokePaint.setStrokeWidth(1.35f * this.density);
            strokePaint.setColor(color);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) {
                return;
            }
            float cx = b.exactCenterX();
            float cy = b.exactCenterY();
            float scale = Math.min(b.width(), b.height()) / (14f * density);
            float d = density * scale;
            float faceR = 4.6f * d;
            float faceCy = cy + 0.9f * d;
            canvas.drawCircle(cx, faceCy, faceR, strokePaint);
            float crownY = faceCy - faceR - 1.9f * d;
            canvas.drawLine(cx - 1.8f * d, crownY, cx + 1.8f * d, crownY, strokePaint);
            canvas.drawLine(cx, crownY, cx, faceCy - faceR, strokePaint);
            canvas.drawLine(cx, faceCy, cx + 2.3f * d, faceCy - 2.0f * d, strokePaint);
        }

        @Override
        public void setAlpha(int alpha) {
            strokePaint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter colorFilter) {
            strokePaint.setColorFilter(colorFilter);
        }

        @Override
        @SuppressWarnings("deprecation")
        public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }

    // -------------------------------------------------------------------------
    // Defensive Fallback Shutter Dispatch (only used if no callback captured)
    // -------------------------------------------------------------------------

    private static void dispatchShutterTap(Activity activity) {
        try {
            if (activity == null || activity.getWindow() == null) {
                return;
            }
            View decor = activity.getWindow().getDecorView();
            if (decor == null) {
                return;
            }
            View shutter = findShutterCandidate(decor);
            float x;
            float y;
            if (shutter != null) {
                int[] location = new int[2];
                shutter.getLocationInWindow(location);
                x = location[0] + shutter.getWidth() / 2f;
                y = location[1] + shutter.getHeight() / 2f;
            } else {
                Rect preview = LocketCameraControls.findPreviewRect(decor, null);
                x = decor.getWidth() / 2f;
                if (preview != null && preview.bottom < decor.getHeight() * 0.9f) {
                    y = preview.bottom + (decor.getHeight() - preview.bottom) * 0.30f;
                } else {
                    y = decor.getHeight() * 0.722f;
                }
            }
            long now = SystemClock.uptimeMillis();
            MotionEvent down = null;
            MotionEvent up = null;
            try {
                down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0);
                up = MotionEvent.obtain(now, now + 60, MotionEvent.ACTION_UP, x, y, 0);
                down.setSource(InputDevice.SOURCE_TOUCHSCREEN);
                up.setSource(InputDevice.SOURCE_TOUCHSCREEN);
                decor.dispatchTouchEvent(down);
                decor.dispatchTouchEvent(up);
            } finally {
                if (down != null) {
                    down.recycle();
                }
                if (up != null) {
                    up.recycle();
                }
            }
            LocketLogger.d(TAG, "Timer fallback tap dispatched at " + (int) x + "," + (int) y);
        } catch (Throwable error) {
            LocketLogger.w(TAG, "Timer shutter tap failed", error);
        }
    }

    private static View findShutterCandidate(View root) {
        View best = null;
        long bestArea = 0;
        ArrayDeque<View> stack = new ArrayDeque<>();
        stack.push(root);
        Rect visible = new Rect();
        while (!stack.isEmpty()) {
            View view = stack.pop();
            if (view instanceof ViewGroup) {
                ViewGroup group = (ViewGroup) view;
                for (int i = group.getChildCount() - 1; i >= 0; i--) {
                    stack.push(group.getChildAt(i));
                }
            }
            if (!view.isClickable() || !view.isShown()
                    || !view.getGlobalVisibleRect(visible) || visible.isEmpty()) {
                continue;
            }
            int size = Math.min(visible.width(), visible.height());
            long area = (long) visible.width() * visible.height();
            float centerX = visible.centerX() / (float) Math.max(1, root.getWidth());
            if (size >= 80 && size <= 400 && area > bestArea
                    && centerX > 0.35f && centerX < 0.65f
                    && visible.centerY() > root.getHeight() * 0.55f) {
                bestArea = area;
                best = view;
            }
        }
        return best;
    }
}
