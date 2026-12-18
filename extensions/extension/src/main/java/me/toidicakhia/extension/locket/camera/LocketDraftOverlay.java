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
// Floating top-left draft pill attached to MainActivity content root.

package me.toidicakhia.extension.locket.camera;

import android.annotation.TargetApi;
import android.app.Activity;
import android.graphics.Insets;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.lang.ref.WeakReference;

import me.toidicakhia.extension.locket.LocketFonts;
import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.debug.LocketLogger;
import me.toidicakhia.extension.locket.history.LocketHistoryBridge;
import me.toidicakhia.extension.locket.ui.LocketUiKit;

/**
 * Attaches a lightweight top-left pill to {@code MainActivity}'s {@code android.R.id.content}
 * container:
 * <ul>
 *     <li>When {@link LocketDraftController#hasActiveComposerDraft()} is {@code true}, renders a
 *     gold-accent {@code DRAFT} pill that saves the active composer moment into
 *     {@link LocketDraftStore}.</li>
 *     <li>When the composer is idle, camera controls are visible, and at least one draft is saved,
 *     renders a subtle {@code Drafts (N)} pill that opens {@link LocketDraftDialog}.</li>
 *     <li>Otherwise remains {@link View#GONE}.</li>
 * </ul>
 *
 * <p>Holds {@link Activity} strictly via {@link WeakReference} and posts all view mutations to the
 * main looper so background callbacks from {@link LocketDraftController} never touch UI off-thread
 * or leak {@code MainActivity}.
 */
@SuppressWarnings("unused")
public final class LocketDraftOverlay {

    private static final String LOG_TAG = "LocketDraftOverlay";
    static final String PILL_TAG = "locket_draft_overlay_pill";

    private static final long SAVE_DEBOUNCE_MS = 900L;
    private static final long COLD_START_RESYNC_DELAY_MS = 350L;
    private static final long PREVIEW_SCAN_THROTTLE_MS = 64L;

    private static final int COLOR_GOLD = LocketUiKit.COLOR_ACCENT;
    private static final int COLOR_DRAFT_BG = 0xD91A1A1D;
    private static final int COLOR_SAVED_BG = 0xCC1C1C1E;
    private static final int COLOR_SAVED_STROKE = 0x44FFFFFF;
    private static final int COLOR_WHITE = LocketUiKit.COLOR_TEXT_PRIMARY;

    private static final int BASE_MARGIN_START_DP = 14;
    private static final int BASE_MARGIN_TOP_DP = 4;
    private static final int PILL_VISUAL_INSET_V_DP = 7;

    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static final Runnable SYNC_RUNNABLE = new Runnable() {
        @Override
        public void run() {
            syncCurrentActivityOnMain();
        }
    };
    private static final Runnable COLD_START_RESYNC_RUNNABLE = new Runnable() {
        @Override
        public void run() {
            syncCurrentActivityOnMain();
        }
    };
    private static final Runnable STATE_LISTENER = LocketDraftOverlay::scheduleSync;

    private static volatile WeakReference<Activity> activityRef = new WeakReference<>(null);
    private static volatile WeakReference<ViewGroup> cachedPreviewRootRef = new WeakReference<>(null);
    private static volatile WeakReference<View> cachedPreviewHostRef = new WeakReference<>(null);
    private static volatile long lastPreviewScanUptimeMs;
    private static volatile long lastSaveTapUptimeMs;
    private static volatile boolean lastObservedControlsVisible = true;
    private static volatile boolean lastObservedPreviewMounted;
    private static volatile boolean lastObservedHistoryActive;
    private static volatile boolean lastObservedReviewScreen;
    private static volatile boolean suppressedByDrawer;

    private LocketDraftOverlay() {
    }

    /**
     * Suppresses the standalone top-left {@code Drafts (N)} badge when another viewfinder tool
     * drawer already hosts the Drafts shortcut.
     */
    public static void setSuppressedByDrawer(boolean suppressed) {
        if (suppressedByDrawer != suppressed) {
            suppressedByDrawer = suppressed;
            scheduleSync();
        }
    }

