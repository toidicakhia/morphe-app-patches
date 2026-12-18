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
// Collapsible bottom-right viewfinder tool drawer matching old locket-patches geometry and visuals.

package me.toidicakhia.extension.locket.camera;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.hardware.camera2.CameraCharacteristics;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.util.Range;
import android.util.Rational;
import android.util.TypedValue;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import me.toidicakhia.extension.locket.LocketFonts;
import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.debug.LocketLogger;
import me.toidicakhia.extension.locket.history.LocketHistoryBridge;
import me.toidicakhia.extension.locket.settings.LocketPreferences;

/**
 * Collapsible bottom-right viewfinder tool drawer ({@code ^} / {@code v} capsule) mounted inside
 * the camera preview host.
 *
 * <p>Collapsed, renders a {@code 34dp} circular {@code ^} anchor ({@code 48dp} touch hit target)
 * at {@code right: 24dp, bottom: 17dp} ({@code 14dp/12dp} on {@code <=260dp}, {@code 8dp/12dp/28dp}
 * on {@code <=225dp}), with a {@code 0x33000000} fill matching Locket's native Flash/Zoom overlay
 * buttons and a gold rim + top-left dot whenever any tool inside is active.
 *
 * <p>Expanded ({@code 200ms} cubic ease-out, respecting {@link ValueAnimator#areAnimatorsEnabled()}),
 * grows upward into a {@code 40dp} frosted capsule listing up to 5 ordered tools bottom-to-top
 * above the morphing {@code v} handle: Exposure (EV), Grid, Timer, Mic, and Drafts.
 */
@SuppressWarnings("unused")
public final class LocketViewfinderDrawer {

    private static final String TAG = "LocketViewfinderDrawer";
    private static final String OVERLAY_TAG = "locket_viewfinder_drawer_overlay";
    private static final String PREF_GRID_STYLE = "locket_extra_grid_style";

    public static final int BTN_NONE = 0;
    public static final int BTN_EXPOSURE = 1;
    public static final int BTN_GRID = 2;
    public static final int BTN_TIMER = 3;
    public static final int BTN_MIC = 4;
    public static final int BTN_DRAFTS = 5;
    public static final int BTN_DRAWER = 6;

    public static final String STYLE_THIRDS = "thirds";
    public static final String STYLE_GRID4 = "grid4";
    public static final String STYLE_GOLDEN = "golden";
    public static final String STYLE_CROSSHAIR = "crosshair";

    private static final String[] STYLE_ORDER = {
            STYLE_THIRDS, STYLE_GRID4, STYLE_GOLDEN, STYLE_CROSSHAIR
    };

    /** Golden ratio conjugate: 1 / (1 + phi) = (3 - sqrt(5)) / 2 ~= 0.38196601. */
    static final float GOLDEN_LOWER = 0.38196601f;
    static final float GOLDEN_UPPER = 1.0f - GOLDEN_LOWER;

    /** EV cycling order in tenths of a stop: 0.0 -> +0.5 -> +1.0 -> +1.5 -> +2.0 -> -2.0 -> -1.5 -> -1.0 -> -0.5 -> 0.0. */
    static final int[] EV_CYCLE_TENTHS = {0, 5, 10, 15, 20, -20, -15, -10, -5};
    private static final int[] TIMER_STOPS = {0, 3, 5, 10};

    // Geometry constants verbatim from old LocketGridDrawable.java
    static final float BTN_SIZE_DP = 34f;
    static final float DRAWER_RIGHT_DP = 24f;
    static final float DRAWER_BOTTOM_DP = 17f;
    static final float COMPACT_VIEWFINDER_MAX_DP = 260f;
    static final float COMPACT_DRAWER_RIGHT_DP = 14f;
    static final float COMPACT_DRAWER_BOTTOM_DP = 12f;
    static final float TIGHT_VIEWFINDER_MAX_DP = 225f;
    static final float TIGHT_DRAWER_RIGHT_DP = 8f;
    static final float TIGHT_BTN_SIZE_DP = 28f;
    static final float DRAWER_EDGE_MIN_MARGIN_DP = 6f;
    static final float DRAWER_TOP_CLEARANCE_DP = 68f; // 24dp top + 34dp Zoom pill + 10dp gap
    static final float DRAWER_CAPSULE_W_DP = 40f;
    static final float DRAWER_COMPACT_MIN_W_DP = 28f;
    static final float DRAWER_COMPACT_MIN_SCALE = 0.40f;
    static final float DRAWER_NORMAL_MIN_SCALE = 0.55f;
    static final float DRAWER_ICON_SIZE_DP = 32f;
    static final float DRAWER_ICON_GAP_DP = 6f;
    static final float DRAWER_PAD_V_DP = 4f;
    static final float DRAWER_DIVIDER_H_DP = 9f;
    static final float BTN_HIT_HALF_DP = 24f; // 48dp x 48dp touch target for collapsed anchor
    static final float CAPSULE_HIT_PAD_DP = 6f;
    static final long LONG_PRESS_MS = 450L;
    static final long DRAWER_ANIM_MS = 200L;
    static final long HUD_PILL_DURATION_MS = 1600L;
    private static final long HUD_FADE_MS = 280L;
    private static final long POLL_INTERVAL_MS = 180L;

    // Color palette verbatim from old LocketGridDrawable.java
    static final int COLOR_DRAWER_BG_COLLAPSED = 0x33000000;
    static final int COLOR_DRAWER_BG_EXPANDED = 0xB3000000;
    static final int COLOR_DRAWER_STROKE = 0x3DFFFFFF;
    static final int COLOR_DRAWER_DIVIDER = 0x2EFFFFFF;
    static final int COLOR_BTN_BG_OFF = 0x26FFFFFF;
    static final int COLOR_BTN_STROKE_OFF = 0x26FFFFFF;
    static final int COLOR_BTN_ICON_OFF = 0xE0FFFFFF;
    static final int COLOR_BTN_BG_ON = 0x45FFB800;
    static final int COLOR_BTN_STROKE_ON = 0xFFFFB800;
    static final int COLOR_BTN_ICON_ON = 0xFFFFB800;
    static final int COLOR_CHEVRON = 0xFFFFFFFF;
    static final int COLOR_DOT_OUTLINE = 0xD9000000;
    static final int COLOR_BADGE_TEXT = 0xFF171717;
    static final int COLOR_HUD_BG = 0xB8000000;

    private static final int DEFAULT_EXPOSURE_MIN_INDEX = -12;
    private static final int DEFAULT_EXPOSURE_MAX_INDEX = 12;
    private static final double DEFAULT_EXPOSURE_STEP = 1.0d / 3.0d;

    private static final Map<Class<?>, Method> EXPOSURE_SETTERS = new ConcurrentHashMap<>();

    private static volatile Handler cachedMainHandler;
    private static final Runnable POLL_RUNNABLE = LocketViewfinderDrawer::pollSync;
    private static final Runnable EXTERNAL_CHANGE_LISTENER = LocketViewfinderDrawer::refresh;

    private static boolean callbacksRegistered;
    private static volatile boolean pollerPaused;
    private static WeakReference<Activity> activityRef = new WeakReference<>(null);
    private static WeakReference<ViewGroup> decorRef = new WeakReference<>(null);
    private static WeakReference<DrawerOverlayView> overlayRef = new WeakReference<>(null);
    private static WeakReference<Object> lastExposureControllerRef = new WeakReference<>(null);

    // Drawer expansion & animation state
    private static volatile boolean drawerExpanded;
    private static volatile float drawerProgress;
    private static volatile float drawerAnimFrom;
    private static volatile float drawerAnimTo;
    private static volatile long drawerAnimStartMs;

    // Live tool states
    private static volatile int currentEvTenths;
    private static volatile String currentGridStyle = STYLE_THIRDS;
    private static volatile boolean gridStyleLoaded;

    // Floating HUD pill state (1600ms EV / style feedback)
    private static volatile String hudPillText;
    private static volatile long hudPillUntilMs;

    private LocketViewfinderDrawer() {
    }

    private static Handler mainHandler() {
        Handler h = cachedMainHandler;
        if (h == null) {
            h = new Handler(Looper.getMainLooper());
            cachedMainHandler = h;
        }
        return h;
    }

    /**
     * Installs the collapsible viewfinder tool drawer on {@code MainActivity}.
     * Hooked from {@code MainActivity.onCreate} via {@code invoke-static/range {p0 .. p0}}.
     */
    public static void install(Activity activity) {
        if (!isAlive(activity) || activity.getWindow() == null) {
            return;
        }
        try {
            LocketPreferences.init(activity);
            LocketDraftStore.init(activity);
            loadGridStyleIfNeeded();
            syncDraftOverlaySuppression();
            LocketHistoryBridge.addChangeListener(EXTERNAL_CHANGE_LISTENER);
            registerLifecycleCallbacks(activity);

            View decorView = activity.getWindow().getDecorView();
            if (!(decorView instanceof ViewGroup)) {
                return;
            }
            ViewGroup decor = (ViewGroup) decorView;

            if (activityRef.get() != activity) {
                Handler h = mainHandler();
                h.removeCallbacks(POLL_RUNNABLE);
                detachCurrentOverlay();
                resetDrawerImmediate();
                activityRef = new WeakReference<>(activity);
                decorRef = new WeakReference<>(decor);
                overlayRef = new WeakReference<>(null);
                pollerPaused = false;
            }
            mainHandler().post(POLL_RUNNABLE);
        } catch (Throwable t) {
            LocketLogger.w(TAG, "Failed installing viewfinder drawer", t);
        }
    }

    /**
     * Returns {@code true} when the viewfinder drawer is active and configured to show the Drafts
     * icon, so {@link LocketDraftOverlay} suppresses its standalone top-left {@code Drafts (N)}
     * badge and never duplicates the drawer shortcut.
     */
    public static boolean isDraftsIconVisible() {
        return isDraftsIconVisible(
                LocketSettings.isViewfinderDrawerPatchApplied(),
                LocketSettings.isPaused(),
                LocketSettings.VIEWFINDER_ICONS_VISIBLE.get(),
                LocketSettings.MOMENT_DRAFTS.isActive(),
                LocketSettings.DRAWER_SHOW_DRAFTS.get()
        );
    }

    static boolean isDraftsIconVisible(
            boolean drawerApplied,
            boolean paused,
            boolean iconsVisible,
            boolean draftsActive,
            boolean showDrafts
    ) {
        return drawerApplied && !paused && iconsVisible && draftsActive && showDrafts;
    }

    /** Schedules an immediate main-thread refresh of drawer visibility, layout, and suppression. */
    public static void refresh() {
        syncDraftOverlaySuppression();
        if (LocketSettings.isPaused() || !LocketSettings.VIEWFINDER_ICONS_VISIBLE.get()) {
            resetDrawerImmediate();
        }
        try {
            Handler h = mainHandler();
            h.removeCallbacks(POLL_RUNNABLE);
            h.post(POLL_RUNNABLE);
        } catch (RuntimeException ignored) {
            // Pure-JVM unit tests without Android Looper.
        }
    }

    private static void syncDraftOverlaySuppression() {
        try {
            LocketDraftOverlay.setSuppressedByDrawer(isDraftsIconVisible());
        } catch (Throwable ignored) {
        }
    }

