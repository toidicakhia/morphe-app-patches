/*
 * Copyright (C) 2026 toidicakhia
 * Copyright (C) 2026 RyuuseiAkira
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
// Java / Android API 27+ / Native Jetpack Compose reflection bridge for Locket 2.5.2-682

package me.toidicakhia.extension.locket.ui;

import android.app.Activity;
import android.app.Application;
import android.graphics.Canvas;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import me.toidicakhia.extension.locket.debug.LocketLogger;

/**
 * Zero-polling, cached-reflection Jetpack Compose bridge targeting Locket {@code 2.5.2-682}.
 *
 * <p>All obfuscated DEX symbols are verified against {@code base.apk} of Locket {@code 2.5.2-682}
 * and resolved once into an immutable {@link Handles} holder so 120fps {@code drawBehind} /
 * recomposition hot paths perform zero per-frame class or method lookups.</p>
 */
@SuppressWarnings("unused")
public final class LocketComposeBridge {

    private static final String TAG = "LocketComposeBridge";
    private static final int MAX_CACHE_ENTRIES = 64;
    private static final float DEFAULT_VISIBILITY_THRESHOLD = 0.01f;

    /**
     * Hardware-accelerated draw callback invoked inside Compose's {@code Modifier.drawBehind} or
     * {@code Canvas} RenderNode recording pass.
     */
    @FunctionalInterface
    public interface DrawCallback {
        void draw(Canvas nativeCanvas, float widthPx, float heightPx, float density);
    }

    /**
     * Immutable bundle of cached reflection handles resolved once against Locket 2.5.2-682 DEX.
     */
    static final class Handles {
        final Object kotlinUnit;

        // Composer (Lgo6;)
        final Method composerStartReplaceGroup; // Lgo6;->h0(I)V
        final Method composerEndGroup;          // Lgo6;->r(Z)V

        // Snapshot mutable int state (Lv3b;)
        final Constructor<?> snapshotIntCtor;   // Lv3b;-><init>(I)V
        final Method snapshotIntGet;            // Lv3b;->h()I
        final Method snapshotIntSet;            // Lv3b;->i(I)V

        // Modifier & BoxScope (Lr3a;, Lu3a;, Llp1;, Lmp1;, Lnp1;, Lnt;, Lot;)
        final Object modifierCompanion;         // Lr3a;->a:Lr3a;
        final Object boxScopeInstance;          // Lmp1;->a:Lmp1;
        final Class<?> lp1Class;                // Llp1; (BoxScope)
        final Class<?> np1Class;                // Lnp1; (BoxWithConstraintsScopeImpl)
        final Method lp1Align;                  // Llp1;->a(Lu3a;Lot;)Lu3a;
        final Method mp1Align;                  // Lmp1;->a(Lu3a;Lot;)Lu3a;
        final Method mp1MatchParentSize;        // Lmp1;->b(Lu3a;)Lu3a;
        final Method np1Align;                  // Lnp1;->a(Lu3a;Lot;)Lu3a;
        final Method np1MaxHeight;              // Lnp1;->c()F
        final Method np1MaxWidth;               // Lnp1;->d()F

        // Alignment singletons (Lnt;)
        final Object alignTopStart;             // Lnt;->b:Lyh1; (-1, -1)
        final Object alignTopCenter;            // Lnt;->c:Lyh1; ( 0, -1)
        final Object alignTopEnd;               // Lnt;->d:Lyh1; ( 1, -1)
        final Object alignCenterStart;          // Lnt;->e:Lyh1; (-1,  0)
        final Object alignCenter;               // Lnt;->f:Lyh1; ( 0,  0)
        final Object alignCenterEnd;            // Lnt;->i:Lyh1; ( 1,  0)
        final Object alignBottomStart;          // Lnt;->v:Lyh1; (-1,  1)
        final Object alignBottomCenter;         // Lnt;->w:Lyh1; ( 0,  1)
        final Object alignBottomEnd;            // Lnt;->X:Lyh1; ( 1,  1)

        // Padding, Size, Shape, Clip, Background (Lzxg;, Lzke;, Lhod;, Lymd;, Lvy3;, Ljs2;)
        final Method padding;                   // Lzxg;->L(Lu3a;FFFF)Lu3a;
        final Method sizeWh;                    // Lzke;->n(Lu3a;FF)Lu3a;
        final Method sizeSquare;                // Lzke;->m(Lu3a;F)Lu3a;
        final Object circleShape;               // Lhod;->a:Lgod;
        final Method roundedCornerShape;        // Lhod;->a(F)Lgod;
        final Method clip;                      // Lymd;->n(Lu3a;Lmde;)Lu3a;
        final Method background;                // Lvy3;->o(Lu3a;JLmde;)Lu3a;
        final Method colorFromArgb;             // Ljs2;->d(J)J
        final Method drawBehind;                // Ljs2;->B(Lu3a;Lkotlin/jvm/functions/Function1;)Lu3a;

        // Clickable & CombinedClickable (Landroidx/compose/foundation/b;)
        final Method clickable;                 // b;->c(Lu3a;ZLjava/lang/String;Lz8d;Function0;I)Lu3a;
        final Method clickableNoIndication;     // b;->a(Lu3a;Lkca;Lv78;ZLjava/lang/String;Lz8d;Function0;)Lu3a;
        final Method combinedClickable;         // b;->d(Lu3a;Lkca;ZLjava/lang/String;Function0;Function0;Function0;I)Lu3a;

        // Composables & DrawScope (Lzo1;, Lmy;, Lxp4;, Llp0;, Lib2;, Lnw;, Lka4;)
        final Method emitBox;                   // Lzo1;->a(Lu3a;Lgo6;I)V
        final Method emitCanvas;                // Lmy;->H(Lu3a;Function1;Lgo6;I)V
        final Method drawScopeContext;          // Lxp4;->B0()Llp0;
        final Method drawContextCanvas;         // Llp0;->B()Lib2;
        final Method drawContextSize;           // Llp0;->L()J (packed widthPx|heightPx; NOT Lxp4.L0 center!)
        final Method nativeCanvas;              // Lnw;->b(Lib2;)Landroid/graphics/Canvas;
        final Method density;                   // Lka4;->b()F

        // Animation (Ln50;, Lrah;, Lpt4;, Lyte;)
        final Method animateFloatAsState;       // Ln50;->b(FLr60;FLjava/lang/String;Function1;Lgo6;II)Ll50;
        final Method tween;                     // Lrah;->n0(IILnt4;I)Lywf;
        final Object cubicEaseOut;              // Lpt4;->b:Lqr3; CubicBezierEasing(0, 0, 0.2, 1)
        final Method stateGetValue;             // Lyte;->getValue()Ljava/lang/Object;

        // GraphicsLayer draw-phase alpha (Loe8;, Lx2d;) — optional, falls back to null
        final Method graphicsLayer;             // Loe8;->L(Lu3a;Lkotlin/jvm/functions/Function1;)Lu3a;
        final Method graphicsLayerSetAlpha;     // Lx2d;->c(F)V

        Handles(
                Object kotlinUnit,
                Method composerStartReplaceGroup,
                Method composerEndGroup,
                Constructor<?> snapshotIntCtor,
                Method snapshotIntGet,
                Method snapshotIntSet,
                Object modifierCompanion,
                Object boxScopeInstance,
                Class<?> lp1Class,
                Class<?> np1Class,
                Method lp1Align,
                Method mp1Align,
                Method mp1MatchParentSize,
                Method np1Align,
                Method np1MaxHeight,
                Method np1MaxWidth,
                Object alignTopStart,
                Object alignTopCenter,
                Object alignTopEnd,
                Object alignCenterStart,
                Object alignCenter,
                Object alignCenterEnd,
                Object alignBottomStart,
                Object alignBottomCenter,
                Object alignBottomEnd,
                Method padding,
                Method sizeWh,
                Method sizeSquare,
                Object circleShape,
                Method roundedCornerShape,
                Method clip,
                Method background,
                Method colorFromArgb,
                Method drawBehind,
                Method clickable,
                Method clickableNoIndication,
                Method combinedClickable,
                Method emitBox,
                Method emitCanvas,
                Method drawScopeContext,
                Method drawContextCanvas,
                Method drawContextSize,
                Method nativeCanvas,
                Method density,
                Method animateFloatAsState,
                Method tween,
                Object cubicEaseOut,
                Method stateGetValue
        ) {
            this(
                    kotlinUnit,
                    composerStartReplaceGroup,
                    composerEndGroup,
                    snapshotIntCtor,
                    snapshotIntGet,
                    snapshotIntSet,
                    modifierCompanion,
                    boxScopeInstance,
                    lp1Class,
                    np1Class,
                    lp1Align,
                    mp1Align,
                    mp1MatchParentSize,
                    np1Align,
                    np1MaxHeight,
                    np1MaxWidth,
                    alignTopStart,
                    alignTopCenter,
                    alignTopEnd,
                    alignCenterStart,
                    alignCenter,
                    alignCenterEnd,
                    alignBottomStart,
                    alignBottomCenter,
                    alignBottomEnd,
                    padding,
                    sizeWh,
                    sizeSquare,
                    circleShape,
                    roundedCornerShape,
                    clip,
                    background,
                    colorFromArgb,
                    drawBehind,
                    clickable,
                    clickableNoIndication,
                    combinedClickable,
                    emitBox,
                    emitCanvas,
                    drawScopeContext,
                    drawContextCanvas,
                    drawContextSize,
                    nativeCanvas,
                    density,
                    animateFloatAsState,
                    tween,
                    cubicEaseOut,
                    stateGetValue,
                    null,
                    null
            );
        }