    /**
     * Returns whether the standalone {@code Drafts (N)} badge is suppressed by the viewfinder drawer.
     */
    public static boolean isSuppressedByDrawer() {
        return suppressedByDrawer;
    }

    /**
     * Called from {@code MainActivity.onResume} to attach and sync the floating draft pill.
     */
    public static void attach(Activity activity) {
        try {
            if (!isAlive(activity)) {
                return;
            }
            LocketDraftStore.init(activity);
            activityRef = new WeakReference<>(activity);
            LocketDraftController.setStateChangeListener(STATE_LISTENER);
            LocketHistoryBridge.addChangeListener(STATE_LISTENER);

            if (Looper.myLooper() == Looper.getMainLooper()) {
                attachAndSyncOnMain(activity);
            } else {
                scheduleSync();
            }
            // Dedicated token so scheduleSync() cannot cancel the cold-start async load resync.
            MAIN_HANDLER.removeCallbacks(COLD_START_RESYNC_RUNNABLE);
            MAIN_HANDLER.postDelayed(COLD_START_RESYNC_RUNNABLE, COLD_START_RESYNC_DELAY_MS);
        } catch (Throwable error) {
            logWarn("Failed attaching draft overlay in onResume", error);
        }
    }

    /**
     * Schedules a main-thread refresh of the floating pill on the last attached activity.
     */
    public static void refresh() {
        scheduleSync();
    }

    /**
     * Updates the tracked activity (if alive) and schedules a main-thread pill refresh.
     */
    public static void refresh(Activity activity) {
        if (isAlive(activity)) {
            activityRef = new WeakReference<>(activity);
        }
        LocketDraftController.syncFromViewModel();
        scheduleSync();
    }

    private static void scheduleSync() {
        MAIN_HANDLER.removeCallbacks(SYNC_RUNNABLE);
        MAIN_HANDLER.post(SYNC_RUNNABLE);
    }

    private static void syncCurrentActivityOnMain() {
        try {
            Activity activity = activityRef.get();
            if (!isAlive(activity)) {
                return;
            }
            attachAndSyncOnMain(activity);
        } catch (Throwable error) {
            logWarn("Failed syncing draft overlay pill", error);
        }
    }

    private static void attachAndSyncOnMain(Activity activity) {
        try {
            if (!isAlive(activity)) {
                return;
            }
            View contentView = activity.findViewById(android.R.id.content);
            if (!(contentView instanceof ViewGroup)) {
                return;
            }
            ViewGroup content = (ViewGroup) contentView;
            View existing = content.findViewWithTag(PILL_TAG);
            TextView pill = existing instanceof TextView ? (TextView) existing : null;

            boolean enabled = LocketSettings.MOMENT_DRAFTS.isActive()
                    && LocketSettings.MOMENT_DRAFTS_SHOW_PILL.get();
            if (!enabled) {
                if (pill != null) {
                    pill.setVisibility(View.GONE);
                    content.removeView(pill);
                }
                cachedPreviewHostRef = new WeakReference<>(null);
                cachedPreviewRootRef = new WeakReference<>(null);
                lastPreviewScanUptimeMs = 0L;
                return;
            }

            // Attach the pill (initially GONE if hidden) whenever Moment drafts pill is enabled so
            // visibilityWatcher always observes camera-control transitions across Compose screens.
            if (pill == null) {
                pill = createAndAttachPill(activity, content);
            }

            boolean hasComposerDraft = LocketDraftController.hasActiveComposerDraft();
            boolean controlsVisible = LocketCameraControls.isControlsVisible();
            boolean reviewScreen = LocketCameraControls.isReviewScreen();
            boolean historyActive = LocketHistoryBridge.isHistoryScreenActive();
            boolean suppressed = suppressedByDrawer;
            int draftCount = LocketDraftStore.getDraftCountFast();
            boolean canShowSavedBadge = !hasComposerDraft
                    && controlsVisible
                    && !reviewScreen
                    && !historyActive
                    && !suppressed
                    && draftCount > 0;
            boolean previewMounted = canShowSavedBadge && resolvePreviewMounted(content);
            lastObservedControlsVisible = controlsVisible;
            lastObservedPreviewMounted = previewMounted;
            lastObservedHistoryActive = historyActive;
            lastObservedReviewScreen = reviewScreen;
            boolean showSavedPill = canShowSavedBadge && previewMounted;

            if (!hasComposerDraft && !showSavedPill) {
                pill.setVisibility(View.GONE);
                return;
            }

            float density = resolveDensity(activity);
            if (hasComposerDraft) {
                applySaveDraftStyle(pill, density);
                pill.setText("DRAFT");
                pill.setContentDescription("Save current moment to drafts");
                pill.setOnClickListener(v -> handleSaveDraftTap());
            } else {
                applySavedCountStyle(pill, density);
                pill.setText("Drafts (" + draftCount + ")");
                pill.setContentDescription("Open saved drafts (" + draftCount + ")");
                pill.setOnClickListener(v -> handleOpenDraftsTap());
            }
            pill.setVisibility(View.VISIBLE);
            pill.bringToFront();
        } catch (Throwable error) {
            logWarn("Draft overlay sync failed", error);
        }
    }

