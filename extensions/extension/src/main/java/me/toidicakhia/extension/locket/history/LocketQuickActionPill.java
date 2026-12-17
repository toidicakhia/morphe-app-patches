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

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.lang.ref.WeakReference;

import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.camera.LocketCameraControls;
import me.toidicakhia.extension.locket.camera.LocketCompactPreviewScale;
import me.toidicakhia.extension.locket.debug.LocketLogger;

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

    private static final String TAG = "LocketQuickActionPill";
    private static final String CONTAINER_TAG = "locket_quick_action_pill_host";
    private static final long POLL_INTERVAL_MS = 220L;

    private static final int COLOR_PILL_BG = 0x99171717;
    private static final int COLOR_PILL_STROKE = 0x26FFFFFF;
    private static final int COLOR_CHIP_BG = 0xCC171717;
    private static final int COLOR_GOLD = 0xFFFFB800;
    private static final int COLOR_GOLD_STROKE = 0x80FFB800;
    private static final int COLOR_WHITE = 0xE6FFFFFF;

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
        return mask;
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
        Rect previewRect = LocketCameraControls.findPreviewRect(content, views.root);
        boolean cameraSurfaceVisible = previewRect != null
                && previewRect.width() > 0
                && previewRect.height() >= previewRect.width() * 0.45f;
        if (cameraSurfaceVisible) {
            LocketHistoryBridge.onCameraViewfinderVisible();
        }
        boolean viewfinderVisible = cameraSurfaceVisible && LocketCameraControls.isControlsVisible();
        boolean historyVisible = !cameraSurfaceVisible && LocketHistoryBridge.isHistoryScreenActive();

        if (!viewfinderVisible && !historyVisible) {
            if (views.root.getVisibility() != View.GONE) {
                views.root.setVisibility(View.GONE);
            }
            return;
        }

        LocketHistoryMoment current = historyVisible ? LocketHistoryBridge.getCurrentMoment() : null;
        boolean isOwn = current == null || current.isOwn || current.authorUid.isEmpty();
        boolean searchBookmarksActive = LocketSettings.HISTORY_SEARCH_BOOKMARKS.isActive();

        int mask = computeVisibleButtons(
                historyVisible,
                searchBookmarksActive,
                LocketSettings.PILL_SHOW_BOOKMARK.get(),
                LocketSettings.PILL_SHOW_SEARCH.get(),
                LocketSettings.VIP_AUTO_SAVE.isApplied() && !LocketSettings.isPaused(),
                LocketSettings.PILL_SHOW_VIP.get(),
                isOwn
        );

        boolean filterActive = searchBookmarksActive && LocketHistoryFilterDialog.isFilterActive();
        if (mask == 0 && !filterActive) {
            if (views.root.getVisibility() != View.GONE) {
                views.root.setVisibility(View.GONE);
            }
            return;
        }

        float d = density(activity);
        int topMarginPx;
        if (viewfinderVisible && previewRect != null) {
            int[] loc = new int[2];
            content.getLocationInWindow(loc);
            topMarginPx = Math.max(0, previewRect.top - loc[1] + dp(d, 14));
        } else {
            topMarginPx = resolveStatusBarHeight(activity) + dp(d, 58);
        }

        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) views.root.getLayoutParams();
        if (lp != null && lp.topMargin != topMarginPx) {
            lp.topMargin = topMarginPx;
            views.root.setLayoutParams(lp);
        }

        views.bindState(activity, historyVisible, current, mask, searchBookmarksActive);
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
        final TextView modeChip;

        private boolean currentIsHistory;
        private LocketHistoryMoment boundMoment;

        PillViews(Activity activity) {
            float d = density(activity);

            root = new LinearLayout(activity);
            root.setTag(CONTAINER_TAG);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setGravity(Gravity.CENTER_HORIZONTAL);
            root.setElevation(dp(d, 8));
            root.setVisibility(View.GONE);

            capsule = new LinearLayout(activity);
            capsule.setOrientation(LinearLayout.HORIZONTAL);
            capsule.setGravity(Gravity.CENTER_VERTICAL);
            capsule.setMinimumHeight(dp(d, 36));
            capsule.setPadding(dp(d, 8), dp(d, 4), dp(d, 8), dp(d, 4));
            GradientDrawable pillBg = new GradientDrawable();
            pillBg.setColor(COLOR_PILL_BG);
            pillBg.setCornerRadius(dp(d, 999));
            pillBg.setStroke(Math.max(1, dp(d, 1)), COLOR_PILL_STROKE);
            capsule.setBackground(pillBg);

            bookmarkBtn = new IconButtonView(activity, IconButtonView.ICON_BOOKMARK);
            bookmarkBtn.setContentDescription("Bookmark");
            bookmarkBtn.setOnClickListener(v -> onBookmarkTap());
            bookmarkBtn.setOnLongClickListener(v -> {
                onBookmarkLongPress();
                return true;
            });
            capsule.addView(bookmarkBtn, iconLp(d));

            searchBtn = new IconButtonView(activity, IconButtonView.ICON_SEARCH);
            searchBtn.setContentDescription("Search History");
            searchBtn.setOnClickListener(v -> onSearchTap());
            searchBtn.setOnLongClickListener(v -> {
                onSearchLongPress();
                return true;
            });
            capsule.addView(searchBtn, iconLp(d));

            vipBtn = new IconButtonView(activity, IconButtonView.ICON_VIP);
            vipBtn.setContentDescription("Add to VIP Auto-Save");
            vipBtn.setOnClickListener(v -> onVipTap());
            capsule.addView(vipBtn, iconLp(d));

            root.addView(capsule);

            modeChip = new TextView(activity);
            modeChip.setTextColor(COLOR_GOLD);
            modeChip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            modeChip.setTypeface(LocketVipDialog.resolveTypeface(activity, true));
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

        private static LinearLayout.LayoutParams iconLp(float d) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(d, 32), dp(d, 28));
            lp.leftMargin = dp(d, 2);
            lp.rightMargin = dp(d, 2);
            return lp;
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

            if (bookmarkBtn.getVisibility() != bmVis) {
                bookmarkBtn.setVisibility(bmVis);
            }
            if (searchBtn.getVisibility() != searchVis) {
                searchBtn.setVisibility(searchVis);
            }
            if (vipBtn.getVisibility() != vipVis) {
                vipBtn.setVisibility(vipVis);
            }

            boolean bmMode = searchBookmarksActive && LocketHistoryFilterDialog.isBookmarksModeActive();
            boolean momentBookmarked = isHistory && moment != null
                    && LocketBookmarksStore.isBookmarkedFast(moment.uid);
            bookmarkBtn.setActiveState(momentBookmarked || bmMode, momentBookmarked);

            boolean searchActive = searchBookmarksActive && LocketHistoryFilterDialog.isSearchModeActive();
            searchBtn.setActiveState(searchActive, false);

            boolean authorVip = isHistory && moment != null && !moment.authorUid.isEmpty()
                    && LocketVipStore.isVipFast(moment.authorUid);
            vipBtn.setActiveState(authorVip, authorVip);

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
    }

    /** Crisp vector icon button drawn directly on Canvas (bookmark ribbon, search glass, VIP star). */
    private static final class IconButtonView extends View {
        static final int ICON_BOOKMARK = 0;
        static final int ICON_SEARCH = 1;
        static final int ICON_VIP = 2;

        private final int kind;
        private final float d;
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private boolean gold;
        private boolean filled;

        IconButtonView(Context context, int kind) {
            super(context);
            this.kind = kind;
            this.d = density(context);
            setClickable(true);
            setFocusable(true);
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(1.8f * d);
            strokePaint.setStrokeCap(Paint.Cap.ROUND);
            strokePaint.setStrokeJoin(Paint.Join.ROUND);
            fillPaint.setStyle(Paint.Style.FILL);
        }

        void setActiveState(boolean isGold, boolean isFilled) {
            if (this.gold != isGold || this.filled != isFilled) {
                this.gold = isGold;
                this.filled = isFilled;
                invalidate();
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            int color = gold ? COLOR_GOLD : COLOR_WHITE;
            strokePaint.setColor(color);
            fillPaint.setColor(color);

            if (kind == ICON_BOOKMARK) {
                float hw = 5.2f * d;
                float hh = 7.2f * d;
                path.reset();
                path.moveTo(cx - hw, cy - hh);
                path.lineTo(cx + hw, cy - hh);
                path.lineTo(cx + hw, cy + hh);
                path.lineTo(cx, cy + hh - 4.2f * d);
                path.lineTo(cx - hw, cy + hh);
                path.close();
                if (filled) {
                    canvas.drawPath(path, fillPaint);
                }
                canvas.drawPath(path, strokePaint);
            } else if (kind == ICON_SEARCH) {
                float r = 5.4f * d;
                float gcx = cx - 1.5f * d;
                float gcy = cy - 1.5f * d;
                canvas.drawCircle(gcx, gcy, r, strokePaint);
                float start = r * 0.72f;
                canvas.drawLine(gcx + start, gcy + start, cx + 6.5f * d, cy + 6.5f * d, strokePaint);
            } else if (kind == ICON_VIP) {
                float outer = 7.4f * d;
                float inner = 3.4f * d;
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
            }
        }
    }

    private static int resolveStatusBarHeight(Activity activity) {
        try {
            int resId = activity.getResources().getIdentifier("status_bar_height", "dimen", "android");
            if (resId > 0) {
                return activity.getResources().getDimensionPixelSize(resId);
            }
        } catch (RuntimeException ignored) {
        }
        return 0;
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
