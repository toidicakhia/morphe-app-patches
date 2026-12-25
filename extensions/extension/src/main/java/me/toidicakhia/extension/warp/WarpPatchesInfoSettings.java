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
package me.toidicakhia.extension.warp;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.text.TextUtils;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import me.toidicakhia.extension.BuildConfig;

/**
 * Adds a "Patches info" row to the WARP Advanced settings screen and opens a
 * dialog listing the 1.1.1.1 patches included in the patched build, with an
 * About & Credits section matching the Locket Extra credits layout.
 */
public final class WarpPatchesInfoSettings {
    private static final String TAG = "WarpPatchesInfo";
    private static final String ROW_TAG = "warp_patches_info_row";
    private static final String ROW_TITLE = "Patches info";

    static final String OWNER_REPO_URL = "https://github.com/toidicakhia/morphe-app-patches";
    static final String OWNER_REPO_LABEL = "toidicakhia/morphe-app-patches";
    static final String DONATION_URL = "https://ko-fi.com/toidicakhia";
    static final String MAINTAINER_URL = "https://github.com/n0td1n0kh0a";
    static final String AKIRA_URL = "https://github.com/RyuuseiAkira";

    private static final int COLOR_GOLD = 0xFFFFB800;
    private static final int COLOR_GOLD_LIGHT = 0xFFFFE399;
    private static final int COLOR_GOLD_TINT = 0x1AFFB800;
    private static final int COLOR_GOLD_STROKE = 0x4DFFB800;
    private static final int COLOR_HERO_START = 0xFF2B210E;
    private static final int COLOR_HERO_END = 0xFF1E1C20;
    private static final int COLOR_DISC = 0xFF1B160C;
    private static final int COLOR_CARD_BG = 0xFF242326;
    private static final int COLOR_SUBCARD_BG = 0xFF1B1A1D;
    private static final int COLOR_WHITE = 0xFFFFFFFF;
    private static final int COLOR_WHITE_88 = 0xE0FFFFFF;
    private static final int COLOR_WHITE_60 = 0x99FFFFFF;
    private static final int COLOR_WHITE_50 = 0x80FFFFFF;
    private static final int COLOR_WHITE_08 = 0x14FFFFFF;
    private static final int COLOR_WHITE_06 = 0x0FFFFFFF;

    private WarpPatchesInfoSettings() {
    }

    public static void attach(Activity activity) {
        if (activity == null) {
            return;
        }
        try {
            attachInternal(activity);
        } catch (Throwable t) {
            Log.w(TAG, "Unable to attach Patches info settings row", t);
        }
    }

    private static int id(Activity activity, String name) {
        Resources res = activity.getResources();
        int id = res.getIdentifier(name, "id", activity.getPackageName());
        if (id != 0) {
            return id;
        }
        return res.getIdentifier(name, "id", "com.cloudflare.onedotonedotonedotone");
    }

    private static void attachInternal(Activity activity) {
        int anchorId = id(activity, "diagnosticsBtn");
        if (anchorId == 0) {
            return;
        }
        View anchor = activity.findViewById(anchorId);
        if (anchor == null || anchor.getParent() == null) {
            return;
        }
        ViewGroup parent = (ViewGroup) anchor.getParent();
        if (parent.findViewWithTag(ROW_TAG) != null) {
            return;
        }
        int layoutId = activity.getResources().getIdentifier(
                "layout_settings_row", "layout", activity.getPackageName());
        if (layoutId == 0) {
            layoutId = activity.getResources().getIdentifier(
                    "layout_settings_row", "layout", "com.cloudflare.onedotonedotonedotone");
        }
        if (layoutId == 0) {
            return;
        }
        View row = LayoutInflater.from(activity).inflate(layoutId, parent, false);
        row.setTag(ROW_TAG);
        TextView title = row.findViewById(id(activity, "rowTitle"));
        TextView value = row.findViewById(id(activity, "rowValueLong"));
        if (title == null || value == null) {
            return;
        }
        View outerDescription = row.findViewById(id(activity, "rowOuterDescription"));
        if (outerDescription != null) {
            outerDescription.setVisibility(View.GONE);
        }
        title.setText(ROW_TITLE);
        value.setVisibility(View.VISIBLE);
        value.setText(WarpPatchesInfo.formatSummary());
        View.OnClickListener clickListener = v -> showDialog(activity, value);
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(clickListener);
        if (value.getParent() instanceof ViewGroup) {
            ViewGroup clickTarget = (ViewGroup) value.getParent();
            clickTarget.setClickable(true);
            clickTarget.setFocusable(true);
            clickTarget.setOnClickListener(clickListener);
        }
        int index = parent.indexOfChild(anchor);
        parent.addView(row, index);
    }

