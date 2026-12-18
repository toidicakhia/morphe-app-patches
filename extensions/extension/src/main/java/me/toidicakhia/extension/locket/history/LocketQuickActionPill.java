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
package me.toidicakhia.extension.locket.history;

import android.annotation.TargetApi;
import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Insets;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.lang.ref.WeakReference;

import me.toidicakhia.extension.locket.LocketFonts;
import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.camera.LocketCameraControls;
import me.toidicakhia.extension.locket.camera.LocketCompactPreviewScale;
import me.toidicakhia.extension.locket.debug.LocketLogger;
import me.toidicakhia.extension.locket.privacy.LocketGhostMode;

/**
 * Floating Quick-Action Pill matching old {@code locket-patches} geometry and interactions:
 * <ul>
 *   <li><b>Viewfinder mode</b> (top-center of camera preview; hidden on cover screens &amp; review):
 *       2 icons — <b>Bookmark</b> (tap toggles Bookmarks mode / long-press opens Vault) and
 *       <b>Search</b> (tap opens filter sheet / long-press clears active search).</li>
 *   <li><b>History mode</b> (top-center below History header; hidden on cover screens):
 *       3 icons — <b>Bookmark</b> ribbon (gold filled when current moment is bookmarked; tap toggles
 *       bookmark, long-press toggles Bookmarks mode), <b>Search</b> (gold when active; tap opens
 *       filter sheet, long-press clears search), and <b>Add to VIP</b> (hidden on own moments; gold
 *       when author is VIP; tap opens quick confirm with exact custom save folder).</li>
 *   <li><b>Active mode chip</b> directly beneath the pill whenever Search or Bookmarks mode is
 *       active (tap to clear).</li>
 * </ul>
 */
@SuppressWarnings("unused")
public final class LocketQuickActionPill {

    public static final int MASK_BOOKMARK = 1;
    public static final int MASK_SEARCH = 1 << 1;
    public static final int MASK_VIP = 1 << 2;
    public static final int MASK_GHOST_VIEW = 1 << 3;

    private static final String TAG = "LocketQuickActionPill";
    private static final String CONTAINER_TAG = "locket_quick_action_pill_host";
    private static final long POLL_INTERVAL_MS = 220L;

    // Viewfinder capsule matches stock Flash & Zoom CameraOverlayButton (0x33000000, 34dp, 24dp top).
    private static final int COLOR_VIEWFINDER_BG = 0x33000000;
    private static final int COLOR_VIEWFINDER_IDLE = 0xE6FFFFFF;
    // History capsule matches old locket-patches translucent bar below "All Friends v".
    private static final int COLOR_HISTORY_BG = 0x14FFFFFF;
    private static final int COLOR_HISTORY_STROKE = 0x1FFFFFFF;
    private static final int COLOR_HISTORY_IDLE = 0xD6FFFFFF;
    private static final int COLOR_GHOST_VIEWED = 0x66FFFFFF;
    private static final int COLOR_CHIP_BG = 0xCC171717;
    private static final int COLOR_GOLD = 0xFFFFB800;
    private static final int COLOR_GOLD_STROKE = 0x80FFB800;

    private static final float ASPECT_COMPACT_THRESHOLD = 1.8f;
    private static final float HEADER_COMPACT_DP = 45f;
    private static final float HEADER_REGULAR_DP = 72f;
    private static final float HEADER_VISUAL_BOTTOM_COMPACT_DP = 41f;
    private static final float HEADER_VISUAL_BOTTOM_REGULAR_DP = 58f;
    private static final float HISTORY_BOTTOM_RESERVE_DP = 158f;
    private static final float HISTORY_COMPACT_CARD_INSET_DP = 40f;
    private static final float HISTORY_BYLINE_BASE_DP = 24f;
    private static final float HISTORY_BAND_TOP_PAD_DP = 4f;

    private static final float VIEWFINDER_TOP_INSET_DP = 24f;
    private static final float VIEWFINDER_PILL_HEIGHT_DP = 34f;
    private static final float VIEWFINDER_RADIUS_DP = 17f;
    private static final float VIEWFINDER_PAD_H_DP = 10f;
    private static final float VIEWFINDER_PAD_V_DP = 4f;
    private static final float VIEWFINDER_ICON_DP = 26f;
    private static final float VIEWFINDER_GAP_DP = 10f;
    private static final float VIEWFINDER_ACTIVE_STROKE_DP = 1.15f;

    private static final float HISTORY_RADIUS_DP = 20f;
    private static final float HISTORY_PAD_H_DP = 18f;
    private static final float HISTORY_PAD_V_DP = 8f;
    private static final float HISTORY_GAP_DP = 22f;
    private static final float HISTORY_BOOKMARK_ICON_DP = 19f;
    private static final float HISTORY_OTHER_ICON_DP = 18f;
    private static final float HISTORY_TOUCH_SLOP_DP = 6f;