        Handles(
                Object kotlinUnit,
                Method composerStartReplaceGroup,
                Method composerEndGroup,
                Constructor<?> snapshotIntCtor,
                Method snapshotIntGet,
                Method snapshotIntSet,
                Object modifierCompanion,
                Object boxScopeInstance,
                Class<?> lp1Class,
                Class<?> np1Class,
                Method lp1Align,
                Method mp1Align,
                Method mp1MatchParentSize,
                Method np1Align,
                Method np1MaxHeight,
                Method np1MaxWidth,
                Object alignTopStart,
                Object alignTopCenter,
                Object alignTopEnd,
                Object alignCenterStart,
                Object alignCenter,
                Object alignCenterEnd,
                Object alignBottomStart,
                Object alignBottomCenter,
                Object alignBottomEnd,
                Method padding,
                Method sizeWh,
                Method sizeSquare,
                Object circleShape,
                Method roundedCornerShape,
                Method clip,
                Method background,
                Method colorFromArgb,
                Method drawBehind,
                Method clickable,
                Method clickableNoIndication,
                Method combinedClickable,
                Method emitBox,
                Method emitCanvas,
                Method drawScopeContext,
                Method drawContextCanvas,
                Method drawContextSize,
                Method nativeCanvas,
                Method density,
                Method animateFloatAsState,
                Method tween,
                Object cubicEaseOut,
                Method stateGetValue,
                Method graphicsLayer,
                Method graphicsLayerSetAlpha
        ) {
            this.kotlinUnit = kotlinUnit;
            this.composerStartReplaceGroup = composerStartReplaceGroup;
            this.composerEndGroup = composerEndGroup;
            this.snapshotIntCtor = snapshotIntCtor;
            this.snapshotIntGet = snapshotIntGet;
            this.snapshotIntSet = snapshotIntSet;
            this.modifierCompanion = modifierCompanion;
            this.boxScopeInstance = boxScopeInstance;
            this.lp1Class = lp1Class;
            this.np1Class = np1Class;
            this.lp1Align = lp1Align;
            this.mp1Align = mp1Align;
            this.mp1MatchParentSize = mp1MatchParentSize;
            this.np1Align = np1Align;
            this.np1MaxHeight = np1MaxHeight;
            this.np1MaxWidth = np1MaxWidth;
            this.alignTopStart = alignTopStart;
            this.alignTopCenter = alignTopCenter;
            this.alignTopEnd = alignTopEnd;
            this.alignCenterStart = alignCenterStart;
            this.alignCenter = alignCenter;
            this.alignCenterEnd = alignCenterEnd;
            this.alignBottomStart = alignBottomStart;
            this.alignBottomCenter = alignBottomCenter;
            this.alignBottomEnd = alignBottomEnd;
            this.padding = padding;
            this.sizeWh = sizeWh;
            this.sizeSquare = sizeSquare;
            this.circleShape = circleShape;
            this.roundedCornerShape = roundedCornerShape;
            this.clip = clip;
            this.background = background;
            this.colorFromArgb = colorFromArgb;
            this.drawBehind = drawBehind;
            this.clickable = clickable;
            this.clickableNoIndication = clickableNoIndication;
            this.combinedClickable = combinedClickable;
            this.emitBox = emitBox;
            this.emitCanvas = emitCanvas;
            this.drawScopeContext = drawScopeContext;
            this.drawContextCanvas = drawContextCanvas;
            this.drawContextSize = drawContextSize;
            this.nativeCanvas = nativeCanvas;
            this.density = density;
            this.animateFloatAsState = animateFloatAsState;
            this.tween = tween;
            this.cubicEaseOut = cubicEaseOut;
            this.stateGetValue = stateGetValue;
            this.graphicsLayer = graphicsLayer;
            this.graphicsLayerSetAlpha = graphicsLayerSetAlpha;
        }
    }

    /**
     * Adapter factory creating {@code kotlin.jvm.functions.Function0} / {@code Function1}
     * instances. Production uses {@link KotlinAdapters} (direct implementations, zero Proxy
     * overhead at 120fps); unit tests may substitute a pure-JVM factory when {@code kotlin-stdlib}
     * is absent from the test runtime classpath.
     */
    interface CallbackAdapter {
        Object wrapRunnable(Runnable action, Object unitResult);

        Object wrapDraw(DrawCallback callback, Handles handles);

        default Object wrapGraphicsLayerAlpha(Object floatState, Handles handles) {
            return null;
        }
    }

    /**
     * Package-private hook for posting deferred coalesced tick flushes. Production uses
     * {@link Handler#post(Runnable)} on {@link Looper#getMainLooper()}; pure-JVM unit tests may
     * inject a manual queue dispatcher to verify burst coalescing without an Android Looper.
     */
    interface MainThreadPoster {
        boolean post(Runnable action);
    }

    private static final Object INIT_LOCK = new Object();
    private static final Object CAMERA_TICK_LOCK = new Object();
    private static final Object HISTORY_TICK_LOCK = new Object();
    private static volatile CallbackAdapter callbackAdapter;

    private static volatile Handles cachedHandles;
    private static volatile boolean handlesInitAttempted;

    // Activity tracking (zero polling)
    private static volatile WeakReference<Activity> trackedActivityRef;
    private static final AtomicBoolean LIFECYCLE_REGISTERED = new AtomicBoolean(false);
    private static volatile Application.ActivityLifecycleCallbacks registeredCallbacks;

    // Zero-polling split snapshot tick channels (Lv3b) + pure-JVM fallbacks
    private static volatile Object cameraTickState;
    private static volatile Method cameraTickGetMethod;
    private static volatile Method cameraTickSetMethod;
    private static volatile boolean cameraTickInitAttempted;
    private static final AtomicInteger FALLBACK_CAMERA_TICK = new AtomicInteger(0);
    private static final AtomicBoolean PENDING_CAMERA_NOTIFY = new AtomicBoolean(false);

    private static volatile Object historyTickState;
    private static volatile Method historyTickGetMethod;
    private static volatile Method historyTickSetMethod;
    private static volatile boolean historyTickInitAttempted;
    private static final AtomicInteger FALLBACK_HISTORY_TICK = new AtomicInteger(0);
    private static final AtomicBoolean PENDING_HISTORY_NOTIFY = new AtomicBoolean(false);

    private static final Runnable FLUSH_CAMERA_TICK = () -> {
        PENDING_CAMERA_NOTIFY.set(false);
        incrementCameraTickLocked();
    };

    private static final Runnable FLUSH_HISTORY_TICK = () -> {
        PENDING_HISTORY_NOTIFY.set(false);
        incrementHistoryTickLocked();
    };

    private static volatile Handler mainHandler;
    private static volatile MainThreadPoster mainThreadPosterForTest;

    // Small bounded caches to prevent per-recomposition allocations
    private static final ConcurrentHashMap<Integer, Object> ROUNDED_SHAPE_CACHE =
            new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<Integer, Object> TWEEN_CACHE =
            new ConcurrentHashMap<>();

    private LocketComposeBridge() {
    }

    // -------------------------------------------------------------------------
    // 1. Activity tracking (zero polling)
    // -------------------------------------------------------------------------

    /**
     * Tracks the active Locket {@link Activity} via a {@link WeakReference} and registers
     * {@link Application.ActivityLifecycleCallbacks} once to keep the resumed activity current
     * and clear the reference when destroyed.
     */
    public static void trackActivity(Activity activity) {
        if (activity == null) {
            return;
        }
        trackedActivityRef = new WeakReference<>(activity);
        registerLifecycleCallbacksOnce(activity);
    }