    static String formatStatus(boolean applied) {
        return applied ? "applied" : "not applied";
    }

    static String formatEntryTitle(WarpPatchesInfo.PatchInfo patch) {
        return patch.name + " \u2022 " + formatStatus(WarpPatchesInfo.isApplied(patch.id));
    }

    private static int dp(Context context, int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, context.getResources().getDisplayMetrics()));
    }

    private static GradientDrawable roundedBackground(int color, int strokeColor, int radiusDp, Context context) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(context, radiusDp));
        bg.setStroke(dp(context, 1), strokeColor);
        return bg;
    }

    private static GradientDrawable pillBackground(boolean primaryGold, Context context) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(primaryGold ? COLOR_GOLD_TINT : COLOR_SUBCARD_BG);
        bg.setCornerRadius(dp(context, 12));
        bg.setStroke(dp(context, 1), primaryGold ? COLOR_GOLD_STROKE : COLOR_WHITE_08);
        return bg;
    }

    private static String appVersionName(Activity activity) {
        try {
            PackageInfo info = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0);
            if (!TextUtils.isEmpty(info.versionName)) {
                return info.versionName;
            }
        } catch (Throwable ignored) {
            // Fall through to the placeholder below.
        }
        return "unknown";
    }

    private static void openUrl(Activity activity, String url, String label) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            activity.startActivity(intent);
        } catch (Throwable t) {
            Log.w(TAG, "Unable to open " + label, t);
            Toast.makeText(activity, "No browser available", Toast.LENGTH_SHORT).show();
        }
    }

    private static void copyUrl(Activity activity, String url, String label) {
        ClipboardManager clipboard = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText(label, url));
            Toast.makeText(activity, "Copied " + label, Toast.LENGTH_SHORT).show();
        }
    }

    private static View buildActionPill(Activity activity, String label, boolean primaryGold,
            Runnable onClick, Runnable onLongClick) {
        TextView pill = new TextView(activity);
        pill.setText(label);
        pill.setTextColor(primaryGold ? COLOR_GOLD_LIGHT : COLOR_WHITE);
        pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, primaryGold ? 13f : 12.5f);
        pill.setTypeface(Typeface.DEFAULT_BOLD);
        pill.setGravity(Gravity.CENTER);
        pill.setSingleLine(true);
        pill.setEllipsize(TextUtils.TruncateAt.END);
        pill.setMinHeight(dp(activity, 44));
        pill.setPadding(dp(activity, 10), dp(activity, 10), dp(activity, 10), dp(activity, 10));
        GradientDrawable content = pillBackground(primaryGold, activity);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(COLOR_WHITE);
        mask.setCornerRadius(dp(activity, 12));
        pill.setBackground(new RippleDrawable(
                ColorStateList.valueOf(primaryGold ? COLOR_GOLD_STROKE : COLOR_WHITE_08), content, mask));
        pill.setClickable(true);
        pill.setFocusable(true);
        pill.setOnClickListener(v -> onClick.run());
        pill.setOnLongClickListener(v -> {
            onLongClick.run();
            return true;
        });
        return pill;
    }

    private static void addAuthorSpotlight(Activity activity, LinearLayout container) {
        LinearLayout hero = new LinearLayout(activity);
        hero.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable heroBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[] {COLOR_HERO_START, COLOR_HERO_END});
        heroBg.setCornerRadius(dp(activity, 16));
        heroBg.setStroke(dp(activity, 1), COLOR_GOLD_STROKE);
        hero.setBackground(heroBg);
        hero.setPadding(dp(activity, 14), dp(activity, 14), dp(activity, 14), dp(activity, 12));
        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        heroLp.topMargin = dp(activity, 8);
        heroLp.bottomMargin = dp(activity, 6);
        container.addView(hero, heroLp);

        LinearLayout headerRow = new LinearLayout(activity);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        hero.addView(headerRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout emblem = new FrameLayout(activity);
        GradientDrawable ring = new GradientDrawable();
        ring.setShape(GradientDrawable.OVAL);
        ring.setColor(COLOR_DISC);
        ring.setStroke(dp(activity, 2), COLOR_GOLD);
        emblem.setBackground(ring);
        LinearLayout.LayoutParams emblemLp = new LinearLayout.LayoutParams(dp(activity, 48), dp(activity, 48));
        emblemLp.rightMargin = dp(activity, 12);
        headerRow.addView(emblem, emblemLp);

        TextView mono = new TextView(activity);
        mono.setText("T");
        mono.setTextColor(COLOR_GOLD_LIGHT);
        mono.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f);
        mono.setTypeface(Typeface.DEFAULT_BOLD);
        mono.setGravity(Gravity.CENTER);
        emblem.addView(mono, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout idCol = new LinearLayout(activity);
        idCol.setOrientation(LinearLayout.VERTICAL);
        headerRow.addView(idCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout nameRow = new LinearLayout(activity);
        nameRow.setOrientation(LinearLayout.HORIZONTAL);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        idCol.addView(nameRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView name = new TextView(activity);
        name.setText("toidicakhia");
        name.setTextColor(COLOR_WHITE);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nameLp.rightMargin = dp(activity, 8);
        nameRow.addView(name, nameLp);

        TextView rolePill = new TextView(activity);
        rolePill.setText("OWNER");
        rolePill.setTextColor(COLOR_GOLD);
        rolePill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        rolePill.setTypeface(Typeface.DEFAULT_BOLD);
        rolePill.setLetterSpacing(0.06f);
        rolePill.setSingleLine(true);
        rolePill.setPadding(dp(activity, 7), dp(activity, 2), dp(activity, 7), dp(activity, 2));
        rolePill.setBackground(roundedBackground(COLOR_GOLD_TINT, COLOR_GOLD_STROKE, 8, activity));
        nameRow.addView(rolePill);

        TextView subtitle = new TextView(activity);
        subtitle.setText("Morphe App Patches v" + BuildConfig.BUNDLE_VERSION);
        subtitle.setTextColor(COLOR_GOLD_LIGHT);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        subtitle.setTypeface(Typeface.DEFAULT_BOLD);
        subtitle.setPadding(0, dp(activity, 2), 0, 0);
        idCol.addView(subtitle);

        TextView meta = new TextView(activity);
        meta.setText("1.1.1.1 v" + appVersionName(activity));
        meta.setTextColor(COLOR_WHITE_50);
        meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        meta.setPadding(0, dp(activity, 2), 0, 0);
        meta.setSingleLine(true);
        meta.setEllipsize(TextUtils.TruncateAt.END);
        idCol.addView(meta);

        LinearLayout actionsRow = new LinearLayout(activity);
        actionsRow.setOrientation(LinearLayout.HORIZONTAL);
        actionsRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams actionsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actionsLp.topMargin = dp(activity, 12);
        hero.addView(actionsRow, actionsLp);

        View github = buildActionPill(activity, "GitHub", true,
                () -> openUrl(activity, OWNER_REPO_URL, "GitHub"),
                () -> copyUrl(activity, OWNER_REPO_URL, "repository URL"));
        LinearLayout.LayoutParams githubLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        githubLp.rightMargin = dp(activity, 8);
        actionsRow.addView(github, githubLp);

        View donate = buildActionPill(activity, "Donate (Ko-fi)", false,
                () -> openUrl(activity, DONATION_URL, "Ko-fi"),
                () -> copyUrl(activity, DONATION_URL, "Ko-fi URL"));
        actionsRow.addView(donate, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    }

    private static void addCreditRow(Activity activity, LinearLayout container, String titleText,
            String subtitleText, String url, String copyLabel) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(activity, 48));
        row.setPadding(dp(activity, 14), dp(activity, 10), dp(activity, 14), dp(activity, 10));
        GradientDrawable content = roundedBackground(COLOR_CARD_BG, COLOR_WHITE_06, 14, activity);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(COLOR_WHITE);
        mask.setCornerRadius(dp(activity, 14));
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(COLOR_WHITE_08), content, mask));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> openUrl(activity, url, titleText));
        row.setOnLongClickListener(v -> {
            copyUrl(activity, url, copyLabel);
            return true;
        });
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(activity, 6);
        container.addView(row, rowLp);

        LinearLayout textCol = new LinearLayout(activity);
        textCol.setOrientation(LinearLayout.VERTICAL);
        row.addView(textCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView title = new TextView(activity);
        title.setText(titleText);
        title.setTextColor(COLOR_WHITE_88);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        textCol.addView(title);

        TextView subtitle = new TextView(activity);
        subtitle.setText(subtitleText);
        subtitle.setTextColor(COLOR_WHITE_50);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        subtitle.setPadding(0, dp(activity, 2), 0, 0);
        textCol.addView(subtitle);
    }

    private static void addCreditsSection(Activity activity, LinearLayout container) {
        TextView heading = new TextView(activity);
        heading.setText("ABOUT & CREDITS");
        heading.setTextColor(COLOR_GOLD);
        heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams headingLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headingLp.topMargin = dp(activity, 4);
        container.addView(heading, headingLp);

        addAuthorSpotlight(activity, container);

        addCreditRow(activity, container, "dinokhoa",
                "Collaborator / Maintainer \u00b7 github.com/n0td1n0kh0a",
                MAINTAINER_URL, "maintainer URL");
        addCreditRow(activity, container, "RyuuseiAkira",
                "Contributor \u00b7 audit fixes",
                AKIRA_URL, "contributor URL");

        TextView disclaimer = new TextView(activity);
        disclaimer.setText("Official source: if you paid for this build, or got it from anywhere other than the owner's official repository above, you are using a fake or replica version.");
        disclaimer.setTextColor(COLOR_WHITE_88);
        disclaimer.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        disclaimer.setPadding(dp(activity, 14), dp(activity, 10), dp(activity, 14), dp(activity, 10));
        disclaimer.setBackground(roundedBackground(COLOR_SUBCARD_BG, COLOR_WHITE_08, 14, activity));
        LinearLayout.LayoutParams disclaimerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        disclaimerLp.topMargin = dp(activity, 6);
        disclaimerLp.bottomMargin = dp(activity, 10);
        container.addView(disclaimer, disclaimerLp);
    }

    private static void showDialog(Activity activity, TextView valueView) {
        if (activity.isFinishing()) {
            return;
        }
        ScrollView scroll = new ScrollView(activity);
        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        int padding = dp(activity, 20);
        container.setPadding(padding, dp(activity, 8), padding, padding);
        scroll.addView(container, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addCreditsSection(activity, container);

        TextView patchesHeading = new TextView(activity);
        patchesHeading.setText("PATCHES");
        patchesHeading.setTextColor(COLOR_GOLD);
        patchesHeading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        patchesHeading.setTypeface(Typeface.DEFAULT_BOLD);
        patchesHeading.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams patchesHeadingLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        patchesHeadingLp.topMargin = dp(activity, 4);
        container.addView(patchesHeading, patchesHeadingLp);

        TextView summary = new TextView(activity);
        summary.setText("1.1.1.1 patch bundle " + BuildConfig.BUNDLE_VERSION + "\n"
                + WarpPatchesInfo.formatSummary());
        summary.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        LinearLayout.LayoutParams summaryLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        summaryLp.topMargin = dp(activity, 4);
        container.addView(summary, summaryLp);

        for (WarpPatchesInfo.PatchInfo patch : WarpPatchesInfo.getPatches()) {
            boolean applied = WarpPatchesInfo.isApplied(patch.id);

            TextView title = new TextView(activity);
            title.setText(patch.name + " \u2022 " + formatStatus(applied));
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            titleLp.topMargin = dp(activity, 14);
            container.addView(title, titleLp);

            TextView description = new TextView(activity);
            description.setText(patch.description);
            description.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            LinearLayout.LayoutParams descriptionLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            descriptionLp.topMargin = dp(activity, 2);
            container.addView(description, descriptionLp);

            if (!TextUtils.isEmpty(patch.options)) {
                TextView options = new TextView(activity);
                options.setText("Options: " + patch.options);
                options.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                LinearLayout.LayoutParams optionsLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                optionsLp.topMargin = dp(activity, 2);
                container.addView(options, optionsLp);
            }
        }

        final AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Patches info")
                .setView(scroll)
                .setPositiveButton("Close", null)
                .setNeutralButton("Copy", null)
                .create();

        dialog.setOnShowListener(d -> {
            valueView.setText(WarpPatchesInfo.formatSummary());
            Button copy = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
            if (copy != null) {
                copy.setOnClickListener(v -> {
                    copyPatchInfo(activity);
                    Toast.makeText(activity, "Patch info copied", Toast.LENGTH_SHORT).show();
                });
            }
        });
        dialog.show();
    }

    private static void copyPatchInfo(Context context) {
        StringBuilder builder = new StringBuilder();
        builder.append("1.1.1.1 patch bundle ").append(BuildConfig.BUNDLE_VERSION)
                .append("\n").append(WarpPatchesInfo.formatSummary());
        builder.append("\n\nAuthor: toidicakhia (").append(OWNER_REPO_URL).append(")")
                .append("\nCollaborator / Maintainer: dinokhoa (").append(MAINTAINER_URL).append(")")
                .append("\nContributor: RyuuseiAkira (").append(AKIRA_URL).append(")");
        for (WarpPatchesInfo.PatchInfo patch : WarpPatchesInfo.getPatches()) {
            builder.append("\n\n").append(patch.name)
                    .append(" [").append(formatStatus(WarpPatchesInfo.isApplied(patch.id))).append("]")
                    .append("\n").append(patch.description);
            if (!TextUtils.isEmpty(patch.options)) {
                builder.append("\nOptions: ").append(patch.options);
            }
        }
        ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("1.1.1.1 patch info", builder.toString()));
        }
    }
}
