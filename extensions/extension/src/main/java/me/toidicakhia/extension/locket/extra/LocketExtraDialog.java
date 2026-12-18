/*
 * Copyright (C) 2026 toidicakhia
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
// Main Locket Extra settings screen and inline sub-setting dialogs.

package me.toidicakhia.extension.locket.extra;

import android.annotation.TargetApi;
import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.net.Uri;
import android.os.Build;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.lang.ref.WeakReference;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import me.toidicakhia.extension.BuildConfig;
import me.toidicakhia.extension.locket.LocketFonts;
import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.camera.LocketBrightnessBoost;
import me.toidicakhia.extension.locket.camera.LocketDisableHaptics;
import me.toidicakhia.extension.locket.camera.LocketDraftDialog;
import me.toidicakhia.extension.locket.camera.LocketDraftOverlay;
import me.toidicakhia.extension.locket.camera.LocketDraftStore;
import me.toidicakhia.extension.locket.camera.LocketFilmStyle;
import me.toidicakhia.extension.locket.camera.LocketFlashlight;
import me.toidicakhia.extension.locket.camera.LocketGridOverlay;
import me.toidicakhia.extension.locket.camera.LocketHighRefreshRate;
import me.toidicakhia.extension.locket.camera.LocketKeepAwake;
import me.toidicakhia.extension.locket.camera.LocketTimer;
import me.toidicakhia.extension.locket.captions.LocketCaptionPresets;
import me.toidicakhia.extension.locket.captions.LocketCustomCaptionsDialog;
import me.toidicakhia.extension.locket.debug.LocketLogger;
import me.toidicakhia.extension.locket.debug.LocketUploadDebug;
import me.toidicakhia.extension.locket.privacy.LocketAccountPrivacy;
import me.toidicakhia.extension.locket.privacy.LocketHideFromRecents;
import me.toidicakhia.extension.locket.privacy.LocketScreenshotPrivacy;
import me.toidicakhia.extension.locket.privacy.LocketTelemetry;
import me.toidicakhia.extension.locket.ui.LocketUiKit;
import me.toidicakhia.extension.locket.widget.LocketCustomWidget;
import me.toidicakhia.extension.patchesmenu.SettingsRows;
import me.toidicakhia.extension.patchesmenu.SettingsStyle;

public final class LocketExtraDialog extends Dialog {

    private static final int CONTENT_BOTTOM_PADDING_DP = 24;

    private static final String FILTER_ALL = "All";
    private static final String FILTER_MODIFIED = "Modified";
    private static final String CATEGORY_CONTROLS = "Controls";
    private static final String CATEGORY_GOLD = "Gold";
    private static final String CATEGORY_APPEARANCE = "Appearance";
    private static final String CATEGORY_CAMERA = "Camera";
    private static final String CATEGORY_CHAT = "Chat";
    private static final String CATEGORY_FRIENDS = "Friends";
    private static final String CATEGORY_CAPTIONS = "Captions";
    private static final String CATEGORY_WIDGET = "Widget";
    private static final String CATEGORY_HISTORY = "History";
    private static final String CATEGORY_PRIVACY = "Privacy";
    private static final String CATEGORY_DEBUG = "Debug";
    private static final String CATEGORY_ABOUT = "About";

    private static final String BUNDLE_NAME = "toidicakhia's patches";
    private static final String DONATION_URL = "https://ko-fi.com/toidicakhia";

    private static final Pattern STRICT_DATE_TIME_PATTERN =
            Pattern.compile("^\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}$");
    private static final Pattern DIGITS_ONLY_PATTERN = Pattern.compile("^\\d+$");

    private static final int MAX_STREAK_DAYS = 36500;
    private static final int MAX_ZOOM_STOPS = 8;
    private static final int MAX_QUICK_REACTIONS = 20;
    private static final int MAX_REACTION_TOKEN_LENGTH = 64;

    private static final String[] FONT_LABELS = {
            "System",
            "Sans serif",
            "Serif",
            "Monospace",
            "Condensed",
            "Light",
            "Medium",
            "Cursive"
    };
    private static final String[] FONT_FAMILIES = {
            "",
            "sans-serif",
            "serif",
            "monospace",
            "sans-serif-condensed",
            "sans-serif-light",
            "sans-serif-medium",
            "cursive"
    };

    private static final String[] GOLD_COLOR_LABELS = {
            "Locket yellow",
            "Light yellow",
            "Hot pink",
            "Cyan",
            "Lime",
            "Lavender",
            "Amber",
            "White",
            "Black"
    };
    private static final String[] GOLD_COLOR_VALUES = {
            "#FFB703",
            "#FFD871",
            "#FF2D65",
            "#19F1FF",
            "#88FF6A",
            "#EAAAFF",
            "#FFB800",
            "#FFFFFF",
            "#000000"
    };

    private static final String[] DEFAULT_REACTION_LABELS = {
            "Locket's order (Default)",
            "\uD83D\uDC9B", "\uD83D\uDD25", "\uD83D\uDE02", "\uD83D\uDC4D",
            "\uD83D\uDC80", "\uD83D\uDE0D", "\uD83D\uDC9D", "\u2764\uFE0F",
            "\uD83E\uDD70", "\uD83D\uDE2E", "\uD83D\uDE22", "\uD83D\uDC4F"
    };
    private static final String[] DEFAULT_REACTION_VALUES = {
            "",
            "\uD83D\uDC9B", "\uD83D\uDD25", "\uD83D\uDE02", "\uD83D\uDC4D",
            "\uD83D\uDC80", "\uD83D\uDE0D", "\uD83D\uDC9D", "\u2764\uFE0F",
            "\uD83E\uDD70", "\uD83D\uDE2E", "\uD83D\uDE22", "\uD83D\uDC4F"
    };

    private static final String[] VIDEO_SIZE_LABELS = {
            "Auto (fit 6 MiB)",
            "720x720",
            "576x576",
            "480x480",
            "368x368",
            "256x256",
            "176x176"
    };
    private static final int[] VIDEO_SIZE_VALUES = {0, 720, 576, 480, 368, 256, 176};

    private static final String[] BLUR_STRENGTH_LABELS = {
            "Light (40%)", "Medium (70%)", "Heavy (95%)"
    };
    private static final int[] BLUR_STRENGTH_VALUES = {40, 70, 95};

    private static final String[] BIOMETRIC_TIMEOUT_LABELS = {
            "Immediately", "30 seconds", "1 minute", "5 minutes", "15 minutes"
    };
    private static final int[] BIOMETRIC_TIMEOUT_VALUES = {0, 30, 60, 300, 900};

    private final Activity activity;
    private final SettingsStyle style;
    private final SettingsRows rows;
    private final List<WeakReference<Dialog>> activeChildDialogs = new ArrayList<>();
    private final List<SectionEntry> sectionEntries = new ArrayList<>();
    private final List<Runnable> rowSyncRunnables = new ArrayList<>();
    private final Map<String, TextView> filterChipViews = new LinkedHashMap<>();

    private ScrollView contentScroll;
    private LinearLayout contentColumn;
    private EditText searchInput;
    private ImageView clearSearchButton;
    private LinearLayout pausedBanner;
    private LinearLayout emptyStateView;
    private TextView emptyTitleView;
    private TextView emptySubtitleView;
    private LinearLayout restartBar;

    private LinearLayout pauseSwitchRow;
    private LinearLayout goldColorRow;
    private LinearLayout fontRow;
    private LinearLayout cameraFilmStyleRow;
    private LinearLayout photoQualityRow;
    private LinearLayout videoQualityRow;
    private LinearLayout videoSizeRow;
    private LinearLayout maxVideoLengthRow;
    private LinearLayout zoomTapStopsRow;
    private LinearLayout momentDraftsPillRow;
    private LinearLayout savedDraftsRow;
    private LinearLayout defaultReactionRow;
    private LinearLayout reactionEmojisRow;
    private LinearLayout customCaptionsSwitchRow;
    private LinearLayout customCaptionsStudioRow;
    private LinearLayout widgetRefreshRow;
    private LinearLayout widgetBlurStrengthRow;
    private LinearLayout streakDaysRow;
    private LinearLayout spoofCoordinatesRow;
    private LinearLayout spoofTimeRow;
    private LinearLayout biometricTimeoutRow;
    private LinearLayout editHiddenConfigRow;

    private List<Runnable> pendingSections;
    private int pendingSectionIndex;
    private long sectionBuildStartMs;
    private int sectionBuildFrames;

    private String activeCategoryFilter = FILTER_ALL;
    private String searchQuery = "";
    private boolean restartPending;
    private int bottomInsetPx;

    public LocketExtraDialog(Activity activity) {
        super(activity, android.R.style.Theme_Material_NoActionBar);
        this.activity = activity;
        this.style = createStyle(activity);
        this.rows = new SettingsRows(activity, style);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setCanceledOnTouchOutside(false);
    }

    boolean isForActivity(Activity candidate) {
        return activity == candidate;
    }

    @Override
    public void show() {
        if (!LocketUiKit.isActivityAlive(activity)) {
            return;
        }
        long showStartMs = System.nanoTime() / 1_000_000L;

        sectionEntries.clear();
        rowSyncRunnables.clear();
        filterChipViews.clear();
        activeCategoryFilter = FILTER_ALL;
        searchQuery = "";
        restartPending = false;
        bottomInsetPx = 0;

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(style.screenBackground);

        root.addView(appBar(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        root.addView(buildSearchBar(), createSearchBarParams());
        root.addView(buildCategoryChipBar(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setPaddingRelative(0, 0, 0, style.dp(CONTENT_BOTTOM_PADDING_DP));

        LinearLayout column = createColumn();
        pausedBanner = buildPausedBanner();
        column.addView(pausedBanner, createPausedBannerParams());
        syncPausedBanner();

        emptyStateView = buildEmptyState();
        emptyStateView.setVisibility(View.GONE);

        contentColumn = column;
        contentScroll = scroll;

        beginSectionBuild(column);
        column.addView(emptyStateView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        scroll.addView(column, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
        ));

        restartBar = buildStickyRestartBar();
        restartBar.setVisibility(View.GONE);
        root.addView(restartBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        applySystemBarInsets(root);

        setContentView(root);
        styleWindow();
        super.show();
        root.requestApplyInsets();
        scheduleRemainingSections();
        LocketLogger.d("LocketExtraDialog", "Synchronous build before first frame took "
                + (System.nanoTime() / 1_000_000L - showStartMs) + " ms");
    }

    @Override
    public void dismiss() {
        pendingSections = null;
        dismissAllChildDialogs();
        super.dismiss();
    }

    private void trackChildDialog(Dialog dialog) {
        if (dialog == null) {
            return;
        }
        Iterator<WeakReference<Dialog>> iterator = activeChildDialogs.iterator();
        while (iterator.hasNext()) {
            Dialog existing = iterator.next().get();
            if (existing == null || !existing.isShowing()) {
                iterator.remove();
            }
        }
        activeChildDialogs.add(new WeakReference<>(dialog));
    }

    private void dismissAllChildDialogs() {
        for (WeakReference<Dialog> ref : activeChildDialogs) {
            Dialog child = ref.get();
            if (child != null && child.isShowing()) {
                try {
                    child.dismiss();
                } catch (RuntimeException ignored) {
                }
            }
        }
        activeChildDialogs.clear();
    }

    // ------------------------------------------------------------------
    // Top Chrome: App Bar, Search Bar, Category Chips, Paused Banner
    // ------------------------------------------------------------------

    private View appBar() {
        LinearLayout bar = new LinearLayout(activity);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setMinimumHeight(style.dp(SettingsStyle.APP_BAR_HEIGHT_DP));
        bar.setPaddingRelative(style.dp(4), style.dp(8), style.dp(16), style.dp(8));

        ImageView back = new ImageView(activity);
        back.setImageDrawable(LocketUiKit.backArrowDrawable(activity, style.primaryText));
        back.setScaleType(ImageView.ScaleType.CENTER);
        back.setContentDescription("Back");
        back.setClickable(true);
        back.setFocusable(true);
        back.setBackground(style.ripple(SettingsStyle.BACK_TOUCH_TARGET_DP / 2));
        LocketUiKit.setButtonRole(back);
        back.setOnClickListener(view -> dismiss());
        bar.addView(back, new LinearLayout.LayoutParams(
                style.dp(SettingsStyle.BACK_TOUCH_TARGET_DP),
                style.dp(SettingsStyle.BACK_TOUCH_TARGET_DP)
        ));

        TextView title = style.text("Locket Extra", 22f, style.primaryText,
                LocketFonts.brandBold(activity));
        title.setPaddingRelative(style.dp(8), 0, style.dp(8), 0);
        LocketUiKit.setHeadingRole(title);
        bar.addView(title, new LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
        ));

        return bar;
    }

    private LinearLayout.LayoutParams createSearchBarParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        lp.setMarginStart(style.dp(SettingsStyle.SCREEN_INSET_DP));
        lp.setMarginEnd(style.dp(SettingsStyle.SCREEN_INSET_DP));
        lp.topMargin = style.dp(2);
        lp.bottomMargin = style.dp(8);
        return lp;
    }

    private View buildSearchBar() {
        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.HORIZONTAL);
        container.setGravity(Gravity.CENTER_VERTICAL);
        container.setMinimumHeight(style.dp(LocketUiKit.TOUCH_TARGET_DP));
        container.setBackground(LocketUiKit.roundedRect(
                LocketUiKit.COLOR_CARD,
                style.dp(14),
                style.dp(1),
                LocketUiKit.COLOR_STROKE
        ));
        container.setPaddingRelative(style.dp(14), 0, style.dp(2), 0);

        ImageView searchIcon = new ImageView(activity);
        searchIcon.setImageDrawable(LocketUiKit.searchDrawable(
                activity, LocketUiKit.COLOR_TEXT_SECONDARY));
        searchIcon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        searchIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(
                style.dp(20), style.dp(20));
        iconLp.setMarginEnd(style.dp(10));
        container.addView(searchIcon, iconLp);

        EditText input = new EditText(activity);
        input.setHint("Search settings\u2026");
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.setTextColor(LocketUiKit.COLOR_TEXT_PRIMARY);
        input.setHintTextColor(LocketUiKit.COLOR_TEXT_SECONDARY);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        input.setTypeface(LocketFonts.brandRegular(activity));
        input.setBackground(null);
        input.setMinimumHeight(style.dp(LocketUiKit.TOUCH_TARGET_DP));
        input.setPaddingRelative(0, style.dp(10), style.dp(4), style.dp(10));
        input.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        input.setContentDescription("Search settings");
        container.addView(input, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        searchInput = input;

        ImageView clear = new ImageView(activity);
        clear.setImageDrawable(LocketUiKit.closeDrawable(
                activity, LocketUiKit.COLOR_TEXT_SECONDARY, style.dp(16)));
        clear.setScaleType(ImageView.ScaleType.CENTER);
        clear.setContentDescription("Clear search");
        clear.setClickable(true);
        clear.setFocusable(true);
        clear.setBackground(LocketUiKit.createInsetTouchTarget(
                null, style.dp(32), style.dp(LocketUiKit.TOUCH_TARGET_DP)));
        LocketUiKit.setButtonRole(clear);
        clear.setVisibility(View.GONE);
        clear.setOnClickListener(v -> {
            input.setText("");
            input.requestFocus();
        });
        container.addView(clear, new LinearLayout.LayoutParams(
                style.dp(LocketUiKit.TOUCH_TARGET_DP),
                style.dp(LocketUiKit.TOUCH_TARGET_DP)
        ));
        clearSearchButton = clear;

        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s != null ? s.toString().trim() : "";
                clear.setVisibility(searchQuery.isEmpty() ? View.GONE : View.VISIBLE);
                if (!searchQuery.isEmpty()) {
                    flushPendingSections();
                }
                applyFilter();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_UP)) {
                hideSoftKeyboard(v);
                return true;
            }
            return false;
        });

        return container;
    }

    private View buildCategoryChipBar() {
        HorizontalScrollView scroller = new HorizontalScrollView(activity);
        scroller.setHorizontalScrollBarEnabled(false);
        scroller.setClipToPadding(false);
        scroller.setPaddingRelative(
                style.dp(SettingsStyle.SCREEN_INSET_DP),
                0,
                style.dp(SettingsStyle.SCREEN_INSET_DP),
                style.dp(6)
        );

        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        List<String> categories = availableFilterCategories();
        for (int i = 0; i < categories.size(); i++) {
            String category = categories.get(i);
            TextView chip = createFilterChip(category);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            if (i > 0) {
                lp.setMarginStart(style.dp(8));
            }
            row.addView(chip, lp);
            filterChipViews.put(category, chip);
        }

        updateFilterChipVisuals();
        scroller.addView(row, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        return scroller;
    }

    private List<String> availableFilterCategories() {
        List<String> list = new ArrayList<>();
        list.add(FILTER_ALL);
        list.add(FILTER_MODIFIED);
        list.add(CATEGORY_CONTROLS);
        if (hasGoldSection()) list.add(CATEGORY_GOLD);
        if (hasAppearanceSection()) list.add(CATEGORY_APPEARANCE);
        if (hasCameraSection()) list.add(CATEGORY_CAMERA);
        if (hasChatSection()) list.add(CATEGORY_CHAT);
        list.add(CATEGORY_FRIENDS);
        if (hasCaptionsSection()) list.add(CATEGORY_CAPTIONS);
        if (hasWidgetSection()) list.add(CATEGORY_WIDGET);
        if (hasHistorySection()) list.add(CATEGORY_HISTORY);
        if (hasPrivacySection()) list.add(CATEGORY_PRIVACY);
        list.add(CATEGORY_DEBUG);
        list.add(CATEGORY_ABOUT);
        return list;
    }

    private TextView createFilterChip(String category) {
        TextView chip = new TextView(activity);
        chip.setText(category);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        chip.setSingleLine(true);
        chip.setGravity(Gravity.CENTER);
        chip.setMinimumHeight(style.dp(LocketUiKit.TOUCH_TARGET_DP));
        chip.setPaddingRelative(style.dp(14), style.dp(10), style.dp(14), style.dp(10));
        chip.setClickable(true);
        chip.setFocusable(true);
        chip.setOnClickListener(v -> {
            if (!activeCategoryFilter.equals(category)) {
                activeCategoryFilter = category;
                updateFilterChipVisuals();
                if (!FILTER_ALL.equals(category)) {
                    flushPendingSections();
                }
                applyFilter();
                if (contentScroll != null) {
                    contentScroll.scrollTo(0, 0);
                }
            }
        });
        return chip;
    }

    private void updateFilterChipVisuals() {
        int radius = style.dp(18);
        int verticalInset = style.dp(6);
        int strokePx = style.dp(1);
        for (Map.Entry<String, TextView> entry : filterChipViews.entrySet()) {
            boolean selected = entry.getKey().equals(activeCategoryFilter);
            TextView chip = entry.getValue();
            chip.setTextColor(selected
                    ? LocketUiKit.COLOR_ACCENT_TEXT
                    : LocketUiKit.COLOR_TEXT_SECONDARY);
            chip.setTypeface(selected
                    ? LocketFonts.brandSemiBold(activity)
                    : LocketFonts.brandMedium(activity));
            GradientDrawable pill = selected
                    ? LocketUiKit.roundedRect(LocketUiKit.COLOR_ACCENT, radius)
                    : LocketUiKit.roundedRect(LocketUiKit.COLOR_CARD, radius, strokePx,
                            LocketUiKit.COLOR_STROKE);
            Drawable insetPill = new InsetDrawable(pill, 0, verticalInset, 0, verticalInset);
            chip.setBackground(LocketUiKit.rippleBackground(
                    insetPill, radius, LocketUiKit.COLOR_RIPPLE));
            LocketUiKit.setSelectedState(chip, selected);
        }
    }

    private LinearLayout.LayoutParams createPausedBannerParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        lp.topMargin = style.dp(12);
        return lp;
    }

    private LinearLayout buildPausedBanner() {
        LinearLayout banner = new LinearLayout(activity);
        banner.setOrientation(LinearLayout.HORIZONTAL);
        banner.setGravity(Gravity.CENTER_VERTICAL);
        banner.setPaddingRelative(style.dp(16), style.dp(14), style.dp(12), style.dp(14));
        banner.setBackground(LocketUiKit.roundedRect(
                LocketUiKit.COLOR_ACCENT_TINT,
                style.dp(SettingsStyle.CARD_RADIUS_DP),
                style.dp(1),
                LocketUiKit.COLOR_ACCENT_STROKE
        ));

        LinearLayout copy = new LinearLayout(activity);
        copy.setOrientation(LinearLayout.VERTICAL);

        TextView heading = style.text("Locket Extra is paused", 15.5f,
                LocketUiKit.COLOR_ACCENT, LocketFonts.brandSemiBold(activity));
        copy.addView(heading);

        TextView detail = style.text(
                "Runtime hooks are skipped until resumed and restarted.",
                13.5f, LocketUiKit.COLOR_TEXT_PRIMARY, LocketFonts.brandRegular(activity));
        detail.setPaddingRelative(0, style.dp(2), 0, 0);
        copy.addView(detail);

        LinearLayout.LayoutParams copyLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        copyLp.setMarginEnd(style.dp(12));
        banner.addView(copy, copyLp);

        TextView resumeBtn = LocketUiKit.buildModalButton(
                activity, "Resume", LocketUiKit.BUTTON_PRIMARY, () -> {
                    LocketSettings.setPaused(activity, false);
                    SettingsRows.setSwitchChecked(pauseSwitchRow, false);
                    syncPausedBanner();
                    markRestartPending();
                });
        banner.addView(resumeBtn);
        return banner;
    }

    private void syncPausedBanner() {
        if (pausedBanner != null) {
            boolean paused = LocketSettings.isPaused(activity);
            pausedBanner.setVisibility(paused ? View.VISIBLE : View.GONE);
        }
    }

    private LinearLayout buildEmptyState() {
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPaddingRelative(style.dp(24), style.dp(48), style.dp(24), style.dp(32));

        emptyTitleView = style.text("No matching settings", 18f,
                LocketUiKit.COLOR_TEXT_PRIMARY, LocketFonts.brandSemiBold(activity));
        emptyTitleView.setGravity(Gravity.CENTER);
        emptyTitleView.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        box.addView(emptyTitleView);

        emptySubtitleView = style.text(
                "Try a different keyword or clear the active filter.",
                14f, LocketUiKit.COLOR_TEXT_SECONDARY, LocketFonts.brandRegular(activity));
        emptySubtitleView.setGravity(Gravity.CENTER);
        emptySubtitleView.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        emptySubtitleView.setPaddingRelative(0, style.dp(6), 0, style.dp(20));
        box.addView(emptySubtitleView);

        TextView clearBtn = LocketUiKit.buildModalButton(
                activity, "Clear filters", LocketUiKit.BUTTON_OUTLINED, this::clearFilters);
        box.addView(clearBtn);
        return box;
    }

    private void clearFilters() {
        activeCategoryFilter = FILTER_ALL;
        searchQuery = "";
        if (searchInput != null && searchInput.getText().length() > 0) {
            searchInput.setText("");
        }
        if (clearSearchButton != null) {
            clearSearchButton.setVisibility(View.GONE);
        }
        updateFilterChipVisuals();
        applyFilter();
    }

    private LinearLayout buildStickyRestartBar() {
        LinearLayout wrapper = new LinearLayout(activity);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setBackgroundColor(LocketUiKit.COLOR_SURFACE);
        wrapper.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);

        View hairline = new View(activity);
        hairline.setBackgroundColor(LocketUiKit.COLOR_DIVIDER);
        hairline.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        wrapper.addView(hairline, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 1));

        LinearLayout inner = new LinearLayout(activity);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPaddingRelative(
                style.dp(SettingsStyle.SCREEN_INSET_DP),
                style.dp(12),
                style.dp(SettingsStyle.SCREEN_INSET_DP),
                style.dp(12)
        );

        TextView restartBtn = LocketUiKit.buildModalButton(
                activity,
                "Restart Locket to apply changes",
                LocketUiKit.BUTTON_PRIMARY,
                this::confirmRestartLocket
        );
        inner.addView(restartBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        wrapper.addView(inner, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        return wrapper;
    }

    private void markRestartPending() {
        if (restartPending) {
            return;
        }
        restartPending = true;
        if (restartBar == null) {
            return;
        }
        restartBar.setVisibility(View.VISIBLE);
        applyBottomInsets();
        if (LocketUiKit.areAnimationsEnabled()) {
            restartBar.setAlpha(0f);
            restartBar.setTranslationY(style.dp(24));
            restartBar.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(200L)
                    .start();
        }
    }

    private void hideSoftKeyboard(View view) {
        if (view == null) {
            return;
        }
        InputMethodManager imm = (InputMethodManager)
                activity.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
    }

    // ------------------------------------------------------------------
    // Section Availability & Progressive Build
    // ------------------------------------------------------------------

    private LinearLayout createColumn() {
        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPaddingRelative(
                style.dp(SettingsStyle.SCREEN_INSET_DP),
                0,
                style.dp(SettingsStyle.SCREEN_INSET_DP),
                0
        );
        return column;
    }

    private static boolean hasGoldSection() {
        return LocketSettings.isGoldPatchApplied()
                || LocketSettings.isGoldColorPatchApplied()
                || LocketSettings.isHideGoldButtonPatchApplied()
                || LocketSettings.isYearOfHorseIconPatchApplied()
                || LocketSettings.isUnlockAllGatedPatchApplied();
    }

    private static boolean hasAppearanceSection() {
        return LocketSettings.isCustomFontPatchApplied()
                || LocketSettings.isDisableHapticsPatchApplied()
                || LocketSettings.isHighRefreshRatePatchApplied()
                || LocketSettings.isHideClutterPatchApplied()
                || LocketSettings.isHideTipsPatchApplied()
                || LocketSettings.isFullResAvatarPatchApplied();
    }

    private static boolean hasCameraSection() {
        return LocketSettings.isFastCameraPatchApplied()
                || LocketSettings.isBackCameraPatchApplied()
                || LocketSettings.isRecordVideoPatchApplied()
                || LocketSettings.isPhotoQualityPatchApplied()
                || LocketSettings.isMirrorFrontPatchApplied()
                || LocketSettings.isKeepScreenAwakePatchApplied()
                || LocketSettings.isCameraBrightnessBoostPatchApplied()
                || LocketSettings.isCameraGridOverlayPatchApplied()
                || LocketSettings.isVideoCropPatchApplied()
                || LocketSettings.isPhotoNoCropPatchApplied()
                || LocketSettings.isMotionPhotoVideoPatchApplied()
                || LocketSettings.isUltrawideCameraPatchApplied()
                || LocketSettings.isHqThumbnailsPatchApplied()
                || LocketSettings.isCameraRotationPatchApplied()
                || LocketSettings.isAutoSaveSentPatchApplied()
                || LocketSettings.isZoomTapStopsPatchApplied()
                || LocketSettings.isVolumeZoomPatchApplied()
                || LocketSettings.isFlashlightPatchApplied()
                || LocketSettings.isRemoveShareWatermarksPatchApplied()
                || LocketSettings.isCameraTimerPatchApplied()
                || LocketSettings.isCameraFilmStylePatchApplied()
                || LocketSettings.isMomentDraftsPatchApplied();
    }

    private static boolean hasChatSection() {
        return LocketSettings.isUnsendMessagePatchApplied()
                || LocketSettings.isDefaultReactionPatchApplied()
                || LocketSettings.isCustomQuickReactionsPatchApplied();
    }

    private static boolean hasCaptionsSection() {
        return LocketSettings.isUnlockAllOverlaysPatchApplied()
                || LocketSettings.isCustomCaptionsStudioPatchApplied();
    }

    private static boolean hasWidgetSection() {
        return LocketSettings.isWidgetRefreshPatchApplied()
                || LocketSettings.isCustomWidgetPatchApplied();
    }

    private static boolean hasHistorySection() {
        return LocketSettings.isMonthlyRewindPatchApplied()
                || LocketSettings.isCatchUpDeckPatchApplied()
                || LocketSettings.isAllShareDestinationsPatchApplied()
                || LocketSettings.isHistoryCacheBoostPatchApplied();
    }

    private static boolean hasPrivacySection() {
        return LocketSettings.isAccountDataExportPatchApplied()
                || LocketSettings.isBypassRecaptchaPatchApplied()
                || LocketSettings.isHistoryAdsPatchApplied()
                || LocketSettings.isTelemetryPatchApplied()
                || LocketSettings.isGhostChatPatchApplied()
                || LocketSettings.isGhostLocketsPatchApplied()
                || LocketSettings.isHideFromRecentsPatchApplied()
                || LocketSettings.isStreakSilencerPatchApplied()
                || LocketSettings.isPrivacyChoicesPatchApplied()
                || LocketSettings.isUploadFailureNotificationsPatchApplied()
                || LocketSettings.isDailyReminderSilencerPatchApplied()
                || LocketSettings.isStoreReviewSilencerPatchApplied()
                || LocketSettings.isHideReferralPopupsPatchApplied()
                || LocketSettings.isBiometricLockPatchApplied()
                || LocketSettings.isNotificationShieldPatchApplied()
                || LocketSettings.isScreenshotPrivacyPatchApplied()
                || LocketSettings.isExifScrubberPatchApplied()
                || LocketSettings.isStreakSpoofPatchApplied()
                || LocketSettings.isLocationSpoofPatchApplied()
                || LocketSettings.isTimeSpoofPatchApplied()
                || LocketSettings.isHideAccountDetailsPatchApplied();
    }

    private List<Runnable> sectionBuilders(LinearLayout column) {
        List<Runnable> sections = new ArrayList<>();
        sections.add(() -> addControlsSection(column));
        sections.add(() -> addGoldSection(column));
        sections.add(() -> addAppearanceSection(column));
        sections.add(() -> addCameraSection(column));
        sections.add(() -> addChatSection(column));
        sections.add(() -> addFriendsSection(column));
        sections.add(() -> addCaptionsSection(column));
        sections.add(() -> addWidgetSection(column));
        sections.add(() -> addHistorySection(column));
        sections.add(() -> addPrivacySection(column));
        sections.add(() -> addDebugSection(column));
        sections.add(() -> addAboutSection(column));
        return sections;
    }

    private void beginSectionBuild(LinearLayout column) {
        pauseSwitchRow = null;
        goldColorRow = null;
        fontRow = null;
        cameraFilmStyleRow = null;
        photoQualityRow = null;
        videoQualityRow = null;
        videoSizeRow = null;
        maxVideoLengthRow = null;
        zoomTapStopsRow = null;
        momentDraftsPillRow = null;
        savedDraftsRow = null;
        defaultReactionRow = null;
        reactionEmojisRow = null;
        customCaptionsSwitchRow = null;
        customCaptionsStudioRow = null;
        widgetRefreshRow = null;
        widgetBlurStrengthRow = null;
        streakDaysRow = null;
        spoofCoordinatesRow = null;
        spoofTimeRow = null;
        biometricTimeoutRow = null;
        editHiddenConfigRow = null;

        List<Runnable> sections = sectionBuilders(column);
        int index = 0;
        while (index < sections.size() && index < 2) {
            sections.get(index++).run();
        }
        pendingSections = sections;
        pendingSectionIndex = index;
        sectionBuildStartMs = System.nanoTime() / 1_000_000L;
        sectionBuildFrames = 0;
    }

    private void flushPendingSections() {
        List<Runnable> sections = pendingSections;
        if (sections == null) {
            return;
        }
        while (pendingSectionIndex < sections.size()) {
            sections.get(pendingSectionIndex++).run();
        }
        pendingSections = null;
    }

    private void scheduleRemainingSections() {
        if (pendingSections != null && pendingSectionIndex < pendingSections.size()) {
            Choreographer.getInstance().postFrameCallback(frameTimeNanos -> {
                List<Runnable> sections = pendingSections;
                if (sections == null || !isShowing()) {
                    pendingSections = null;
                    return;
                }
                if (pendingSectionIndex < sections.size()) {
                    sections.get(pendingSectionIndex++).run();
                    sectionBuildFrames++;
                }
                if (pendingSectionIndex < sections.size()) {
                    scheduleRemainingSections();
                } else {
                    pendingSections = null;
                    LocketLogger.d("LocketExtraDialog", "All sections built in "
                            + (System.nanoTime() / 1_000_000L - sectionBuildStartMs)
                            + " ms over " + sectionBuildFrames + " frames");
                    if (!FILTER_ALL.equals(activeCategoryFilter) || !searchQuery.isEmpty()) {
                        applyFilter();
                    }
                }
            });
        }
    }

    // ------------------------------------------------------------------
    // Section & Row Tracking / Live Non-Destructive Filtering
    // ------------------------------------------------------------------

    private interface BooleanSupplier {
        boolean getAsBoolean();
    }

    private interface StringSupplier {
        String get();
    }

    private static final class SectionEntry {
        final String category;
        final TextView headerView;
        final LinearLayout cardView;
        final List<RowEntry> rowEntries;

        SectionEntry(String category, TextView headerView, LinearLayout cardView,
                     List<RowEntry> rowEntries) {
            this.category = category;
            this.headerView = headerView;
            this.cardView = cardView;
            this.rowEntries = rowEntries;
        }
    }

    private static final class RowEntry {
        final String category;
        final String searchBlob;
        final LinearLayout rowView;
        final BooleanSupplier modifiedSupplier;

        RowEntry(String category, String title, String description,
                 LinearLayout rowView, BooleanSupplier modifiedSupplier) {
            this.category = category;
            this.searchBlob = buildSearchBlob(category, title, description);
            this.rowView = rowView;
            this.modifiedSupplier = modifiedSupplier;
        }

        private static String buildSearchBlob(String category, String title, String description) {
            StringBuilder sb = new StringBuilder();
            if (category != null) sb.append(category.toLowerCase(Locale.ROOT)).append(' ');
            if (title != null) sb.append(title.toLowerCase(Locale.ROOT)).append(' ');
            if (description != null) sb.append(description.toLowerCase(Locale.ROOT));
            return sb.toString();
        }
    }

    private LinearLayout registerSwitch(
            LinearLayout card,
            List<RowEntry> bucket,
            String category,
            int iconRes,
            String title,
            String description,
            String badgeText,
            int badgeType,
            BooleanSupplier getter,
            boolean defaultValue,
            boolean requiresRestart,
            SettingsRows.OnSwitchChanged onChanged
    ) {
        LinearLayout row = rows.switchRow(
                card,
                iconRes,
                title,
                description,
                getter.getAsBoolean(),
                badgeText,
                badgeType,
                enabled -> {
                    onChanged.onChanged(enabled);
                    if (requiresRestart) {
                        markRestartPending();
                    }
                }
        );
        bucket.add(new RowEntry(category, title, description, row,
                () -> getter.getAsBoolean() != defaultValue));
        rowSyncRunnables.add(() -> SettingsRows.setSwitchChecked(row, getter.getAsBoolean()));
        return row;
    }

    private LinearLayout registerAction(
            LinearLayout card,
            List<RowEntry> bucket,
            String category,
            int iconRes,
            String title,
            StringSupplier descSupplier,
            String badgeText,
            int badgeType,
            BooleanSupplier modifiedSupplier,
            Runnable action
    ) {
        String initialDesc = descSupplier.get();
        LinearLayout row = rows.actionRow(
                card, iconRes, title, initialDesc, badgeText, badgeType, action);
        bucket.add(new RowEntry(category, title, initialDesc, row, modifiedSupplier));
        rowSyncRunnables.add(() -> rows.setDescription(row, descSupplier.get()));
        return row;
    }

    private LinearLayout registerInfo(
            LinearLayout card,
            List<RowEntry> bucket,
            String category,
            int iconRes,
            String title,
            String description
    ) {
        LinearLayout row = rows.infoRow(card, iconRes, title, description);
        bucket.add(new RowEntry(category, title, description, row, null));
        return row;
    }

    private void addSection(LinearLayout column, String category,
                            LinearLayout card, List<RowEntry> bucket) {
        if (card.getChildCount() == 0) {
            return;
        }
        TextView header = rows.sectionHeader(category);
        int insertIndex = emptyStateView != null ? column.indexOfChild(emptyStateView) : -1;
        if (insertIndex >= 0) {
            column.addView(header, insertIndex);
            column.addView(card, insertIndex + 1);
        } else {
            column.addView(header);
            column.addView(card);
        }
        SectionEntry entry = new SectionEntry(category, header, card, bucket);
        sectionEntries.add(entry);
        if (!FILTER_ALL.equals(activeCategoryFilter) || !searchQuery.isEmpty()) {
            applyFilterToSection(entry, searchQuery.toLowerCase(Locale.ROOT));
        }
    }

    private void applyFilter() {
        String query = searchQuery.toLowerCase(Locale.ROOT);
        int totalVisibleRows = 0;
        for (SectionEntry section : sectionEntries) {
            totalVisibleRows += applyFilterToSection(section, query);
        }
        if (emptyStateView != null) {
            boolean empty = totalVisibleRows == 0;
            emptyStateView.setVisibility(empty ? View.VISIBLE : View.GONE);
            if (empty) {
                if (FILTER_MODIFIED.equals(activeCategoryFilter) && query.isEmpty()) {
                    emptyTitleView.setText("No modified settings");
                    emptySubtitleView.setText(
                            "Every setting is currently using its default value.");
                } else {
                    emptyTitleView.setText("No matching settings");
                    emptySubtitleView.setText(
                            "Try a different keyword or clear the active filter.");
                }
            }
        }
    }

    private int applyFilterToSection(SectionEntry section, String lowerQuery) {
        boolean categoryMatches = FILTER_ALL.equals(activeCategoryFilter)
                || FILTER_MODIFIED.equals(activeCategoryFilter)
                || section.category.equals(activeCategoryFilter);

        int visibleCount = 0;
        for (RowEntry entry : section.rowEntries) {
            boolean matches = categoryMatches;
            if (matches && FILTER_MODIFIED.equals(activeCategoryFilter)) {
                matches = entry.modifiedSupplier != null && entry.modifiedSupplier.getAsBoolean();
            }
            if (matches && !lowerQuery.isEmpty()) {
                matches = entry.searchBlob.contains(lowerQuery);
            }
            entry.rowView.setVisibility(matches ? View.VISIBLE : View.GONE);
            if (matches) {
                visibleCount++;
            }
        }

        boolean showSection = visibleCount > 0;
        section.headerView.setVisibility(showSection ? View.VISIBLE : View.GONE);
        section.cardView.setVisibility(showSection ? View.VISIBLE : View.GONE);
        if (showSection) {
            updateCardDividers(section.cardView);
        }
        return visibleCount;
    }

    private static void updateCardDividers(LinearLayout card) {
        boolean hasVisibleRowBefore = false;
        for (int i = 0; i < card.getChildCount(); i++) {
            View child = card.getChildAt(i);
            if (child instanceof LinearLayout) {
                boolean visible = child.getVisibility() == View.VISIBLE;
                if (i > 0) {
                    View prev = card.getChildAt(i - 1);
                    if (!(prev instanceof LinearLayout)) {
                        prev.setVisibility(visible && hasVisibleRowBefore ? View.VISIBLE : View.GONE);
                    }
                }
                if (visible) {
                    hasVisibleRowBefore = true;
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Sections (1–12)
    // ------------------------------------------------------------------

    private void addControlsSection(LinearLayout column) {
        LinearLayout card = rows.card();
        List<RowEntry> bucket = new ArrayList<>();

        pauseSwitchRow = registerSwitch(
                card, bucket, CATEGORY_CONTROLS,
                android.R.drawable.ic_media_pause,
                "Pause Locket Extra",
                "Skips all runtime hooks until resumed.",
                "Restart", SettingsRows.BADGE_RESTART,
                () -> LocketSettings.isPaused(activity),
                false,
                true,
                paused -> {
                    LocketSettings.setPaused(activity, paused);
                    syncPausedBanner();
                }
        );

        registerAction(
                card, bucket, CATEGORY_CONTROLS,
                android.R.drawable.ic_menu_rotate,
                "Restart Locket",
                () -> "Closes and reopens Locket so changed settings take effect.",
                null, SettingsRows.BADGE_NEUTRAL,
                null,
                this::confirmRestartLocket
        );

        registerAction(
                card, bucket, CATEGORY_CONTROLS,
                android.R.drawable.ic_menu_revert,
                "Reset settings",
                () -> "Restores all Locket Extra preferences to their defaults.",
                null, SettingsRows.BADGE_NEUTRAL,
                null,
                this::confirmReset
        );

        addSection(column, CATEGORY_CONTROLS, card, bucket);
    }

    private void addGoldSection(LinearLayout column) {
        if (!hasGoldSection()) {
            return;
        }
        LinearLayout card = rows.card();
        List<RowEntry> bucket = new ArrayList<>();

        if (LocketSettings.isUnlockAllGatedPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_GOLD,
                    android.R.drawable.btn_star_big_on,
                    "Unlock all gated features",
                    "Turns on every switched-off feature gate in app config, including future gates. "
                            + "Ads and telemetry keys are skipped; specific toggles below still win.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isUnlockAllGatedEnabled, false, true,
                    enabled -> LocketSettings.setUnlockAllGatedEnabled(activity, enabled));
        }
        if (LocketSettings.isGoldPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_GOLD,
                    android.R.drawable.btn_star_big_on,
                    "Unlock Locket Gold",
                    "Treats this account as Gold.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isUnlockGold, true, true,
                    enabled -> LocketSettings.setUnlockGold(activity, enabled));
            registerSwitch(card, bucket, CATEGORY_GOLD,
                    android.R.drawable.ic_menu_preferences,
                    "Force feature gates",
                    "Forces feature gates on.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isForceFeatureGates, true, true,
                    enabled -> LocketSettings.setForceFeatureGates(activity, enabled));
        }
        if (LocketSettings.isGoldColorPatchApplied()) {
            goldColorRow = registerAction(card, bucket, CATEGORY_GOLD,
                    android.R.drawable.ic_menu_edit,
                    "Gold color",
                    () -> goldColorDescription(LocketSettings.getGoldColor()),
                    "Restart", SettingsRows.BADGE_RESTART,
                    () -> !LocketSettings.STOCK_GOLD_COLOR.equalsIgnoreCase(
                            LocketSettings.getGoldColor()),
                    this::showGoldColorDialog);
        }
        if (LocketSettings.isHideGoldButtonPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_GOLD,
                    android.R.drawable.ic_menu_view,
                    "Hide Gold subscribe button",
                    "Hides the Subscribe-to-Gold button in menus.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isHideGoldButtonEnabled, true, true,
                    enabled -> LocketSettings.setHideGoldButtonEnabled(activity, enabled));
        }
        if (LocketSettings.isYearOfHorseIconPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_GOLD,
                    android.R.drawable.btn_star_big_on,
                    "Year of the Horse icon",
                    "Enables the seasonal Year of the Horse app icon.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isYearOfHorseIconEnabled, true, true,
                    enabled -> LocketSettings.setYearOfHorseIconEnabled(activity, enabled));
        }
        addSection(column, CATEGORY_GOLD, card, bucket);
    }

    private void addAppearanceSection(LinearLayout column) {
        if (!hasAppearanceSection()) {
            return;
        }
        LinearLayout card = rows.card();
        List<RowEntry> bucket = new ArrayList<>();

        if (LocketSettings.isCustomFontPatchApplied()) {
            fontRow = registerAction(card, bucket, CATEGORY_APPEARANCE,
                    android.R.drawable.ic_menu_edit,
                    "Font",
                    () -> fontDescription(LocketSettings.getCustomFont()),
                    "Restart", SettingsRows.BADGE_RESTART,
                    () -> !LocketSettings.getCustomFont().isEmpty(),
                    this::showFontDialog);
        }
        if (LocketSettings.isDisableHapticsPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_APPEARANCE,
                    android.R.drawable.ic_lock_silent_mode,
                    "Disable haptic feedback",
                    "Turns off vibration feedback on taps and gestures.",
                    "Live", SettingsRows.BADGE_LIVE,
                    LocketSettings::isDisableHapticsEnabled, false, false,
                    enabled -> {
                        LocketSettings.setDisableHapticsEnabled(activity, enabled);
                        LocketDisableHaptics.apply(activity);
                    });
        }
        if (LocketSettings.isHighRefreshRatePatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_APPEARANCE,
                    android.R.drawable.ic_menu_preferences,
                    "High refresh rate (120Hz)",
                    "Uses the highest display refresh rate while Locket is open.",
                    "Live", SettingsRows.BADGE_LIVE,
                    LocketSettings::isHighRefreshRateEnabled, false, false,
                    enabled -> {
                        LocketSettings.setHighRefreshRateEnabled(activity, enabled);
                        LocketHighRefreshRate.apply(activity);
                    });
        }
        if (LocketSettings.isHideClutterPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_APPEARANCE,
                    android.R.drawable.ic_menu_view,
                    "Hide UI clutter",
                    "Hides Gold upsell prompts and History friend-suggestion cards.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isHideUiClutterEnabled, true, true,
                    enabled -> LocketSettings.setHideUiClutterEnabled(activity, enabled));
        }
        if (LocketSettings.isHideTipsPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_APPEARANCE,
                    android.R.drawable.ic_menu_view,
                    "Hide tips & discovery popups",
                    "Hides caption tips, username tip, QR discovery tooltips, and feature-discovery popups.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isHideTipsEnabled, true, true,
                    enabled -> LocketSettings.setHideTipsEnabled(activity, enabled));
        }
        if (LocketSettings.isFullResAvatarPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_APPEARANCE,
                    android.R.drawable.ic_menu_gallery,
                    "Full-res avatar viewer & save",
                    "Long-press profile avatars to preview full resolution and save.",
                    "Live", SettingsRows.BADGE_LIVE,
                    LocketSettings::isFullResAvatarEnabled, true, false,
                    enabled -> LocketSettings.setFullResAvatarEnabled(activity, enabled));
        }
        addSection(column, CATEGORY_APPEARANCE, card, bucket);
    }

    private void addCameraSection(LinearLayout column) {
        if (!hasCameraSection()) {
            return;
        }
        LinearLayout card = rows.card();
        List<RowEntry> bucket = new ArrayList<>();

        if (LocketSettings.isCameraFilmStylePatchApplied()) {
            cameraFilmStyleRow = registerAction(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_menu_camera,
                    "Camera film style",
                    () -> LocketFilmStyle.labelFor(LocketSettings.getCameraFilmStyle()),
                    "Beta", SettingsRows.BADGE_BETA,
                    () -> !LocketFilmStyle.ORIGINAL_ID.equals(LocketSettings.getCameraFilmStyle()),
                    this::showCameraFilmStyleDialog);
            registerSwitch(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_menu_view,
                    "Show film button",
                    "Shows the quick film button in the preview's bottom-left corner.",
                    "Live", SettingsRows.BADGE_LIVE,
                    LocketSettings::isFilmButtonEnabled, false, false,
                    enabled -> {
                        LocketSettings.setFilmButtonEnabled(activity, enabled);
                        refreshFilmTintOverlay();
                    });
        }
        if (LocketSettings.isMirrorFrontPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_menu_camera,
                    "Mirror front camera",
                    "Mirrors the front preview and photo. Turn off to keep photos unmirrored.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isMirrorFrontEnabled, true, true,
                    enabled -> LocketSettings.setMirrorFrontEnabled(activity, enabled));
        }
        if (LocketSettings.isBackCameraPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_menu_camera,
                    "Default to back camera",
                    "Starts the camera with the rear lens instead of the front camera.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isBackCameraDefault, true, true,
                    enabled -> LocketSettings.setBackCameraDefault(activity, enabled));
        }
        if (LocketSettings.isFastCameraPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_menu_camera,
                    "Fast camera shutter",
                    "Uses the current preview frame. Turn off for a full photo with focus, exposure, and HDR.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isFastCamera, true, true,
                    enabled -> LocketSettings.setFastCamera(activity, enabled));
        }
        if (LocketSettings.isRecordVideoPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_menu_slideshow,
                    "Record video",
                    "Shows video camera mode and records videos with audio up to the max recording time.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isRecordVideoEnabled, true, true,
                    enabled -> {
                        LocketSettings.setRecordVideo(activity, enabled);
                        SettingsRows.setRowEnabled(videoQualityRow, enabled);
                        SettingsRows.setRowEnabled(maxVideoLengthRow, enabled);
                    });
            videoQualityRow = registerAction(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_media_play,
                    "Video quality",
                    () -> videoQualityDescription(LocketSettings.getVideoBitrateKbps()),
                    "Live", SettingsRows.BADGE_LIVE,
                    () -> LocketSettings.getVideoBitrateKbps()
                            != LocketSettings.DEFAULT_VIDEO_BITRATE_KBPS,
                    this::showVideoQualityDialog);
            maxVideoLengthRow = registerAction(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_menu_recent_history,
                    "Max recording time",
                    () -> maxVideoLengthDescription(LocketSettings.getMaxVideoLengthSeconds()),
                    "Live", SettingsRows.BADGE_LIVE,
                    () -> LocketSettings.getMaxVideoLengthSeconds()
                            != LocketSettings.DEFAULT_MAX_VIDEO_LENGTH_SECONDS,
                    this::showMaxVideoLengthDialog);

            boolean videoEnabled = LocketSettings.isRecordVideoEnabled();
            SettingsRows.setRowEnabled(videoQualityRow, videoEnabled);
            SettingsRows.setRowEnabled(maxVideoLengthRow, videoEnabled);
            rowSyncRunnables.add(() -> {
                boolean on = LocketSettings.isRecordVideoEnabled();
                SettingsRows.setRowEnabled(videoQualityRow, on);
                SettingsRows.setRowEnabled(maxVideoLengthRow, on);
            });
        }
        if (LocketSettings.isPhotoQualityPatchApplied()) {
            photoQualityRow = registerAction(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_menu_gallery,
                    "JPEG quality",
                    () -> photoQualityDescription(LocketSettings.getPhotoQualityPercent()),
                    "Live", SettingsRows.BADGE_LIVE,
                    () -> LocketSettings.getPhotoQualityPercent()
                            != LocketSettings.DEFAULT_PHOTO_QUALITY,
                    this::showPhotoQualityDialog);
        }
        if (LocketSettings.isVideoCropPatchApplied()) {
            videoSizeRow = registerAction(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_menu_slideshow,
                    "Video size",
                    () -> videoSizeDescription(LocketSettings.getVideoSizePx()),
                    "Live", SettingsRows.BADGE_LIVE,
                    () -> LocketSettings.getVideoSizePx() != LocketSettings.VIDEO_SIZE_AUTO,
                    this::showVideoSizeDialog);
            registerSwitch(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_menu_crop,
                    "Fit videos uncropped",
                    "Fits portrait and landscape videos inside the square upload instead of center-cropping them.",
                    "Live", SettingsRows.BADGE_LIVE,
                    LocketSettings::isVideoNoCropEnabled, false, false,
                    enabled -> LocketSettings.setVideoNoCropEnabled(activity, enabled));
        }
        if (LocketSettings.isMotionPhotoVideoPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_menu_slideshow,
                    "Upload motion photos as videos",
                    "Extracts the embedded video from a gallery motion (live) photo and sends it as a video. "
                            + "Requires the gallery videos patch.",
                    "Beta", SettingsRows.BADGE_BETA,
                    LocketSettings::isMotionPhotoVideoEnabled, false, false,
                    enabled -> LocketSettings.setMotionPhotoVideoEnabled(activity, enabled));
        }
        if (LocketSettings.isCameraTimerPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_lock_idle_alarm,
                    "Camera timer",
                    "Shows a timer button in the preview's bottom-right corner (tap to count down, long-press for 3/5/10s).",
                    "Beta", SettingsRows.BADGE_BETA,
                    LocketSettings::isCameraTimerEnabled, false, false,
                    enabled -> {
                        LocketSettings.setCameraTimerEnabled(activity, enabled);
                        LocketTimer.refresh(activity);
                    });
        }
        if (LocketSettings.isPhotoNoCropPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_menu_crop,
                    "Fit photos uncropped",
                    "Keeps full portrait or landscape gallery photos inside a 1:1 blurred backdrop instead of a center-crop.",
                    "Live", SettingsRows.BADGE_LIVE,
                    LocketSettings::isPhotoNoCropEnabled, false, false,
                    enabled -> LocketSettings.setPhotoNoCropEnabled(activity, enabled));
        }
        if (LocketSettings.isKeepScreenAwakePatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_menu_view,
                    "Keep screen awake",
                    "Keeps the screen on while Locket is open.",
                    "Live", SettingsRows.BADGE_LIVE,
                    LocketSettings::isKeepScreenAwakeEnabled, true, false,
                    enabled -> {
                        LocketSettings.setKeepScreenAwakeEnabled(activity, enabled);
                        LocketKeepAwake.apply(activity);
                    });
        }
        if (LocketSettings.isCameraBrightnessBoostPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_menu_view,
                    "Camera brightness boost",
                    "Raises screen brightness to full while Locket is open.",
                    "Live", SettingsRows.BADGE_LIVE,
                    LocketSettings::isCameraBrightnessBoostEnabled, false, false,
                    enabled -> {
                        LocketSettings.setCameraBrightnessBoostEnabled(activity, enabled);
                        LocketBrightnessBoost.apply(activity);
                    });
        }
        if (LocketSettings.isCameraGridOverlayPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_menu_crop,
                    "Camera grid overlay",
                    "Draws a rule-of-thirds grid over the viewfinder.",
                    "Live", SettingsRows.BADGE_LIVE,
                    LocketSettings::isCameraGridOverlayEnabled, false, false,
                    enabled -> {
                        LocketSettings.setCameraGridOverlayEnabled(activity, enabled);
                        LocketGridOverlay.apply(activity);
                    });
        }
        if (LocketSettings.isRemoveShareWatermarksPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_menu_share,
                    "Remove share watermarks",
                    "Strips Locket overlays when sharing images.",
                    "Live", SettingsRows.BADGE_LIVE,
                    LocketSettings::isRemoveShareWatermarksEnabled, true, false,
                    enabled -> LocketSettings.setRemoveShareWatermarksEnabled(activity, enabled));
        }
        if (LocketSettings.isUltrawideCameraPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_menu_camera,
                    "Ultrawide camera",
                    "Enables the standalone ultrawide lens mode where supported.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isUltrawideCameraEnabled, true, true,
                    enabled -> LocketSettings.setUltrawideCameraEnabled(activity, enabled));
        }
        if (LocketSettings.isHqThumbnailsPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_menu_gallery,
                    "High-quality JPEG thumbnails",
                    "Uploads 1440px JPEG thumbnails at 92% quality instead of WebP.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isHqThumbnailsEnabled, true, true,
                    enabled -> LocketSettings.setHqThumbnailsEnabled(activity, enabled));
        }
        if (LocketSettings.isCameraRotationPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_menu_rotate,
                    "Camera orientation rotation",
                    "Lets the camera viewfinder rotate with the device.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isCameraRotationEnabled, true, true,
                    enabled -> LocketSettings.setCameraRotationEnabled(activity, enabled));
        }
        if (LocketSettings.isAutoSaveSentPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_menu_save,
                    "Auto-save sent moments",
                    "Copies every photo moment you send into DCIM/Locket.",
                    "Live", SettingsRows.BADGE_LIVE,
                    LocketSettings::isAutoSaveSentEnabled, false, false,
                    enabled -> LocketSettings.setAutoSaveSentEnabled(activity, enabled));
        }
        if (LocketSettings.isZoomTapStopsPatchApplied()) {
            zoomTapStopsRow = registerAction(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_menu_zoom,
                    "Zoom tap stops",
                    this::zoomTapStopsDescription,
                    "Live", SettingsRows.BADGE_LIVE,
                    () -> !LocketSettings.getZoomTapStopsText().isEmpty(),
                    this::showZoomTapStopsDialog);
        }
        if (LocketSettings.isVolumeZoomPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_menu_zoom,
                    "Volume key zoom",
                    "Volume up and down step zoom stops while the camera is open.",
                    "Live", SettingsRows.BADGE_LIVE,
                    LocketSettings::isVolumeZoomEnabled, false, false,
                    enabled -> LocketSettings.setVolumeZoomEnabled(activity, enabled));
        }
        if (LocketSettings.isFlashlightPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_menu_camera,
                    "Flashlight",
                    "Keeps the LED torch on while the camera is open.",
                    "Live", SettingsRows.BADGE_LIVE,
                    LocketSettings::isFlashlightEnabled, false, false,
                    enabled -> {
                        LocketSettings.setFlashlightEnabled(activity, enabled);
                        LocketFlashlight.apply(activity);
                    });
        }
        if (LocketSettings.isMomentDraftsPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_menu_save,
                    "Moment drafts",
                    "Saves captured moments as drafts so you can edit or send them later.",
                    "Live", SettingsRows.BADGE_LIVE,
                    LocketSettings::isMomentDraftsEnabled, true, false,
                    enabled -> {
                        LocketSettings.setMomentDraftsEnabled(activity, enabled);
                        SettingsRows.setRowEnabled(momentDraftsPillRow, enabled);
                        LocketDraftOverlay.refresh(activity);
                    });
            momentDraftsPillRow = registerSwitch(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_menu_view,
                    "Show floating draft pill",
                    "Shows a quick-access drafts button on the camera screen when drafts are saved.",
                    "Live", SettingsRows.BADGE_LIVE,
                    LocketSettings::isMomentDraftsShowPill, true, false,
                    enabled -> {
                        LocketSettings.setMomentDraftsShowPill(activity, enabled);
                        LocketDraftOverlay.refresh(activity);
                    });
            SettingsRows.setRowEnabled(momentDraftsPillRow, LocketSettings.isMomentDraftsEnabled());
            rowSyncRunnables.add(() -> SettingsRows.setRowEnabled(
                    momentDraftsPillRow, LocketSettings.isMomentDraftsEnabled()));

            savedDraftsRow = registerAction(card, bucket, CATEGORY_CAMERA,
                    android.R.drawable.ic_menu_agenda,
                    "Saved drafts",
                    this::savedDraftsDescription,
                    null, SettingsRows.BADGE_NEUTRAL,
                    null,
                    this::showSavedDraftsDialog);
        }
        addSection(column, CATEGORY_CAMERA, card, bucket);
    }

    private void addChatSection(LinearLayout column) {
        if (!hasChatSection()) {
            return;
        }
        LinearLayout card = rows.card();
        List<RowEntry> bucket = new ArrayList<>();

        if (LocketSettings.isUnsendMessagePatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_CHAT,
                    android.R.drawable.ic_menu_revert,
                    "Unsend message",
                    "Shows Undo Send for your own chat messages within 24 hours.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isUnsendMessageEnabled, true, true,
                    enabled -> LocketSettings.setUnsendMessageEnabled(activity, enabled));
        }
        if (LocketSettings.isDefaultReactionPatchApplied()) {
            defaultReactionRow = registerAction(card, bucket, CATEGORY_CHAT,
                    android.R.drawable.ic_menu_send,
                    "Default reaction",
                    this::defaultReactionDescription,
                    "Restart", SettingsRows.BADGE_RESTART,
                    () -> {
                        String e = LocketSettings.getDefaultReaction();
                        return e != null && !e.isEmpty();
                    },
                    this::showDefaultReactionDialog);
        }
        if (LocketSettings.isCustomQuickReactionsPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_CHAT,
                    android.R.drawable.ic_menu_send,
                    "Custom quick reactions",
                    "Replaces the quick-reaction row with your own emojis.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isCustomQuickReactionsEnabled, false, true,
                    enabled -> {
                        LocketSettings.setCustomQuickReactionsEnabled(activity, enabled);
                        SettingsRows.setRowEnabled(reactionEmojisRow, enabled);
                    });
            reactionEmojisRow = registerAction(card, bucket, CATEGORY_CHAT,
                    android.R.drawable.ic_menu_edit,
                    "Reaction emojis",
                    this::customQuickReactionsDescription,
                    "Restart", SettingsRows.BADGE_RESTART,
                    () -> !LocketSettings.getCustomQuickReactionsList().isEmpty(),
                    this::showCustomQuickReactionsDialog);
            SettingsRows.setRowEnabled(reactionEmojisRow,
                    LocketSettings.isCustomQuickReactionsEnabled());
            rowSyncRunnables.add(() -> SettingsRows.setRowEnabled(
                    reactionEmojisRow, LocketSettings.isCustomQuickReactionsEnabled()));
        }
        addSection(column, CATEGORY_CHAT, card, bucket);
    }

    private void addFriendsSection(LinearLayout column) {
        LinearLayout card = rows.card();
        List<RowEntry> bucket = new ArrayList<>();

        registerAction(card, bucket, CATEGORY_FRIENDS,
                android.R.drawable.ic_menu_search,
                "Celeb finder",
                () -> "Find a public celebrity by @username and open their invite.",
                null, SettingsRows.BADGE_NEUTRAL,
                null,
                () -> LocketToolsDialogs.showCelebFinder(activity, style));
        registerAction(card, bucket, CATEGORY_FRIENDS,
                android.R.drawable.ic_menu_info_details,
                "Friend info",
                () -> "Look up a user by @username or uid: name, Gold status, and avatar.",
                null, SettingsRows.BADGE_NEUTRAL,
                null,
                () -> LocketToolsDialogs.showFriendInfo(activity));

        if (LocketSettings.isUnlockSocialPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_FRIENDS,
                    android.R.drawable.ic_menu_agenda,
                    "Unlock Groups, Rollcall & Birthday",
                    "Enables Groups chat and creation, Rollcall, and Birthday frames.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isUnlockSocial, true, true,
                    enabled -> LocketSettings.setUnlockSocial(activity, enabled));
        }
        if (LocketSettings.isQrScannerPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_FRIENDS,
                    android.R.drawable.ic_menu_camera,
                    "QR code scanner",
                    "Enables the camera QR scanner and your profile QR sheet.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isQrScannerEnabled, true, true,
                    enabled -> LocketSettings.setQrScannerEnabled(activity, enabled));
        }
        if (LocketSettings.isRaiseFriendLimitPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_FRIENDS,
                    android.R.drawable.ic_menu_agenda,
                    "Raise friend limit",
                    "Raises the client-side friend cap from 20 to 1000. Server limits may still apply.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isRaiseFriendLimitEnabled, true, true,
                    enabled -> LocketSettings.setRaiseFriendLimitEnabled(activity, enabled));
        }
        if (LocketSettings.isUsernameSuggestionsPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_FRIENDS,
                    android.R.drawable.ic_menu_edit,
                    "Username suggestions",
                    "Shows username suggestions while claiming a username.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isUsernameSuggestionsEnabled, true, true,
                    enabled -> LocketSettings.setUsernameSuggestionsEnabled(activity, enabled));
        }
        if (LocketSettings.isFofSuggestionsPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_FRIENDS,
                    android.R.drawable.ic_menu_agenda,
                    "Friends-of-friends suggestions",
                    "Shows people your friends know in the friends list so you can add new friends.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isFofSuggestionsEnabled, true, true,
                    enabled -> LocketSettings.setFofSuggestionsEnabled(activity, enabled));
        }
        if (LocketSettings.isFresherCachePatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_FRIENDS,
                    android.R.drawable.ic_menu_recent_history,
                    "Fresher friend & profile cache",
                    "Refreshes friends and profiles in 1 hour instead of 1\u20137 days.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isFresherCacheEnabled, true, true,
                    enabled -> LocketSettings.setFresherCacheEnabled(activity, enabled));
        }
        if (LocketSettings.isGroupsHeartbeatPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_FRIENDS,
                    android.R.drawable.ic_menu_preferences,
                    "Groups heartbeat (data saver)",
                    "Sets the Groups websocket heartbeat to 5 minutes instead of 30 seconds.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isGroupsHeartbeatEnabled, true, true,
                    enabled -> LocketSettings.setGroupsHeartbeatEnabled(activity, enabled));
        }
        addSection(column, CATEGORY_FRIENDS, card, bucket);
    }

    private void addCaptionsSection(LinearLayout column) {
        if (!hasCaptionsSection()) {
            return;
        }
        LinearLayout card = rows.card();
        List<RowEntry> bucket = new ArrayList<>();

        if (LocketSettings.isUnlockAllOverlaysPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_CAPTIONS,
                    android.R.drawable.ic_menu_edit,
                    "Unlock all caption overlays",
                    "Enables every caption overlay kind (polls, weather, location, review, streak, star sign, and more).",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isUnlockAllOverlaysEnabled, true, true,
                    enabled -> LocketSettings.setUnlockAllOverlaysEnabled(activity, enabled));
        }
        if (LocketSettings.isCustomCaptionsStudioPatchApplied()) {
            customCaptionsSwitchRow = registerSwitch(card, bucket, CATEGORY_CAPTIONS,
                    android.R.drawable.ic_menu_edit,
                    "Custom captions studio",
                    "Adds your custom styled captions to the caption picker.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isCustomCaptionsStudioEnabled, true, true,
                    enabled -> LocketSettings.setCustomCaptionsStudioEnabled(activity, enabled));
            customCaptionsStudioRow = registerAction(card, bucket, CATEGORY_CAPTIONS,
                    android.R.drawable.ic_menu_preferences,
                    "Open Custom Captions Studio",
                    this::customCaptionsStudioDescription,
                    null, SettingsRows.BADGE_NEUTRAL,
                    () -> !LocketSettings.getCustomCaptionsSpec().isEmpty(),
                    this::showCustomCaptionsStudioDialog);
        }
        addSection(column, CATEGORY_CAPTIONS, card, bucket);
    }

    private void addWidgetSection(LinearLayout column) {
        if (!hasWidgetSection()) {
            return;
        }
        LinearLayout card = rows.card();
        List<RowEntry> bucket = new ArrayList<>();

        if (LocketSettings.isWidgetRefreshPatchApplied()) {
            widgetRefreshRow = registerAction(card, bucket, CATEGORY_WIDGET,
                    android.R.drawable.ic_menu_recent_history,
                    "Widget refresh interval",
                    () -> widgetRefreshDescription(LocketSettings.getWidgetRefreshMinutes()),
                    "Restart", SettingsRows.BADGE_RESTART,
                    () -> LocketSettings.getWidgetRefreshMinutes()
                            != LocketSettings.DEFAULT_WIDGET_REFRESH_MINUTES,
                    this::showWidgetRefreshDialog);
        }
        if (LocketSettings.isCustomWidgetPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_WIDGET,
                    android.R.drawable.ic_menu_view,
                    "Hide captions",
                    "Hides caption text overlays on the home screen widget.",
                    "Live", SettingsRows.BADGE_LIVE,
                    LocketSettings::isWidgetHideCaptions, true, false,
                    enabled -> {
                        LocketSettings.setWidgetHideCaptions(activity, enabled);
                        notifyWidgetChanged();
                    });
            registerSwitch(card, bucket, CATEGORY_WIDGET,
                    android.R.drawable.ic_menu_view,
                    "Hide sender avatar",
                    "Hides the sender profile avatar on the home screen widget.",
                    "Live", SettingsRows.BADGE_LIVE,
                    LocketSettings::isWidgetHideSenderAvatar, false, false,
                    enabled -> {
                        LocketSettings.setWidgetHideSenderAvatar(activity, enabled);
                        notifyWidgetChanged();
                    });
            registerSwitch(card, bucket, CATEGORY_WIDGET,
                    android.R.drawable.ic_menu_view,
                    "Hide badges & streak",
                    "Hides badge and streak overlays on the home screen widget.",
                    "Live", SettingsRows.BADGE_LIVE,
                    LocketSettings::isWidgetHideBadges, true, false,
                    enabled -> {
                        LocketSettings.setWidgetHideBadges(activity, enabled);
                        notifyWidgetChanged();
                    });
            registerSwitch(card, bucket, CATEGORY_WIDGET,
                    android.R.drawable.ic_menu_view,
                    "Hide widget frame",
                    "Hides decorative frames on the home screen widget.",
                    "Live", SettingsRows.BADGE_LIVE,
                    LocketSettings::isWidgetHideFrame, false, false,
                    enabled -> {
                        LocketSettings.setWidgetHideFrame(activity, enabled);
                        notifyWidgetChanged();
                    });
            registerSwitch(card, bucket, CATEGORY_WIDGET,
                    android.R.drawable.ic_lock_lock,
                    "Widget privacy blur",
                    "Blurs widget photos on the home screen until opened.",
                    "Live", SettingsRows.BADGE_LIVE,
                    LocketSettings::isWidgetPrivacyBlur, false, false,
                    enabled -> {
                        LocketSettings.setWidgetPrivacyBlur(activity, enabled);
                        SettingsRows.setRowEnabled(widgetBlurStrengthRow, enabled);
                        notifyWidgetChanged();
                    });
            widgetBlurStrengthRow = registerAction(card, bucket, CATEGORY_WIDGET,
                    android.R.drawable.ic_menu_preferences,
                    "Blur strength",
                    () -> widgetBlurStrengthDescription(LocketSettings.getWidgetBlurStrength()),
                    "Live", SettingsRows.BADGE_LIVE,
                    () -> LocketSettings.getWidgetBlurStrength()
                            != LocketSettings.DEFAULT_WIDGET_BLUR_STRENGTH,
                    this::showWidgetBlurStrengthDialog);
            SettingsRows.setRowEnabled(widgetBlurStrengthRow, LocketSettings.isWidgetPrivacyBlur());
            rowSyncRunnables.add(() -> SettingsRows.setRowEnabled(
                    widgetBlurStrengthRow, LocketSettings.isWidgetPrivacyBlur()));
        }
        addSection(column, CATEGORY_WIDGET, card, bucket);
    }

    private void addHistorySection(LinearLayout column) {
        if (!hasHistorySection()) {
            return;
        }
        LinearLayout card = rows.card();
        List<RowEntry> bucket = new ArrayList<>();

        if (LocketSettings.isMonthlyRewindPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_HISTORY,
                    android.R.drawable.ic_menu_today,
                    "Monthly Rewind 24/7",
                    "Keeps the monthly recap window open throughout the month. Recap availability still depends on Locket.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isMonthlyRewindEnabled, true, true,
                    enabled -> LocketSettings.setMonthlyRewindEnabled(activity, enabled));
        }
        if (LocketSettings.isCatchUpDeckPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_HISTORY,
                    android.R.drawable.ic_menu_recent_history,
                    "Unlock Catch Up deck",
                    "Shows the Catch Up swipe deck for moments you missed.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isCatchUpDeckEnabled, true, true,
                    enabled -> LocketSettings.setCatchUpDeckEnabled(activity, enabled));
        }
        if (LocketSettings.isHistoryCacheBoostPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_HISTORY,
                    android.R.drawable.ic_menu_recent_history,
                    "Larger History cache & pages",
                    "Fetches 48 moments per History page, caches 12 months of journal, and batches friend lookups.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isHistoryCacheBoostEnabled, true, true,
                    enabled -> LocketSettings.setHistoryCacheBoostEnabled(activity, enabled));
        }
        if (LocketSettings.isAllShareDestinationsPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_HISTORY,
                    android.R.drawable.ic_menu_share,
                    "All History share destinations",
                    "Offers every share destination (WhatsApp, Telegram, Messenger, Line, KakaoTalk, Zalo, Instagram, and more).",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isAllShareDestinationsEnabled, true, true,
                    enabled -> LocketSettings.setAllShareDestinationsEnabled(activity, enabled));
        }
        addSection(column, CATEGORY_HISTORY, card, bucket);
    }

    private void addPrivacySection(LinearLayout column) {
        if (!hasPrivacySection()) {
            return;
        }
        LinearLayout card = rows.card();
        List<RowEntry> bucket = new ArrayList<>();

        if (LocketSettings.isAccountDataExportPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_PRIVACY,
                    android.R.drawable.ic_menu_save,
                    "Account data export",
                    "Shows Account Data Export in Privacy & Data. Server approval may still be required.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isAccountDataExportEnabled, true, true,
                    enabled -> LocketSettings.setAccountDataExportEnabled(activity, enabled));
        }
        if (LocketSettings.isBypassRecaptchaPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_PRIVACY,
                    android.R.drawable.ic_menu_preferences,
                    "Bypass reCAPTCHA gates",
                    "Skips client-side reCAPTCHA on supported account and social actions. Server checks may still apply.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isBypassRecaptchaEnabled, true, true,
                    enabled -> LocketSettings.setBypassRecaptchaEnabled(activity, enabled));
        }
        if (LocketSettings.isGhostChatPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_PRIVACY,
                    android.R.drawable.ic_menu_send,
                    "Ghost mode for chat",
                    "Stops the other person from seeing when you read their messages.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isGhostChatEnabled, false, true,
                    enabled -> LocketSettings.setGhostChatEnabled(activity, enabled));
        }
        if (LocketSettings.isGhostLocketsPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_PRIVACY,
                    android.R.drawable.ic_menu_view,
                    "Ghost mode for Lockets",
                    "Stops the sender from seeing that you viewed their Locket.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isGhostLocketsEnabled, false, true,
                    enabled -> LocketSettings.setGhostLocketsEnabled(activity, enabled));
        }
        if (LocketSettings.isExifScrubberPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_PRIVACY,
                    android.R.drawable.ic_menu_myplaces,
                    "Strip upload metadata",
                    "Removes JPEG metadata and MP4/MOV GPS tags from local upload files while preserving orientation.",
                    "Live", SettingsRows.BADGE_LIVE,
                    LocketSettings::isExifScrubberEnabled, false, false,
                    enabled -> LocketSettings.setExifScrubberEnabled(activity, enabled));
        }
        if (LocketSettings.isStreakSpoofPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_PRIVACY,
                    android.R.drawable.ic_menu_recent_history,
                    "Spoof streak",
                    "Shows a custom streak count instead of the real one for newly fetched streaks.",
                    "Beta", SettingsRows.BADGE_BETA,
                    LocketSettings::isStreakSpoofEnabled, false, false,
                    enabled -> {
                        LocketSettings.setStreakSpoofEnabled(activity, enabled);
                        SettingsRows.setRowEnabled(streakDaysRow, enabled);
                    });
            streakDaysRow = registerAction(card, bucket, CATEGORY_PRIVACY,
                    android.R.drawable.ic_menu_today,
                    "Streak days",
                    this::streakDaysDescription,
                    "Live", SettingsRows.BADGE_LIVE,
                    () -> LocketSettings.getStreakSpoofDays() > 0,
                    this::showStreakDaysDialog);
            SettingsRows.setRowEnabled(streakDaysRow, LocketSettings.isStreakSpoofEnabled());
            rowSyncRunnables.add(() -> SettingsRows.setRowEnabled(
                    streakDaysRow, LocketSettings.isStreakSpoofEnabled()));
        }
        if (LocketSettings.isLocationSpoofPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_PRIVACY,
                    android.R.drawable.ic_menu_compass,
                    "Spoof location",
                    "Reports custom coordinates to weather and location overlays. Applies after restart.",
                    "Beta", SettingsRows.BADGE_BETA,
                    LocketSettings::isLocationSpoofEnabled, false, true,
                    enabled -> {
                        LocketSettings.setLocationSpoofEnabled(activity, enabled);
                        SettingsRows.setRowEnabled(spoofCoordinatesRow, enabled);
                    });
            spoofCoordinatesRow = registerAction(card, bucket, CATEGORY_PRIVACY,
                    android.R.drawable.ic_menu_myplaces,
                    "Spoof coordinates",
                    this::spoofCoordinatesDescription,
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::hasSpoofCoordinates,
                    this::showSpoofCoordinatesDialog);
            SettingsRows.setRowEnabled(spoofCoordinatesRow,
                    LocketSettings.isLocationSpoofEnabled());
            rowSyncRunnables.add(() -> SettingsRows.setRowEnabled(
                    spoofCoordinatesRow, LocketSettings.isLocationSpoofEnabled()));
        }
        if (LocketSettings.isTimeSpoofPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_PRIVACY,
                    android.R.drawable.ic_menu_recent_history,
                    "Spoof time",
                    "Freezes the app clock at a custom date and time for overlays. Applies after restart; may affect cache timing.",
                    "Beta", SettingsRows.BADGE_BETA,
                    LocketSettings::isTimeSpoofEnabled, false, true,
                    enabled -> {
                        LocketSettings.setTimeSpoofEnabled(activity, enabled);
                        SettingsRows.setRowEnabled(spoofTimeRow, enabled);
                    });
            spoofTimeRow = registerAction(card, bucket, CATEGORY_PRIVACY,
                    android.R.drawable.ic_menu_today,
                    "Spoofed time",
                    () -> spoofTimeDisplayDescription(LocketSettings.getTimeSpoofMillis()),
                    "Restart", SettingsRows.BADGE_RESTART,
                    () -> LocketSettings.getTimeSpoofMillis() > 0,
                    this::showTimeSpoofDialog);
            SettingsRows.setRowEnabled(spoofTimeRow, LocketSettings.isTimeSpoofEnabled());
            rowSyncRunnables.add(() -> SettingsRows.setRowEnabled(
                    spoofTimeRow, LocketSettings.isTimeSpoofEnabled()));
        }
        if (LocketSettings.isHideAccountDetailsPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_PRIVACY,
                    android.R.drawable.ic_lock_lock,
                    "Hide email & phone in settings",
                    "Covers your email address and phone number on the settings screen. Best effort; applies immediately.",
                    "Beta", SettingsRows.BADGE_BETA,
                    LocketSettings::isHideAccountDetailsEnabled, false, false,
                    enabled -> {
                        LocketSettings.setHideAccountDetailsEnabled(activity, enabled);
                        LocketAccountPrivacy.invalidate(activity);
                    });
        }
        if (LocketSettings.isScreenshotPrivacyPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_PRIVACY,
                    android.R.drawable.ic_menu_camera,
                    "Screenshot privacy",
                    "Allows screenshots and screen recording.",
                    "Live", SettingsRows.BADGE_LIVE,
                    LocketSettings::isScreenshotPrivacyEnabled, true, false,
                    enabled -> {
                        LocketSettings.setScreenshotPrivacyEnabled(activity, enabled);
                        LocketScreenshotPrivacy.apply(activity);
                    });
        }
        if (LocketSettings.isHistoryAdsPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_PRIVACY,
                    android.R.drawable.ic_menu_view,
                    "Disable History ads",
                    "Hides sponsored cards in History. Turn off to allow ads.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    () -> LocketSettings.isHistoryAdsDisabled(activity), true, true,
                    disabled -> LocketSettings.setHistoryAdsDisabled(activity, disabled));
        }
        if (LocketSettings.isTelemetryPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_PRIVACY,
                    android.R.drawable.ic_lock_silent_mode,
                    "Disable telemetry",
                    "Stops Firebase, Sentry, AppsFlyer, and Amplitude analytics. Firebase follows this switch immediately.",
                    "Live", SettingsRows.BADGE_LIVE,
                    () -> LocketSettings.isTelemetryDisabled(activity), true, false,
                    disabled -> {
                        LocketSettings.setTelemetryDisabled(activity, disabled);
                        LocketTelemetry.apply(activity);
                    });
        }
        if (LocketSettings.isHideFromRecentsPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_PRIVACY,
                    android.R.drawable.ic_lock_lock,
                    "Hide Locket in recents",
                    "Blanks Locket's card in the recents screen on Android 14+.",
                    "Live", SettingsRows.BADGE_LIVE,
                    LocketSettings::isHideFromRecentsEnabled, false, false,
                    enabled -> {
                        LocketSettings.setHideFromRecentsEnabled(activity, enabled);
                        LocketHideFromRecents.apply(activity);
                    });
        }
        if (LocketSettings.isStreakSilencerPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_PRIVACY,
                    android.R.drawable.ic_lock_silent_mode,
                    "Streak & nudge silencer",
                    "Silences daily streak reminder nudges.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isStreakSilencerEnabled, false, true,
                    enabled -> LocketSettings.setStreakSilencerEnabled(activity, enabled));
        }
        if (LocketSettings.isPrivacyChoicesPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_PRIVACY,
                    android.R.drawable.ic_menu_preferences,
                    "Privacy Choices setting",
                    "Shows the Privacy Choices row in Locket settings.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isPrivacyChoicesEnabled, true, true,
                    enabled -> LocketSettings.setPrivacyChoicesEnabled(activity, enabled));
        }
        if (LocketSettings.isUploadFailureNotificationsPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_PRIVACY,
                    android.R.drawable.ic_menu_send,
                    "Upload failure notifications",
                    "Notifies you when a moment upload fails.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isUploadFailureNotificationsEnabled, true, true,
                    enabled -> LocketSettings.setUploadFailureNotificationsEnabled(
                            activity, enabled));
        }
        if (LocketSettings.isDailyReminderSilencerPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_PRIVACY,
                    android.R.drawable.ic_lock_silent_mode,
                    "Disable daily reminders",
                    "Stops Locket's scheduled daily reminder notifications.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isDailyReminderSilencerEnabled, true, true,
                    enabled -> LocketSettings.setDailyReminderSilencerEnabled(activity, enabled));
        }
        if (LocketSettings.isStoreReviewSilencerPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_PRIVACY,
                    android.R.drawable.ic_lock_silent_mode,
                    "Disable store review prompts",
                    "Stops Locket asking you to review it on the Play Store.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isStoreReviewSilencerEnabled, true, true,
                    enabled -> LocketSettings.setStoreReviewSilencerEnabled(activity, enabled));
        }
        if (LocketSettings.isHideReferralPopupsPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_PRIVACY,
                    android.R.drawable.ic_menu_view,
                    "Hide rewarded referral popups",
                    "Stops rewarded-referral popups from appearing.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isHideReferralPopupsEnabled, true, true,
                    enabled -> LocketSettings.setHideReferralPopupsEnabled(activity, enabled));
        }
        if (LocketSettings.isBiometricLockPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_PRIVACY,
                    android.R.drawable.ic_lock_lock,
                    "App biometric lock",
                    "Asks for fingerprint, face, or device PIN after the timeout in the background.",
                    "Live", SettingsRows.BADGE_LIVE,
                    LocketSettings::isBiometricLockEnabled, false, false,
                    enabled -> {
                        LocketSettings.setBiometricLockEnabled(activity, enabled);
                        SettingsRows.setRowEnabled(biometricTimeoutRow, enabled);
                    });
            biometricTimeoutRow = registerAction(card, bucket, CATEGORY_PRIVACY,
                    android.R.drawable.ic_lock_idle_alarm,
                    "Lock timeout",
                    () -> biometricTimeoutDescription(LocketSettings.getBiometricTimeoutSec()),
                    "Live", SettingsRows.BADGE_LIVE,
                    () -> LocketSettings.getBiometricTimeoutSec() != 60,
                    this::showBiometricTimeoutDialog);
            SettingsRows.setRowEnabled(biometricTimeoutRow,
                    LocketSettings.isBiometricLockEnabled());
            rowSyncRunnables.add(() -> SettingsRows.setRowEnabled(
                    biometricTimeoutRow, LocketSettings.isBiometricLockEnabled()));
        }
        if (LocketSettings.isNotificationShieldPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_PRIVACY,
                    android.R.drawable.ic_lock_silent_mode,
                    "Notification privacy shield",
                    "Silences push notifications (no sender or message previews) while on; widget updates pause too.",
                    "Live", SettingsRows.BADGE_LIVE,
                    LocketSettings::isNotificationShieldEnabled, false, false,
                    enabled -> LocketSettings.setNotificationShieldEnabled(activity, enabled));
        }
        addSection(column, CATEGORY_PRIVACY, card, bucket);
    }

    private void addDebugSection(LinearLayout column) {
        LinearLayout card = rows.card();
        List<RowEntry> bucket = new ArrayList<>();

        if (LocketSettings.isUploadDebugPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_DEBUG,
                    android.R.drawable.ic_menu_info_details,
                    "Upload size debug",
                    "Shows the size of the file being uploaded as a toast and in logcat.",
                    "Live", SettingsRows.BADGE_LIVE,
                    LocketSettings::isUploadDebugEnabled, false, false,
                    enabled -> LocketSettings.setUploadDebugEnabled(activity, enabled));
            registerInfo(card, bucket, CATEGORY_DEBUG,
                    android.R.drawable.ic_menu_save,
                    "Last upload",
                    LocketUploadDebug.getLastUpload());
        }
        String lastExit = LocketLogger.getLastExitSummary();
        if (lastExit != null) {
            registerAction(card, bucket, CATEGORY_DEBUG,
                    android.R.drawable.stat_notify_error,
                    "Last exit",
                    () -> lastExit,
                    null, SettingsRows.BADGE_NEUTRAL,
                    null,
                    () -> LocketToolsDialogs.showLogs(activity, style));
        }
        if (LocketSettings.isRemoteConfigExplorerPatchApplied()) {
            Map<String, String> snapshot = LocketSettings.getLastSnapshot();
            String snapshotDesc = snapshot == null
                    ? "No snapshot captured yet"
                    : snapshot.size() + " feature-config keys from the last snapshot";
            registerAction(card, bucket, CATEGORY_DEBUG,
                    android.R.drawable.ic_menu_info_details,
                    "Remote Config",
                    () -> snapshotDesc,
                    null, SettingsRows.BADGE_NEUTRAL,
                    null,
                    () -> LocketConfigEditorDialog.showRemoteConfig(activity, style));
        }
        if (LocketSettings.isConfigEditorPatchApplied()) {
            registerSwitch(card, bucket, CATEGORY_DEBUG,
                    android.R.drawable.ic_menu_preferences,
                    "Config overrides",
                    "Applies your edited feature-config values on top of everything else.",
                    "Restart", SettingsRows.BADGE_RESTART,
                    LocketSettings::isConfigOverridesEnabled, true, true,
                    enabled -> {
                        LocketSettings.setConfigOverridesEnabled(activity, enabled);
                        SettingsRows.setRowEnabled(editHiddenConfigRow, enabled);
                    });
            editHiddenConfigRow = registerAction(card, bucket, CATEGORY_DEBUG,
                    android.R.drawable.ic_menu_edit,
                    "Edit hidden config",
                    () -> formatOverridesDescription(LocketSettings.getConfigOverrides().size()),
                    "Restart", SettingsRows.BADGE_RESTART,
                    () -> !LocketSettings.getConfigOverrides().isEmpty(),
                    () -> LocketConfigEditorDialog.showEditor(
                            activity, style, this::onConfigOverridesChanged));
            SettingsRows.setRowEnabled(editHiddenConfigRow,
                    LocketSettings.isConfigOverridesEnabled());
            rowSyncRunnables.add(() -> SettingsRows.setRowEnabled(
                    editHiddenConfigRow, LocketSettings.isConfigOverridesEnabled()));
        }
        registerAction(card, bucket, CATEGORY_DEBUG,
                android.R.drawable.ic_menu_sort_by_size,
                "View logs",
                () -> "Saved extension messages plus recent native logcat.",
                null, SettingsRows.BADGE_NEUTRAL,
                null,
                () -> LocketToolsDialogs.showLogs(activity, style));
        registerAction(card, bucket, CATEGORY_DEBUG,
                android.R.drawable.ic_menu_share,
                "Export logs",
                () -> "Saves a report with native logcat and opens the share sheet.",
                null, SettingsRows.BADGE_NEUTRAL,
                null,
                () -> LocketLogger.exportReport(activity));

        addSection(column, CATEGORY_DEBUG, card, bucket);
    }

    private void addAboutSection(LinearLayout column) {
        LinearLayout card = rows.card();
        List<RowEntry> bucket = new ArrayList<>();

        registerInfo(card, bucket, CATEGORY_ABOUT,
                android.R.drawable.ic_menu_info_details,
                "App version", appVersion());
        registerInfo(card, bucket, CATEGORY_ABOUT,
                android.R.drawable.ic_menu_agenda,
                "Patch bundle", BUNDLE_NAME + " " + bundleVersion());
        registerAction(card, bucket, CATEGORY_ABOUT,
                android.R.drawable.ic_menu_share,
                "Donate",
                () -> "Supports development via Ko-fi. Opens in your browser.",
                null, SettingsRows.BADGE_NEUTRAL,
                null,
                () -> openExternalUrl(DONATION_URL));
        registerAction(card, bucket, CATEGORY_ABOUT,
                android.R.drawable.ic_menu_agenda,
                "Owner",
                () -> "toidicakhia \u2014 official repository. Opens in your browser.",
                null, SettingsRows.BADGE_NEUTRAL,
                null,
                () -> openExternalUrl("https://github.com/toidicakhia/morphe-app-patches"));
        registerAction(card, bucket, CATEGORY_ABOUT,
                android.R.drawable.ic_menu_manage,
                "Collaborator / Maintainer",
                () -> "dinokhoa. Opens in your browser.",
                null, SettingsRows.BADGE_NEUTRAL,
                null,
                () -> openExternalUrl("https://github.com/n0td1n0kh0a"));
        registerAction(card, bucket, CATEGORY_ABOUT,
                android.R.drawable.ic_menu_edit,
                "Patches",
                () -> "Adapted from Akira (RyuuseiAkira/locket-patches). Opens in your browser.",
                null, SettingsRows.BADGE_NEUTRAL,
                null,
                () -> openExternalUrl("https://github.com/RyuuseiAkira/locket-patches"));
        registerInfo(card, bucket, CATEGORY_ABOUT,
                android.R.drawable.ic_menu_info_details,
                "Disclaimer",
                "If you paid for this build, or got it from anywhere other than the "
                        + "owner's official repository above, you are using a fake or "
                        + "replica version. Only download from the official source.");

        addSection(column, CATEGORY_ABOUT, card, bucket);
    }

    // ------------------------------------------------------------------
    // Surgical Row Sync & Sub-Dialog Callbacks
    // ------------------------------------------------------------------

    private void onConfigOverridesChanged() {
        rows.setDescription(editHiddenConfigRow,
                formatOverridesDescription(LocketSettings.getConfigOverrides().size()));
        markRestartPending();
    }

    private void updateSavedDraftsSubtitle() {
        rows.setDescription(savedDraftsRow, savedDraftsDescription());
        LocketDraftOverlay.refresh(activity);
    }

    private void showSavedDraftsDialog() {
        LocketDraftDialog.show(activity, this::updateSavedDraftsSubtitle);
    }

    private void showCustomCaptionsStudioDialog() {
        LocketCustomCaptionsDialog.show(activity, this::onCustomCaptionsChanged);
    }

    private void onCustomCaptionsChanged() {
        if (customCaptionsSwitchRow != null) {
            SettingsRows.setSwitchChecked(
                    customCaptionsSwitchRow, LocketSettings.isCustomCaptionsStudioEnabled());
        }
        if (customCaptionsStudioRow != null) {
            rows.setDescription(customCaptionsStudioRow, customCaptionsStudioDescription());
        }
        markRestartPending();
    }

    private void refreshFilmTintOverlay() {
        if (!LocketUiKit.isActivityAlive(activity)) {
            return;
        }
        Window activityWindow = activity.getWindow();
        View decor = activityWindow != null ? activityWindow.getDecorView() : null;
        View tint = decor != null ? decor.findViewWithTag(LocketFilmStyle.TINT_TAG) : null;
        if (tint != null) {
            tint.invalidate();
        } else if (LocketSettings.isCameraFilmStylePatchApplied()) {
            LocketFilmStyle.applyPreviewTint(activity);
        }
    }

    private void notifyWidgetChanged() {
        LocketSettings.flush(activity);
        LocketCustomWidget.requestWidgetRefresh(activity);
    }

    // ------------------------------------------------------------------
    // 7 Unified Dark Single-Choice Pickers (P1-S2, SYS-1)
    // ------------------------------------------------------------------

    private void showGoldColorDialog() {
        String current = LocketSettings.getGoldColor();
        int selectedIndex = 0;
        for (int i = 0; i < GOLD_COLOR_VALUES.length; i++) {
            if (GOLD_COLOR_VALUES[i].equalsIgnoreCase(current)) {
                selectedIndex = i;
                break;
            }
        }
        int swatchSize = style.dp(20);
        int swatchStroke = style.dp(1);
        int swatchGap = style.dp(12);

        Dialog picker = LocketUiKit.showSingleChoiceDialog(
                activity,
                "Gold color",
                "Applies to Gold highlights after restart.",
                GOLD_COLOR_LABELS,
                selectedIndex,
                (index, row, labelView) -> {
                    View swatch = new View(activity);
                    GradientDrawable circle = new GradientDrawable();
                    circle.setShape(GradientDrawable.OVAL);
                    circle.setColor(Color.parseColor(GOLD_COLOR_VALUES[index]));
                    circle.setStroke(swatchStroke, LocketUiKit.COLOR_STROKE);
                    swatch.setBackground(circle);
                    swatch.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                    LinearLayout.LayoutParams lp =
                            new LinearLayout.LayoutParams(swatchSize, swatchSize);
                    lp.setMarginEnd(swatchGap);
                    row.addView(swatch, 0, lp);
                },
                which -> {
                    LocketSettings.setGoldColor(activity, GOLD_COLOR_VALUES[which]);
                    LocketSettings.flush(activity);
                    rows.setDescription(goldColorRow,
                            goldColorDescription(GOLD_COLOR_VALUES[which]));
                    markRestartPending();
                    Toast.makeText(activity, "Gold color applies after restart",
                            Toast.LENGTH_SHORT).show();
                }
        );
        trackChildDialog(picker);
    }

    private void showFontDialog() {
        String current = LocketSettings.getCustomFont();
        int selectedIndex = 0;
        for (int i = 0; i < FONT_FAMILIES.length; i++) {
            if (FONT_FAMILIES[i].equals(current)) {
                selectedIndex = i;
                break;
            }
        }
        Dialog picker = LocketUiKit.showSingleChoiceDialog(
                activity,
                "Font",
                "Preview each typeface below. Applies after restart.",
                FONT_LABELS,
                selectedIndex,
                (index, row, labelView) -> {
                    String family = FONT_FAMILIES[index];
                    if (family.isEmpty()) {
                        labelView.setTypeface(LocketFonts.brandRegular(activity));
                    } else {
                        try {
                            labelView.setTypeface(Typeface.create(family, Typeface.NORMAL));
                        } catch (RuntimeException ignored) {
                        }
                    }
                },
                which -> {
                    LocketSettings.setCustomFont(activity, FONT_FAMILIES[which]);
                    LocketSettings.flush(activity);
                    rows.setDescription(fontRow, fontDescription(FONT_FAMILIES[which]));
                    markRestartPending();
                    Toast.makeText(activity, "Font applies after restart",
                            Toast.LENGTH_SHORT).show();
                }
        );
        trackChildDialog(picker);
    }

    private void showDefaultReactionDialog() {
        String current = LocketSettings.getDefaultReaction();
        int selectedIndex = 0;
        if (current != null && !current.isEmpty()) {
            for (int i = 1; i < DEFAULT_REACTION_VALUES.length; i++) {
                if (DEFAULT_REACTION_VALUES[i].equals(current)) {
                    selectedIndex = i;
                    break;
                }
            }
        }
        Dialog picker = LocketUiKit.showSingleChoiceDialog(
                activity,
                "Default reaction",
                "Choose a default emoji or restore Locket's order.",
                DEFAULT_REACTION_LABELS,
                selectedIndex,
                null,
                which -> {
                    LocketSettings.setDefaultReaction(activity, DEFAULT_REACTION_VALUES[which]);
                    LocketSettings.flush(activity);
                    rows.setDescription(defaultReactionRow, defaultReactionDescription());
                    markRestartPending();
                    Toast.makeText(activity, "Reaction applies after restart",
                            Toast.LENGTH_SHORT).show();
                }
        );
        trackChildDialog(picker);
    }

    private void showCameraFilmStyleDialog() {
        LocketFilmStyle.Preset[] presets = LocketFilmStyle.presets();
        String current = LocketSettings.getCameraFilmStyle();
        String[] labels = new String[presets.length];
        int selectedIndex = 0;
        for (int i = 0; i < presets.length; i++) {
            labels[i] = presets[i].label;
            if (presets[i].id.equals(current)) {
                selectedIndex = i;
            }
        }
        Dialog picker = LocketUiKit.showSingleChoiceDialog(
                activity,
                "Camera film style",
                "Updates live preview and applies to new captures.",
                labels,
                selectedIndex,
                null,
                which -> {
                    LocketSettings.setCameraFilmStyle(activity, presets[which].id);
                    LocketSettings.flush(activity);
                    rows.setDescription(cameraFilmStyleRow,
                            LocketFilmStyle.labelFor(presets[which].id));
                    refreshFilmTintOverlay();
                    Toast.makeText(activity, "Film style applies to new captures",
                            Toast.LENGTH_SHORT).show();
                }
        );
        trackChildDialog(picker);
    }

    private void showVideoSizeDialog() {
        int current = LocketSettings.getVideoSizePx();
        int selectedIndex = 0;
        for (int i = 0; i < VIDEO_SIZE_VALUES.length; i++) {
            if (VIDEO_SIZE_VALUES[i] == current) {
                selectedIndex = i;
                break;
            }
        }
        Dialog picker = LocketUiKit.showSingleChoiceDialog(
                activity,
                "Video size",
                "Applies to the next video.",
                VIDEO_SIZE_LABELS,
                selectedIndex,
                null,
                which -> {
                    LocketSettings.setVideoSizePx(activity, VIDEO_SIZE_VALUES[which]);
                    LocketSettings.flush(activity);
                    rows.setDescription(videoSizeRow,
                            videoSizeDescription(VIDEO_SIZE_VALUES[which]));
                    Toast.makeText(activity, "Video size applies to the next video",
                            Toast.LENGTH_SHORT).show();
                }
        );
        trackChildDialog(picker);
    }

    private void showWidgetBlurStrengthDialog() {
        int current = LocketSettings.getWidgetBlurStrength();
        int selectedIndex = current <= 55 ? 0 : (current <= 82 ? 1 : 2);
        Dialog picker = LocketUiKit.showSingleChoiceDialog(
                activity,
                "Blur strength",
                "Controls privacy blur intensity on the home screen widget.",
                BLUR_STRENGTH_LABELS,
                selectedIndex,
                null,
                which -> {
                    int strength = BLUR_STRENGTH_VALUES[which];
                    LocketSettings.setWidgetBlurStrength(activity, strength);
                    notifyWidgetChanged();
                    rows.setDescription(widgetBlurStrengthRow,
                            widgetBlurStrengthDescription(strength));
                }
        );
        trackChildDialog(picker);
    }

    private void showBiometricTimeoutDialog() {
        int current = LocketSettings.getBiometricTimeoutSec();
        int selectedIndex = 2; // 1 minute default
        for (int i = 0; i < BIOMETRIC_TIMEOUT_VALUES.length; i++) {
            if (BIOMETRIC_TIMEOUT_VALUES[i] == current) {
                selectedIndex = i;
                break;
            }
        }
        Dialog picker = LocketUiKit.showSingleChoiceDialog(
                activity,
                "Lock timeout",
                "Time in the background before locking Locket again.",
                BIOMETRIC_TIMEOUT_LABELS,
                selectedIndex,
                null,
                which -> {
                    int seconds = BIOMETRIC_TIMEOUT_VALUES[which];
                    LocketSettings.setBiometricTimeoutSec(activity, seconds);
                    LocketSettings.flush(activity);
                    rows.setDescription(biometricTimeoutRow,
                            biometricTimeoutDescription(seconds));
                    Toast.makeText(activity, "Lock timeout updated",
                            Toast.LENGTH_SHORT).show();
                }
        );
        trackChildDialog(picker);
    }

    // ------------------------------------------------------------------
    // 5 Validated Input / Date-Time Picker Dialogs (P0-2, SYS-1)
    // ------------------------------------------------------------------

    private void showStreakDaysDialog() {
        String initial = LocketSettings.getStreakSpoofDays() > 0
                ? String.valueOf(LocketSettings.getStreakSpoofDays()) : "";
        Dialog dialog = LocketUiKit.showTextInputDialog(
                activity,
                "Spoofed streak days",
                "Enter a whole number from 0 to 36500. Leave empty or enter 0 to show your real streak.",
                initial,
                "0 = real streak",
                InputType.TYPE_CLASS_NUMBER,
                LocketExtraDialog::validateStreakDaysInput,
                validInput -> {
                    int days = parseStreakDays(validInput);
                    LocketSettings.setStreakSpoofDays(activity, days);
                    LocketSettings.flush(activity);
                    rows.setDescription(streakDaysRow, streakDaysDescription());
                }
        );
        trackChildDialog(dialog);
    }

    private void showSpoofCoordinatesDialog() {
        String initial = LocketSettings.hasSpoofCoordinates()
                ? formatCoordinates(LocketSettings.getSpoofLatitude(),
                        LocketSettings.getSpoofLongitude())
                : "";
        Dialog dialog = LocketUiKit.showTextInputDialog(
                activity,
                "Spoof coordinates",
                "Enter latitude, longitude (for example: 35.6762, 139.6503). Leave empty to use your real location.",
                initial,
                "35.6762, 139.6503",
                InputType.TYPE_CLASS_TEXT,
                LocketExtraDialog::validateSpoofCoordinatesInput,
                validInput -> {
                    double[] coords = parseSpoofCoordinates(validInput);
                    if (coords == null) {
                        LocketSettings.setSpoofCoordinates(activity, Double.NaN, Double.NaN);
                    } else {
                        LocketSettings.setSpoofCoordinates(activity, coords[0], coords[1]);
                    }
                    LocketSettings.flush(activity);
                    rows.setDescription(spoofCoordinatesRow, spoofCoordinatesDescription());
                    markRestartPending();
                }
        );
        trackChildDialog(dialog);
    }

    private void showTimeSpoofDialog() {
        if (!LocketUiKit.isActivityAlive(activity)) {
            return;
        }
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPaddingRelative(style.dp(20), style.dp(22), style.dp(20), style.dp(16));

        TextView title = style.text("Spoofed time", 20f,
                LocketUiKit.COLOR_TEXT_PRIMARY, LocketFonts.brandBold(activity));
        LocketUiKit.setHeadingRole(title);
        body.addView(title);

        TextView subtitle = style.text(
                "Pick a date & time or type yyyy-MM-dd HH:mm (device timezone). "
                        + "Leave empty or tap Clear to use real time.",
                14f, LocketUiKit.COLOR_TEXT_SECONDARY, LocketFonts.brandRegular(activity));
        subtitle.setLineSpacing(0f, 1.25f);
        subtitle.setPaddingRelative(0, style.dp(8), 0, 0);
        body.addView(subtitle);

        int inputRadius = style.dp(12);
        int strokePx = style.dp(1);
        GradientDrawable normalBg = LocketUiKit.roundedRect(
                LocketUiKit.COLOR_CARD_ELEVATED, inputRadius, strokePx, LocketUiKit.COLOR_STROKE);
        GradientDrawable errorBg = LocketUiKit.roundedRect(
                LocketUiKit.COLOR_CARD_ELEVATED, inputRadius, strokePx, LocketUiKit.COLOR_DANGER);

        EditText input = new EditText(activity);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setSingleLine(true);
        input.setHint("2026-12-25 09:30");
        long currentMillis = LocketSettings.getTimeSpoofMillis();
        if (currentMillis > 0) {
            String formatted = formatTimeSpoofInput(currentMillis);
            input.setText(formatted);
            input.setSelection(formatted.length());
        }
        input.setTextColor(LocketUiKit.COLOR_TEXT_PRIMARY);
        input.setHintTextColor(LocketUiKit.COLOR_TEXT_SECONDARY);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        input.setTypeface(LocketFonts.brandRegular(activity));
        input.setMinimumHeight(style.dp(LocketUiKit.TOUCH_TARGET_DP));
        input.setPaddingRelative(style.dp(14), style.dp(12), style.dp(14), style.dp(12));
        input.setBackground(normalBg);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        input.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        LinearLayout.LayoutParams inputLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inputLp.topMargin = style.dp(14);
        body.addView(input, inputLp);

        TextView errorView = style.text("", 13f,
                LocketUiKit.COLOR_DANGER, LocketFonts.brandRegular(activity));
        errorView.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        errorView.setVisibility(View.GONE);
        LinearLayout.LayoutParams errLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        errLp.topMargin = style.dp(6);
        body.addView(errorView, errLp);

        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (errorView.getVisibility() == View.VISIBLE) {
                    errorView.setVisibility(View.GONE);
                    errorView.setText("");
                    input.setBackground(normalBg);
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        TextView pickDateTimeBtn = LocketUiKit.buildModalButton(
                activity, "Pick date & time", LocketUiKit.BUTTON_OUTLINED,
                () -> launchDateTimePickers(input));
        LinearLayout.LayoutParams pickLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pickLp.topMargin = style.dp(12);
        body.addView(pickDateTimeBtn, pickLp);

        final Dialog[] dialogRef = new Dialog[1];
        Runnable submit = () -> {
            String text = input.getText() != null ? input.getText().toString() : "";
            String error = validateTimeSpoofInput(text);
            if (error != null) {
                errorView.setText(error);
                errorView.setVisibility(View.VISIBLE);
                input.setBackground(errorBg);
                return;
            }
            long parsedMillis = parseTimeSpoofMillis(text);
            LocketSettings.setTimeSpoofMillis(activity, parsedMillis);
            LocketSettings.flush(activity);
            rows.setDescription(spoofTimeRow, spoofTimeDisplayDescription(parsedMillis));
            markRestartPending();
            if (dialogRef[0] != null) {
                dialogRef[0].dismiss();
            }
        };

        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_UP)) {
                submit.run();
                return true;
            }
            return false;
        });

        LinearLayout actions = new LinearLayout(activity);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams actionsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actionsLp.topMargin = style.dp(18);

        TextView clearBtn = LocketUiKit.buildModalButton(
                activity, "Clear", LocketUiKit.BUTTON_TEXT_SECONDARY, () -> {
                    LocketSettings.setTimeSpoofMillis(activity, 0L);
                    LocketSettings.flush(activity);
                    rows.setDescription(spoofTimeRow, spoofTimeDisplayDescription(0L));
                    markRestartPending();
                    if (dialogRef[0] != null) {
                        dialogRef[0].dismiss();
                    }
                });
        TextView cancelBtn = LocketUiKit.buildModalButton(
                activity, "Cancel", LocketUiKit.BUTTON_TEXT_SECONDARY, () -> {
                    if (dialogRef[0] != null) {
                        dialogRef[0].dismiss();
                    }
                });
        TextView saveBtn = LocketUiKit.buildModalButton(
                activity, "Save", LocketUiKit.BUTTON_PRIMARY, submit);

        int gap = style.dp(LocketUiKit.BUTTON_GAP_DP);
        actions.addView(clearBtn);
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cancelLp.setMarginStart(gap);
        actions.addView(cancelBtn, cancelLp);
        LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        saveLp.setMarginStart(gap);
        actions.addView(saveBtn, saveLp);

        body.addView(actions, actionsLp);

        Dialog dialog = LocketUiKit.createDarkDialog(activity, body, true);
        dialogRef[0] = dialog;
        if (LocketUiKit.showIfAlive(activity, dialog)) {
            trackChildDialog(dialog);
        }
    }

    private void launchDateTimePickers(EditText targetInput) {
        if (!LocketUiKit.isActivityAlive(activity)) {
            return;
        }
        Calendar cal = Calendar.getInstance();
        String existing = targetInput.getText() != null ? targetInput.getText().toString() : "";
        if (validateTimeSpoofInput(existing) == null && !existing.trim().isEmpty()) {
            long parsed = parseTimeSpoofMillis(existing);
            if (parsed > 0) {
                cal.setTimeInMillis(parsed);
            }
        } else if (LocketSettings.getTimeSpoofMillis() > 0) {
            cal.setTimeInMillis(LocketSettings.getTimeSpoofMillis());
        }

        DatePickerDialog datePicker = new DatePickerDialog(
                activity,
                android.R.style.Theme_DeviceDefault_Dialog_Alert,
                (dateView, year, month, dayOfMonth) -> {
                    if (!LocketUiKit.isActivityAlive(activity)) {
                        return;
                    }
                    TimePickerDialog timePicker = new TimePickerDialog(
                            activity,
                            android.R.style.Theme_DeviceDefault_Dialog_Alert,
                            (timeView, hourOfDay, minute) -> {
                                Calendar chosen = Calendar.getInstance();
                                chosen.set(Calendar.YEAR, year);
                                chosen.set(Calendar.MONTH, month);
                                chosen.set(Calendar.DAY_OF_MONTH, dayOfMonth);
                                chosen.set(Calendar.HOUR_OF_DAY, hourOfDay);
                                chosen.set(Calendar.MINUTE, minute);
                                chosen.set(Calendar.SECOND, 0);
                                chosen.set(Calendar.MILLISECOND, 0);
                                String formatted = formatTimeSpoofInput(chosen.getTimeInMillis());
                                targetInput.setText(formatted);
                                targetInput.setSelection(formatted.length());
                            },
                            cal.get(Calendar.HOUR_OF_DAY),
                            cal.get(Calendar.MINUTE),
                            DateFormat.is24HourFormat(activity)
                    );
                    if (LocketUiKit.showIfAlive(activity, timePicker)) {
                        trackChildDialog(timePicker);
                    }
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        );
        if (LocketUiKit.showIfAlive(activity, datePicker)) {
            trackChildDialog(datePicker);
        }
    }

    private void showZoomTapStopsDialog() {
        Dialog dialog = LocketUiKit.showTextInputDialog(
                activity,
                "Zoom tap stops",
                "Enter up to 8 zoom ratios between 0.1 and 20 separated by spaces "
                        + "(for example: 0.5 1 1.5 2 3 5). Leave empty for defaults.",
                LocketSettings.getZoomTapStopsText(),
                "0.5 1 2 3 5",
                InputType.TYPE_CLASS_TEXT,
                LocketExtraDialog::validateZoomTapStopsInput,
                validInput -> {
                    LocketSettings.setZoomTapStops(
                            activity, normalizeZoomTapStopsInput(validInput));
                    LocketSettings.flush(activity);
                    rows.setDescription(zoomTapStopsRow, zoomTapStopsDescription());
                    Toast.makeText(activity, "Zoom stops updated", Toast.LENGTH_SHORT).show();
                }
        );
        trackChildDialog(dialog);
    }

    private void showCustomQuickReactionsDialog() {
        String initial = String.join(" ", LocketSettings.getCustomQuickReactionsList());
        Dialog dialog = LocketUiKit.showTextInputDialog(
                activity,
                "Custom quick reactions",
                "Enter up to 20 emojis separated by spaces. Leave empty to clear.",
                initial,
                "\uD83D\uDC9B \uD83D\uDD25 \uD83D\uDE02 \uD83D\uDC4D \uD83D\uDC80",
                InputType.TYPE_CLASS_TEXT,
                LocketExtraDialog::validateCustomQuickReactionsInput,
                validInput -> {
                    LocketSettings.setCustomQuickReactions(activity, validInput);
                    LocketSettings.flush(activity);
                    rows.setDescription(reactionEmojisRow, customQuickReactionsDescription());
                    markRestartPending();
                    String msg = validInput.trim().isEmpty()
                            ? "Custom reactions cleared"
                            : "Reactions apply after restart";
                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show();
                }
        );
        trackChildDialog(dialog);
    }

    // ------------------------------------------------------------------
    // 4 Accessible Sliders (P0-6, SYS-1)
    // ------------------------------------------------------------------

    private void showMaxVideoLengthDialog() {
        Dialog dialog = LocketUiKit.showSliderDialog(
                activity,
                "Max recording time",
                LocketSettings.MIN_MAX_VIDEO_LENGTH_SECONDS,
                LocketSettings.MAX_MAX_VIDEO_LENGTH_SECONDS,
                1,
                LocketSettings.getMaxVideoLengthSeconds(),
                "Camera recordings stop at this length. Gallery videos are not limited by this value. "
                        + "Applies to the next video you record.",
                LocketExtraDialog::formatSeconds,
                seconds -> {
                    LocketSettings.setMaxVideoLengthSeconds(activity, seconds);
                    LocketSettings.flush(activity);
                    rows.setDescription(maxVideoLengthRow, maxVideoLengthDescription(seconds));
                }
        );
        trackChildDialog(dialog);
    }

    private void showWidgetRefreshDialog() {
        Dialog dialog = LocketUiKit.showSliderDialog(
                activity,
                "Widget refresh interval",
                LocketSettings.MIN_WIDGET_REFRESH_MINUTES,
                LocketSettings.MAX_WIDGET_REFRESH_MINUTES,
                1,
                LocketSettings.getWidgetRefreshMinutes(),
                "How often the widget asks Locket for new Lockets. The alarm is rescheduled on restart.",
                LocketExtraDialog::formatMinutes,
                minutes -> {
                    LocketSettings.setWidgetRefreshMinutes(activity, minutes);
                    LocketSettings.flush(activity);
                    rows.setDescription(widgetRefreshRow, widgetRefreshDescription(minutes));
                    markRestartPending();
                }
        );
        trackChildDialog(dialog);
    }

    private void showPhotoQualityDialog() {
        Dialog dialog = LocketUiKit.showSliderDialog(
                activity,
                "JPEG quality",
                LocketSettings.MIN_PHOTO_QUALITY,
                LocketSettings.MAX_PHOTO_QUALITY,
                1,
                LocketSettings.getPhotoQualityPercent(),
                "Lower quality makes full photos smaller and faster to save. "
                        + "Higher quality keeps more detail. Applies to the next photo.",
                percent -> percent + "%",
                percent -> {
                    LocketSettings.setPhotoQualityPercent(activity, percent);
                    LocketSettings.flush(activity);
                    rows.setDescription(photoQualityRow, photoQualityDescription(percent));
                }
        );
        trackChildDialog(dialog);
    }

    private void showVideoQualityDialog() {
        Dialog dialog = LocketUiKit.showSliderDialog(
                activity,
                "Video quality",
                LocketSettings.MIN_VIDEO_BITRATE_KBPS,
                LocketSettings.MAX_VIDEO_BITRATE_KBPS,
                LocketSettings.VIDEO_BITRATE_STEP_KBPS,
                LocketSettings.getVideoBitrateKbps(),
                LocketSettings.MIN_VIDEO_BITRATE_KBPS + " kbps is about 5.5 MB per 60 seconds "
                        + "with audio; " + LocketSettings.MAX_VIDEO_BITRATE_KBPS
                        + " kbps is about 10 MB. Applies to the next recording.",
                kbps -> kbps + " kbps",
                kbps -> {
                    LocketSettings.setVideoBitrateKbps(activity, kbps);
                    LocketSettings.flush(activity);
                    rows.setDescription(videoQualityRow, videoQualityDescription(kbps));
                }
        );
        trackChildDialog(dialog);
    }

    // ------------------------------------------------------------------
    // Destructive Confirmation Dialogs: Reset & Restart (P1-M4, SYS-5)
    // ------------------------------------------------------------------

    private void confirmReset() {
        Dialog dialog = LocketUiKit.showConfirmDialog(
                activity,
                "Reset settings",
                "Restore all Locket Extra settings to their defaults? Live settings update immediately; "
                        + "restart Locket for all changes to take effect.",
                "Reset",
                "Cancel",
                true,
                this::performResetToDefaults
        );
        trackChildDialog(dialog);
    }

    private void performResetToDefaults() {
        LocketSettings.resetToDefaults(activity);
        LocketSettings.flush(activity);
        reapplyAllLiveHooks();
        for (Runnable sync : rowSyncRunnables) {
            sync.run();
        }
        syncPausedBanner();
        markRestartPending();
        if (!FILTER_ALL.equals(activeCategoryFilter) || !searchQuery.isEmpty()) {
            applyFilter();
        }
        Toast.makeText(activity, "Settings reset to defaults", Toast.LENGTH_SHORT).show();
    }

    private void reapplyAllLiveHooks() {
        if (!LocketUiKit.isActivityAlive(activity)) {
            return;
        }
        try {
            if (LocketSettings.isDisableHapticsPatchApplied()) {
                LocketDisableHaptics.apply(activity);
            }
            if (LocketSettings.isHighRefreshRatePatchApplied()) {
                LocketHighRefreshRate.apply(activity);
            }
            if (LocketSettings.isKeepScreenAwakePatchApplied()) {
                LocketKeepAwake.apply(activity);
            }
            if (LocketSettings.isCameraBrightnessBoostPatchApplied()) {
                LocketBrightnessBoost.apply(activity);
            }
            if (LocketSettings.isCameraGridOverlayPatchApplied()) {
                LocketGridOverlay.apply(activity);
            }
            if (LocketSettings.isFlashlightPatchApplied()) {
                LocketFlashlight.apply(activity);
            }
            if (LocketSettings.isCameraTimerPatchApplied()) {
                LocketTimer.refresh(activity);
            }
            if (LocketSettings.isMomentDraftsPatchApplied()) {
                LocketDraftOverlay.refresh(activity);
            }
            if (LocketSettings.isCameraFilmStylePatchApplied()) {
                refreshFilmTintOverlay();
            }
            if (LocketSettings.isHideAccountDetailsPatchApplied()) {
                LocketAccountPrivacy.invalidate(activity);
            }
            if (LocketSettings.isScreenshotPrivacyPatchApplied()) {
                LocketScreenshotPrivacy.apply(activity);
            }
            if (LocketSettings.isTelemetryPatchApplied()) {
                LocketTelemetry.apply(activity);
            }
            if (LocketSettings.isHideFromRecentsPatchApplied()) {
                LocketHideFromRecents.apply(activity);
            }
            if (LocketSettings.isCustomWidgetPatchApplied()) {
                LocketCustomWidget.requestWidgetRefresh(activity);
            }
        } catch (RuntimeException error) {
            LocketLogger.w("LocketExtraDialog", "Failed to re-apply live hook after reset", error);
        }
    }

    private void confirmRestartLocket() {
        Dialog dialog = LocketUiKit.showConfirmDialog(
                activity,
                "Restart Locket",
                "Locket will close and reopen so your pending changes take effect.",
                "Restart",
                "Cancel",
                true,
                this::performRestartLocket
        );
        trackChildDialog(dialog);
    }

    private void performRestartLocket() {
        if (!LocketSettings.flush(activity)) {
            Toast.makeText(activity, "Couldn't save settings. Try again.", Toast.LENGTH_SHORT)
                    .show();
            return;
        }

        Intent launch = activity.getPackageManager()
                .getLaunchIntentForPackage(activity.getPackageName());
        if (launch == null) {
            Toast.makeText(activity, "Couldn't restart Locket.", Toast.LENGTH_SHORT).show();
            return;
        }

        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        dismiss();
        activity.startActivity(launch);
        activity.finishAffinity();
        Runtime.getRuntime().exit(0);
    }

    // ------------------------------------------------------------------
    // Pure Validation & Formatting Helpers (JVM-Testable)
    // ------------------------------------------------------------------

    /**
     * Validates strict {@code yyyy-MM-dd HH:mm} spoofed time input.
     * Empty input is valid (clears spoofed time).
     */
    public static String validateTimeSpoofInput(String input) {
        String trimmed = input == null ? "" : input.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (!STRICT_DATE_TIME_PATTERN.matcher(trimmed).matches()) {
            return "Use format yyyy-MM-dd HH:mm (for example: 2026-12-25 09:30).";
        }
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        sdf.setLenient(false);
        ParsePosition pos = new ParsePosition(0);
        Date parsed = sdf.parse(trimmed, pos);
        if (parsed == null || pos.getIndex() != trimmed.length()) {
            return "Invalid calendar date or time. Check month, day, and 24-hour clock.";
        }
        if (parsed.getTime() <= 0L) {
            return "Date must be after 1970-01-01 00:00.";
        }
        return null;
    }

    /**
     * Parses a validated spoofed time input into epoch milliseconds ({@code 0L} when empty).
     * Throws {@link IllegalArgumentException} if non-empty input is invalid.
     */
    public static long parseTimeSpoofMillis(String input) {
        String error = validateTimeSpoofInput(input);
        if (error != null) {
            throw new IllegalArgumentException(error);
        }
        String trimmed = input == null ? "" : input.trim();
        if (trimmed.isEmpty()) {
            return 0L;
        }
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        sdf.setLenient(false);
        Date parsed = sdf.parse(trimmed, new ParsePosition(0));
        if (parsed == null) {
            throw new IllegalArgumentException("Invalid date/time");
        }
        return parsed.getTime();
    }

    public static String formatTimeSpoofInput(long millis) {
        if (millis <= 0L) {
            return "";
        }
        return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(millis));
    }

    public static String spoofTimeDisplayDescription(long millis) {
        if (millis <= 0L) {
            return "Not set";
        }
        return java.text.DateFormat.getDateTimeInstance(
                java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT, Locale.getDefault())
                .format(new Date(millis));
    }

    /** Validates spoofed streak days (empty or integer in 0..36500). */
    public static String validateStreakDaysInput(String input) {
        String trimmed = input == null ? "" : input.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (!DIGITS_ONLY_PATTERN.matcher(trimmed).matches()) {
            return "Enter a whole number between 0 and " + MAX_STREAK_DAYS + ".";
        }
        try {
            long value = Long.parseLong(trimmed);
            if (value < 0 || value > MAX_STREAK_DAYS) {
                return "Enter a whole number between 0 and " + MAX_STREAK_DAYS + ".";
            }
            return null;
        } catch (NumberFormatException ignored) {
            return "Enter a whole number between 0 and " + MAX_STREAK_DAYS + ".";
        }
    }

    /** Parses a validated streak days input ({@code 0} when empty). */
    public static int parseStreakDays(String input) {
        String error = validateStreakDaysInput(input);
        if (error != null) {
            throw new IllegalArgumentException(error);
        }
        String trimmed = input == null ? "" : input.trim();
        return trimmed.isEmpty() ? 0 : Integer.parseInt(trimmed);
    }

    /** Validates latitude, longitude coordinates (empty clears to real location). */
    public static String validateSpoofCoordinatesInput(String input) {
        String trimmed = input == null ? "" : input.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.startsWith(",") || trimmed.endsWith(",")) {
            return "Enter latitude and longitude separated by a comma (e.g. 35.6762, 139.6503).";
        }
        String[] parts = trimmed.split("[,\\s]+");
        if (parts.length != 2) {
            return "Enter exactly two numbers: latitude, longitude (e.g. 35.6762, 139.6503).";
        }
        double lat;
        double lon;
        try {
            lat = Double.parseDouble(parts[0]);
            lon = Double.parseDouble(parts[1]);
        } catch (NumberFormatException ignored) {
            return "Coordinates must be valid numbers (e.g. 35.6762, 139.6503).";
        }
        if (Double.isNaN(lat) || Double.isInfinite(lat)
                || Double.isNaN(lon) || Double.isInfinite(lon)) {
            return "Coordinates must be finite numbers.";
        }
        if (lat < -90.0 || lat > 90.0) {
            return "Latitude must be between -90 and 90.";
        }
        if (lon < -180.0 || lon > 180.0) {
            return "Longitude must be between -180 and 180.";
        }
        return null;
    }

    /** Parses validated coordinates ({@code null} when empty, else {@code [lat, lon]}). */
    public static double[] parseSpoofCoordinates(String input) {
        String error = validateSpoofCoordinatesInput(input);
        if (error != null) {
            throw new IllegalArgumentException(error);
        }
        String trimmed = input == null ? "" : input.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        String[] parts = trimmed.split("[,\\s]+");
        return new double[]{Double.parseDouble(parts[0]), Double.parseDouble(parts[1])};
    }

    public static String formatCoordinates(double latitude, double longitude) {
        return String.format(Locale.US, "%.4f, %.4f", latitude, longitude);
    }

    /** Validates space/comma-separated zoom tap stops (empty resets to defaults). */
    public static String validateZoomTapStopsInput(String input) {
        String trimmed = input == null ? "" : input.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        String[] tokens = trimmed.split("[\\s,]+");
        List<Float> stops = new ArrayList<>();
        for (String token : tokens) {
            if (token.isEmpty()) {
                continue;
            }
            String cleaned = (token.endsWith("x") || token.endsWith("X"))
                    ? token.substring(0, token.length() - 1)
                    : token;
            if (cleaned.isEmpty()) {
                return "Each zoom stop must be a number between 0.1 and 20 (e.g. 0.5 1 2 3 5).";
            }
            float value;
            try {
                value = Float.parseFloat(cleaned);
            } catch (NumberFormatException ignored) {
                return "Invalid zoom stop \"" + token
                        + "\". Use numbers between 0.1 and 20 (e.g. 0.5 1 2 3 5).";
            }
            if (Float.isNaN(value) || Float.isInfinite(value) || value < 0.1f || value > 20f) {
                return "Each zoom stop must be between 0.1 and 20.";
            }
            if (!stops.contains(value)) {
                stops.add(value);
                if (stops.size() > MAX_ZOOM_STOPS) {
                    return "Enter at most " + MAX_ZOOM_STOPS + " unique zoom stops.";
                }
            }
        }
        if (stops.isEmpty()) {
            return "Enter zoom ratios separated by spaces (e.g. 0.5 1 2 3 5).";
        }
        return null;
    }

    /** Normalizes validated zoom stops (including uppercase 'X' suffixes) for LocketSettings. */
    public static String normalizeZoomTapStopsInput(String input) {
        if (input == null) {
            return "";
        }
        return input.trim().toLowerCase(Locale.ROOT);
    }

    /** Validates space/comma-separated custom quick reactions (empty clears reactions). */
    public static String validateCustomQuickReactionsInput(String input) {
        String trimmed = input == null ? "" : input.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        String[] tokens = trimmed.split("[\\s,]+");
        List<String> reactions = new ArrayList<>();
        for (String token : tokens) {
            if (token.isEmpty()) {
                continue;
            }
            if (token.length() > MAX_REACTION_TOKEN_LENGTH) {
                return "Each reaction must be " + MAX_REACTION_TOKEN_LENGTH
                        + " characters or fewer.";
            }
            if (!reactions.contains(token)) {
                reactions.add(token);
                if (reactions.size() > MAX_QUICK_REACTIONS) {
                    return "Enter at most " + MAX_QUICK_REACTIONS
                            + " unique reactions separated by spaces.";
                }
            }
        }
        if (reactions.isEmpty()) {
            return "Enter emojis separated by spaces, or leave empty to clear.";
        }
        return null;
    }

    public static String formatSeconds(int seconds) {
        return seconds == 1 ? "1 second" : seconds + " seconds";
    }

    public static String formatMinutes(int minutes) {
        return minutes == 1 ? "1 minute" : minutes + " minutes";
    }

    public static String formatDays(int days) {
        return days == 1 ? "1 day" : days + " days";
    }

    public static String formatOverridesDescription(int count) {
        if (count <= 0) {
            return "No overrides \u2014 stock values";
        }
        return count == 1 ? "1 override active" : count + " overrides active";
    }

    public static String formatSavedDraftsDescription(int count, int maxDrafts) {
        if (count <= 0) {
            return "No saved drafts yet.";
        }
        return count + " of " + maxDrafts + " drafts saved.";
    }

    public static String fontDisplayName(String family) {
        if (family == null || family.isEmpty()) {
            return FONT_LABELS[0];
        }
        for (int i = 0; i < FONT_FAMILIES.length; i++) {
            if (FONT_FAMILIES[i].equals(family)) {
                return FONT_LABELS[i];
            }
        }
        return family;
    }

    public static String biometricTimeoutDescription(int seconds) {
        if (seconds <= 0) {
            return "Immediately";
        }
        if (seconds < 60) {
            return formatSeconds(seconds);
        }
        return formatMinutes(seconds / 60);
    }

    // ------------------------------------------------------------------
    // Row Descriptions
    // ------------------------------------------------------------------

    private String fontDescription(String family) {
        return fontDisplayName(family);
    }

    private String defaultReactionDescription() {
        String emoji = LocketSettings.getDefaultReaction();
        return emoji == null || emoji.isEmpty() ? "Locket's order" : emoji;
    }

    private String customQuickReactionsDescription() {
        List<String> reactions = LocketSettings.getCustomQuickReactionsList();
        return reactions.isEmpty() ? "Not set" : String.join(" ", reactions);
    }

    private String streakDaysDescription() {
        int days = LocketSettings.getStreakSpoofDays();
        return days > 0 ? formatDays(days) : "Real streak";
    }

    private String spoofCoordinatesDescription() {
        return LocketSettings.hasSpoofCoordinates()
                ? formatCoordinates(
                        LocketSettings.getSpoofLatitude(),
                        LocketSettings.getSpoofLongitude())
                : "Real location";
    }

    private String zoomTapStopsDescription() {
        String custom = LocketSettings.getZoomTapStopsText();
        return custom.isEmpty() ? "Default (0.5, 1, 2, 3, 5)" : custom;
    }

    private String savedDraftsDescription() {
        LocketDraftStore.init(activity);
        return formatSavedDraftsDescription(
                LocketDraftStore.getDraftCountFast(), LocketDraftStore.MAX_DRAFTS);
    }

    private String customCaptionsStudioDescription() {
        int userCount = LocketCaptionPresets.parseCustomCards(
                LocketSettings.getCustomCaptionsSpec()).size();
        int patchCount = LocketCaptionPresets.parseCustomCards(
                LocketCaptionPresets.getPatchCustomPresets()).size();
        if (userCount <= 0 && patchCount <= 0) {
            return "0 / " + LocketCaptionPresets.MAX_CUSTOM_CARDS
                    + " custom cards. Design emoji & gradient captions.";
        }
        StringBuilder desc = new StringBuilder();
        desc.append(userCount).append(" / ").append(LocketCaptionPresets.MAX_CUSTOM_CARDS)
                .append(userCount == 1 ? " studio card" : " studio cards");
        if (patchCount > 0) {
            desc.append(" (+").append(patchCount).append(" patch ")
                    .append(patchCount == 1 ? "preset" : "presets").append(')');
        }
        desc.append(". Restart Locket to refresh the caption picker.");
        return desc.toString();
    }

    private static String goldColorDescription(String color) {
        String name;
        switch (color == null ? "" : color.toUpperCase(Locale.US)) {
            case "#FFD871":
                name = "Light yellow";
                break;
            case "#FF2D65":
                name = "Hot pink";
                break;
            case "#19F1FF":
                name = "Cyan";
                break;
            case "#88FF6A":
                name = "Lime";
                break;
            case "#EAAAFF":
                name = "Lavender";
                break;
            case "#FFB800":
                name = "Amber";
                break;
            case "#FFFFFF":
                name = "White";
                break;
            case "#000000":
                name = "Black";
                break;
            default:
                name = "Locket yellow";
                break;
        }
        return name;
    }

    private static String videoSizeDescription(int size) {
        if (size <= 0) {
            return "Auto (fit 6 MiB). Applies to the next video.";
        }
        return size + "x" + size + ". Applies to the next video.";
    }

    private static String maxVideoLengthDescription(int seconds) {
        return formatSeconds(seconds)
                + ". Recordings stop at this length. Applies to the next video you record.";
    }

    private static String widgetRefreshDescription(int minutes) {
        return formatMinutes(minutes);
    }

    private static String widgetBlurStrengthDescription(int strength) {
        if (strength <= 55) {
            return "Light (" + strength + "%)";
        }
        if (strength <= 82) {
            return "Medium (" + strength + "%)";
        }
        return "Heavy (" + strength + "%)";
    }

    private static String photoQualityDescription(int percent) {
        return percent + "%. Full-photo quality; lower is smaller and faster. "
                + "Applies to the next photo.";
    }

    private static String videoQualityDescription(int kbps) {
        return kbps + " kbps. Higher keeps more detail but uploads a larger file. "
                + "Applies to the next video.";
    }

    // ------------------------------------------------------------------
    // Window Styling, Insets (API 30+ & API < 30), Utilities
    // ------------------------------------------------------------------

    /** Package-private compatibility helper retained for sibling dialogs (e.g. LocketToolsDialogs). */
    static void styleDialog(Activity activity, Dialog dialog) {
        LocketUiKit.styleDarkDialogWindow(activity, dialog);
    }

    private void openExternalUrl(String url) {
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException ignored) {
            Toast.makeText(activity, "Couldn't open the link.", Toast.LENGTH_SHORT).show();
        }
    }

    private String appVersion() {
        try {
            String version = activity.getPackageManager()
                    .getPackageInfo(activity.getPackageName(), 0)
                    .versionName;
            return version == null || version.isEmpty() ? "unknown" : version;
        } catch (PackageManager.NameNotFoundException ignored) {
            return "unknown";
        }
    }

    private String bundleVersion() {
        return BuildConfig.BUNDLE_VERSION.isEmpty() ? "unknown" : BuildConfig.BUNDLE_VERSION;
    }

    @SuppressWarnings("deprecation")
    private void applySystemBarInsets(View root) {
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            int left;
            int top;
            int right;
            int bottom;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Insets bars = ModernSystemBars.extractInsets(insets);
                left = bars.left;
                top = bars.top;
                right = bars.right;
                bottom = bars.bottom;
            } else {
                left = insets.getSystemWindowInsetLeft();
                top = insets.getSystemWindowInsetTop();
                right = insets.getSystemWindowInsetRight();
                bottom = insets.getSystemWindowInsetBottom();
            }
            // Apply top/side insets to root; route bottom inset to ScrollView (clipToPadding=false)
            // or the sticky restart bar when visible so content scrolls edge-to-edge cleanly.
            view.setPadding(left, top, right, 0);
            bottomInsetPx = bottom;
            applyBottomInsets();
            return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                    ? WindowInsets.CONSUMED
                    : insets.consumeSystemWindowInsets();
        });
    }

    private void applyBottomInsets() {
        boolean barVisible = restartBar != null && restartBar.getVisibility() == View.VISIBLE;
        if (restartBar != null) {
            restartBar.setPadding(0, 0, 0, barVisible ? bottomInsetPx : 0);
        }
        if (contentScroll != null) {
            int scrollBottom = style.dp(CONTENT_BOTTOM_PADDING_DP)
                    + (barVisible ? 0 : bottomInsetPx);
            contentScroll.setPaddingRelative(0, 0, 0, scrollBottom);
        }
    }

    @SuppressWarnings("deprecation")
    private void styleWindow() {
        Window window = getWindow();
        if (window == null) {
            return;
        }
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        window.setBackgroundDrawable(new ColorDrawable(style.screenBackground));
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        window.setStatusBarColor(style.screenBackground);
        window.setNavigationBarColor(style.screenBackground);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ModernSystemBars.styleWindow(window);
        } else {
            View decor = window.getDecorView();
            if (decor != null) {
                decor.setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                );
            }
        }
    }

    private static SettingsStyle createStyle(Activity activity) {
        return new SettingsStyle(
                activity,
                true,
                LocketUiKit.COLOR_BG,
                LocketUiKit.COLOR_CARD,
                LocketUiKit.COLOR_DIVIDER,
                LocketUiKit.COLOR_TEXT_PRIMARY,
                LocketUiKit.COLOR_TEXT_SECONDARY,
                LocketUiKit.COLOR_ACCENT,
                LocketFonts.brandRegular(activity),
                LocketFonts.brandMedium(activity)
        );
    }

    @TargetApi(Build.VERSION_CODES.R)
    private static final class ModernSystemBars {
        static Insets extractInsets(WindowInsets insets) {
            Insets sys = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsets.Type.ime());
            return Insets.of(sys.left, sys.top, sys.right, Math.max(sys.bottom, ime.bottom));
        }

        static void styleWindow(Window window) {
            window.setDecorFitsSystemWindows(false);
            if (window.getInsetsController() != null) {
                window.getInsetsController().setSystemBarsAppearance(0,
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            }
        }
    }
}