    /**
     * Returns the currently tracked {@link Activity}, or {@code null} if none is tracked or if
     * it has been garbage collected or destroyed.
     */
    public static Activity getTrackedActivity() {
        WeakReference<Activity> ref = trackedActivityRef;
        if (ref == null) {
            return null;
        }
        Activity activity = ref.get();
        if (activity == null) {
            return null;
        }
        if (isActivityDestroyedSafe(activity)) {
            if (trackedActivityRef == ref) {
                trackedActivityRef = null;
            }
            return null;
        }
        return activity;
    }

    private static void registerLifecycleCallbacksOnce(Activity activity) {
        if (LIFECYCLE_REGISTERED.get()) {
            return;
        }
        Application app;
        try {
            app = activity.getApplication();
        } catch (Throwable ignored) {
            return;
        }
        if (app == null || !LIFECYCLE_REGISTERED.compareAndSet(false, true)) {
            return;
        }
        Application.ActivityLifecycleCallbacks callbacks =
                new Application.ActivityLifecycleCallbacks() {
                    @Override
                    public void onActivityCreated(Activity a, Bundle savedInstanceState) {
                        if (getTrackedActivity() == null) {
                            trackedActivityRef = new WeakReference<>(a);
                        }
                    }

                    @Override
                    public void onActivityStarted(Activity a) {
                        if (getTrackedActivity() == null) {
                            trackedActivityRef = new WeakReference<>(a);
                        }
                    }

                    @Override
                    public void onActivityResumed(Activity a) {
                        trackedActivityRef = new WeakReference<>(a);
                    }

                    @Override
                    public void onActivityPaused(Activity a) {
                    }

                    @Override
                    public void onActivityStopped(Activity a) {
                    }

                    @Override
                    public void onActivitySaveInstanceState(Activity a, Bundle outState) {
                    }

                    @Override
                    public void onActivityDestroyed(Activity a) {
                        WeakReference<Activity> currentRef = trackedActivityRef;
                        if (currentRef != null && currentRef.get() == a) {
                            trackedActivityRef = null;
                        }
                    }
                };
        try {
            app.registerActivityLifecycleCallbacks(callbacks);
            registeredCallbacks = callbacks;
        } catch (Throwable error) {
            LIFECYCLE_REGISTERED.set(false);
            safeLogWarning("Failed to register ActivityLifecycleCallbacks", error);
        }
    }

    private static boolean isActivityDestroyedSafe(Activity activity) {
        try {
            return activity.isDestroyed();
        } catch (Throwable ignored) {
            // Pure-JVM unit tests use android.jar stubs that throw RuntimeException("Stub!").
            return false;
        }
    }

    // -------------------------------------------------------------------------
    // 2. Zero-polling split Compose state ticks (Camera & History Lv3b channels)
    // -------------------------------------------------------------------------

    /**
     * Reads the Camera-channel {@code Lv3b} ({@code ParcelableSnapshotMutableIntState}) tick
     * counter so viewfinder Compose scopes ({@code Lhk2.a}) subscribe exclusively to camera-side
     * invalidations without being disturbed by History feed changes.
     */
    public static int observeCameraTick() {
        ensureCameraTickState();
        Object state = cameraTickState;
        Method getter = cameraTickGetMethod;
        if (state != null && getter != null) {
            try {
                Object result = getter.invoke(state);
                if (result instanceof Integer) {
                    return (Integer) result;
                }
            } catch (Throwable error) {
                safeLogWarning("Failed reading Compose camera tick state", error);
            }
        }
        return FALLBACK_CAMERA_TICK.get();
    }

    /**
     * Reads the History-channel {@code Lv3b} ({@code ParcelableSnapshotMutableIntState}) tick
     * counter so History viewer Compose scopes ({@code Lao7.a}) subscribe exclusively to
     * history-side invalidations without waking Camera viewfinder scopes.
     */
    public static int observeHistoryTick() {
        ensureHistoryTickState();
        Object state = historyTickState;
        Method getter = historyTickGetMethod;
        if (state != null && getter != null) {
            try {
                Object result = getter.invoke(state);
                if (result instanceof Integer) {
                    return (Integer) result;
                }
            } catch (Throwable error) {
                safeLogWarning("Failed reading Compose history tick state", error);
            }
        }
        return FALLBACK_HISTORY_TICK.get();
    }

    /**
     * Schedules a deferred, coalesced increment of the Camera-channel {@code Lv3b} tick on the
     * Android main thread ({@code mainHandler.post}). Never writes {@code Lv3b.i(...)}
     * synchronously on Android so calls from composition or {@code drawBehind} cannot cause
     * re-entrant SnapshotState mutations. Executes synchronously in headless JVM unit tests.
     */
    public static void notifyCameraChanged() {
        ensureCameraTickState();
        scheduleTickIncrement(
                PENDING_CAMERA_NOTIFY,
                FLUSH_CAMERA_TICK,
                LocketComposeBridge::incrementCameraTickLocked
        );
    }

    /**
     * Schedules a deferred, coalesced increment of the History-channel {@code Lv3b} tick on the
     * Android main thread ({@code mainHandler.post}). Never writes {@code Lv3b.i(...)}
     * synchronously on Android so calls from composition cannot cause re-entrant SnapshotState
     * mutations. Executes synchronously in headless JVM unit tests.
     */
    public static void notifyHistoryChanged() {
        ensureHistoryTickState();
        scheduleTickIncrement(
                PENDING_HISTORY_NOTIFY,
                FLUSH_HISTORY_TICK,
                LocketComposeBridge::incrementHistoryTickLocked
        );
    }

    /**
     * Legacy combined observer subscribing the active {@code RecomposeScope} to both Camera and
     * History tick channels while preserving the single-step counter contract for existing callers.
     */
    public static int observeStateTick() {
        int cameraTick = observeCameraTick();
        observeHistoryTick();
        return cameraTick;
    }

    /**
     * Legacy combined notifier invalidating both Camera and History Compose channels via their
     * deferred, coalesced main-thread dispatchers.
     */
    public static void notifyStateChanged() {
        notifyCameraChanged();
        notifyHistoryChanged();
    }

    private static void scheduleTickIncrement(
            AtomicBoolean pendingFlag,
            Runnable flushRunnable,
            Runnable directIncrement
    ) {
        MainThreadPoster testPoster = mainThreadPosterForTest;
        if (testPoster != null) {
            if (!pendingFlag.compareAndSet(false, true)) {
                return;
            }
            boolean posted;
            try {
                posted = testPoster.post(flushRunnable);
            } catch (Throwable ignored) {
                posted = false;
            }
            if (!posted) {
                pendingFlag.set(false);
                directIncrement.run();
            }
            return;
        }

        Handler handler = getMainHandlerSafe();
        if (handler != null) {
            if (!pendingFlag.compareAndSet(false, true)) {
                return;
            }
            boolean posted;
            try {
                posted = handler.post(flushRunnable);
            } catch (Throwable ignored) {
                posted = false;
            }
            if (!posted) {
                pendingFlag.set(false);
                directIncrement.run();
            }
            return;
        }

        // Pure-JVM headless unit tests (no Android Looper): increment synchronously.
        directIncrement.run();
    }

    private static void ensureCameraTickState() {
        if (cameraTickInitAttempted) {
            return;
        }
        synchronized (CAMERA_TICK_LOCK) {
            if (cameraTickInitAttempted) {
                return;
            }
            cameraTickInitAttempted = true;
            Handles h = ensureHandles();
            if (h == null || h.snapshotIntCtor == null) {
                return;
            }
            try {
                cameraTickState = h.snapshotIntCtor.newInstance(0);
                cameraTickGetMethod = h.snapshotIntGet;
                cameraTickSetMethod = h.snapshotIntSet;
            } catch (Throwable error) {
                safeLogWarning("Failed to allocate Lv3b camera snapshot tick state", error);
            }
        }
    }

    private static void ensureHistoryTickState() {
        if (historyTickInitAttempted) {
            return;
        }
        synchronized (HISTORY_TICK_LOCK) {
            if (historyTickInitAttempted) {
                return;
            }
            historyTickInitAttempted = true;
            Handles h = ensureHandles();
            if (h == null || h.snapshotIntCtor == null) {
                return;
            }
            try {
                historyTickState = h.snapshotIntCtor.newInstance(0);
                historyTickGetMethod = h.snapshotIntGet;
                historyTickSetMethod = h.snapshotIntSet;
            } catch (Throwable error) {
                safeLogWarning("Failed to allocate Lv3b history snapshot tick state", error);
            }
        }
    }