    private static volatile Handler cachedMainHandler;
    private static final Runnable POLL_RUNNABLE = LocketQuickActionPill::pollSync;
    private static final Runnable BRIDGE_LISTENER = LocketQuickActionPill::refresh;

    private static Handler mainHandler() {
        Handler h = cachedMainHandler;
        if (h == null) {
            h = new Handler(Looper.getMainLooper());
            cachedMainHandler = h;
        }
        return h;
    }

    private static boolean callbacksRegistered;
    private static volatile boolean pollerPaused;
    private static WeakReference<Activity> activityRef = new WeakReference<>(null);
    private static WeakReference<PillViews> viewsRef = new WeakReference<>(null);

    private LocketQuickActionPill() {
    }

    /**
     * Pure-JVM deterministic bitmask computing which buttons appear in the Quick-Action Pill.
     */
    public static int computeVisibleButtons(
            boolean isHistory,
            boolean bookmarkApplied,
            boolean bookmarkToggle,
            boolean searchToggle,
            boolean vipApplied,
            boolean vipToggle,
            boolean isOwnMoment
    ) {
        return computeVisibleButtons(
                isHistory,
                bookmarkApplied,
                bookmarkToggle,
                searchToggle,
                vipApplied,
                vipToggle,
                isOwnMoment,
                false
        );
    }

    /**
     * Pure-JVM deterministic bitmask computing which buttons appear in the Quick-Action Pill,
     * including the reserved {@link #MASK_GHOST_VIEW} slot on friends' History moments.
     */
    public static int computeVisibleButtons(
            boolean isHistory,
            boolean bookmarkApplied,
            boolean bookmarkToggle,
            boolean searchToggle,
            boolean vipApplied,
            boolean vipToggle,
            boolean isOwnMoment,
            boolean showGhostView
    ) {
        int mask = 0;
        if (bookmarkApplied && bookmarkToggle) {
            mask |= MASK_BOOKMARK;
        }
        if (bookmarkApplied && searchToggle) {
            mask |= MASK_SEARCH;
        }
        if (isHistory && vipApplied && vipToggle && !isOwnMoment) {
            mask |= MASK_VIP;
        }
        if (isHistory && showGhostView && !isOwnMoment) {
            mask |= MASK_GHOST_VIEW;
        }
        return mask;
    }

    /**
     * Pure-JVM layout helper computing the History (Moments) pill top margin in pixels so the
     * capsule sits cleanly below the {@code "All Friends v"} header ({@code Lza8.m}/{@code Lmg9.a})
     * and vertically centered above the square moment card ({@code Lao7.a}/{@code Lvk7.c}).
     */
    public static int computeHistoryPillTopPx(
            int statusBarPx,
            int navBarPx,
            int screenW,
            int screenH,
            int pillH,
            float density
    ) {
        float safeD = density > 0f ? density : 1f;
        int safeStatus = Math.max(0, statusBarPx);
        int safeNav = Math.max(0, navBarPx);
        int safeW = Math.max(1, screenW);
        int safeH = Math.max(1, screenH);
        int safePillH = Math.max(0, pillH);

        boolean compactAspect = ((float) safeH / (float) safeW) < ASPECT_COMPACT_THRESHOLD;
        int headerContainerH = compactAspect
                ? dp(safeD, HEADER_COMPACT_DP)
                : dp(safeD, HEADER_REGULAR_DP);
        int headerContainerBottom = safeStatus + headerContainerH;

        int bottomReservePx = safeNav + dp(safeD, HISTORY_BOTTOM_RESERVE_DP);
        int availableH = Math.max(0, safeH - headerContainerBottom - bottomReservePx);
        int cardSide = compactAspect
                ? Math.max(0, safeW - dp(safeD, HISTORY_COMPACT_CARD_INSET_DP))
                : safeW;
        int bylinePx = Math.round(cardSide * 0.04f) + dp(safeD, HISTORY_BYLINE_BASE_DP);
        int contentH = cardSide + bylinePx;
        int cardTopPx = headerContainerBottom + Math.max(0, availableH - contentH) / 2;

        int friendsVisualBottomPx = safeStatus + (compactAspect
                ? dp(safeD, HEADER_VISUAL_BOTTOM_COMPACT_DP)
                : dp(safeD, HEADER_VISUAL_BOTTOM_REGULAR_DP));
        int minSafeTop = friendsVisualBottomPx + dp(safeD, HISTORY_BAND_TOP_PAD_DP);
        int gap = Math.max(0, cardTopPx - friendsVisualBottomPx);
        int centeredTop = friendsVisualBottomPx + Math.max(0, gap - safePillH) / 2;
        return Math.max(minSafeTop, centeredTop);
    }