    private static void registerLifecycleCallbacks(Activity activity) {
        Application app = activity.getApplication();
        if (app == null) {
            return;
        }
        synchronized (LocketViewfinderDrawer.class) {
            if (callbacksRegistered) {
                return;
            }
            callbacksRegistered = true;
        }
        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override
            public void onActivityResumed(Activity resumed) {
                if (resumed != null && resumed == activityRef.get()) {
                    pollerPaused = false;
                    refresh();
                }
            }

            @Override
            public void onActivityPaused(Activity paused) {
                if (paused != null && paused == activityRef.get()) {
                    pollerPaused = true;
                    mainHandler().removeCallbacks(POLL_RUNNABLE);
                    resetDrawerImmediate();
                    DrawerOverlayView overlay = overlayRef.get();
                    if (overlay != null) {
                        overlay.cancelTracking();
                        overlay.invalidate();
                    }
                }
            }

            @Override
            public void onActivityDestroyed(Activity destroyed) {
                if (destroyed != null && destroyed == activityRef.get()) {
                    pollerPaused = true;
                    mainHandler().removeCallbacks(POLL_RUNNABLE);
                    LocketHistoryBridge.removeChangeListener(EXTERNAL_CHANGE_LISTENER);
                    detachCurrentOverlay();
                    resetDrawerImmediate();
                    activityRef.clear();
                    decorRef.clear();
                    overlayRef.clear();
                    lastExposureControllerRef.clear();
                }
            }

            @Override public void onActivityCreated(Activity a, Bundle b) {}
            @Override public void onActivityStarted(Activity a) {}
            @Override public void onActivityStopped(Activity a) {}
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
        });
    }

    private static void detachCurrentOverlay() {
        DrawerOverlayView overlay = overlayRef.get();
        if (overlay != null) {
            overlay.cancelTracking();
            overlay.clearScheduledTicks();
            if (overlay.getParent() instanceof ViewGroup) {
                ((ViewGroup) overlay.getParent()).removeView(overlay);
            }
        }
    }

    private static void pollSync() {
        if (pollerPaused) {
            return;
        }
        Activity activity = activityRef.get();
        if (!isAlive(activity)) {
            mainHandler().removeCallbacks(POLL_RUNNABLE);
            return;
        }
        try {
            syncOnMain(activity);
        } catch (Throwable t) {
            LocketLogger.w(TAG, "Viewfinder drawer sync error", t);
        }
        if (!pollerPaused && isAlive(activity)) {
            Handler h = mainHandler();
            h.removeCallbacks(POLL_RUNNABLE);
            h.postDelayed(POLL_RUNNABLE, POLL_INTERVAL_MS);
        }
    }

    private static void syncOnMain(Activity activity) {
        syncDraftOverlaySuppression();
        ViewGroup decor = decorRef.get();
        if (decor == null && activity.getWindow() != null) {
            View dv = activity.getWindow().getDecorView();
            if (dv instanceof ViewGroup) {
                decor = (ViewGroup) dv;
                decorRef = new WeakReference<>(decor);
            }
        }
        if (decor == null) {
            return;
        }

        int[] visibleIcons = resolveVisibleIcons();
        boolean shouldShow = shouldShowDrawer(
                LocketSettings.isViewfinderDrawerPatchApplied(),
                LocketSettings.isPaused(),
                LocketSettings.VIEWFINDER_ICONS_VISIBLE.get(),
                LocketCameraControls.isReviewScreen(),
                LocketHistoryBridge.isHistoryScreenActive(),
                LocketCameraControls.isControlsVisible(),
                visibleIcons.length
        );

        DrawerOverlayView overlay = overlayRef.get();
        if (!shouldShow) {
            resetDrawerImmediate();
            if (overlay != null) {
                overlay.cancelTracking();
                if (overlay.getVisibility() != View.GONE) {
                    overlay.setVisibility(View.GONE);
                }
            }
            syncLegacyGridViewVisibility(decor);
            return;
        }

        View host = findLivePreviewHost(decor, overlay);
        if (!(host instanceof FrameLayout)) {
            resetDrawerImmediate();
            if (overlay != null) {
                overlay.cancelTracking();
                if (overlay.getParent() instanceof ViewGroup) {
                    ((ViewGroup) overlay.getParent()).removeView(overlay);
                }
            }
            return;
        }

        if (overlay == null) {
            View existing = host.findViewWithTag(OVERLAY_TAG);
            if (existing instanceof DrawerOverlayView) {
                overlay = (DrawerOverlayView) existing;
            } else {
                overlay = new DrawerOverlayView(activity);
                overlay.setTag(OVERLAY_TAG);
            }
            overlayRef = new WeakReference<>(overlay);
        }

        if (overlay.getParent() != host) {
            if (overlay.getParent() instanceof ViewGroup) {
                ((ViewGroup) overlay.getParent()).removeView(overlay);
            }
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
            );
            ((ViewGroup) host).addView(overlay, lp);
        }

        if (overlay.getVisibility() != View.VISIBLE) {
            overlay.setVisibility(View.VISIBLE);
        }
        ViewGroup hostGroup = (ViewGroup) host;
        if (hostGroup.getChildCount() > 0 && hostGroup.getChildAt(hostGroup.getChildCount() - 1) != overlay) {
            overlay.bringToFront();
        }

        reapplyExposureIfControllerChanged();
        syncLegacyGridViewVisibility(decor);
        overlay.invalidate();
    }

    private static View findLivePreviewHost(ViewGroup decor, DrawerOverlayView currentOverlay) {
        if (currentOverlay != null && currentOverlay.getParent() instanceof View) {
            View parent = (View) currentOverlay.getParent();
            if (isPreviewHostLive(parent)) {
                return parent;
            }
        }
        View host = LocketCameraControls.findPreviewHost(decor);
        return isPreviewHostLive(host) ? host : null;
    }

    private static boolean isPreviewHostLive(View view) {
        if (view == null
                || !view.isAttachedToWindow()
                || view.getVisibility() != View.VISIBLE
                || view.getWidth() <= 0
                || view.getHeight() <= 0) {
            return false;
        }
        Rect visible = new Rect();
        return view.getGlobalVisibleRect(visible)
                && !visible.isEmpty()
                && visible.width() > 0
                && visible.height() >= Math.max(1, visible.width() / 4);
    }

    /**
     * Suppresses LocketGridOverlay's hardcoded 3x3 view while a non-thirds grid style is drawn by
     * this drawer overlay so two grids never stack on top of each other.
     */
    private static void syncLegacyGridViewVisibility(ViewGroup decor) {
        if (decor == null) {
            return;
        }
        boolean gridOn = !LocketSettings.isPaused()
                && LocketSettings.CAMERA_GRID_OVERLAY.isApplied()
                && LocketSettings.CAMERA_GRID_OVERLAY.get();
        boolean useCustomGrid = gridOn && !STYLE_THIRDS.equals(normalizeGridStyle(currentGridStyle));
        for (int i = 0; i < decor.getChildCount(); i++) {
            View child = decor.getChildAt(i);
            if (child != null && child.getClass().getName().endsWith("LocketGridOverlay$GridView")) {
                int want = useCustomGrid ? View.INVISIBLE : View.VISIBLE;
                if (child.getVisibility() != want) {
                    child.setVisibility(want);
                }
            }
        }
    }

    // =========================================================================
    // Pure Visibility, Tool Order, Active Detection, Geometry & Cycling Logic
    // =========================================================================

    /**
     * Pure auto-hide gate deciding whether the viewfinder drawer should be visible right now.
     */
    public static boolean shouldShowDrawer(
            boolean drawerApplied,
            boolean paused,
            boolean iconsVisible,
            boolean reviewScreen,
            boolean historyActive,
            boolean controlsVisible,
            int visibleIconCount
    ) {
        return drawerApplied
                && !paused
                && iconsVisible
                && !reviewScreen
                && !historyActive
                && controlsVisible
                && visibleIconCount > 0;
    }

    /**
     * Returns the ordered bottom-to-top list of visible tool IDs enabled right now:
     * {@code [Exposure, Grid, Timer, Mic, Drafts]}.
     */
    public static int[] resolveVisibleIcons() {
        return resolveVisibleIcons(
                LocketSettings.isViewfinderDrawerPatchApplied(),
                LocketSettings.isPaused(),
                LocketSettings.VIEWFINDER_ICONS_VISIBLE.get(),
                LocketSettings.DRAWER_SHOW_EXPOSURE.get(),
                LocketSettings.CAMERA_GRID_OVERLAY.isApplied(),
                LocketSettings.DRAWER_SHOW_GRID.get(),
                LocketSettings.CAMERA_TIMER_ENABLED.isApplied(),
                LocketSettings.DRAWER_SHOW_TIMER.get(),
                LocketSettings.RECORD_VIDEO.isApplied(),
                LocketSettings.DRAWER_SHOW_MIC.get(),
                LocketSettings.MOMENT_DRAFTS.isActive(),
                LocketSettings.DRAWER_SHOW_DRAFTS.get()
        );
    }

    /**
     * Pure deterministic visible tool resolver for unit testing and live evaluation.
     * Order (bottom-to-top above {@code v}): Exposure, Grid, Timer, Mic, Drafts.
     */
    public static int[] resolveVisibleIcons(
            boolean drawerApplied,
            boolean paused,
            boolean iconsVisible,
            boolean showExposure,
            boolean gridApplied,
            boolean showGrid,
            boolean timerApplied,
            boolean showTimer,
            boolean micApplied,
            boolean showMic,
            boolean draftsActive,
            boolean showDrafts
    ) {
        if (!drawerApplied || paused || !iconsVisible) {
            return new int[0];
        }
        boolean exposureOn = showExposure;
        boolean gridOn = gridApplied && showGrid;
        boolean timerOn = timerApplied && showTimer;
        boolean micOn = micApplied && showMic;
        boolean draftsOn = draftsActive && showDrafts;

        int count = (exposureOn ? 1 : 0)
                + (gridOn ? 1 : 0)
                + (timerOn ? 1 : 0)
                + (micOn ? 1 : 0)
                + (draftsOn ? 1 : 0);
        if (count == 0) {
            return new int[0];
        }
        int[] icons = new int[count];
        int idx = 0;
        if (exposureOn) {
            icons[idx++] = BTN_EXPOSURE;
        }
        if (gridOn) {
            icons[idx++] = BTN_GRID;
        }
        if (timerOn) {
            icons[idx++] = BTN_TIMER;
        }
        if (micOn) {
            icons[idx++] = BTN_MIC;
        }
        if (draftsOn) {
            icons[idx] = BTN_DRAFTS;
        }
        return icons;
    }

    /**
     * Pure active-tool badge detector for the collapsed {@code ^} anchor's gold rim and top-left dot.
     * Only inspects tools that are currently visible inside {@code visibleIcons}.
     */
    public static boolean hasAnyActiveTool(
            int[] visibleIcons,
            int evTenths,
            boolean gridEnabled,
            int timerSec,
            boolean micMuted,
            int draftCount
    ) {
        if (visibleIcons == null) {
            return false;
        }
        for (int icon : visibleIcons) {
            if (icon == BTN_EXPOSURE && evTenths != 0) {
                return true;
            }
            if (icon == BTN_GRID && gridEnabled) {
                return true;
            }
            if (icon == BTN_TIMER && timerSec > 0) {
                return true;
            }
            if (icon == BTN_MIC && micMuted) {
                return true;
            }
            if (icon == BTN_DRAFTS && draftCount > 0) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasAnyActiveToolLive(int[] visibleIcons, Context context) {
        boolean gridEnabled = LocketSettings.CAMERA_GRID_OVERLAY.isApplied()
                && LocketSettings.CAMERA_GRID_OVERLAY.get();
        int timerSec = currentTimerSecondsLive();
        boolean micMuted = !LocketSettings.MICROPHONE.get();
        int draftCount = LocketDraftStore.getDraftCountFast();
        return hasAnyActiveTool(visibleIcons, currentEvTenths, gridEnabled, timerSec, micMuted, draftCount);
    }

    private static boolean isCompactViewfinder(float height, float density) {
        float d = density > 0f ? density : 1f;
        return height > 0f && (height / d) <= COMPACT_VIEWFINDER_MAX_DP;
    }

    private static boolean isTightViewfinder(float height, float density) {
        float d = density > 0f ? density : 1f;
        return height > 0f && (height / d) <= TIGHT_VIEWFINDER_MAX_DP;
    }

    static float resolveDrawerRightDp(float height, float density) {
        if (isTightViewfinder(height, density)) {
            return TIGHT_DRAWER_RIGHT_DP;
        }
        return isCompactViewfinder(height, density) ? COMPACT_DRAWER_RIGHT_DP : DRAWER_RIGHT_DP;
    }

    static float resolveDrawerBottomDp(float height, float density) {
        return isCompactViewfinder(height, density) ? COMPACT_DRAWER_BOTTOM_DP : DRAWER_BOTTOM_DP;
    }

    static float resolveDrawerCollapsedSizeDp(float height, float density) {
        return isTightViewfinder(height, density) ? TIGHT_BTN_SIZE_DP : BTN_SIZE_DP;
    }

    /**
     * Computes the collapsed {@code ^} anchor bounds {@code [left, top, right, bottom]} in the
     * bottom-right corner of the preview host.
     */
    public static float[] computeDrawerAnchorRect(float width, float height, float density) {
        float d = density > 0f ? density : 1f;
        float sizeDp = resolveDrawerCollapsedSizeDp(height, d);
        float size = sizeDp * d;
        float rightDp = resolveDrawerRightDp(height, d);
        float bottomDp = resolveDrawerBottomDp(height, d);
        float minH = (bottomDp + sizeDp + DRAWER_TOP_CLEARANCE_DP) * d;
        if (width < size * 2f || height < minH) {
            return new float[0];
        }
        float right = width - rightDp * d;
        float bottom = height - bottomDp * d;
        return new float[]{right - size, bottom - size, right, bottom};
    }

    /**
     * Computes the uniform vertical scale factor ({@code 0.40..1.0} on {@code <=260dp} cover
     * viewfinders, {@code 0.55..1.0} above) so the expanded capsule clears the top-right Zoom pill
     * ({@code topClearance = 68dp}) without clipping.
     */
    public static float computeDrawerLayoutScale(float height, float density, int iconCount) {
        if (iconCount <= 0) {
            return 1f;
        }
        float d = density > 0f ? density : 1f;
        float unscaledFullH = (DRAWER_PAD_V_DP * 2f
                + iconCount * DRAWER_ICON_SIZE_DP
                + Math.max(0, iconCount - 1) * DRAWER_ICON_GAP_DP
                + DRAWER_DIVIDER_H_DP
                + DRAWER_ICON_SIZE_DP) * d;
        float bottomDp = resolveDrawerBottomDp(height, d);
        float maxH = height - (bottomDp + DRAWER_TOP_CLEARANCE_DP) * d;
        if (unscaledFullH <= 0f || unscaledFullH <= maxH) {
            return 1f;
        }
        float minScale = isCompactViewfinder(height, d)
                ? DRAWER_COMPACT_MIN_SCALE
                : DRAWER_NORMAL_MIN_SCALE;
        return Math.max(minScale, maxH / unscaledFullH);
    }

    /**
     * Computes the animated vertical capsule bounds {@code [left, top, right, bottom]} growing
     * upward from the bottom-right anchor as {@code progress} moves {@code 0 -> 1}.
     */
    public static float[] computeDrawerCapsuleRect(
            float width,
            float height,
            float density,
            int iconCount,
            float progress
    ) {
        if (iconCount <= 0) {
            return new float[0];
        }
        float[] anchor = computeDrawerAnchorRect(width, height, density);
        if (anchor.length < 4) {
            return new float[0];
        }
        float d = density > 0f ? density : 1f;
        float p = Math.max(0f, Math.min(1f, progress));
        float s = computeDrawerLayoutScale(height, d, iconCount);
        float collapsedW = resolveDrawerCollapsedSizeDp(height, d) * d;
        float collapsedH = collapsedW;
        float fullW = s < 0.999f
                ? Math.max(DRAWER_COMPACT_MIN_W_DP * d, DRAWER_CAPSULE_W_DP * d * s)
                : DRAWER_CAPSULE_W_DP * d;
        float padV = DRAWER_PAD_V_DP * d * s;
        float iconSize = DRAWER_ICON_SIZE_DP * d * s;
        float iconGap = DRAWER_ICON_GAP_DP * d * s;
        float dividerH = DRAWER_DIVIDER_H_DP * d * s;
        float fullH = Math.max(
                collapsedH,
                padV * 2f
                        + iconCount * iconSize
                        + Math.max(0, iconCount - 1) * iconGap
                        + dividerH
                        + iconSize
        );

        float curW = collapsedW + (fullW - collapsedW) * p;
        float curH = collapsedH + (fullH - collapsedH) * p;
        float cx = (anchor[0] + anchor[2]) * 0.5f;
        float maxRight = width - DRAWER_EDGE_MIN_MARGIN_DP * d;
        if (cx + curW * 0.5f > maxRight) {
            cx = maxRight - curW * 0.5f;
        }
        float bottom = anchor[3];
        return new float[]{cx - curW * 0.5f, bottom - curH, cx + curW * 0.5f, bottom};
    }

    /**
     * Computes the {@code iconIndex}-th tool slot bounds {@code [left, top, right, bottom]} inside
     * the expanded vertical capsule ({@code iconIndex = 0} sits directly above the bottom divider
     * and {@code v} handle; higher indices stack upward).
     */
    public static float[] computeDrawerIconRect(
            float width,
            float height,
            float density,
            int iconIndex,
            int iconCount,
            float progress
    ) {
        if (iconIndex < 0 || iconIndex >= iconCount) {
            return new float[0];
        }
        float[] capsule = computeDrawerCapsuleRect(width, height, density, iconCount, progress);
        if (capsule.length < 4) {
            return new float[0];
        }
        float d = density > 0f ? density : 1f;
        float s = computeDrawerLayoutScale(height, d, iconCount);
        float padV = DRAWER_PAD_V_DP * d * s;
        float iconSize = DRAWER_ICON_SIZE_DP * d * s;
        float iconGap = DRAWER_ICON_GAP_DP * d * s;
        int distFromTopIdx = (iconCount - 1) - iconIndex;
        float top = capsule[1] + padV + distFromTopIdx * (iconSize + iconGap);
        float cx = (capsule[0] + capsule[2]) * 0.5f;
        return new float[]{cx - iconSize * 0.5f, top, cx + iconSize * 0.5f, top + iconSize};
    }

    /** Computes the bottom {@code ^} / {@code v} chevron handle slot inside the vertical capsule. */
    static float[] computeDrawerHandleRect(
            float width,
            float height,
            float density,
            int iconCount,
            float progress
    ) {
        float[] capsule = computeDrawerCapsuleRect(width, height, density, iconCount, progress);
        if (capsule.length < 4) {
            return new float[0];
        }
        float d = density > 0f ? density : 1f;
        float p = Math.max(0f, Math.min(1f, progress));
        float s = computeDrawerLayoutScale(height, d, iconCount);
        float collapsedSize = resolveDrawerCollapsedSizeDp(height, d) * d;
        float expandedSize = DRAWER_ICON_SIZE_DP * d * s;
        float size = collapsedSize + (expandedSize - collapsedSize) * p;
        float padB = DRAWER_PAD_V_DP * d * s * p;
        float bottom = capsule[3] - padB;
        float cx = (capsule[0] + capsule[2]) * 0.5f;
        return new float[]{cx - size * 0.5f, bottom - size, cx + size * 0.5f, bottom};
    }

    /** Pure cubic ease-out animation progress helper (respects Reduce Motion). */
    static float computeAnimatedProgress(
            float from,
            float to,
            long startMs,
            long nowMs,
            boolean animatorsEnabled
    ) {
        if (!animatorsEnabled || startMs <= 0L) {
            return to;
        }
        long elapsed = nowMs - startMs;
        if (elapsed <= 0L) {
            return from;
        }
        if (elapsed >= DRAWER_ANIM_MS) {
            return to;
        }
        float t = Math.max(0f, Math.min(1f, (float) elapsed / (float) DRAWER_ANIM_MS));
        float inv = 1f - t;
        float eased = 1f - inv * inv * inv;
        return from + (to - from) * eased;
    }

    /**
     * Cycles EV exposure bias in tenths of a stop:
     * {@code 0 -> +5 -> +10 -> +15 -> +20 -> -20 -> -15 -> -10 -> -5 -> 0}.
     */
    public static int cycleNextExposureTenths(int currentTenths) {
        for (int i = 0; i < EV_CYCLE_TENTHS.length; i++) {
            if (EV_CYCLE_TENTHS[i] == currentTenths) {
                return EV_CYCLE_TENTHS[(i + 1) % EV_CYCLE_TENTHS.length];
            }
        }
        return 5;
    }

    /** Formats compact button EV label ({@code "EV"}, {@code "+0.5"}, {@code "-2.0"}). */
    public static String formatEvCompact(int evTenths) {
        if (evTenths == 0) {
            return "EV";
        }
        return String.format(Locale.US, "%+.1f", evTenths / 10.0d);
    }

    /** Formats HUD pill EV label ({@code "0.0 EV"}, {@code "+0.5 EV"}, {@code "-2.0 EV"}). */
    public static String formatEvLabel(int evTenths) {
        if (evTenths == 0) {
            return "0.0 EV";
        }
        return String.format(Locale.US, "%+.1f EV", evTenths / 10.0d);
    }

    /**
     * Converts desired EV stops into a CameraX integer compensation index clamped within
     * {@code [minIndex, maxIndex]}.
     */
    public static int evStopsToCompensationIndex(
            double desiredEv,
            double evStep,
            int minIndex,
            int maxIndex
    ) {
        int lo = Math.min(minIndex, maxIndex);
        int hi = Math.max(minIndex, maxIndex);
        if (lo == 0 && hi == 0) {
            return 0;
        }
        double safeStep = (evStep > 0.01d && !Double.isNaN(evStep) && !Double.isInfinite(evStep))
                ? evStep
                : DEFAULT_EXPOSURE_STEP;
        double scaled = desiredEv / safeStep;
        int rounded = (int) (scaled >= 0.0d ? Math.floor(scaled + 0.5d) : Math.ceil(scaled - 0.5d));
        return Math.max(lo, Math.min(hi, rounded));
    }

    /** Cycles composition grid styles: {@code thirds -> grid4 -> golden -> crosshair -> thirds}. */
    public static String cycleNextGridStyle(String current) {
        String normalized = normalizeGridStyle(current);
        for (int i = 0; i < STYLE_ORDER.length; i++) {
            if (STYLE_ORDER[i].equals(normalized)) {
                return STYLE_ORDER[(i + 1) % STYLE_ORDER.length];
            }
        }
        return STYLE_THIRDS;
    }

    public static String normalizeGridStyle(String raw) {
        if (STYLE_GRID4.equals(raw) || STYLE_GOLDEN.equals(raw) || STYLE_CROSSHAIR.equals(raw)) {
            return raw;
        }
        return STYLE_THIRDS;
    }

    static String formatGridStyleLabel(String style) {
        String resolved = normalizeGridStyle(style);
        if (STYLE_GRID4.equals(resolved)) {
            return "4\u00D74 Grid";
        }
        if (STYLE_GOLDEN.equals(resolved)) {
            return "Golden Ratio";
        }
        if (STYLE_CROSSHAIR.equals(resolved)) {
            return "Crosshair";
        }
        return "Rule of Thirds";
    }

    /** Computes guide line endpoints {@code [x0, y0, x1, y1, ...]} for a viewport. */
    public static float[] computeGuideSegments(String style, float width, float height) {
        if (width <= 0f || height <= 0f) {
            return new float[0];
        }
        String resolved = normalizeGridStyle(style);
        if (STYLE_GRID4.equals(resolved)) {
            return new float[]{
                    width * 0.25f, 0f, width * 0.25f, height,
                    width * 0.50f, 0f, width * 0.50f, height,
                    width * 0.75f, 0f, width * 0.75f, height,
                    0f, height * 0.25f, width, height * 0.25f,
                    0f, height * 0.50f, width, height * 0.50f,
                    0f, height * 0.75f, width, height * 0.75f,
            };
        }
        if (STYLE_GOLDEN.equals(resolved)) {
            float x1 = width * GOLDEN_LOWER;
            float x2 = width * GOLDEN_UPPER;
            float y1 = height * GOLDEN_LOWER;
            float y2 = height * GOLDEN_UPPER;
            return new float[]{
                    x1, 0f, x1, height,
                    x2, 0f, x2, height,
                    0f, y1, width, y1,
                    0f, y2, width, y2,
            };
        }
        if (STYLE_CROSSHAIR.equals(resolved)) {
            float cx = width * 0.5f;
            float cy = height * 0.5f;
            float arm = Math.min(width, height) * 0.14f;
            float gap = Math.min(width, height) * 0.025f;
            return new float[]{
                    cx - arm, cy, cx - gap, cy,
                    cx + gap, cy, cx + arm, cy,
                    cx, cy - arm, cx, cy - gap,
                    cx, cy + gap, cx, cy + arm,
            };
        }
        float x1 = width / 3f;
        float x2 = width * 2f / 3f;
        float y1 = height / 3f;
        float y2 = height * 2f / 3f;
        return new float[]{
                x1, 0f, x1, height,
                x2, 0f, x2, height,
                0f, y1, width, y1,
                0f, y2, width, y2,
        };
    }

    /** Cycles timer presets: {@code 0 -> 3 -> 5 -> 10 -> 0}. */
    public static int cycleNextTimerSec(int currentSec) {
        for (int stop : TIMER_STOPS) {
            if (stop > currentSec) {
                return stop;
            }
        }
        return 0;
    }

    /** Long-press toggle for timer: {@code >0 -> 0}, {@code 0 -> lastNonZero} (default {@code 3}). */
    public static int toggleTimerHoldSec(int currentSec, int lastNonZero) {
        if (currentSec > 0) {
            return 0;
        }
        return (lastNonZero == 3 || lastNonZero == 5 || lastNonZero == 10) ? lastNonZero : 3;
    }

    // =========================================================================
    // CameraX Ls02 Exposure Compensation Reflection Bridge
    // =========================================================================

    private static final class ExposureCaps {
        final boolean supported;
        final int minIndex;
        final int maxIndex;
        final double step;

        ExposureCaps(boolean supported, int minIndex, int maxIndex, double step) {
            this.supported = supported;
            this.minIndex = minIndex;
            this.maxIndex = maxIndex;
            this.step = step;
        }
    }

    private static boolean applyCurrentExposureLive() {
        Object controller = LocketCameraZoom.currentControllerInstance(
                LocketCameraControls.isFrontFacing());
        if (controller == null) {
            controller = LocketCameraZoom.currentControllerInstance(false);
        }
        if (controller == null) {
            return false;
        }
        lastExposureControllerRef = new WeakReference<>(controller);
        return applyExposureToController(controller, currentEvTenths);
    }

    private static void reapplyExposureIfControllerChanged() {
        if (currentEvTenths == 0) {
            return;
        }
        Object controller = LocketCameraZoom.currentControllerInstance(
                LocketCameraControls.isFrontFacing());
        if (controller == null) {
            controller = LocketCameraZoom.currentControllerInstance(false);
        }
        if (controller != null && controller != lastExposureControllerRef.get()) {
            lastExposureControllerRef = new WeakReference<>(controller);
            applyExposureToController(controller, currentEvTenths);
        }
    }

    /**
     * Reflectively sets exposure compensation index on CameraX {@code Ls02} ({@code k(I)Lk89;} in
     * Locket 2.5.2, or standard {@code setExposureCompensationIndex(int)}), probing range and EV
     * step from {@code Ls02.c} ({@code Lp15} -> {@code Ls15}/{@code Lr15}) or
     * {@link CameraCharacteristics}.
     */
    static boolean applyExposureToController(Object controller, int evTenths) {
        if (controller == null) {
            return false;
        }
        Method setter = resolveExposureSetter(controller.getClass());
        if (setter == null) {
            LocketLogger.d(TAG, "No exposure setter found on " + controller.getClass().getName());
            return false;
        }
        ExposureCaps caps = inspectExposureCaps(controller);
        if (!caps.supported) {
            LocketLogger.d(TAG, "Exposure compensation unsupported by active lens");
            return false;
        }
        int index = evStopsToCompensationIndex(
                evTenths / 10.0d, caps.step, caps.minIndex, caps.maxIndex);
        try {
            setter.invoke(controller, Integer.valueOf(index));
            LocketLogger.d(TAG, String.format(
                    Locale.US,
                    "Applied EV %+.1f (index=%d, range=[%d..%d], step=%.4f)",
                    evTenths / 10.0d, index, caps.minIndex, caps.maxIndex, caps.step));
            return true;
        } catch (Throwable t) {
            LocketLogger.d(TAG, "Exposure compensation invoke failed: " + t.getMessage());
            return false;
        }
    }

    private static Method resolveExposureSetter(Class<?> cls) {
        Method cached = EXPOSURE_SETTERS.get(cls);
        if (cached != null) {
            return cached;
        }
        Method found = null;
        try {
            found = cls.getMethod("setExposureCompensationIndex", int.class);
        } catch (NoSuchMethodException ignored) {
        }
        if (found == null) {
            // Verified in Locket 2.5.2 DEX: Ls02.k(I)Lk89; delegates to Ls02.c (Lp15) EvCompControl.
            try {
                found = cls.getMethod("k", int.class);
            } catch (NoSuchMethodException ignored) {
            }
        }
        if (found != null) {
            found.setAccessible(true);
            EXPOSURE_SETTERS.put(cls, found);
        }
        return found;
    }

    private static ExposureCaps inspectExposureCaps(Object controller) {
        // 1. Primary path (Locket 2.5.2 Ls02.c -> Lp15 -> c:Ls15 or a:Lr15)
        try {
            Object evControl = readField(controller, "c");
            if (evControl != null) {
                ExposureCaps fromState = readCapsFromHolder(readField(evControl, "c"));
                if (fromState != null) {
                    return fromState;
                }
                ExposureCaps fromRepo = readCapsFromHolder(readField(evControl, "a"));
                if (fromRepo != null) {
                    return fromRepo;
                }
                ExposureCaps direct = readCapsFromHolder(evControl);
                if (direct != null) {
                    return direct;
                }
            }
        } catch (Throwable ignored) {
        }
        // 2. Fallback: CameraCharacteristics via Ls02.b (Lj42) -> b (Lk32) -> h(CameraCharacteristics.class)
        try {
            Object cameraInfo = readField(controller, "b");
            Object internal = cameraInfo != null ? readField(cameraInfo, "b") : null;
            if (internal != null) {
                Method h = internal.getClass().getMethod("h", Class.class);
                Object charsObj = h.invoke(internal, CameraCharacteristics.class);
                if (charsObj instanceof CameraCharacteristics) {
                    CameraCharacteristics chars = (CameraCharacteristics) charsObj;
                    Range<Integer> range = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE);
                    Rational step = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP);
                    if (range != null && step != null) {
                        int lo = range.getLower();
                        int hi = range.getUpper();
                        boolean supported = lo != 0 || hi != 0;
                        double stepVal = step.doubleValue();
                        if (stepVal <= 0.01d || Double.isNaN(stepVal) || Double.isInfinite(stepVal)) {
                            stepVal = DEFAULT_EXPOSURE_STEP;
                        }
                        return new ExposureCaps(supported, lo, hi, stepVal);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return new ExposureCaps(
                true,
                DEFAULT_EXPOSURE_MIN_INDEX,
                DEFAULT_EXPOSURE_MAX_INDEX,
                DEFAULT_EXPOSURE_STEP
        );
    }

    @SuppressWarnings("unchecked")
    private static ExposureCaps readCapsFromHolder(Object holder) {
        if (holder == null) {
            return null;
        }
        Range<Integer> range = null;
        Rational step = null;
        Boolean supported = null;
        for (Class<?> cur = holder.getClass(); cur != null && cur != Object.class; cur = cur.getSuperclass()) {
            for (Field f : cur.getDeclaredFields()) {
                try {
                    f.setAccessible(true);
                    Class<?> type = f.getType();
                    if (type == Range.class && range == null) {
                        Object val = f.get(holder);
                        if (val instanceof Range<?>) {
                            Range<?> r = (Range<?>) val;
                            if (r.getLower() instanceof Integer && r.getUpper() instanceof Integer) {
                                range = (Range<Integer>) r;
                            }
                        }
                    } else if (type == Rational.class && step == null) {
                        Object val = f.get(holder);
                        if (val instanceof Rational) {
                            step = (Rational) val;
                        }
                    } else if (type == boolean.class && supported == null) {
                        supported = Boolean.valueOf(f.getBoolean(holder));
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        if (range == null) {
            return null;
        }
        int lo = range.getLower();
        int hi = range.getUpper();
        boolean isSupported = supported != null ? supported.booleanValue() : (lo != 0 || hi != 0);
        double stepVal = step != null ? step.doubleValue() : DEFAULT_EXPOSURE_STEP;
        if (stepVal <= 0.01d || Double.isNaN(stepVal) || Double.isInfinite(stepVal)) {
            stepVal = DEFAULT_EXPOSURE_STEP;
        }
        return new ExposureCaps(isSupported, lo, hi, stepVal);
    }

    private static Object readField(Object instance, String name) {
        if (instance == null) {
            return null;
        }
        for (Class<?> cur = instance.getClass(); cur != null && cur != Object.class; cur = cur.getSuperclass()) {
            try {
                Field f = cur.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(instance);
            } catch (NoSuchFieldException | SecurityException | IllegalAccessException ignored) {
            }
        }
        return null;
    }

    // =========================================================================
    // Animation, Settings Persistence & Action Helpers
    // =========================================================================

    private static void loadGridStyleIfNeeded() {
        if (gridStyleLoaded) {
            return;
        }
        gridStyleLoaded = true;
        try {
            SharedPreferences prefs = LocketPreferences.get();
            if (prefs != null) {
                currentGridStyle = normalizeGridStyle(prefs.getString(PREF_GRID_STYLE, STYLE_THIRDS));
            }
        } catch (Throwable ignored) {
        }
    }

    private static void saveGridStyle(Context context, String style) {
        String normalized = normalizeGridStyle(style);
        currentGridStyle = normalized;
        gridStyleLoaded = true;
        try {
            LocketPreferences.init(context);
            SharedPreferences prefs = LocketPreferences.get();
            if (prefs != null) {
                prefs.edit().putString(PREF_GRID_STYLE, normalized).apply();
            }
        } catch (Throwable ignored) {
        }
    }

    private static int currentTimerSecondsLive() {
        if (!LocketSettings.CAMERA_TIMER_ENABLED.isApplied()
                || !LocketSettings.CAMERA_TIMER_ENABLED.get()) {
            return 0;
        }
        int sec = LocketSettings.TIMER_SECONDS.get();
        return sec > 0 ? sec : 0;
    }

    private static boolean hasMicPermission(Context context) {
        if (context == null) {
            return false;
        }
        try {
            return context.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                    == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isMicEffectivelyOn(Context context) {
        return LocketSettings.MICROPHONE.get() && hasMicPermission(context);
    }

    private static void resetDrawerImmediate() {
        drawerExpanded = false;
        drawerProgress = 0f;
        drawerAnimFrom = 0f;
        drawerAnimTo = 0f;
        drawerAnimStartMs = 0L;
    }

    private static boolean areAnimatorsEnabledSafe() {
        try {
            return ValueAnimator.areAnimatorsEnabled();
        } catch (RuntimeException ignored) {
            return true;
        }
    }

    private static long safeUptimeMillis() {
        try {
            return SystemClock.uptimeMillis();
        } catch (Throwable ignored) {
            return System.currentTimeMillis();
        }
    }

    private static float computeCurrentDrawerProgress() {
        long start = drawerAnimStartMs;
        if (start <= 0L) {
            return drawerExpanded ? 1f : 0f;
        }
        long now = safeUptimeMillis();
        float p = computeAnimatedProgress(drawerAnimFrom, drawerAnimTo, start, now, true);
        if (now - start >= DRAWER_ANIM_MS) {
            drawerAnimStartMs = 0L;
        }
        drawerProgress = p;
        return p;
    }

    private static void setDrawerExpanded(DrawerOverlayView view, boolean expanded) {
        if (drawerExpanded == expanded && drawerAnimStartMs == 0L) {
            return;
        }
        if (!areAnimatorsEnabledSafe()) {
            drawerExpanded = expanded;
            drawerAnimFrom = expanded ? 1f : 0f;
            drawerAnimTo = expanded ? 1f : 0f;
            drawerProgress = drawerAnimTo;
            drawerAnimStartMs = 0L;
            if (view != null) {
                view.invalidate();
            }
            return;
        }
        float cur = computeCurrentDrawerProgress();
        drawerExpanded = expanded;
        drawerAnimFrom = cur;
        drawerAnimTo = expanded ? 1f : 0f;
        drawerAnimStartMs = safeUptimeMillis();
        if (view != null) {
            view.scheduleDrawerAnimTick();
        }
    }

    private static void showHudPill(DrawerOverlayView view, String label) {
        hudPillText = label;
        hudPillUntilMs = safeUptimeMillis() + HUD_PILL_DURATION_MS;
        if (view != null) {
            view.invalidate();
            long fadeStartDelayMs = Math.max(0L, HUD_PILL_DURATION_MS - HUD_FADE_MS);
            view.postDelayed(view::invalidate, fadeStartDelayMs);
            view.postDelayed(view::invalidate, HUD_PILL_DURATION_MS + 40L);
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

    private static void showSafeToast(Context context, String message) {
        if (context == null || message == null) {
            return;
        }
        try {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
        } catch (RuntimeException ignored) {
        }
    }

    private static boolean isAlive(Activity activity) {
        return activity != null && !activity.isFinishing() && !activity.isDestroyed();
    }

    private static int withAlpha(int argb, float factor) {
        int baseAlpha = (argb >>> 24) & 0xff;
        int scaled = Math.max(0, Math.min(255, Math.round(baseAlpha * factor)));
        return (scaled << 24) | (argb & 0x00FFFFFF);
    }

    // =========================================================================
    // Drawer Overlay View (Canvas Rendering + Touch Dispatch)
    // =========================================================================

    private static final class DrawerOverlayView extends View {

        private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint capsuleFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint capsuleStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dividerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint btnFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint btnStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint btnIconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint btnTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dotFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dotRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clipPath = new Path();
        private final RectF scratchRectF = new RectF();

        private float density;
        private int trackingButton = BTN_NONE;
        private int pressedButton = BTN_NONE;
        private float downX;
        private float downY;
        private boolean longPressTriggered;
        private Runnable pendingLongPress;

        private boolean hudTickScheduled;
        private final Runnable drawerAnimTick = new Runnable() {
            @Override
            public void run() {
                computeCurrentDrawerProgress();
                invalidate();
                if (drawerAnimStartMs > 0L && isAttachedToWindow()) {
                    postOnAnimation(this);
                }
            }
        };
        private final Runnable hudAnimTick = new Runnable() {
            @Override
            public void run() {
                hudTickScheduled = false;
                invalidate();
            }
        };

        private boolean lastObservedReview;
        private boolean lastObservedHistory;
        private boolean lastObservedControls = true;
        private final ViewTreeObserver.OnGlobalLayoutListener visibilityObserver = () -> {
            boolean rev = LocketCameraControls.isReviewScreen();
            boolean hist = LocketHistoryBridge.isHistoryScreenActive();
            boolean ctrl = LocketCameraControls.isControlsVisible();
            if (rev != lastObservedReview || hist != lastObservedHistory || ctrl != lastObservedControls) {
                lastObservedReview = rev;
                lastObservedHistory = hist;
                lastObservedControls = ctrl;
                refresh();
            }
        };

        DrawerOverlayView(Context context) {
            super(context);
            this.density = resolveLiveDensity();
            setWillNotDraw(false);
            setClickable(false);
            setFocusable(false);

            linePaint.setStyle(Paint.Style.STROKE);
            linePaint.setStrokeCap(Paint.Cap.SQUARE);

            shadowPaint.setStyle(Paint.Style.STROKE);
            shadowPaint.setStrokeCap(Paint.Cap.SQUARE);

            capsuleFillPaint.setStyle(Paint.Style.FILL);
            capsuleStrokePaint.setStyle(Paint.Style.STROKE);

            dividerPaint.setStyle(Paint.Style.STROKE);
            dividerPaint.setStrokeCap(Paint.Cap.ROUND);
            dividerPaint.setColor(COLOR_DRAWER_DIVIDER);

            btnFillPaint.setStyle(Paint.Style.FILL);
            btnStrokePaint.setStyle(Paint.Style.STROKE);

            btnIconPaint.setStyle(Paint.Style.STROKE);
            btnIconPaint.setStrokeCap(Paint.Cap.ROUND);
            btnIconPaint.setStrokeJoin(Paint.Join.ROUND);

            btnTextPaint.setTextAlign(Paint.Align.CENTER);
            refreshTextTypeface(context);

            dotFillPaint.setStyle(Paint.Style.FILL);
            dotFillPaint.setColor(COLOR_BTN_ICON_ON);

            dotRingPaint.setStyle(Paint.Style.STROKE);
            dotRingPaint.setColor(COLOR_DOT_OUTLINE);
        }

        private void refreshTextTypeface(Context context) {
            Typeface tf = LocketFonts.resolveUiTypeface(context, LocketFonts.WEIGHT_BOLD);
            btnTextPaint.setTypeface(tf != null ? tf : Typeface.DEFAULT_BOLD);
        }

        private float resolveLiveDensity() {
            if (getResources() != null) {
                float d = getResources().getDisplayMetrics().density;
                if (d > 0f) {
                    this.density = d;
                    return d;
                }
            }
            return this.density > 0f ? this.density : 1f;
        }

        private float spToPx(float sp, float maxFontScale) {
            if (getResources() != null) {
                try {
                    DisplayMetrics dm = getResources().getDisplayMetrics();
                    float px = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, dm);
                    float cap = sp * density * maxFontScale;
                    return Math.min(px, cap);
                } catch (RuntimeException ignored) {
                }
            }
            return sp * density;
        }

        void scheduleDrawerAnimTick() {
            removeCallbacks(drawerAnimTick);
            postOnAnimation(drawerAnimTick);
        }

        private void scheduleHudTick() {
            if (hudTickScheduled) {
                return;
            }
            hudTickScheduled = true;
            removeCallbacks(hudAnimTick);
            postOnAnimation(hudAnimTick);
        }

        void clearScheduledTicks() {
            removeCallbacks(drawerAnimTick);
            removeCallbacks(hudAnimTick);
            hudTickScheduled = false;
        }

        void cancelTracking() {
            if (pendingLongPress != null) {
                removeCallbacks(pendingLongPress);
                pendingLongPress = null;
            }
            if (pressedButton != BTN_NONE) {
                pressedButton = BTN_NONE;
                invalidate();
            }
            trackingButton = BTN_NONE;
            longPressTriggered = false;
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            refreshTextTypeface(getContext());
            ViewTreeObserver vto = getViewTreeObserver();
            if (vto != null && vto.isAlive()) {
                vto.addOnGlobalLayoutListener(visibilityObserver);
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            ViewTreeObserver vto = getViewTreeObserver();
            if (vto != null && vto.isAlive()) {
                vto.removeOnGlobalLayoutListener(visibilityObserver);
            }
            cancelTracking();
            clearScheduledTicks();
            super.onDetachedFromWindow();
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (event == null) {
                return false;
            }
            resolveLiveDensity();
            int[] visibleIcons = resolveVisibleIcons();
            boolean active = shouldShowDrawer(
                    LocketSettings.isViewfinderDrawerPatchApplied(),
                    LocketSettings.isPaused(),
                    LocketSettings.VIEWFINDER_ICONS_VISIBLE.get(),
                    LocketCameraControls.isReviewScreen(),
                    LocketHistoryBridge.isHistoryScreenActive(),
                    LocketCameraControls.isControlsVisible(),
                    visibleIcons.length
            );
            if (!active) {
                resetDrawerImmediate();
                cancelTracking();
                return false;
            }

            int action = event.getActionMasked();
            float x = event.getX();
            float y = event.getY();
            float w = getWidth();
            float h = getHeight();
            if (w <= 0f || h <= 0f) {
                return false;
            }

            if (action == MotionEvent.ACTION_DOWN) {
                cancelTracking();
                int hitButton = BTN_NONE;
                if (!drawerExpanded) {
                    float[] anchor = computeDrawerAnchorRect(w, h, density);
                    if (anchor.length == 4) {
                        float cx = (anchor[0] + anchor[2]) * 0.5f;
                        float cy = (anchor[1] + anchor[3]) * 0.5f;
                        float half = BTN_HIT_HALF_DP * density;
                        if (Math.abs(x - cx) <= half && Math.abs(y - cy) <= half) {
                            hitButton = BTN_DRAWER;
                        }
                    }
                } else {
                    float[] capsule = computeDrawerCapsuleRect(w, h, density, visibleIcons.length, 1f);
                    float pad = CAPSULE_HIT_PAD_DP * density;
                    if (capsule.length == 4
                            && x >= capsule[0] - pad && x <= capsule[2] + pad
                            && y >= capsule[1] - pad && y <= capsule[3] + pad) {
                        hitButton = resolveExpandedHitButton(w, h, density, visibleIcons, y);
                    } else {
                        // Tapped outside expanded capsule: collapse smoothly without consuming touch!
                        setDrawerExpanded(this, false);
                        return false;
                    }
                }

                if (hitButton == BTN_NONE) {
                    return false;
                }

                trackingButton = hitButton;
                pressedButton = hitButton;
                downX = x;
                downY = y;
                longPressTriggered = false;
                invalidate();

                if (hitButton == BTN_EXPOSURE || hitButton == BTN_GRID || hitButton == BTN_TIMER) {
                    final int targetBtn = hitButton;
                    Runnable lp = () -> {
                        if (trackingButton != targetBtn || pressedButton != targetBtn) {
                            return;
                        }
                        longPressTriggered = true;
                        handleLongPress(targetBtn);
                        performSafeHaptic(this, HapticFeedbackConstants.LONG_PRESS);
                        pressedButton = BTN_NONE;
                        invalidate();
                    };
                    pendingLongPress = lp;
                    postDelayed(lp, LONG_PRESS_MS);
                }
                return true;
            }

            if (trackingButton == BTN_NONE) {
                return false;
            }

            if (action == MotionEvent.ACTION_POINTER_DOWN) {
                cancelTracking();
                return false;
            }

            if (action == MotionEvent.ACTION_MOVE) {
                float slop = 12f * density;
                float dx = x - downX;
                float dy = y - downY;
                if ((dx * dx + dy * dy) > (slop * slop)
                        || !isPointInsideTrackedTarget(w, h, visibleIcons, x, y)) {
                    if (pendingLongPress != null) {
                        removeCallbacks(pendingLongPress);
                        pendingLongPress = null;
                    }
                    if (pressedButton != BTN_NONE) {
                        pressedButton = BTN_NONE;
                        invalidate();
                    }
                }
                return true;
            }

            if (action == MotionEvent.ACTION_UP) {
                int btn = trackingButton;
                boolean shouldTap = !longPressTriggered
                        && pressedButton == btn
                        && isPointInsideTrackedTarget(w, h, visibleIcons, x, y);
                cancelTracking();
                if (shouldTap) {
                    handleTap(btn);
                }
                return true;
            }

            if (action == MotionEvent.ACTION_CANCEL) {
                cancelTracking();
                return true;
            }

            return true;
        }

        private int resolveExpandedHitButton(
                float w,
                float h,
                float d,
                int[] visibleIcons,
                float localY
        ) {
            float s = computeDrawerLayoutScale(h, d, visibleIcons.length);
            float[] handleRect = computeDrawerHandleRect(w, h, d, visibleIcons.length, 1f);
            if (handleRect.length == 4
                    && localY >= handleRect[1] - DRAWER_DIVIDER_H_DP * 0.5f * d * s) {
                return BTN_DRAWER;
            }
            int bestBtn = BTN_DRAWER;
            float bestDist = Float.MAX_VALUE;
            for (int i = 0; i < visibleIcons.length; i++) {
                float[] r = computeDrawerIconRect(w, h, d, i, visibleIcons.length, 1f);
                if (r.length == 4) {
                    float cy = (r[1] + r[3]) * 0.5f;
                    float dist = Math.abs(localY - cy);
                    if (dist < bestDist) {
                        bestDist = dist;
                        bestBtn = visibleIcons[i];
                    }
                }
            }
            return bestBtn;
        }

        private boolean isPointInsideTrackedTarget(
                float w,
                float h,
                int[] visibleIcons,
                float x,
                float y
        ) {
            if (!drawerExpanded) {
                float[] anchor = computeDrawerAnchorRect(w, h, density);
                if (anchor.length < 4) {
                    return false;
                }
                float cx = (anchor[0] + anchor[2]) * 0.5f;
                float cy = (anchor[1] + anchor[3]) * 0.5f;
                float half = BTN_HIT_HALF_DP * density;
                return Math.abs(x - cx) <= half && Math.abs(y - cy) <= half;
            }
            float[] capsule = computeDrawerCapsuleRect(w, h, density, visibleIcons.length, 1f);
            if (capsule.length < 4) {
                return false;
            }
            float pad = CAPSULE_HIT_PAD_DP * density;
            return x >= capsule[0] - pad && x <= capsule[2] + pad
                    && y >= capsule[1] - pad && y <= capsule[3] + pad;
        }

        private void handleTap(int btn) {
            Context ctx = getContext();
            Activity activity = activityRef.get();
            if (btn == BTN_DRAWER) {
                setDrawerExpanded(this, !drawerExpanded);
                performSafeHaptic(this, HapticFeedbackConstants.KEYBOARD_TAP);
            } else if (btn == BTN_EXPOSURE) {
                currentEvTenths = cycleNextExposureTenths(currentEvTenths);
                applyCurrentExposureLive();
                showHudPill(this, formatEvLabel(currentEvTenths));
                performSafeHaptic(this, HapticFeedbackConstants.KEYBOARD_TAP);
                invalidate();
            } else if (btn == BTN_GRID) {
                boolean next = !LocketSettings.CAMERA_GRID_OVERLAY.get();
                LocketSettings.CAMERA_GRID_OVERLAY.set(ctx, next);
                if (isAlive(activity)) {
                    LocketGridOverlay.apply(activity);
                }
                syncLegacyGridViewVisibility(decorRef.get());
                performSafeHaptic(this, HapticFeedbackConstants.KEYBOARD_TAP);
                invalidate();
            } else if (btn == BTN_TIMER) {
                int current = currentTimerSecondsLive();
                int next = cycleNextTimerSec(current);
                if (next <= 0) {
                    LocketSettings.CAMERA_TIMER_ENABLED.set(ctx, false);
                } else {
                    LocketSettings.TIMER_SECONDS.set(ctx, next);
                    LocketSettings.CAMERA_TIMER_ENABLED.set(ctx, true);
                }
                if (isAlive(activity)) {
                    LocketTimer.apply(activity);
                    LocketTimer.refresh(activity);
                }
                performSafeHaptic(this, HapticFeedbackConstants.KEYBOARD_TAP);
                invalidate();
            } else if (btn == BTN_MIC) {
                Context permCtx = isAlive(activity) ? activity : ctx;
                boolean currentlyEnabled = LocketSettings.MICROPHONE.get();
                boolean hasPerm = hasMicPermission(permCtx);
                if (!currentlyEnabled) {
                    LocketSettings.MICROPHONE.set(ctx, true);
                    if (isAlive(activity)) {
                        LocketMicrophone.requestIfNeeded(activity, true);
                    }
                    showSafeToast(ctx, hasPerm
                            ? "Mic ON \u2014 next video records audio"
                            : "Grant Microphone permission to record audio");
                } else if (!hasPerm) {
                    if (isAlive(activity)) {
                        LocketMicrophone.requestIfNeeded(activity, true);
                    }
                    showSafeToast(ctx, "Grant Microphone permission to record audio");
                } else {
                    LocketSettings.MICROPHONE.set(ctx, false);
                    showSafeToast(ctx, "Mic OFF \u2014 next video is silent");
                }
                performSafeHaptic(this, HapticFeedbackConstants.KEYBOARD_TAP);
                invalidate();
            } else if (btn == BTN_DRAFTS) {
                setDrawerExpanded(this, false);
                performSafeHaptic(this, HapticFeedbackConstants.KEYBOARD_TAP);
                if (isAlive(activity)) {
                    LocketDraftDialog.show(activity, () -> {
                        LocketDraftOverlay.refresh(activity);
                        refresh();
                    });
                }
            }
        }

        private void handleLongPress(int btn) {
            Context ctx = getContext();
            Activity activity = activityRef.get();
            if (btn == BTN_EXPOSURE) {
                currentEvTenths = 0;
                applyCurrentExposureLive();
                showHudPill(this, formatEvLabel(0));
            } else if (btn == BTN_GRID) {
                String next = cycleNextGridStyle(currentGridStyle);
                saveGridStyle(ctx, next);
                if (!LocketSettings.CAMERA_GRID_OVERLAY.get()) {
                    LocketSettings.CAMERA_GRID_OVERLAY.set(ctx, true);
                }
                if (isAlive(activity)) {
                    LocketGridOverlay.apply(activity);
                }
                syncLegacyGridViewVisibility(decorRef.get());
                showHudPill(this, formatGridStyleLabel(next));
            } else if (btn == BTN_TIMER) {
                int current = currentTimerSecondsLive();
                int last = LocketSettings.TIMER_SECONDS.get();
                int next = toggleTimerHoldSec(current, last);
                if (next <= 0) {
                    LocketSettings.CAMERA_TIMER_ENABLED.set(ctx, false);
                } else {
                    LocketSettings.TIMER_SECONDS.set(ctx, next);
                    LocketSettings.CAMERA_TIMER_ENABLED.set(ctx, true);
                }
                if (isAlive(activity)) {
                    LocketTimer.apply(activity);
                    LocketTimer.refresh(activity);
                }
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            resolveLiveDensity();
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) {
                return;
            }
            int[] visibleIcons = resolveVisibleIcons();
            boolean showDrawer = shouldShowDrawer(
                    LocketSettings.isViewfinderDrawerPatchApplied(),
                    LocketSettings.isPaused(),
                    LocketSettings.VIEWFINDER_ICONS_VISIBLE.get(),
                    LocketCameraControls.isReviewScreen(),
                    LocketHistoryBridge.isHistoryScreenActive(),
                    LocketCameraControls.isControlsVisible(),
                    visibleIcons.length
            );
            if (!showDrawer) {
                return;
            }

            boolean gridEnabled = LocketSettings.CAMERA_GRID_OVERLAY.isApplied()
                    && LocketSettings.CAMERA_GRID_OVERLAY.get();
            String style = normalizeGridStyle(currentGridStyle);
            if (gridEnabled && !STYLE_THIRDS.equals(style)) {
                drawCustomGridGuides(canvas, (float) w, (float) h, style);
            }

            refreshTextTypeface(getContext());
            drawCollapsibleDrawer(canvas, (float) w, (float) h, visibleIcons, gridEnabled, style);

            long nowMs = safeUptimeMillis();
            if (hudPillText != null && nowMs < hudPillUntilMs) {
                boolean topPillLikelyVisible = LocketSettings.QUICK_ACTION_PILL.isActive();
                drawHudPill(canvas, (float) w, hudPillText, hudPillUntilMs - nowMs, topPillLikelyVisible);
            }
        }

        private void drawCustomGridGuides(Canvas canvas, float w, float h, String style) {
            float[] lines = computeGuideSegments(style, w, h);
            if (lines.length < 4) {
                return;
            }
            int whiteAlpha = 0x66;
            int shadowAlpha = Math.max(12, Math.round(whiteAlpha * 0.45f));
            shadowPaint.setColor(shadowAlpha << 24);
            shadowPaint.setStrokeWidth(Math.max(2f, 2.0f * density));
            linePaint.setColor((whiteAlpha << 24) | 0x00FFFFFF);
            linePaint.setStrokeWidth(Math.max(1f, 1.0f * density));
            canvas.drawLines(lines, shadowPaint);
            canvas.drawLines(lines, linePaint);
        }

        private void drawCollapsibleDrawer(
                Canvas canvas,
                float width,
                float height,
                int[] visibleIcons,
                boolean gridEnabled,
                String style
        ) {
            float progress = computeCurrentDrawerProgress();
            float[] capsule = computeDrawerCapsuleRect(width, height, density, visibleIcons.length, progress);
            if (capsule.length < 4) {
                return;
            }
            float radius = (capsule[2] - capsule[0]) * 0.5f;
            float[] handleRect = computeDrawerHandleRect(width, height, density, visibleIcons.length, progress);
            float handleCx = (handleRect[0] + handleRect[2]) * 0.5f;
            float handleCy = (handleRect[1] + handleRect[3]) * 0.5f;
            boolean anyActive = hasAnyActiveToolLive(visibleIcons, getContext());

            canvas.save();
            if (pressedButton == BTN_DRAWER && progress < 0.05f) {
                canvas.scale(0.90f, 0.90f, handleCx, handleCy);
            }

            // Capsule fill: collapsed 0x33000000 -> expanded 0xB3000000
            scratchRectF.set(capsule[0], capsule[1], capsule[2], capsule[3]);
            int collapsedAlpha = COLOR_DRAWER_BG_COLLAPSED >>> 24;
            int expandedAlpha = COLOR_DRAWER_BG_EXPANDED >>> 24;
            int bgAlpha = Math.round(collapsedAlpha + (expandedAlpha - collapsedAlpha) * progress);
            capsuleFillPaint.setColor(bgAlpha << 24);
            canvas.drawRoundRect(scratchRectF, radius, radius, capsuleFillPaint);

            // Capsule border: no stroke idle collapsed; 1.15dp gold rim if active collapsed; 1dp 0x3DFFFFFF expanded
            boolean goldRimCollapsed = anyActive && progress < 0.5f;
            if (goldRimCollapsed || progress > 0.01f) {
                float strokeW = (goldRimCollapsed ? 1.15f : 1.0f) * density;
                capsuleStrokePaint.setStrokeWidth(strokeW);
                capsuleStrokePaint.setColor(goldRimCollapsed
                        ? COLOR_BTN_STROKE_ON
                        : withAlpha(COLOR_DRAWER_STROKE, progress));
                float halfStroke = strokeW * 0.5f;
                scratchRectF.set(
                        capsule[0] + halfStroke,
                        capsule[1] + halfStroke,
                        capsule[2] - halfStroke,
                        capsule[3] - halfStroke
                );
                canvas.drawRoundRect(scratchRectF, radius - halfStroke, radius - halfStroke, capsuleStrokePaint);
            }

            // Clipped interior tool slots + hairline divider
            if (progress > 0.05f) {
                float iconAlpha = Math.max(0f, Math.min(1f, (progress - 0.12f) / 0.88f));
                canvas.save();
                clipPath.reset();
                scratchRectF.set(capsule[0], capsule[1], capsule[2], capsule[3]);
                clipPath.addRoundRect(scratchRectF, radius, radius, Path.Direction.CW);
                canvas.clipPath(clipPath);

                int timerSec = currentTimerSecondsLive();
                boolean micEffectiveOn = isMicEffectivelyOn(getContext());
                int draftCount = LocketDraftStore.getDraftCountFast();

                for (int i = 0; i < visibleIcons.length; i++) {
                    float[] slot = computeDrawerIconRect(width, height, density, i, visibleIcons.length, progress);
                    if (slot.length == 4) {
                        int iconId = visibleIcons[i];
                        if (iconId == BTN_EXPOSURE) {
                            drawDrawerExposureItem(canvas, slot, currentEvTenths, iconAlpha);
                        } else if (iconId == BTN_GRID) {
                            drawDrawerGridItem(canvas, slot, gridEnabled, style, iconAlpha);
                        } else if (iconId == BTN_TIMER) {
                            drawDrawerTimerItem(canvas, slot, timerSec, iconAlpha);
                        } else if (iconId == BTN_MIC) {
                            drawDrawerMicItem(canvas, slot, micEffectiveOn, iconAlpha);
                        } else if (iconId == BTN_DRAFTS) {
                            drawDrawerDraftsItem(canvas, slot, draftCount, iconAlpha);
                        }
                    }
                }

                float s = computeDrawerLayoutScale(height, density, visibleIcons.length);
                float divY = capsule[3]
                        - (DRAWER_PAD_V_DP + DRAWER_ICON_SIZE_DP + DRAWER_DIVIDER_H_DP * 0.5f) * density * s;
                float divHalfW = 8.5f * density * s;
                dividerPaint.setStrokeWidth(1.0f * density);
                dividerPaint.setAlpha(Math.round(0x2E * iconAlpha));
                canvas.drawLine(handleCx - divHalfW, divY, handleCx + divHalfW, divY, dividerPaint);

                canvas.restore();
            }

            // Morphing '^' -> 'v' chevron (rotates 180 deg smoothly with progress)
            canvas.save();
            float collapsedScale = resolveDrawerCollapsedSizeDp(height, density) / BTN_SIZE_DP;
            float expandedScale = computeDrawerLayoutScale(height, density, visibleIcons.length);
            float chevLayoutScale = collapsedScale + (expandedScale - collapsedScale) * progress;
            if (pressedButton == BTN_DRAWER && progress >= 0.05f) {
                canvas.scale(0.86f * chevLayoutScale, 0.86f * chevLayoutScale, handleCx, handleCy);
            } else if (chevLayoutScale < 0.999f) {
                canvas.scale(chevLayoutScale, chevLayoutScale, handleCx, handleCy);
            }
            canvas.rotate(180f * progress, handleCx, handleCy);
            btnIconPaint.setColor(COLOR_CHEVRON);
            btnIconPaint.setStrokeWidth(1.85f * density);
            float chevW = 5.2f * density;
            float chevH = 3.2f * density;
            canvas.drawLine(handleCx - chevW, handleCy + chevH * 0.5f, handleCx, handleCy - chevH * 0.7f, btnIconPaint);
            canvas.drawLine(handleCx, handleCy - chevH * 0.7f, handleCx + chevW, handleCy + chevH * 0.5f, btnIconPaint);
            canvas.restore();

            // Active top-left gold indicator dot on collapsed '^' circle
            if (anyActive && progress < 0.35f) {
                float dotAlpha = 1f - (progress / 0.35f);
                float dotR = 3.0f * density * collapsedScale;
                float dotOffset = 5.5f * density * collapsedScale;
                float dotCx = capsule[0] + dotOffset;
                float dotCy = capsule[1] + dotOffset;
                dotRingPaint.setStrokeWidth(1.4f * density);
                dotRingPaint.setAlpha(Math.round(0xD9 * dotAlpha));
                dotFillPaint.setColor(COLOR_BTN_ICON_ON);
                dotFillPaint.setAlpha(Math.round(0xFF * dotAlpha));
                canvas.drawCircle(dotCx, dotCy, dotR + 0.7f * density, dotRingPaint);
                canvas.drawCircle(dotCx, dotCy, dotR, dotFillPaint);
            }

            canvas.restore();
        }

        private void scaleDrawerGlyphToSlot(Canvas canvas, float[] rect, float cx, float cy) {
            float glyphScale = (rect[2] - rect[0]) / (DRAWER_ICON_SIZE_DP * density);
            if (glyphScale > 0f && glyphScale < 0.999f) {
                canvas.scale(glyphScale, glyphScale, cx, cy);
            }
        }

        private void drawDrawerExposureItem(Canvas canvas, float[] rect, int evTenths, float alphaFactor) {
            float cx = (rect[0] + rect[2]) * 0.5f;
            float cy = (rect[1] + rect[3]) * 0.5f;
            float radius = (rect[2] - rect[0]) * 0.5f;
            boolean active = evTenths != 0;

            canvas.save();
            float scale = (0.86f + 0.14f * alphaFactor) * (pressedButton == BTN_EXPOSURE ? 0.90f : 1.0f);
            canvas.scale(scale, scale, cx, cy);

            btnFillPaint.setColor(withAlpha(active ? COLOR_BTN_BG_ON : COLOR_BTN_BG_OFF, alphaFactor));
            canvas.drawCircle(cx, cy, radius, btnFillPaint);

            btnStrokePaint.setColor(withAlpha(active ? COLOR_BTN_STROKE_ON : COLOR_BTN_STROKE_OFF, alphaFactor));
            btnStrokePaint.setStrokeWidth((active ? 1.15f : 0.9f) * density);
            canvas.drawCircle(cx, cy, radius - btnStrokePaint.getStrokeWidth() * 0.5f, btnStrokePaint);
            scaleDrawerGlyphToSlot(canvas, rect, cx, cy);

            String label = formatEvCompact(evTenths);
            btnTextPaint.setColor(withAlpha(active ? COLOR_BTN_ICON_ON : COLOR_BTN_ICON_OFF, alphaFactor));
            btnTextPaint.setTextSize(spToPx(label.length() >= 4 ? 9.2f : 10.5f, 1.15f));
            Paint.FontMetrics fm = btnTextPaint.getFontMetrics();
            float baseline = cy - (fm.ascent + fm.descent) * 0.5f;
            canvas.drawText(label, cx, baseline, btnTextPaint);

            canvas.restore();
        }

        private void drawDrawerGridItem(
                Canvas canvas,
                float[] rect,
                boolean gridEnabled,
                String style,
                float alphaFactor
        ) {
            float cx = (rect[0] + rect[2]) * 0.5f;
            float cy = (rect[1] + rect[3]) * 0.5f;
            float radius = (rect[2] - rect[0]) * 0.5f;

            canvas.save();
            float scale = (0.86f + 0.14f * alphaFactor) * (pressedButton == BTN_GRID ? 0.90f : 1.0f);
            canvas.scale(scale, scale, cx, cy);

            btnFillPaint.setColor(withAlpha(gridEnabled ? COLOR_BTN_BG_ON : COLOR_BTN_BG_OFF, alphaFactor));
            canvas.drawCircle(cx, cy, radius, btnFillPaint);

            btnStrokePaint.setColor(withAlpha(gridEnabled ? COLOR_BTN_STROKE_ON : COLOR_BTN_STROKE_OFF, alphaFactor));
            btnStrokePaint.setStrokeWidth((gridEnabled ? 1.15f : 0.9f) * density);
            canvas.drawCircle(cx, cy, radius - btnStrokePaint.getStrokeWidth() * 0.5f, btnStrokePaint);
            scaleDrawerGlyphToSlot(canvas, rect, cx, cy);

            float halfIcon = 6.6f * density;
            float left = cx - halfIcon;
            float top = cy - halfIcon;
            float right = cx + halfIcon;
            float bottom = cy + halfIcon;

            btnIconPaint.setColor(withAlpha(gridEnabled ? COLOR_BTN_ICON_ON : COLOR_BTN_ICON_OFF, alphaFactor));
            btnIconPaint.setStrokeWidth(1.3f * density);

            String resolved = normalizeGridStyle(style);
            if (STYLE_CROSSHAIR.equals(resolved)) {
                float gap = 2.0f * density;
                canvas.drawLine(left, cy, cx - gap, cy, btnIconPaint);
                canvas.drawLine(cx + gap, cy, right, cy, btnIconPaint);
                canvas.drawLine(cx, top, cx, cy - gap, btnIconPaint);
                canvas.drawLine(cx, cy + gap, cx, bottom, btnIconPaint);
            } else {
                float r = 2.0f * density;
                scratchRectF.set(left, top, right, bottom);
                canvas.drawRoundRect(scratchRectF, r, r, btnIconPaint);
                float span = right - left;
                if (STYLE_GRID4.equals(resolved)) {
                    for (int i = 1; i <= 3; i++) {
                        float f = i * 0.25f;
                        canvas.drawLine(left + span * f, top, left + span * f, bottom, btnIconPaint);
                        canvas.drawLine(left, top + span * f, right, top + span * f, btnIconPaint);
                    }
                } else if (STYLE_GOLDEN.equals(resolved)) {
                    canvas.drawLine(left + span * GOLDEN_LOWER, top, left + span * GOLDEN_LOWER, bottom, btnIconPaint);
                    canvas.drawLine(left + span * GOLDEN_UPPER, top, left + span * GOLDEN_UPPER, bottom, btnIconPaint);
                    canvas.drawLine(left, top + span * GOLDEN_LOWER, right, top + span * GOLDEN_LOWER, btnIconPaint);
                    canvas.drawLine(left, top + span * GOLDEN_UPPER, right, top + span * GOLDEN_UPPER, btnIconPaint);
                } else {
                    float t1 = span / 3f;
                    float t2 = span * 2f / 3f;
                    canvas.drawLine(left + t1, top, left + t1, bottom, btnIconPaint);
                    canvas.drawLine(left + t2, top, left + t2, bottom, btnIconPaint);
                    canvas.drawLine(left, top + t1, right, top + t1, btnIconPaint);
                    canvas.drawLine(left, top + t2, right, top + t2, btnIconPaint);
                }
            }

            canvas.restore();
        }

        private void drawDrawerTimerItem(Canvas canvas, float[] rect, int timerSec, float alphaFactor) {
            float cx = (rect[0] + rect[2]) * 0.5f;
            float cy = (rect[1] + rect[3]) * 0.5f;
            float radius = (rect[2] - rect[0]) * 0.5f;
            boolean active = timerSec > 0;

            canvas.save();
            float scale = (0.86f + 0.14f * alphaFactor) * (pressedButton == BTN_TIMER ? 0.90f : 1.0f);
            canvas.scale(scale, scale, cx, cy);

            btnFillPaint.setColor(withAlpha(active ? COLOR_BTN_BG_ON : COLOR_BTN_BG_OFF, alphaFactor));
            canvas.drawCircle(cx, cy, radius, btnFillPaint);

            btnStrokePaint.setColor(withAlpha(active ? COLOR_BTN_STROKE_ON : COLOR_BTN_STROKE_OFF, alphaFactor));
            btnStrokePaint.setStrokeWidth((active ? 1.15f : 0.9f) * density);
            canvas.drawCircle(cx, cy, radius - btnStrokePaint.getStrokeWidth() * 0.5f, btnStrokePaint);
            scaleDrawerGlyphToSlot(canvas, rect, cx, cy);

            if (active) {
                String label = timerSec + "s";
                btnTextPaint.setColor(withAlpha(COLOR_BTN_ICON_ON, alphaFactor));
                btnTextPaint.setTextSize(spToPx(label.length() >= 3 ? 10.0f : 11.0f, 1.15f));
                Paint.FontMetrics fm = btnTextPaint.getFontMetrics();
                float baseline = cy - (fm.ascent + fm.descent) * 0.5f;
                canvas.drawText(label, cx, baseline, btnTextPaint);
            } else {
                btnIconPaint.setColor(withAlpha(COLOR_BTN_ICON_OFF, alphaFactor));
                btnIconPaint.setStrokeWidth(1.4f * density);
                float faceR = 5.7f * density;
                float faceCy = cy + 1.0f * density;
                canvas.drawCircle(cx, faceCy, faceR, btnIconPaint);
                float crownY = faceCy - faceR - 2.2f * density;
                canvas.drawLine(cx - 2.1f * density, crownY, cx + 2.1f * density, crownY, btnIconPaint);
                canvas.drawLine(cx, crownY, cx, faceCy - faceR, btnIconPaint);
                canvas.drawLine(cx, faceCy, cx + 2.8f * density, faceCy - 2.4f * density, btnIconPaint);
            }

            canvas.restore();
        }

        private void drawDrawerMicItem(Canvas canvas, float[] rect, boolean micEnabled, float alphaFactor) {
            float cx = (rect[0] + rect[2]) * 0.5f;
            float cy = (rect[1] + rect[3]) * 0.5f;
            float radius = (rect[2] - rect[0]) * 0.5f;

            canvas.save();
            float scale = (0.86f + 0.14f * alphaFactor) * (pressedButton == BTN_MIC ? 0.90f : 1.0f);
            canvas.scale(scale, scale, cx, cy);

            btnFillPaint.setColor(withAlpha(micEnabled ? COLOR_BTN_BG_ON : COLOR_BTN_BG_OFF, alphaFactor));
            canvas.drawCircle(cx, cy, radius, btnFillPaint);

            btnStrokePaint.setColor(withAlpha(micEnabled ? COLOR_BTN_STROKE_ON : COLOR_BTN_STROKE_OFF, alphaFactor));
            btnStrokePaint.setStrokeWidth((micEnabled ? 1.15f : 0.9f) * density);
            canvas.drawCircle(cx, cy, radius - btnStrokePaint.getStrokeWidth() * 0.5f, btnStrokePaint);
            scaleDrawerGlyphToSlot(canvas, rect, cx, cy);

            btnIconPaint.setColor(withAlpha(micEnabled ? COLOR_BTN_ICON_ON : COLOR_BTN_ICON_OFF, alphaFactor));
            btnIconPaint.setStrokeWidth(1.35f * density);

            // Microphone capsule
            float capHalfW = 2.3f * density;
            float capTop = cy - 6.2f * density;
            float capBottom = cy + 0.8f * density;
            scratchRectF.set(cx - capHalfW, capTop, cx + capHalfW, capBottom);
            canvas.drawRoundRect(scratchRectF, capHalfW, capHalfW, btnIconPaint);

            // U-shaped cradle arc
            float arcHalfW = 4.4f * density;
            float arcTop = cy - 3.6f * density;
            float arcBottom = cy + 3.2f * density;
            scratchRectF.set(cx - arcHalfW, arcTop, cx + arcHalfW, arcBottom);
            canvas.drawArc(scratchRectF, 0f, 180f, false, btnIconPaint);

            // Stand stem and base foot
            float footY = cy + 6.0f * density;
            canvas.drawLine(cx, arcBottom, cx, footY, btnIconPaint);
            canvas.drawLine(cx - 2.5f * density, footY, cx + 2.5f * density, footY, btnIconPaint);

            // Diagonal slash when muted or missing RECORD_AUDIO permission
            if (!micEnabled) {
                btnIconPaint.setStrokeWidth(1.45f * density);
                float slash = 5.6f * density;
                canvas.drawLine(cx - slash, cy - slash, cx + slash, cy + slash, btnIconPaint);
            }

            canvas.restore();
        }

        private void drawDrawerDraftsItem(Canvas canvas, float[] rect, int draftCount, float alphaFactor) {
            float cx = (rect[0] + rect[2]) * 0.5f;
            float cy = (rect[1] + rect[3]) * 0.5f;
            float radius = (rect[2] - rect[0]) * 0.5f;
            boolean active = draftCount > 0;

            canvas.save();
            float scale = (0.86f + 0.14f * alphaFactor) * (pressedButton == BTN_DRAFTS ? 0.90f : 1.0f);
            canvas.scale(scale, scale, cx, cy);

            btnFillPaint.setColor(withAlpha(active ? COLOR_BTN_BG_ON : COLOR_BTN_BG_OFF, alphaFactor));
            canvas.drawCircle(cx, cy, radius, btnFillPaint);

            btnStrokePaint.setColor(withAlpha(active ? COLOR_BTN_STROKE_ON : COLOR_BTN_STROKE_OFF, alphaFactor));
            btnStrokePaint.setStrokeWidth((active ? 1.15f : 0.9f) * density);
            canvas.drawCircle(cx, cy, radius - btnStrokePaint.getStrokeWidth() * 0.5f, btnStrokePaint);
            scaleDrawerGlyphToSlot(canvas, rect, cx, cy);

            // Crisp document/draft tray glyph
            btnIconPaint.setColor(withAlpha(active ? COLOR_BTN_ICON_ON : COLOR_BTN_ICON_OFF, alphaFactor));
            btnIconPaint.setStrokeWidth(1.35f * density);
            float docHalfW = 4.9f * density;
            float docHalfH = 5.8f * density;
            scratchRectF.set(cx - docHalfW, cy - docHalfH, cx + docHalfW, cy + docHalfH);
            canvas.drawRoundRect(scratchRectF, 1.8f * density, 1.8f * density, btnIconPaint);
            float lineL = cx - 2.6f * density;
            float lineR = cx + 2.6f * density;
            canvas.drawLine(lineL, cy - 1.9f * density, lineR, cy - 1.9f * density, btnIconPaint);
            canvas.drawLine(lineL, cy + 0.6f * density, lineR, cy + 0.6f * density, btnIconPaint);
            canvas.drawLine(lineL, cy + 3.1f * density, cx + 0.8f * density, cy + 3.1f * density, btnIconPaint);

            // Gold count pill badge when drafts are saved
            if (active) {
                String badgeLabel = draftCount > 99 ? "99+" : Integer.toString(draftCount);
                btnTextPaint.setTextSize(spToPx(7.6f, 1.15f));
                float textW = btnTextPaint.measureText(badgeLabel);
                float badgeH = 10.8f * density;
                float badgeW = Math.max(badgeH, textW + 4.8f * density);
                float badgeCx = cx + 9.4f * density;
                float badgeCy = cy - 9.2f * density;
                float badgeR = badgeH * 0.5f;

                scratchRectF.set(
                        badgeCx - badgeW * 0.5f,
                        badgeCy - badgeH * 0.5f,
                        badgeCx + badgeW * 0.5f,
                        badgeCy + badgeH * 0.5f
                );
                dotFillPaint.setColor(withAlpha(COLOR_BTN_ICON_ON, alphaFactor));
                canvas.drawRoundRect(scratchRectF, badgeR, badgeR, dotFillPaint);

                dotRingPaint.setStrokeWidth(1.0f * density);
                dotRingPaint.setAlpha(Math.round(0xD9 * alphaFactor));
                canvas.drawRoundRect(scratchRectF, badgeR, badgeR, dotRingPaint);

                btnTextPaint.setColor(withAlpha(COLOR_BADGE_TEXT, alphaFactor));
                Paint.FontMetrics fm = btnTextPaint.getFontMetrics();
                float baseline = badgeCy - (fm.ascent + fm.descent) * 0.5f;
                canvas.drawText(badgeLabel, badgeCx, baseline, btnTextPaint);
            }

            canvas.restore();
        }

        private void drawHudPill(
                Canvas canvas,
                float width,
                String label,
                long remainingMs,
                boolean topPillVisible
        ) {
            if (label == null || label.isEmpty()) {
                return;
            }
            float alpha = remainingMs < HUD_FADE_MS ? Math.max(0f, remainingMs / (float) HUD_FADE_MS) : 1f;
            btnTextPaint.setTextSize(spToPx(12.5f, 1.35f));
            float textW = btnTextPaint.measureText(label);
            float padH = 14f * density;
            float pillW = textW + padH * 2f;
            float pillH = 28f * density;
            float cx = width * 0.5f;
            float top = (topPillVisible ? 66f : 16f) * density;
            float left = cx - pillW * 0.5f;
            float r = pillH * 0.5f;

            scratchRectF.set(left, top, left + pillW, top + pillH);
            capsuleFillPaint.setColor(withAlpha(COLOR_HUD_BG, alpha));
            canvas.drawRoundRect(scratchRectF, r, r, capsuleFillPaint);

            capsuleStrokePaint.setStrokeWidth(1.0f * density);
            capsuleStrokePaint.setColor(withAlpha(COLOR_BTN_STROKE_ON, alpha * 0.85f));
            canvas.drawRoundRect(scratchRectF, r, r, capsuleStrokePaint);

            btnTextPaint.setColor(withAlpha(COLOR_CHEVRON, alpha));
            Paint.FontMetrics fm = btnTextPaint.getFontMetrics();
            float baseline = (top + pillH * 0.5f) - (fm.ascent + fm.descent) * 0.5f;
            canvas.drawText(label, cx, baseline, btnTextPaint);

            if (remainingMs > 0L && remainingMs < HUD_FADE_MS && isAttachedToWindow()) {
                scheduleHudTick();
            }
        }
    }
}