    private static void incrementCameraTickLocked() {
        synchronized (CAMERA_TICK_LOCK) {
            Object state = cameraTickState;
            Method getter = cameraTickGetMethod;
            Method setter = cameraTickSetMethod;
            if (state == null || getter == null || setter == null) {
                FALLBACK_CAMERA_TICK.incrementAndGet();
                return;
            }
            try {
                int current = ((Integer) getter.invoke(state)).intValue();
                setter.invoke(state, current + 1);
            } catch (Throwable error) {
                safeLogWarning("Failed updating Compose camera tick state", error);
            }
        }
    }

    private static void incrementHistoryTickLocked() {
        synchronized (HISTORY_TICK_LOCK) {
            Object state = historyTickState;
            Method getter = historyTickGetMethod;
            Method setter = historyTickSetMethod;
            if (state == null || getter == null || setter == null) {
                FALLBACK_HISTORY_TICK.incrementAndGet();
                return;
            }
            try {
                int current = ((Integer) getter.invoke(state)).intValue();
                setter.invoke(state, current + 1);
            } catch (Throwable error) {
                safeLogWarning("Failed updating Compose history tick state", error);
            }
        }
    }

    private static Handler getMainHandlerSafe() {
        Handler existing = mainHandler;
        if (existing != null) {
            return existing;
        }
        try {
            Looper main = Looper.getMainLooper();
            if (main == null) {
                return null;
            }
            Handler created = new Handler(main);
            mainHandler = created;
            return created;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Package-private test hook (legacy alias) injecting a {@code Lv3b}-shaped object for the
     * Camera tick channel exposing {@code int h()} and {@code void i(int)}.
     */
    static void setTickStateForTest(Object state) {
        setCameraTickStateForTest(state);
    }

    /**
     * Package-private test hook injecting a {@code Lv3b}-shaped object for the Camera tick channel
     * exposing {@code int h()} and {@code void i(int)}.
     */
    static void setCameraTickStateForTest(Object state) {
        synchronized (CAMERA_TICK_LOCK) {
            if (state == null) {
                cameraTickState = null;
                cameraTickGetMethod = null;
                cameraTickSetMethod = null;
                cameraTickInitAttempted = false;
                return;
            }
            try {
                Method getter = state.getClass().getMethod("h");
                Method setter = state.getClass().getMethod("i", int.class);
                getter.setAccessible(true);
                setter.setAccessible(true);
                cameraTickState = state;
                cameraTickGetMethod = getter;
                cameraTickSetMethod = setter;
                cameraTickInitAttempted = true;
            } catch (NoSuchMethodException e) {
                throw new IllegalArgumentException(
                        "Test tick state must declare public int h() and public void i(int)", e
                );
            }
        }
    }

    /**
     * Package-private test hook injecting a {@code Lv3b}-shaped object for the History tick channel
     * exposing {@code int h()} and {@code void i(int)}.
     */
    static void setHistoryTickStateForTest(Object state) {
        synchronized (HISTORY_TICK_LOCK) {
            if (state == null) {
                historyTickState = null;
                historyTickGetMethod = null;
                historyTickSetMethod = null;
                historyTickInitAttempted = false;
                return;
            }
            try {
                Method getter = state.getClass().getMethod("h");
                Method setter = state.getClass().getMethod("i", int.class);
                getter.setAccessible(true);
                setter.setAccessible(true);
                historyTickState = state;
                historyTickGetMethod = getter;
                historyTickSetMethod = setter;
                historyTickInitAttempted = true;
            } catch (NoSuchMethodException e) {
                throw new IllegalArgumentException(
                        "Test tick state must declare public int h() and public void i(int)", e
                );
            }
        }
    }

    /**
     * Package-private test hook installing a custom main-thread poster to verify deferred
     * coalescing in pure-JVM tests.
     */
    static void setMainThreadPosterForTest(MainThreadPoster poster) {
        mainThreadPosterForTest = poster;
    }

    /**
     * Package-private test hook allowing unit tests to inject a custom {@link Handles} bundle.
     */
    static void setHandlesForTest(Handles handles) {
        synchronized (INIT_LOCK) {
            cachedHandles = handles;
            handlesInitAttempted = (handles != null);
        }
    }

    /**
     * Package-private test hook resetting all cached bridge state between unit tests.
     */
    static void resetForTest() {
        synchronized (INIT_LOCK) {
            cachedHandles = null;
            handlesInitAttempted = false;
        }
        synchronized (CAMERA_TICK_LOCK) {
            cameraTickState = null;
            cameraTickGetMethod = null;
            cameraTickSetMethod = null;
            cameraTickInitAttempted = false;
        }
        synchronized (HISTORY_TICK_LOCK) {
            historyTickState = null;
            historyTickGetMethod = null;
            historyTickSetMethod = null;
            historyTickInitAttempted = false;
        }
        FALLBACK_CAMERA_TICK.set(0);
        FALLBACK_HISTORY_TICK.set(0);
        PENDING_CAMERA_NOTIFY.set(false);
        PENDING_HISTORY_NOTIFY.set(false);
        mainHandler = null;
        mainThreadPosterForTest = null;
        trackedActivityRef = null;
        LIFECYCLE_REGISTERED.set(false);
        registeredCallbacks = null;
        callbackAdapter = null;
        ROUNDED_SHAPE_CACHE.clear();
        TWEEN_CACHE.clear();
    }

    static void setCallbackAdapterForTest(CallbackAdapter adapter) {
        callbackAdapter = adapter;
    }

    // -------------------------------------------------------------------------
    // 3. Slot-table safe group helpers
    // -------------------------------------------------------------------------

    /**
     * Returns {@code true} once the one-time cached reflection handles against Locket's Compose
     * runtime have resolved cleanly.
     */
    public static boolean isAvailable() {
        return ensureHandles() != null;
    }

    /**
     * Opens a Compose replace group ({@code Lgo6;->h0(I)V}).
     *
     * @return {@code true} if the group was successfully started and MUST be matched with
     * {@link #endGroup(Object)}.
     */
    public static boolean startGroup(Object composer, int key) {
        if (composer == null) {
            return false;
        }
        Handles h = ensureHandles();
        if (h == null || h.composerStartReplaceGroup == null) {
            return false;
        }
        try {
            h.composerStartReplaceGroup.invoke(composer, key);
            return true;
        } catch (Throwable error) {
            safeLogWarning("startGroup(" + key + ") failed", error);
            return false;
        }
    }

    /**
     * Closes a Compose replace group ({@code Lgo6;->r(Z)V} with {@code false}).
     */
    public static void endGroup(Object composer) {
        if (composer == null) {
            return;
        }
        Handles h = ensureHandles();
        if (h == null || h.composerEndGroup == null) {
            return;
        }
        try {
            h.composerEndGroup.invoke(composer, Boolean.FALSE);
        } catch (Throwable error) {
            safeLogWarning("endGroup failed", error);
        }
    }

    /**
     * Executes {@code body} inside a balanced Compose replace group. Always invokes
     * {@link #endGroup(Object)} in a {@code finally} block if {@link #startGroup(Object, int)}
     * succeeded, catching and logging any inner {@link Throwable} so Compose's slot table never
     * corrupts.
     */
    public static void composeGroup(Object composer, int key, Runnable body) {
        if (composer == null || body == null) {
            return;
        }
        if (!startGroup(composer, key)) {
            return;
        }
        try {
            body.run();
        } catch (Throwable error) {
            safeLogWarning("composeGroup(" + key + ") body threw", error);
        } finally {
            endGroup(composer);
        }
    }

    // -------------------------------------------------------------------------
    // 4. Cached-reflection Compose builders
    // -------------------------------------------------------------------------

    public static Object modifierCompanion() {
        Handles h = ensureHandles();
        return h != null ? h.modifierCompanion : null;
    }

    /**
     * Applies {@code BoxScope.align(modifier, alignment)}, using {@code Lnp1;->a} when
     * {@code boxScopeOrNull} is a {@code BoxWithConstraintsScopeImpl}, {@code Llp1;->a} for any
     * other {@code BoxScope}, or the {@code Lmp1;->a} singleton when {@code null}.
     */
    public static Object alignInBox(Object boxScopeOrNull, Object modifier, Object alignment) {
        if (modifier == null || alignment == null) {
            return modifier;
        }
        Handles h = ensureHandles();
        if (h == null) {
            return modifier;
        }
        try {
            if (boxScopeOrNull != null) {
                if (h.np1Class != null && h.np1Class.isInstance(boxScopeOrNull) && h.np1Align != null) {
                    return h.np1Align.invoke(boxScopeOrNull, modifier, alignment);
                }
                if (h.lp1Class != null && h.lp1Class.isInstance(boxScopeOrNull) && h.lp1Align != null) {
                    return h.lp1Align.invoke(boxScopeOrNull, modifier, alignment);
                }
            }
            if (h.mp1Align != null && h.boxScopeInstance != null) {
                return h.mp1Align.invoke(h.boxScopeInstance, modifier, alignment);
            }
        } catch (Throwable error) {
            safeLogWarning("alignInBox failed", error);
        }
        return modifier;
    }

    /**
     * Applies {@code BoxScopeInstance.matchParentSize(modifier)} ({@code Lmp1;->b(Lu3a;)Lu3a;}).
     */
    public static Object matchParentSize(Object modifier) {
        if (modifier == null) {
            return null;
        }
        Handles h = ensureHandles();
        if (h == null || h.mp1MatchParentSize == null || h.boxScopeInstance == null) {
            return modifier;
        }
        try {
            return h.mp1MatchParentSize.invoke(h.boxScopeInstance, modifier);
        } catch (Throwable error) {
            safeLogWarning("matchParentSize failed", error);
            return modifier;
        }
    }

    public static Object alignmentTopStart() {
        Handles h = ensureHandles();
        return h != null ? h.alignTopStart : null;
    }

    public static Object alignmentTopCenter() {
        Handles h = ensureHandles();
        return h != null ? h.alignTopCenter : null;
    }

    public static Object alignmentTopEnd() {
        Handles h = ensureHandles();
        return h != null ? h.alignTopEnd : null;
    }

    public static Object alignmentCenterStart() {
        Handles h = ensureHandles();
        return h != null ? h.alignCenterStart : null;
    }

    public static Object alignmentCenter() {
        Handles h = ensureHandles();
        return h != null ? h.alignCenter : null;
    }

    public static Object alignmentCenterEnd() {
        Handles h = ensureHandles();
        return h != null ? h.alignCenterEnd : null;
    }

    public static Object alignmentBottomStart() {
        Handles h = ensureHandles();
        return h != null ? h.alignBottomStart : null;
    }

    public static Object alignmentBottomCenter() {
        Handles h = ensureHandles();
        return h != null ? h.alignBottomCenter : null;
    }

    public static Object alignmentBottomEnd() {
        Handles h = ensureHandles();
        return h != null ? h.alignBottomEnd : null;
    }

    /**
     * Reads {@code BoxWithConstraintsScope.maxWidth} in dp ({@code Lnp1;->d()F}).
     */
    public static float boxMaxWidthDp(Object boxWithConstraintsScope) {
        if (boxWithConstraintsScope == null) {
            return 0f;
        }
        Handles h = ensureHandles();
        if (h == null || h.np1MaxWidth == null) {
            return 0f;
        }
        try {
            Object result = h.np1MaxWidth.invoke(boxWithConstraintsScope);
            return result instanceof Number ? ((Number) result).floatValue() : 0f;
        } catch (Throwable error) {
            safeLogWarning("boxMaxWidthDp failed", error);
            return 0f;
        }
    }

    /**
     * Reads {@code BoxWithConstraintsScope.maxHeight} in dp ({@code Lnp1;->c()F}).
     */
    public static float boxMaxHeightDp(Object boxWithConstraintsScope) {
        if (boxWithConstraintsScope == null) {
            return 0f;
        }
        Handles h = ensureHandles();
        if (h == null || h.np1MaxHeight == null) {
            return 0f;
        }
        try {
            Object result = h.np1MaxHeight.invoke(boxWithConstraintsScope);
            return result instanceof Number ? ((Number) result).floatValue() : 0f;
        } catch (Throwable error) {
            safeLogWarning("boxMaxHeightDp failed", error);
            return 0f;
        }
    }

    /**
     * Applies {@code Modifier.padding(start, top, end, bottom)} in dp ({@code Lzxg;->L}).
     */
    public static Object padding(
            Object mod, float startDp, float topDp, float endDp, float bottomDp
    ) {
        if (mod == null) {
            return null;
        }
        Handles h = ensureHandles();
        if (h == null || h.padding == null) {
            return mod;
        }
        try {
            return h.padding.invoke(null, mod, startDp, topDp, endDp, bottomDp);
        } catch (Throwable error) {
            safeLogWarning("padding failed", error);
            return mod;
        }
    }

    /**
     * Applies {@code Modifier.size(widthDp, heightDp)} ({@code Lzke;->m} if square, else
     * {@code Lzke;->n}).
     */
    public static Object size(Object mod, float widthDp, float heightDp) {
        if (mod == null) {
            return null;
        }
        Handles h = ensureHandles();
        if (h == null) {
            return mod;
        }
        try {
            if (Float.compare(widthDp, heightDp) == 0 && h.sizeSquare != null) {
                return h.sizeSquare.invoke(null, mod, widthDp);
            }
            if (h.sizeWh != null) {
                return h.sizeWh.invoke(null, mod, widthDp, heightDp);
            }
        } catch (Throwable error) {
            safeLogWarning("size failed", error);
        }
        return mod;
    }

    /**
     * Applies {@code Modifier.clip(CircleShape)} ({@code Lymd;->n} + {@code Lhod;->a}).
     */
    public static Object clipCircle(Object mod) {
        if (mod == null) {
            return null;
        }
        Handles h = ensureHandles();
        if (h == null || h.clip == null || h.circleShape == null) {
            return mod;
        }
        try {
            return h.clip.invoke(null, mod, h.circleShape);
        } catch (Throwable error) {
            safeLogWarning("clipCircle failed", error);
            return mod;
        }
    }

    /**
     * Applies {@code Modifier.clip(RoundedCornerShape(radiusDp))} ({@code Lymd;->n} +
     * {@code Lhod;->a(F)}).
     */
    public static Object clipRounded(Object mod, float radiusDp) {
        if (mod == null) {
            return null;
        }
        Handles h = ensureHandles();
        if (h == null || h.clip == null) {
            return mod;
        }
        Object shape = getOrCreateRoundedShape(h, radiusDp);
        if (shape == null) {
            return mod;
        }
        try {
            return h.clip.invoke(null, mod, shape);
        } catch (Throwable error) {
            safeLogWarning("clipRounded failed", error);
            return mod;
        }
    }

    /**
     * Applies {@code Modifier.background(Color(argb), CircleShape)} ({@code Lvy3;->o} +
     * {@code Ljs2;->d} + {@code Lhod;->a}).
     */
    public static Object backgroundCircle(Object mod, long argb) {
        if (mod == null) {
            return null;
        }
        Handles h = ensureHandles();
        if (h == null || h.background == null || h.circleShape == null) {
            return mod;
        }
        try {
            long packedColor = packComposeColor(h, argb);
            return h.background.invoke(null, mod, packedColor, h.circleShape);
        } catch (Throwable error) {
            safeLogWarning("backgroundCircle failed", error);
            return mod;
        }
    }

    /**
     * Applies {@code Modifier.background(Color(argb), RoundedCornerShape(radiusDp))}
     * ({@code Lvy3;->o} + {@code Ljs2;->d} + {@code Lhod;->a(F)}).
     */
    public static Object backgroundRounded(Object mod, long argb, float radiusDp) {
        if (mod == null) {
            return null;
        }
        Handles h = ensureHandles();
        if (h == null || h.background == null) {
            return mod;
        }
        Object shape = getOrCreateRoundedShape(h, radiusDp);
        if (shape == null) {
            return mod;
        }
        try {
            long packedColor = packComposeColor(h, argb);
            return h.background.invoke(null, mod, packedColor, shape);
        } catch (Throwable error) {
            safeLogWarning("backgroundRounded failed", error);
            return mod;
        }
    }

    /**
     * Applies {@code Modifier.drawBehind(onDraw)} ({@code Ljs2;->B}), wrapping {@code callback}
     * in a cached-handle {@link Function1} that extracts the live hardware {@link Canvas},
     * pixel dimensions ({@code Llp0;->L()J}), and display density ({@code Lka4;->b()F}) with
     * zero per-frame reflection lookup.
     */
    public static Object drawBehind(Object mod, DrawCallback callback) {
        if (mod == null || callback == null) {
            return mod;
        }
        Handles h = ensureHandles();
        if (h == null || h.drawBehind == null) {
            return mod;
        }
        try {
            return h.drawBehind.invoke(null, mod, adaptDraw(callback, h));
        } catch (Throwable error) {
            safeLogWarning("drawBehind failed", error);
            return mod;
        }
    }

    /**
     * Returns {@code true} when draw-phase {@code Modifier.graphicsLayer { alpha = ... }}
     * ({@code Loe8;->L} + {@code Lx2d;->c}) and {@code State.getValue()} ({@code Lyte;->getValue})
     * are resolved and ready for zero-recomposition alpha fades.
     */
    public static boolean supportsGraphicsLayerAlpha() {
        Handles h = ensureHandles();
        return h != null
                && h.graphicsLayer != null
                && h.graphicsLayerSetAlpha != null
                && h.stateGetValue != null;
    }

    /**
     * Applies draw-phase {@code Modifier.graphicsLayer { alpha = floatState.value }}
     * ({@code Loe8;->L} + {@code Lx2d;->c}), reading {@code floatState} only during Compose's
     * RenderNode layer/draw pass so 120Hz animations trigger zero recompositions.
     */
    public static Object graphicsLayerAlpha(Object modifier, Object floatState) {
        if (modifier == null || floatState == null) {
            return modifier;
        }
        Handles h = ensureHandles();
        if (h == null
                || h.graphicsLayer == null
                || h.graphicsLayerSetAlpha == null
                || h.stateGetValue == null) {
            return modifier;
        }
        try {
            Object lambda = adaptGraphicsLayerAlpha(floatState, h);
            if (lambda == null) {
                return modifier;
            }
            return h.graphicsLayer.invoke(null, modifier, lambda);
        } catch (Throwable error) {
            safeLogWarning("graphicsLayerAlpha failed", error);
            return modifier;
        }
    }

    /**
     * Reads a Compose {@code State<Boolean>} via {@code Lyte;->getValue()Ljava/lang/Object;},
     * returning {@code true} strictly when the value is {@link Boolean#TRUE} and {@code false}
     * for {@link Boolean#FALSE}, {@code null}, non-{@link Boolean}, or unavailable handles.
     */
    public static boolean readBooleanState(Object boolState) {
        if (boolState == null) {
            return false;
        }
        Handles h = ensureHandles();
        if (h == null || h.stateGetValue == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(h.stateGetValue.invoke(boolState));
        } catch (Throwable error) {
            safeLogWarning("readBooleanState failed", error);
            return false;
        }
    }

    /**
     * Applies {@code Modifier.clickable(enabled, onClickLabel, role = null, onClick)} with
     * Compose's local indication ({@code Landroidx/compose/foundation/b;->c}).
     */
    public static Object clickable(
            Object mod, String contentDescription, boolean enabled, Runnable onClick
    ) {
        if (mod == null || onClick == null) {
            return mod;
        }
        Handles h = ensureHandles();
        if (h == null || h.clickable == null) {
            return mod;
        }
        try {
            Object action = adaptRunnable(onClick, h.kotlinUnit);
            return h.clickable.invoke(null, mod, enabled, contentDescription, null, action, 0);
        } catch (Throwable error) {
            safeLogWarning("clickable failed", error);
            return mod;
        }
    }

    /**
     * Applies {@code Modifier.clickable(interactionSource = null, indication = null, enabled = true,
     * onClick = onClick)} ({@code Landroidx/compose/foundation/b;->a}) so backdrop dismiss taps
     * never flash a ripple.
     */
    public static Object clickableNoIndication(Object mod, Runnable onClick) {
        if (mod == null || onClick == null) {
            return mod;
        }
        Handles h = ensureHandles();
        if (h == null || h.clickableNoIndication == null) {
            return mod;
        }
        try {
            Object action = adaptRunnable(onClick, h.kotlinUnit);
            return h.clickableNoIndication.invoke(
                    null, mod, null, null, Boolean.TRUE, null, null, action
            );
        } catch (Throwable error) {
            safeLogWarning("clickableNoIndication failed", error);
            return mod;
        }
    }

    /**
     * Applies {@code Modifier.combinedClickable} supporting enabled state, content description,
     * optional long-press, and click ({@code Landroidx/compose/foundation/b;->d}).
     */
    public static Object combinedClickable(
            Object mod,
            String contentDescription,
            boolean enabled,
            Runnable onLongClick,
            Runnable onClick
    ) {
        if (mod == null || onClick == null) {
            return mod;
        }
        Handles h = ensureHandles();
        if (h == null || h.combinedClickable == null) {
            return mod;
        }
        try {
            Object longClickFn = onLongClick != null
                    ? adaptRunnable(onLongClick, h.kotlinUnit)
                    : null;
            Object clickFn = adaptRunnable(onClick, h.kotlinUnit);
            return h.combinedClickable.invoke(
                    null,
                    mod,
                    null,
                    enabled,
                    contentDescription,
                    longClickFn,
                    null,
                    clickFn,
                    0
            );
        } catch (Throwable error) {
            safeLogWarning("combinedClickable failed", error);
            return mod;
        }
    }

    /**
     * Emits an empty Compose {@code Box(modifier)} leaf ({@code Lzo1;->a(Lu3a;Lgo6;I)V}).
     */
    public static void emitBox(Object mod, Object composer) {
        if (mod == null || composer == null) {
            return;
        }
        Handles h = ensureHandles();
        if (h == null || h.emitBox == null) {
            return;
        }
        try {
            h.emitBox.invoke(null, mod, composer, 0);
        } catch (Throwable error) {
            safeLogWarning("emitBox failed", error);
        }
    }

    /**
     * Emits a native Compose {@code Canvas(modifier, onDraw)} leaf
     * ({@code Lmy;->H(Lu3a;Lkotlin/jvm/functions/Function1;Lgo6;I)V}).
     */
    public static void emitCanvas(Object mod, DrawCallback callback, Object composer) {
        if (mod == null || callback == null || composer == null) {
            return;
        }
        Handles h = ensureHandles();
        if (h == null || h.emitCanvas == null) {
            return;
        }
        try {
            h.emitCanvas.invoke(null, mod, adaptDraw(callback, h), composer, 0);
        } catch (Throwable error) {
            safeLogWarning("emitCanvas failed", error);
        }
    }

    /**
     * Animates a float value inside composition via Compose's {@code animateFloatAsState}
     * ({@code Ln50;->b}) with a cubic ease-out {@code tween} ({@code Lrah;->n0} +
     * {@code Lpt4;->b} {@code LinearOutSlowInEasing}) when {@code durationMs > 0}, or returns
     * {@code target} immediately when {@code durationMs <= 0} or Compose is unavailable.
     */
    public static float animateFloat(float target, int durationMs, String label, Object composer) {
        if (durationMs <= 0 || composer == null) {
            return target;
        }
        Handles h = ensureHandles();
        if (h == null || h.animateFloatAsState == null || h.stateGetValue == null) {
            return target;
        }
        try {
            Object tweenSpec = getOrCreateTween(h, durationMs);
            if (tweenSpec == null) {
                return target;
            }
            String safeLabel = label != null ? label : "FloatAnimation";
            Object state = h.animateFloatAsState.invoke(
                    null,
                    target,
                    tweenSpec,
                    DEFAULT_VISIBILITY_THRESHOLD,
                    safeLabel,
                    null,
                    composer,
                    0,
                    0
            );
            if (state == null) {
                return target;
            }
            Object value = h.stateGetValue.invoke(state);
            return value instanceof Number ? ((Number) value).floatValue() : target;
        } catch (Throwable error) {
            safeLogWarning("animateFloat failed", error);
            return target;
        }
    }

    // -------------------------------------------------------------------------
    // 5. Pure-JVM Compose Size long decoding helpers
    // -------------------------------------------------------------------------

    /**
     * Decodes the high 32-bit float (e.g., {@code widthPx} from Compose {@code Size}).
     */
    public static float unpackFloatHigh(long packed) {
        return Float.intBitsToFloat((int) (packed >>> 32));
    }

    /**
     * Decodes the low 32-bit float (e.g., {@code heightPx} from Compose {@code Size}).
     */
    public static float unpackFloatLow(long packed) {
        return Float.intBitsToFloat((int) (packed & 0xFFFFFFFFL));
    }

    // -------------------------------------------------------------------------
    // Internal helpers & one-time reflection resolution
    // -------------------------------------------------------------------------

    private static long packComposeColor(Handles h, long argb) throws Exception {
        long unsignedArgb = argb & 0xFFFFFFFFL;
        if (h.colorFromArgb != null) {
            Object packed = h.colorFromArgb.invoke(null, unsignedArgb);
            if (packed instanceof Long) {
                return (Long) packed;
            }
        }
        return unsignedArgb << 32;
    }

    private static Object getOrCreateRoundedShape(Handles h, float radiusDp) {
        if (h.roundedCornerShape == null) {
            return null;
        }
        int key = Float.floatToIntBits(radiusDp);
        Object cached = ROUNDED_SHAPE_CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        try {
            Object created = h.roundedCornerShape.invoke(null, radiusDp);
            if (created != null && ROUNDED_SHAPE_CACHE.size() < MAX_CACHE_ENTRIES) {
                ROUNDED_SHAPE_CACHE.putIfAbsent(key, created);
            }
            return created;
        } catch (Throwable error) {
            safeLogWarning("RoundedCornerShape(" + radiusDp + ") failed", error);
            return null;
        }
    }

    private static Object getOrCreateTween(Handles h, int durationMs) {
        if (h.tween == null || h.cubicEaseOut == null) {
            return null;
        }
        Object cached = TWEEN_CACHE.get(durationMs);
        if (cached != null) {
            return cached;
        }
        try {
            Object created = h.tween.invoke(null, durationMs, 0, h.cubicEaseOut, 0);
            if (created != null && TWEEN_CACHE.size() < MAX_CACHE_ENTRIES) {
                TWEEN_CACHE.putIfAbsent(durationMs, created);
            }
            return created;
        } catch (Throwable error) {
            safeLogWarning("tween(" + durationMs + ") failed", error);
            return null;
        }
    }

    private static Handles ensureHandles() {
        Handles h = cachedHandles;
        if (h != null) {
            return h;
        }
        if (handlesInitAttempted) {
            return null;
        }
        synchronized (INIT_LOCK) {
            if (cachedHandles != null) {
                return cachedHandles;
            }
            if (handlesInitAttempted) {
                return null;
            }
            handlesInitAttempted = true;
            try {
                cachedHandles = resolveHandles();
            } catch (Throwable error) {
                safeLogWarning("Compose bridge reflection init unavailable", error);
                cachedHandles = null;
            }
            return cachedHandles;
        }
    }

    private static Handles resolveHandles() throws Exception {
        Object kotlinUnit = resolveKotlinUnit();
        Class<?> fn0Class = Class.forName("kotlin.jvm.functions.Function0");
        Class<?> fn1Class = Class.forName("kotlin.jvm.functions.Function1");

        // Composer (Lgo6;)
        Class<?> go6Class = Class.forName("go6");
        Method composerStart = go6Class.getDeclaredMethod("h0", int.class);
        Method composerEnd = go6Class.getDeclaredMethod("r", boolean.class);

        // SnapshotMutableIntState (Lv3b;)
        Class<?> v3bClass = Class.forName("v3b");
        Constructor<?> v3bCtor = v3bClass.getDeclaredConstructor(int.class);
        Method v3bGet = v3bClass.getDeclaredMethod("h");
        Method v3bSet = v3bClass.getDeclaredMethod("i", int.class);

        // Modifier & BoxScope (Lr3a;, Lu3a;, Llp1;, Lmp1;, Lnp1;, Lot;, Lnt;)
        Class<?> u3aClass = Class.forName("u3a");
        Class<?> r3aClass = Class.forName("r3a");
        Object modifierCompanion = r3aClass.getDeclaredField("a").get(null);

        Class<?> otClass = Class.forName("ot");
        Class<?> lp1Class = Class.forName("lp1");
        Class<?> mp1Class = Class.forName("mp1");
        Class<?> np1Class = Class.forName("np1");
        Object boxScopeInstance = mp1Class.getDeclaredField("a").get(null);
        Method lp1Align = lp1Class.getDeclaredMethod("a", u3aClass, otClass);
        Method mp1Align = mp1Class.getDeclaredMethod("a", u3aClass, otClass);
        Method mp1MatchParentSize = mp1Class.getDeclaredMethod("b", u3aClass);
        Method np1Align = np1Class.getDeclaredMethod("a", u3aClass, otClass);
        Method np1MaxHeight = np1Class.getDeclaredMethod("c");
        Method np1MaxWidth = np1Class.getDeclaredMethod("d");

        Class<?> ntClass = Class.forName("nt");
        Object alignTopStart = ntClass.getDeclaredField("b").get(null);
        Object alignTopCenter = ntClass.getDeclaredField("c").get(null);
        Object alignTopEnd = ntClass.getDeclaredField("d").get(null);
        Object alignCenterStart = ntClass.getDeclaredField("e").get(null);
        Object alignCenter = ntClass.getDeclaredField("f").get(null);
        Object alignCenterEnd = ntClass.getDeclaredField("i").get(null);
        Object alignBottomStart = ntClass.getDeclaredField("v").get(null);
        Object alignBottomCenter = ntClass.getDeclaredField("w").get(null);
        Object alignBottomEnd = ntClass.getDeclaredField("X").get(null);

        // Padding, Size, Shape, Clip, Background
        Class<?> zxgClass = Class.forName("zxg");
        Method padding = zxgClass.getDeclaredMethod(
                "L", u3aClass, float.class, float.class, float.class, float.class
        );
        Class<?> zkeClass = Class.forName("zke");
        Method sizeWh = zkeClass.getDeclaredMethod("n", u3aClass, float.class, float.class);
        Method sizeSquare = zkeClass.getDeclaredMethod("m", u3aClass, float.class);

        Class<?> hodClass = Class.forName("hod");
        Object circleShape = hodClass.getDeclaredField("a").get(null);
        Method roundedCornerShape = hodClass.getDeclaredMethod("a", float.class);

        Class<?> mdeClass = Class.forName("mde");
        Class<?> ymdClass = Class.forName("ymd");
        Method clip = ymdClass.getDeclaredMethod("n", u3aClass, mdeClass);

        Class<?> vy3Class = Class.forName("vy3");
        Method background = vy3Class.getDeclaredMethod("o", u3aClass, long.class, mdeClass);

        Class<?> js2Class = Class.forName("js2");
        Method colorFromArgb = js2Class.getDeclaredMethod("d", long.class);
        Method drawBehind = js2Class.getDeclaredMethod("B", u3aClass, fn1Class);

        // Clickable & CombinedClickable (Landroidx/compose/foundation/b;)
        Class<?> foundationBClass = Class.forName("androidx.compose.foundation.b");
        Class<?> kcaClass = Class.forName("kca");
        Class<?> v78Class = Class.forName("v78");
        Class<?> z8dClass = Class.forName("z8d");
        Method clickable = foundationBClass.getDeclaredMethod(
                "c", u3aClass, boolean.class, String.class, z8dClass, fn0Class, int.class
        );
        Method clickableNoIndication = foundationBClass.getDeclaredMethod(
                "a", u3aClass, kcaClass, v78Class, boolean.class, String.class, z8dClass,
                fn0Class
        );
        Method combinedClickable = foundationBClass.getDeclaredMethod(
                "d", u3aClass, kcaClass, boolean.class, String.class,
                fn0Class, fn0Class, fn0Class, int.class
        );

        // Composables & DrawScope
        Class<?> zo1Class = Class.forName("zo1");
        Method emitBox = zo1Class.getDeclaredMethod("a", u3aClass, go6Class, int.class);

        Class<?> myClass = Class.forName("my");
        Method emitCanvas = myClass.getDeclaredMethod(
                "H", u3aClass, fn1Class, go6Class, int.class
        );

        Class<?> xp4Class = Class.forName("xp4");
        Method drawScopeContext = xp4Class.getDeclaredMethod("B0");

        Class<?> lp0Class = Class.forName("lp0");
        Method drawContextCanvas = lp0Class.getDeclaredMethod("B");
        Method drawContextSize = lp0Class.getDeclaredMethod("L");

        Class<?> ib2Class = Class.forName("ib2");
        Class<?> nwClass = Class.forName("nw");
        Method nativeCanvas = nwClass.getDeclaredMethod("b", ib2Class);

        Class<?> ka4Class = Class.forName("ka4");
        Method density = ka4Class.getDeclaredMethod("b");

        // Animation
        Class<?> n50Class = Class.forName("n50");
        Class<?> r60Class = Class.forName("r60");
        Method animateFloatAsState = n50Class.getDeclaredMethod(
                "b",
                float.class,
                r60Class,
                float.class,
                String.class,
                fn1Class,
                go6Class,
                int.class,
                int.class
        );

        Class<?> rahClass = Class.forName("rah");
        Class<?> nt4Class = Class.forName("nt4");
        Method tween = rahClass.getDeclaredMethod("n0", int.class, int.class, nt4Class, int.class);

        Class<?> pt4Class = Class.forName("pt4");
        Object cubicEaseOut = pt4Class.getDeclaredField("b").get(null);

        Class<?> yteClass = Class.forName("yte");
        Method stateGetValue = yteClass.getDeclaredMethod("getValue");

        // Optional GraphicsLayer draw-phase alpha (Loe8;->L, Lx2d;->c)
        Method graphicsLayer = null;
        Method graphicsLayerSetAlpha = null;
        try {
            Class<?> oe8Class = Class.forName("oe8");
            Method gl = oe8Class.getDeclaredMethod("L", u3aClass, fn1Class);
            Class<?> x2dClass = Class.forName("x2d");
            Method setAlpha = x2dClass.getDeclaredMethod("c", float.class);
            graphicsLayer = gl;
            graphicsLayerSetAlpha = setAlpha;
        } catch (Throwable error) {
            safeLogWarning("Compose graphicsLayer alpha reflection unavailable", error);
        }

        return new Handles(
                kotlinUnit,
                composerStart,
                composerEnd,
                v3bCtor,
                v3bGet,
                v3bSet,
                modifierCompanion,
                boxScopeInstance,
                lp1Class,
                np1Class,
                lp1Align,
                mp1Align,
                mp1MatchParentSize,
                np1Align,
                np1MaxHeight,
                np1MaxWidth,
                alignTopStart,
                alignTopCenter,
                alignTopEnd,
                alignCenterStart,
                alignCenter,
                alignCenterEnd,
                alignBottomStart,
                alignBottomCenter,
                alignBottomEnd,
                padding,
                sizeWh,
                sizeSquare,
                circleShape,
                roundedCornerShape,
                clip,
                background,
                colorFromArgb,
                drawBehind,
                clickable,
                clickableNoIndication,
                combinedClickable,
                emitBox,
                emitCanvas,
                drawScopeContext,
                drawContextCanvas,
                drawContextSize,
                nativeCanvas,
                density,
                animateFloatAsState,
                tween,
                cubicEaseOut,
                stateGetValue,
                graphicsLayer,
                graphicsLayerSetAlpha
        );
    }

    /**
     * Resolves {@code kotlin.Unit} singleton safely. In Locket 2.5.2-682 DEX, R8 renames
     * {@code kotlin.Unit.INSTANCE} to {@code Lkotlin/Unit;->a:Lkotlin/Unit;}, so we must never
     * reference {@code Unit.INSTANCE} directly in bytecode.
     */
    static Object resolveKotlinUnit() {
        try {
            Class<?> unitClass = Class.forName("kotlin.Unit");
            for (String candidate : new String[]{"a", "INSTANCE"}) {
                try {
                    Field f = unitClass.getDeclaredField(candidate);
                    if (Modifier.isStatic(f.getModifiers()) && f.getType() == unitClass) {
                        f.setAccessible(true);
                        Object value = f.get(null);
                        if (value != null) {
                            return value;
                        }
                    }
                } catch (NoSuchFieldException ignored) {
                }
            }
            for (Field f : unitClass.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) && f.getType() == unitClass) {
                    f.setAccessible(true);
                    Object value = f.get(null);
                    if (value != null) {
                        return value;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static void safeLogWarning(String message, Throwable error) {
        try {
            LocketLogger.w(TAG, message, error);
        } catch (Throwable ignored) {
            // Safe in pure-JVM tests where android.util.Log stubs throw.
        }
    }

    private static Object adaptRunnable(Runnable action, Object unitResult) {
        CallbackAdapter adapter = callbackAdapter;
        if (adapter != null) {
            return adapter.wrapRunnable(action, unitResult);
        }
        return KotlinAdapters.wrapRunnable(action, unitResult);
    }

    private static Object adaptDraw(DrawCallback callback, Handles handles) {
        CallbackAdapter adapter = callbackAdapter;
        if (adapter != null) {
            return adapter.wrapDraw(callback, handles);
        }
        return KotlinAdapters.wrapDraw(callback, handles);
    }

    private static Object adaptGraphicsLayerAlpha(Object floatState, Handles handles) {
        CallbackAdapter adapter = callbackAdapter;
        if (adapter != null) {
            return adapter.wrapGraphicsLayerAlpha(floatState, handles);
        }
        return KotlinAdapters.wrapGraphicsLayerAlpha(floatState, handles);
    }

    static Object dispatchRunnable(Runnable action, Object unitResult) {
        try {
            action.run();
        } catch (Throwable error) {
            safeLogWarning("Compose click action threw", error);
        }
        return unitResult;
    }

    static Object dispatchGraphicsLayerAlpha(
            Object graphicsLayerScope, Object floatState, Handles handles
    ) {
        if (graphicsLayerScope == null || handles == null || handles.graphicsLayerSetAlpha == null) {
            return handles != null ? handles.kotlinUnit : null;
        }
        float alpha = 1f;
        if (floatState != null && handles.stateGetValue != null) {
            try {
                Object raw = handles.stateGetValue.invoke(floatState);
                if (raw instanceof Number) {
                    float parsed = ((Number) raw).floatValue();
                    if (Float.isFinite(parsed)) {
                        alpha = Math.max(0f, Math.min(1f, parsed));
                    }
                }
            } catch (Throwable error) {
                safeLogWarning("Compose graphicsLayerAlpha state read failed", error);
            }
        }
        try {
            handles.graphicsLayerSetAlpha.invoke(graphicsLayerScope, alpha);
        } catch (Throwable error) {
            safeLogWarning("Compose graphicsLayerAlpha setAlpha failed", error);
        }
        return handles.kotlinUnit;
    }

    static Object dispatchDrawScope(Object drawScope, DrawCallback callback, Handles handles) {
        if (drawScope == null) {
            return handles.kotlinUnit;
        }
        try {
            Object drawContext = handles.drawScopeContext.invoke(drawScope);
            if (drawContext == null) {
                return handles.kotlinUnit;
            }
            Object composeCanvas = handles.drawContextCanvas.invoke(drawContext);
            if (composeCanvas == null) {
                return handles.kotlinUnit;
            }
            Canvas nativeCanvas = (Canvas) handles.nativeCanvas.invoke(null, composeCanvas);
            if (nativeCanvas == null) {
                return handles.kotlinUnit;
            }
            long packedSize = ((Long) handles.drawContextSize.invoke(drawContext)).longValue();
            float widthPx = unpackFloatHigh(packedSize);
            float heightPx = unpackFloatLow(packedSize);
            float density = ((Float) handles.density.invoke(drawScope)).floatValue();
            callback.draw(nativeCanvas, widthPx, heightPx, density);
        } catch (Throwable error) {
            safeLogWarning("Compose drawBehind callback threw", error);
        }
        return handles.kotlinUnit;
    }

    /**
     * Lazily loaded holder isolating {@code kotlin.jvm.functions.*} references from
     * {@link LocketComposeBridge}'s outer bytecode so pure-JVM tests without {@code kotlin-stdlib}
     * on the runtime classpath load cleanly while Android ART gets direct zero-Proxy dispatch.
     */
    private static final class KotlinAdapters {
        private KotlinAdapters() {
        }

        static Object wrapRunnable(Runnable action, Object unitResult) {
            return new RunnableFunction0(action, unitResult);
        }

        static Object wrapDraw(DrawCallback callback, Handles handles) {
            return new DrawBehindFunction1(callback, handles);
        }

        static Object wrapGraphicsLayerAlpha(Object floatState, Handles handles) {
            return new GraphicsLayerAlphaFunction1(floatState, handles);
        }

        private static final class RunnableFunction0
                implements kotlin.jvm.functions.Function0<Object> {
            private final Runnable action;
            private final Object unitResult;

            RunnableFunction0(Runnable action, Object unitResult) {
                this.action = action;
                this.unitResult = unitResult;
            }

            @Override
            public Object invoke() {
                return dispatchRunnable(action, unitResult);
            }
        }

        private static final class DrawBehindFunction1
                implements kotlin.jvm.functions.Function1<Object, Object> {
            private final DrawCallback callback;
            private final Handles handles;

            DrawBehindFunction1(DrawCallback callback, Handles handles) {
                this.callback = callback;
                this.handles = handles;
            }

            @Override
            public Object invoke(Object drawScope) {
                return dispatchDrawScope(drawScope, callback, handles);
            }
        }

        private static final class GraphicsLayerAlphaFunction1
                implements kotlin.jvm.functions.Function1<Object, Object> {
            private final Object floatState;
            private final Handles handles;

            GraphicsLayerAlphaFunction1(Object floatState, Handles handles) {
                this.floatState = floatState;
                this.handles = handles;
            }

            @Override
            public Object invoke(Object graphicsLayerScope) {
                return dispatchGraphicsLayerAlpha(graphicsLayerScope, floatState, handles);
            }
        }
    }
}