    /** Hooked in {@code MainActivity.onCreate} via {@code invoke-static/range {p0 .. p0}}. */
    public static void install(Activity activity) {
        if (!isAlive(activity)) {
            return;
        }
        try {
            LocketBookmarksStore.init(activity);
            LocketVipStore.init(activity);
            LocketHistoryBridge.addChangeListener(BRIDGE_LISTENER);
            registerLifecycleCallbacks(activity);

            if (activityRef.get() != activity) {
                mainHandler().removeCallbacks(POLL_RUNNABLE);
                activityRef = new WeakReference<>(activity);
                viewsRef = new WeakReference<>(null);
                pollerPaused = false;
            }
            mainHandler().post(POLL_RUNNABLE);
        } catch (Throwable t) {
            LocketLogger.w(TAG, "Failed installing quick-action pill", t);
        }
    }

    /** Schedules an immediate main-thread refresh of the floating pill & active mode chip. */
    public static void refresh() {
        Handler h = mainHandler();
        h.removeCallbacks(POLL_RUNNABLE);
        h.post(POLL_RUNNABLE);
    }

    private static void registerLifecycleCallbacks(Activity activity) {
        Application app = activity.getApplication();
        if (app == null) {
            return;
        }
        synchronized (LocketQuickActionPill.class) {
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
                }
            }

            @Override
            public void onActivityDestroyed(Activity destroyed) {
                if (destroyed != null && destroyed == activityRef.get()) {
                    pollerPaused = true;
                    mainHandler().removeCallbacks(POLL_RUNNABLE);
                    LocketHistoryBridge.removeChangeListener(BRIDGE_LISTENER);
                    detachCurrentViews();
                    activityRef.clear();
                    viewsRef.clear();
                }
            }