    private static TextView createAndAttachPill(Activity activity, ViewGroup content) {
        float density = resolveDensity(activity);
        TextView pill = new TextView(activity);
        pill.setTag(PILL_TAG);
        pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        pill.setTypeface(resolveBoldFont(activity));
        pill.setGravity(Gravity.CENTER);
        pill.setSingleLine(true);
        pill.setClickable(true);
        pill.setFocusable(true);
        int minTouchPx = dp(density, LocketUiKit.TOUCH_TARGET_DP);
        pill.setMinimumHeight(minTouchPx);
        pill.setMinimumWidth(minTouchPx);
        pill.setElevation(dp(density, 6));
        LocketUiKit.setButtonRole(pill);

        pill.setVisibility(View.GONE);

        int baseStart = dp(density, BASE_MARGIN_START_DP);
        int baseTop = dp(density, BASE_MARGIN_TOP_DP);
        int fallbackTop = resolveFallbackStatusBarHeight(activity);

        ViewGroup.MarginLayoutParams lp;
        if (content instanceof FrameLayout) {
            FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP | Gravity.START
            );
            flp.setMarginStart(baseStart);
            flp.topMargin = baseTop + fallbackTop;
            lp = flp;
        } else {
            ViewGroup.MarginLayoutParams mlp = new ViewGroup.MarginLayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            mlp.setMarginStart(baseStart);
            mlp.topMargin = baseTop + fallbackTop;
            lp = mlp;
        }