            @Override public void onActivityCreated(Activity a, Bundle b) {}
            @Override public void onActivityStarted(Activity a) {}
            @Override public void onActivityStopped(Activity a) {}
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
        });
    }

    private static void detachCurrentViews() {
        PillViews views = viewsRef.get();
        if (views != null && views.root.getParent() instanceof ViewGroup) {
            ((ViewGroup) views.root.getParent()).removeView(views.root);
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
            LocketLogger.w(TAG, "Quick-action pill sync error", t);
        }
        if (!pollerPaused && isAlive(activity)) {
            Handler h = mainHandler();
            h.removeCallbacks(POLL_RUNNABLE);
            h.postDelayed(POLL_RUNNABLE, POLL_INTERVAL_MS);
        }
    }

    private static void syncOnMain(Activity activity) {
        View rawContent = activity.findViewById(android.R.id.content);
        if (!(rawContent instanceof ViewGroup)) {
            return;
        }
        ViewGroup content = (ViewGroup) rawContent;

        PillViews views = viewsRef.get();
        boolean masterEnabled = LocketSettings.QUICK_ACTION_PILL.isActive()
                && !LocketCompactPreviewScale.isCoverLayout();

        if (!masterEnabled) {
            if (views != null && views.root.getVisibility() != View.GONE) {
                views.root.setVisibility(View.GONE);
            }
            return;
        }

        if (views == null || views.root.getParent() != content) {
            View existing = content.findViewWithTag(CONTAINER_TAG);
            if (existing != null && existing.getParent() instanceof ViewGroup) {
                ((ViewGroup) existing.getParent()).removeView(existing);
            }
            views = new PillViews(activity);
            viewsRef = new WeakReference<>(views);
            FrameLayout.LayoutParams rootLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP | Gravity.CENTER_HORIZONTAL
            );
            content.addView(views.root, rootLp);
        }

        // Determine Viewfinder vs Camera Review vs History vs Hidden.
        boolean reviewScreen = LocketCameraControls.isReviewScreen();
        if (reviewScreen) {
            LocketHistoryBridge.clearHistoryVisible();
            if (views.root.getVisibility() != View.GONE) {
                views.root.setVisibility(View.GONE);
            }
            return;
        }

        Rect previewRect = LocketCameraControls.findPreviewRect(content, views.root);
        boolean cameraSurfaceVisible = previewRect != null
                && previewRect.width() > 0
                && previewRect.height() >= previewRect.width() * 0.45f;
        if (cameraSurfaceVisible) {
            LocketHistoryBridge.onCameraViewfinderVisible();
        }
        boolean viewfinderVisible = cameraSurfaceVisible
                && LocketCameraControls.isControlsVisible()
                && !LocketCameraControls.isReviewScreen();
        boolean historyVisible = !cameraSurfaceVisible
                && !reviewScreen
                && LocketHistoryBridge.isHistoryScreenActive();

        if (!viewfinderVisible && !historyVisible) {
            if (views.root.getVisibility() != View.GONE) {
                views.root.setVisibility(View.GONE);
            }
            return;
        }

        LocketHistoryMoment current = historyVisible ? LocketHistoryBridge.getCurrentMoment() : null;
        boolean isOwn = current == null || current.isOwn || current.authorUid.isEmpty();
        boolean searchBookmarksActive = LocketSettings.HISTORY_SEARCH_BOOKMARKS.isActive();
        boolean showGhostView = LocketSettings.GHOST_LOCKETS.isActive()
                && LocketSettings.GHOST_SHOW_MARK_ICON.get();

        int mask = computeVisibleButtons(
                historyVisible,
                searchBookmarksActive,
                LocketSettings.PILL_SHOW_BOOKMARK.get(),
                LocketSettings.PILL_SHOW_SEARCH.get(),
                LocketSettings.VIP_AUTO_SAVE.isApplied() && !LocketSettings.isPaused(),
                LocketSettings.PILL_SHOW_VIP.get(),
                isOwn,
                showGhostView
        );

        boolean filterActive = searchBookmarksActive && LocketHistoryFilterDialog.isFilterActive();
        if (mask == 0 && !filterActive) {
            if (views.root.getVisibility() != View.GONE) {
                views.root.setVisibility(View.GONE);
            }
            return;
        }

        views.bindState(activity, historyVisible, current, mask, searchBookmarksActive);

        float d = density(activity);
        int[] loc = new int[2];
        content.getLocationInWindow(loc);
        int topMarginPx;
        if (viewfinderVisible && previewRect != null) {
            topMarginPx = Math.max(0, previewRect.top - loc[1] + dp(d, VIEWFINDER_TOP_INSET_DP));
        } else {
            DisplayMetrics dm = activity.getResources().getDisplayMetrics();
            int screenW = content.getWidth() > 0 ? content.getWidth() : dm.widthPixels;
            int screenH = content.getHeight() > 0 ? content.getHeight() : dm.heightPixels;
            int statusBarPx = resolveStatusBarHeight(activity, content);
            int navBarPx = resolveNavBarHeight(activity, content);
            int defaultPillH = dp(d, HISTORY_BOOKMARK_ICON_DP + 2f * HISTORY_PAD_V_DP);
            int pillH = views.capsule.getHeight() > 0 ? views.capsule.getHeight() : defaultPillH;
            int absTop = computeHistoryPillTopPx(statusBarPx, navBarPx, screenW, screenH, pillH, d);
            topMarginPx = Math.max(0, absTop - loc[1]);
        }

        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) views.root.getLayoutParams();
        if (lp != null && lp.topMargin != topMarginPx) {
            lp.topMargin = topMarginPx;
            views.root.setLayoutParams(lp);
        }

        if (views.root.getVisibility() != View.VISIBLE) {
            views.root.setVisibility(View.VISIBLE);
        }
        if (content.getChildCount() > 0 && content.getChildAt(content.getChildCount() - 1) != views.root) {
            views.root.bringToFront();
        }
    }

    private static final class PillViews {
        final LinearLayout root;
        final LinearLayout capsule;
        final IconButtonView bookmarkBtn;
        final IconButtonView searchBtn;
        final IconButtonView vipBtn;
        final IconButtonView ghostViewBtn;
        final TextView modeChip;

        private final float d;
        private boolean currentIsHistory;
        private LocketHistoryMoment boundMoment;
        private int styledMode = -1; // 0 = viewfinder, 1 = history
        private boolean styledActiveStroke;
        private int styledMask = -1;

        PillViews(Activity activity) {
            this.d = density(activity);

            root = new LinearLayout(activity);
            root.setTag(CONTAINER_TAG);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setGravity(Gravity.CENTER_HORIZONTAL);
            root.setElevation(dp(d, 8));
            root.setVisibility(View.GONE);

            capsule = new LinearLayout(activity);
            capsule.setOrientation(LinearLayout.HORIZONTAL);
            capsule.setGravity(Gravity.CENTER_VERTICAL);

            bookmarkBtn = new IconButtonView(activity, IconButtonView.ICON_BOOKMARK);
            bookmarkBtn.setContentDescription("Bookmark");
            bookmarkBtn.setOnClickListener(v -> onBookmarkTap());
            bookmarkBtn.setOnLongClickListener(v -> {
                onBookmarkLongPress();
                return true;
            });
            capsule.addView(bookmarkBtn, new LinearLayout.LayoutParams(
                    dp(d, VIEWFINDER_ICON_DP), dp(d, VIEWFINDER_ICON_DP)));

            searchBtn = new IconButtonView(activity, IconButtonView.ICON_SEARCH);
            searchBtn.setContentDescription("Search History");
            searchBtn.setOnClickListener(v -> onSearchTap());
            searchBtn.setOnLongClickListener(v -> {
                onSearchLongPress();
                return true;
            });
            capsule.addView(searchBtn, new LinearLayout.LayoutParams(
                    dp(d, VIEWFINDER_ICON_DP), dp(d, VIEWFINDER_ICON_DP)));

            vipBtn = new IconButtonView(activity, IconButtonView.ICON_VIP);
            vipBtn.setContentDescription("Add to VIP Auto-Save");
            vipBtn.setOnClickListener(v -> onVipTap());
            capsule.addView(vipBtn, new LinearLayout.LayoutParams(
                    dp(d, VIEWFINDER_ICON_DP), dp(d, VIEWFINDER_ICON_DP)));

            ghostViewBtn = new IconButtonView(activity, IconButtonView.ICON_GHOST_VIEW);
            ghostViewBtn.setContentDescription("Mark as viewed");
            ghostViewBtn.setOnClickListener(v -> onGhostViewTap());
            capsule.addView(ghostViewBtn, new LinearLayout.LayoutParams(
                    dp(d, VIEWFINDER_ICON_DP), dp(d, VIEWFINDER_ICON_DP)));

            root.addView(capsule);

            modeChip = new TextView(activity);
            modeChip.setTextColor(COLOR_GOLD);
            modeChip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            modeChip.setTypeface(LocketFonts.resolveUiTypeface(activity, LocketFonts.WEIGHT_SEMIBOLD));
            modeChip.setSingleLine(true);
            modeChip.setGravity(Gravity.CENTER);
            modeChip.setPadding(dp(d, 12), dp(d, 5), dp(d, 12), dp(d, 5));
            GradientDrawable chipBg = new GradientDrawable();
            chipBg.setColor(COLOR_CHIP_BG);
            chipBg.setCornerRadius(dp(d, 999));
            chipBg.setStroke(Math.max(1, dp(d, 1)), COLOR_GOLD_STROKE);
            modeChip.setBackground(chipBg);
            modeChip.setVisibility(View.GONE);
            modeChip.setOnClickListener(v -> {
                LocketHistoryFilterDialog.clearAllFilters();
                Activity a = activityRef.get();
                if (isAlive(a)) {
                    toast(a, "Filters cleared");
                }
                refresh();
            });
            LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            chipLp.topMargin = dp(d, 6);
            root.addView(modeChip, chipLp);
        }

        private void applyCapsuleStyle(boolean isHistory, boolean activeStroke, int mask) {
            int mode = isHistory ? 1 : 0;
            boolean modeChanged = styledMode != mode;
            boolean strokeChanged = !isHistory && styledActiveStroke != activeStroke;
            boolean maskChanged = styledMask != mask;
            if (!modeChanged && !strokeChanged && !maskChanged) {
                return;
            }
            styledMode = mode;
            styledActiveStroke = activeStroke;
            styledMask = mask;

            if (modeChanged || strokeChanged) {
                GradientDrawable pillBg = new GradientDrawable();
                if (isHistory) {
                    pillBg.setColor(COLOR_HISTORY_BG);
                    pillBg.setCornerRadius(dp(d, HISTORY_RADIUS_DP));
                    pillBg.setStroke(Math.max(1, dp(d, 1f)), COLOR_HISTORY_STROKE);
                } else {
                    pillBg.setColor(COLOR_VIEWFINDER_BG);
                    pillBg.setCornerRadius(dp(d, VIEWFINDER_RADIUS_DP));
                    if (activeStroke) {
                        pillBg.setStroke(Math.max(1, dp(d, VIEWFINDER_ACTIVE_STROKE_DP)), COLOR_GOLD);
                    } else {
                        pillBg.setStroke(0, 0);
                    }
                }
                capsule.setBackground(pillBg);
            }

            if (modeChanged) {
                if (isHistory) {
                    int slop = dp(d, HISTORY_TOUCH_SLOP_DP);
                    int padH = Math.max(0, dp(d, HISTORY_PAD_H_DP) - slop);
                    int padV = Math.max(0, dp(d, HISTORY_PAD_V_DP) - slop);
                    capsule.setMinimumHeight(dp(d, VIEWFINDER_PILL_HEIGHT_DP));
                    capsule.setPadding(padH, padV, padH, padV);
                } else {
                    capsule.setMinimumHeight(dp(d, VIEWFINDER_PILL_HEIGHT_DP));
                    capsule.setPadding(
                            dp(d, VIEWFINDER_PAD_H_DP),
                            dp(d, VIEWFINDER_PAD_V_DP),
                            dp(d, VIEWFINDER_PAD_H_DP),
                            dp(d, VIEWFINDER_PAD_V_DP)
                    );
                }
                bookmarkBtn.setHistoryStyle(isHistory);
                searchBtn.setHistoryStyle(isHistory);
                vipBtn.setHistoryStyle(isHistory);
                ghostViewBtn.setHistoryStyle(isHistory);
            }

            // Recompute exact icon sizes and inter-icon gaps for visible buttons.
            int gapPx = isHistory
                    ? Math.max(0, dp(d, HISTORY_GAP_DP) - 2 * dp(d, HISTORY_TOUCH_SLOP_DP))
                    : dp(d, VIEWFINDER_GAP_DP);
            int extraSlop = isHistory ? 2 * dp(d, HISTORY_TOUCH_SLOP_DP) : 0;

            boolean firstShown = false;
            firstShown = applyButtonLayout(
                    bookmarkBtn,
                    (mask & MASK_BOOKMARK) != 0,
                    isHistory ? dp(d, HISTORY_BOOKMARK_ICON_DP) + extraSlop : dp(d, VIEWFINDER_ICON_DP),
                    gapPx,
                    firstShown
            );
            firstShown = applyButtonLayout(
                    searchBtn,
                    (mask & MASK_SEARCH) != 0,
                    isHistory ? dp(d, HISTORY_OTHER_ICON_DP) + extraSlop : dp(d, VIEWFINDER_ICON_DP),
                    gapPx,
                    firstShown
            );
            firstShown = applyButtonLayout(
                    vipBtn,
                    (mask & MASK_VIP) != 0,
                    isHistory ? dp(d, HISTORY_OTHER_ICON_DP) + extraSlop : dp(d, VIEWFINDER_ICON_DP),
                    gapPx,
                    firstShown
            );
            applyButtonLayout(
                    ghostViewBtn,
                    (mask & MASK_GHOST_VIEW) != 0,
                    isHistory ? dp(d, HISTORY_OTHER_ICON_DP) + extraSlop : dp(d, VIEWFINDER_ICON_DP),
                    gapPx,
                    firstShown
            );
        }

        private static boolean applyButtonLayout(
                View button,
                boolean visible,
                int sizePx,
                int gapPx,
                boolean hasPreviousVisible
        ) {
            if (!visible) {
                return hasPreviousVisible;
            }
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) button.getLayoutParams();
            int leftMargin = hasPreviousVisible ? gapPx : 0;
            if (lp == null || lp.width != sizePx || lp.height != sizePx || lp.leftMargin != leftMargin) {
                LinearLayout.LayoutParams next = new LinearLayout.LayoutParams(sizePx, sizePx);
                next.leftMargin = leftMargin;
                button.setLayoutParams(next);
            }
            return true;
        }

        void bindState(
                Activity activity,
                boolean isHistory,
                LocketHistoryMoment moment,
                int mask,
                boolean searchBookmarksActive
        ) {
            this.currentIsHistory = isHistory;
            this.boundMoment = moment;

            int capsuleVis = mask == 0 ? View.GONE : View.VISIBLE;
            if (capsule.getVisibility() != capsuleVis) {
                capsule.setVisibility(capsuleVis);
            }

            int bmVis = (mask & MASK_BOOKMARK) != 0 ? View.VISIBLE : View.GONE;
            int searchVis = (mask & MASK_SEARCH) != 0 ? View.VISIBLE : View.GONE;
            int vipVis = (mask & MASK_VIP) != 0 ? View.VISIBLE : View.GONE;
            int ghostVis = (mask & MASK_GHOST_VIEW) != 0 ? View.VISIBLE : View.GONE;

            if (bookmarkBtn.getVisibility() != bmVis) {
                bookmarkBtn.setVisibility(bmVis);
            }
            if (searchBtn.getVisibility() != searchVis) {
                searchBtn.setVisibility(searchVis);
            }
            if (vipBtn.getVisibility() != vipVis) {
                vipBtn.setVisibility(vipVis);
            }
            if (ghostViewBtn.getVisibility() != ghostVis) {
                ghostViewBtn.setVisibility(ghostVis);
            }

            boolean bmMode = searchBookmarksActive && LocketHistoryFilterDialog.isBookmarksModeActive();
            boolean momentBookmarked = isHistory && moment != null
                    && LocketBookmarksStore.isBookmarkedFast(moment.uid);
            bookmarkBtn.setActiveState(momentBookmarked || bmMode, momentBookmarked || (!isHistory && bmMode));

            boolean searchActive = searchBookmarksActive && LocketHistoryFilterDialog.isSearchModeActive();
            searchBtn.setActiveState(searchActive, false);

            boolean authorVip = isHistory && moment != null && !moment.authorUid.isEmpty()
                    && LocketVipStore.isVipFast(moment.authorUid);
            vipBtn.setActiveState(authorVip, authorVip);

            boolean momentViewed = isHistory && moment != null
                    && LocketGhostMode.isMomentMarkedViewed(moment.uid);
            ghostViewBtn.setGhostViewedState(momentViewed);
            ghostViewBtn.setEnabled(!momentViewed);
            ghostViewBtn.setClickable(!momentViewed);
            ghostViewBtn.setContentDescription(momentViewed ? "Marked as viewed" : "Mark as viewed");

            applyCapsuleStyle(isHistory, bmMode || searchActive, mask);

            if (searchBookmarksActive && LocketHistoryFilterDialog.isFilterActive()) {
                String summary = LocketHistoryFilterDialog.getActiveFilterSummary();
                String chipText = summary + " \u00B7 tap to clear";
                if (!chipText.equals(String.valueOf(modeChip.getText()))) {
                    modeChip.setText(chipText);
                }
                if (modeChip.getVisibility() != View.VISIBLE) {
                    modeChip.setVisibility(View.VISIBLE);
                }
            } else if (modeChip.getVisibility() != View.GONE) {
                modeChip.setVisibility(View.GONE);
            }
        }

        private void onBookmarkTap() {
            Activity a = activityRef.get();
            if (!isAlive(a)) return;
            if (currentIsHistory && boundMoment != null) {
                boolean added = LocketBookmarksStore.toggleBookmark(a, boundMoment);
                toast(a, added ? "Bookmarked" : "Removed bookmark");
                refresh();
            } else {
                boolean next = LocketHistoryFilterDialog.toggleBookmarksFeedMode(a);
                toast(a, next ? "Bookmarks feed active" : "Bookmarks feed off");
                refresh();
            }
        }

        private void onBookmarkLongPress() {
            Activity a = activityRef.get();
            if (!isAlive(a)) return;
            if (currentIsHistory) {
                boolean next = LocketHistoryFilterDialog.toggleBookmarksFeedMode(a);
                toast(a, next ? "Bookmarks feed active" : "Bookmarks feed off");
                refresh();
            } else {
                LocketBookmarksDialog.show(a, LocketQuickActionPill::refresh);
            }
        }

        private void onSearchTap() {
            Activity a = activityRef.get();
            if (!isAlive(a)) return;
            LocketHistoryFilterDialog.show(a, LocketQuickActionPill::refresh);
        }

        private void onSearchLongPress() {
            Activity a = activityRef.get();
            if (!isAlive(a)) return;
            if (LocketHistoryFilterDialog.isSearchModeActive()) {
                LocketHistoryFilterDialog.clearSearchMode();
                toast(a, "Search cleared");
                refresh();
            } else {
                LocketHistoryFilterDialog.show(a, LocketQuickActionPill::refresh);
            }
        }

        private void onVipTap() {
            Activity a = activityRef.get();
            if (!isAlive(a) || boundMoment == null || boundMoment.isOwn || boundMoment.authorUid.isEmpty()) {
                return;
            }
            LocketVipDialog.showQuickConfirm(
                    a,
                    boundMoment.authorUid,
                    boundMoment.resolvedDisplayName(),
                    LocketQuickActionPill::refresh
            );
        }

        private void onGhostViewTap() {
            Activity a = activityRef.get();
            if (!isAlive(a) || boundMoment == null || boundMoment.isOwn || boundMoment.uid.isEmpty()) {
                return;
            }
            if (LocketGhostMode.isMomentMarkedViewed(boundMoment.uid)) {
                return;
            }
            boolean ok = LocketGhostMode.markMomentAsViewedNow(boundMoment.uid);
            if (ok) {
                // Flip icon synchronously (<16ms) before scheduling full pill refresh.
                ghostViewBtn.setGhostViewedState(true);
                ghostViewBtn.setEnabled(false);
                ghostViewBtn.setClickable(false);
                ghostViewBtn.setContentDescription("Marked as viewed");
            }
            toast(a, ok ? "Marked as viewed" : "Couldn't mark as viewed");
            refresh();
        }
    }

    /** Crisp vector icon button drawn directly on Canvas (bookmark ribbon, search glass, VIP star, Ghost eye). */
    private static final class IconButtonView extends View {
        static final int ICON_BOOKMARK = 0;
        static final int ICON_SEARCH = 1;
        static final int ICON_VIP = 2;
        static final int ICON_GHOST_VIEW = 3;

        private final int kind;
        private final float d;
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private boolean gold;
        private boolean filled;
        private boolean historyStyle;
        private boolean ghostViewed;

        IconButtonView(Context context, int kind) {
            super(context);
            this.kind = kind;
            this.d = density(context);
            setClickable(true);
            setFocusable(true);
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(1.65f * d);
            strokePaint.setStrokeCap(Paint.Cap.ROUND);
            strokePaint.setStrokeJoin(Paint.Join.ROUND);
            fillPaint.setStyle(Paint.Style.FILL);
        }

        void setHistoryStyle(boolean history) {
            if (this.historyStyle != history) {
                this.historyStyle = history;
                strokePaint.setStrokeWidth((history ? 1.8f : 1.65f) * d);
                invalidate();
            }
        }

        void setActiveState(boolean isGold, boolean isFilled) {
            if (this.gold != isGold || this.filled != isFilled) {
                this.gold = isGold;
                this.filled = isFilled;
                invalidate();
            }
        }

        void setGhostViewedState(boolean viewed) {
            if (this.ghostViewed != viewed) {
                this.ghostViewed = viewed;
                invalidate();
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            int idleColor = historyStyle ? COLOR_HISTORY_IDLE : COLOR_VIEWFINDER_IDLE;
            int color = gold ? COLOR_GOLD : idleColor;
            strokePaint.setColor(color);
            fillPaint.setColor(color);

            if (kind == ICON_BOOKMARK) {
                float hw = (historyStyle ? 5.6f : 5.0f) * d;
                float hh = (historyStyle ? 7.6f : 6.5f) * d;
                float notch = (historyStyle ? 4.2f : 3.2f) * d;
                path.reset();
                path.moveTo(cx - hw, cy - hh);
                path.lineTo(cx + hw, cy - hh);
                path.lineTo(cx + hw, cy + hh);
                path.lineTo(cx, cy + hh - notch);
                path.lineTo(cx - hw, cy + hh);
                path.close();
                if (filled) {
                    canvas.drawPath(path, fillPaint);
                }
                canvas.drawPath(path, strokePaint);
            } else if (kind == ICON_SEARCH) {
                float r = (historyStyle ? 5.4f : 4.5f) * d;
                float gcx = cx - (historyStyle ? 1.5f : 1.3f) * d;
                float gcy = cy - (historyStyle ? 1.5f : 1.3f) * d;
                canvas.drawCircle(gcx, gcy, r, strokePaint);
                float start = r * 0.72f;
                float handleEnd = (historyStyle ? 6.5f : 5.5f) * d;
                canvas.drawLine(gcx + start, gcy + start, cx + handleEnd, cy + handleEnd, strokePaint);
            } else if (kind == ICON_VIP) {
                float outer = 7.6f * d;
                float inner = 3.5f * d;
                path.reset();
                for (int i = 0; i < 10; i++) {
                    double angle = Math.toRadians(-90.0 + i * 36.0);
                    float rad = (i % 2 == 0) ? outer : inner;
                    float px = (float) (cx + Math.cos(angle) * rad);
                    float py = (float) (cy + Math.sin(angle) * rad);
                    if (i == 0) {
                        path.moveTo(px, py);
                    } else {
                        path.lineTo(px, py);
                    }
                }
                path.close();
                if (filled) {
                    canvas.drawPath(path, fillPaint);
                }
                canvas.drawPath(path, strokePaint);
            } else if (kind == ICON_GHOST_VIEW) {
                int eyeColor = ghostViewed ? COLOR_GHOST_VIEWED : COLOR_HISTORY_IDLE;
                LocketGhostMode.drawEyeGlyph(
                        canvas, cx, cy, d, !ghostViewed, eyeColor, strokePaint, fillPaint, path);
            }
        }
    }

    private static int resolveStatusBarHeight(Activity activity, View content) {
        try {
            WindowInsets insets = content != null ? content.getRootWindowInsets() : null;
            if (insets != null) {
                int top = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                        ? ModernInsets.topBar(insets)
                        : readLegacyTopInset(insets);
                if (top > 0) {
                    return top;
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            int resId = activity.getResources().getIdentifier("status_bar_height", "dimen", "android");
            if (resId > 0) {
                return activity.getResources().getDimensionPixelSize(resId);
            }
        } catch (RuntimeException ignored) {
        }
        return 0;
    }

    private static int resolveNavBarHeight(Activity activity, View content) {
        try {
            WindowInsets insets = content != null ? content.getRootWindowInsets() : null;
            if (insets != null) {
                int bottom = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                        ? ModernInsets.bottomBar(insets)
                        : readLegacyBottomInset(insets);
                if (bottom > 0) {
                    return bottom;
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            int resId = activity.getResources().getIdentifier("navigation_bar_height", "dimen", "android");
            if (resId > 0) {
                return activity.getResources().getDimensionPixelSize(resId);
            }
        } catch (RuntimeException ignored) {
        }
        return 0;
    }

    @SuppressWarnings("deprecation")
    private static int readLegacyTopInset(WindowInsets insets) {
        return insets.getSystemWindowInsetTop();
    }

    @SuppressWarnings("deprecation")
    private static int readLegacyBottomInset(WindowInsets insets) {
        return insets.getSystemWindowInsetBottom();
    }

    @TargetApi(Build.VERSION_CODES.R)
    private static final class ModernInsets {
        static int topBar(WindowInsets insets) {
            Insets bars = insets.getInsets(
                    WindowInsets.Type.statusBars() | WindowInsets.Type.displayCutout()
            );
            return bars.top;
        }

        static int bottomBar(WindowInsets insets) {
            Insets bars = insets.getInsets(WindowInsets.Type.navigationBars());
            return bars.bottom;
        }
    }

    private static void toast(Context ctx, String msg) {
        try {
            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show();
        } catch (RuntimeException ignored) {
        }
    }

    private static float density(Context ctx) {
        float d = ctx.getResources().getDisplayMetrics().density;
        return d > 0f ? d : 1f;
    }

    private static int dp(float d, float v) {
        return Math.round(v * d);
    }

    private static boolean isAlive(Activity a) {
        return a != null && !a.isFinishing() && !a.isDestroyed();
    }
}