        // Track camera control visibility and preview mount flips across Compose navigation
        // without leaking Activity or content ViewGroup.
        final WeakReference<ViewGroup> contentRef = new WeakReference<>(content);
        final ViewTreeObserver.OnGlobalLayoutListener visibilityWatcher = () -> {
            if (!LocketSettings.MOMENT_DRAFTS.isActive()
                    || !LocketSettings.MOMENT_DRAFTS_SHOW_PILL.get()) {
                return;
            }
            boolean currentControls = LocketCameraControls.isControlsVisible();
            boolean currentHistory = LocketHistoryBridge.isHistoryScreenActive();
            boolean currentReview = LocketCameraControls.isReviewScreen();
            ViewGroup root = contentRef.get();
            boolean currentPreview = root != null
                    && root.isAttachedToWindow()
                    && resolvePreviewMounted(root);
            if (currentControls != lastObservedControlsVisible
                    || currentPreview != lastObservedPreviewMounted
                    || currentHistory != lastObservedHistoryActive
                    || currentReview != lastObservedReviewScreen) {
                lastObservedControlsVisible = currentControls;
                lastObservedPreviewMounted = currentPreview;
                lastObservedHistoryActive = currentHistory;
                lastObservedReviewScreen = currentReview;
                scheduleSync();
            }
        };
        pill.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                ViewTreeObserver vto = v.getViewTreeObserver();
                if (vto.isAlive()) {
                    vto.addOnGlobalLayoutListener(visibilityWatcher);
                }
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                ViewTreeObserver vto = v.getViewTreeObserver();
                if (vto.isAlive()) {
                    vto.removeOnGlobalLayoutListener(visibilityWatcher);
                }
            }
        });

        content.addView(pill, lp);

        // Observe WindowInsets without consuming them so host Compose layout is unaffected.
        pill.setOnApplyWindowInsetsListener((view, insets) -> {
            applyInsetsToPill(view, insets, baseStart, baseTop);
            return insets;
        });
        WindowInsets rootInsets = content.getRootWindowInsets();
        if (rootInsets != null) {
            applyInsetsToPill(pill, rootInsets, baseStart, baseTop);
        }
        pill.requestApplyInsets();
        return pill;
    }

    private static boolean isPreviewHostLive(View view) {
        if (view == null
                || !view.isAttachedToWindow()
                || view.getVisibility() != View.VISIBLE
                || view.getWidth() <= 0
                || view.getHeight() <= 0) {
            return false;
        }
        Rect visibleRect = new Rect();
        if (!view.getGlobalVisibleRect(visibleRect) || visibleRect.isEmpty()) {
            return false;
        }
        return visibleRect.width() > 0
                && visibleRect.height() >= Math.max(1, visibleRect.width() / 4);
    }

    private static boolean resolvePreviewMounted(ViewGroup root) {
        if (root == null) {
            return false;
        }
        long now = SystemClock.uptimeMillis();
        boolean sameRoot = cachedPreviewRootRef.get() == root;
        if (sameRoot) {
            View cached = cachedPreviewHostRef.get();
            if (isPreviewHostLive(cached)) {
                return true;
            }
            // If no cached preview host was mounted, avoid repeating full-tree DFS walks within
            // the same layout pass (e.g., visibilityWatcher -> scheduleSync -> attachAndSyncOnMain).
            if (cached == null && now - lastPreviewScanUptimeMs < PREVIEW_SCAN_THROTTLE_MS) {
                return false;
            }
        }
        View host = LocketCameraControls.findPreviewHost(root);
        cachedPreviewRootRef = new WeakReference<>(root);
        cachedPreviewHostRef = new WeakReference<>(host);
        lastPreviewScanUptimeMs = now;
        return isPreviewHostLive(host);
    }

    private static void applyInsetsToPill(
            View pill, WindowInsets insets, int baseStartPx, int baseTopPx) {
        try {
            if (pill == null || insets == null) {
                return;
            }
            boolean rtl = pill.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
            int topInset;
            int startInset;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Insets bars = ModernInsets.topAndCutout(insets);
                topInset = bars.top;
                startInset = rtl ? bars.right : bars.left;
            } else {
                topInset = readLegacyTopInset(insets);
                startInset = rtl ? readLegacyRightInset(insets) : readLegacyLeftInset(insets);
            }
            ViewGroup.LayoutParams rawLp = pill.getLayoutParams();
            if (rawLp instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) rawLp;
                int targetStart = baseStartPx + startInset;
                int targetTop = baseTopPx + topInset;
                if (mlp.getMarginStart() != targetStart || mlp.topMargin != targetTop) {
                    mlp.setMarginStart(targetStart);
                    mlp.topMargin = targetTop;
                    pill.setLayoutParams(mlp);
                }
            }
        } catch (Throwable error) {
            logWarn("Failed applying insets to draft pill", error);
        }
    }

    @SuppressWarnings("deprecation")
    private static int readLegacyTopInset(WindowInsets insets) {
        return insets.getSystemWindowInsetTop();
    }

    @SuppressWarnings("deprecation")
    private static int readLegacyLeftInset(WindowInsets insets) {
        return insets.getSystemWindowInsetLeft();
    }

    @SuppressWarnings("deprecation")
    private static int readLegacyRightInset(WindowInsets insets) {
        return insets.getSystemWindowInsetRight();
    }

    private static void applySaveDraftStyle(TextView pill, float density) {
        pill.setTextColor(COLOR_GOLD);
        applyInsetPillBackground(
                pill, density, COLOR_DRAFT_BG, Math.max(1, dp(density, 1.5f)), COLOR_GOLD);
    }

    private static void applySavedCountStyle(TextView pill, float density) {
        pill.setTextColor(COLOR_WHITE);
        applyInsetPillBackground(
                pill, density, COLOR_SAVED_BG, Math.max(1, dp(density, 1f)), COLOR_SAVED_STROKE);
    }

    private static void applyInsetPillBackground(
            TextView pill, float density, int fillColor, int strokePx, int strokeColor) {
        int radius = dp(density, 18);
        int vInset = dp(density, PILL_VISUAL_INSET_V_DP);
        GradientDrawable visual = LocketUiKit.roundedRect(fillColor, radius, strokePx, strokeColor);
        Drawable insetVisual = new InsetDrawable(visual, 0, vInset, 0, vInset);
        Drawable mask = new InsetDrawable(
                LocketUiKit.roundedRect(0xFFFFFFFF, radius), 0, vInset, 0, vInset);
        pill.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(LocketUiKit.COLOR_RIPPLE),
                insetVisual,
                mask
        ));
        pill.setPaddingRelative(
                dp(density, 12), dp(density, 6) + vInset, dp(density, 12), dp(density, 6) + vInset);
    }

    private static void handleSaveDraftTap() {
        try {
            Activity activity = activityRef.get();
            if (!isAlive(activity)) {
                return;
            }
            long now = SystemClock.uptimeMillis();
            if (now - lastSaveTapUptimeMs < SAVE_DEBOUNCE_MS) {
                return;
            }
            lastSaveTapUptimeMs = now;
            LocketDraftController.saveActiveDraft(activity, STATE_LISTENER);
        } catch (Throwable error) {
            logWarn("Failed saving draft from pill tap", error);
        }
    }

    private static void handleOpenDraftsTap() {
        try {
            Activity activity = activityRef.get();
            if (!isAlive(activity)) {
                return;
            }
            LocketDraftDialog.show(activity, STATE_LISTENER);
        } catch (Throwable error) {
            logWarn("Failed opening drafts sheet from pill tap", error);
        }
    }

    private static void logWarn(String message, Throwable error) {
        try {
            LocketLogger.w(LOG_TAG, message, error);
        } catch (Throwable ignored) {
        }
    }

    private static Typeface resolveBoldFont(Activity activity) {
        return LocketFonts.brandBold(activity);
    }

    private static int resolveFallbackStatusBarHeight(Activity activity) {
        try {
            int resId = activity.getResources()
                    .getIdentifier("status_bar_height", "dimen", "android");
            if (resId > 0) {
                return activity.getResources().getDimensionPixelSize(resId);
            }
        } catch (RuntimeException ignored) {
        }
        return 0;
    }

    private static float resolveDensity(Activity activity) {
        float d = activity.getResources().getDisplayMetrics().density;
        return d > 0f ? d : 1f;
    }

    private static int dp(float density, float value) {
        return Math.round(value * density);
    }

    private static boolean isAlive(Activity activity) {
        return activity != null && !activity.isFinishing() && !activity.isDestroyed();
    }

    @TargetApi(Build.VERSION_CODES.R)
    private static final class ModernInsets {
        static Insets topAndCutout(WindowInsets insets) {
            return insets.getInsets(
                    WindowInsets.Type.statusBars() | WindowInsets.Type.displayCutout()
            );
        }
    }
}
