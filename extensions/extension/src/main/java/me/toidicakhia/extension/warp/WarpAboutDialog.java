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
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.util.Log;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import me.toidicakhia.extension.BuildConfig;

/**
 * Native WARP-style About dialog. Built from framework views and the host
 * activity theme so it follows 1.1.1.1's own colors, typography and dialog
 * surface instead of the Locket bottom-sheet chrome.
 */
final class WarpAboutDialog {
    private static final String TAG = "WarpAbout";
    private static final float MAX_HEIGHT_FRACTION = 0.72f;

    private WarpAboutDialog() {
    }

    static void show(Activity host) {
        if (host == null) {
            return;
        }
        if (host.isFinishing() || (Build.VERSION.SDK_INT >= 17 && host.isDestroyed())) {
            return;
        }
        try {
            build(host).show();
        } catch (Throwable t) {
            Log.w(TAG, "Unable to show About dialog", t);
        }
    }

    private static AlertDialog build(Activity host) {
        int textPrimary = resolveColor(host, android.R.attr.textColorPrimary, Color.BLACK);
        int textSecondary = resolveColor(host, android.R.attr.textColorSecondary, Color.GRAY);
        int accent = resolveColor(host, android.R.attr.colorAccent, textPrimary);

        LinearLayout body = new LinearLayout(host);
        body.setOrientation(LinearLayout.VERTICAL);
        int side = dp(host, 24);
        body.setPadding(side, dp(host, 4), side, dp(host, 8));

        addOwnerHeader(host, body, textPrimary, textSecondary);
        addLinkRow(host, body, "GitHub", WarpAboutSettings.OWNER_REPO_URL, accent, textSecondary,
                () -> WarpAboutSettings.openUrl(host, WarpAboutSettings.OWNER_REPO_URL, "GitHub"),
                () -> WarpAboutSettings.copyUrl(host, WarpAboutSettings.OWNER_REPO_URL, "repository URL"));
        addLinkRow(host, body, "Donate (Ko-fi)", WarpAboutSettings.DONATION_URL, accent, textSecondary,
                () -> WarpAboutSettings.openUrl(host, WarpAboutSettings.DONATION_URL, "Ko-fi"),
                () -> WarpAboutSettings.copyUrl(host, WarpAboutSettings.DONATION_URL, "Ko-fi URL"));

        addDivider(host, body, textSecondary);
        addSectionLabel(host, body, "CREDITS", textSecondary);
        for (WarpAboutSettings.CreditRow credit : WarpAboutSettings.getCreditRows()) {
            addLinkRow(host, body, credit.name, credit.subtitle, accent, textSecondary,
                    () -> WarpAboutSettings.openUrl(host, credit.url, credit.name + " GitHub"),
                    () -> WarpAboutSettings.copyUrl(host, credit.url, credit.copyLabel));
        }

        addDivider(host, body, textSecondary);
        addText(host, body, WarpAboutSettings.DISCLAIMER_TITLE, 14f,
                Typeface.create("sans-serif-medium", Typeface.NORMAL), textPrimary, 0);
        addText(host, body, WarpAboutSettings.DISCLAIMER_TEXT, 13f, null, textSecondary, dp(host, 4));

        MaxHeightScrollView scroll = new MaxHeightScrollView(host);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(body, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        return new AlertDialog.Builder(host)
                .setTitle("About")
                .setView(scroll)
                .setPositiveButton("Close", null)
                .create();
    }

    private static void addOwnerHeader(Activity host, LinearLayout body,
            int textPrimary, int textSecondary) {
        addText(host, body, WarpAboutSettings.OWNER_NAME, 20f,
                Typeface.create("sans-serif-medium", Typeface.NORMAL), textPrimary, dp(host, 4));
        addText(host, body, WarpAboutSettings.OWNER_ROLE, 12f,
                Typeface.DEFAULT_BOLD, textSecondary, 0);
        addText(host, body, WarpAboutSettings.formatRoleSubtitle(BuildConfig.BUNDLE_VERSION), 14f,
                null, textSecondary, dp(host, 2));
        addText(host, body, WarpAboutSettings.formatMetaLine(WarpAboutSettings.appVersionName(host)), 13f,
                null, textSecondary, 0);
    }

    private static void addSectionLabel(Activity host, LinearLayout body, String label, int color) {
        addText(host, body, label, 12f, Typeface.DEFAULT_BOLD, color, dp(host, 8));
    }

    private static void addText(Activity host, LinearLayout body, String text, float sizeSp,
            Typeface typeface, int color, int topMargin) {
        TextView view = new TextView(host);
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        if (typeface != null) {
            view.setTypeface(typeface);
        }
        view.setTextColor(color);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = topMargin;
        body.addView(view, lp);
    }

    private static void addLinkRow(Activity host, LinearLayout body, String title, String subtitle,
            int accent, int secondary, Runnable click, Runnable longClick) {
        LinearLayout row = new LinearLayout(host);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setClickable(true);
        row.setFocusable(true);
        row.setLongClickable(true);
        int padH = dp(host, 8);
        int padV = dp(host, 10);
        row.setPadding(padH, padV, padH, padV);
        applySelectableBackground(host, row);
        row.setOnClickListener(v -> click.run());
        row.setOnLongClickListener(v -> {
            longClick.run();
            return true;
        });

        TextView titleView = new TextView(host);
        titleView.setText(title);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        titleView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        titleView.setTextColor(accent);
        row.addView(titleView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView subtitleView = new TextView(host);
        subtitleView.setText(subtitle);
        subtitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        subtitleView.setTextColor(secondary);
        LinearLayout.LayoutParams subtitleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subtitleLp.topMargin = dp(host, 2);
        row.addView(subtitleView, subtitleLp);

        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(host, 2);
        body.addView(row, rowLp);
    }

    private static void addDivider(Activity host, LinearLayout body, int color) {
        View divider = new View(host);
        divider.setBackgroundColor(Color.argb(0x33, Color.red(color), Color.green(color), Color.blue(color)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(host, 1)));
        lp.topMargin = dp(host, 10);
        body.addView(divider, lp);
    }

    private static void applySelectableBackground(Activity host, View view) {
        TypedValue value = new TypedValue();
        if (host.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, value, true)
                && value.resourceId != 0) {
            view.setBackgroundResource(value.resourceId);
        }
    }

    private static int resolveColor(Activity host, int attr, int fallback) {
        TypedValue value = new TypedValue();
        if (host.getTheme().resolveAttribute(attr, value, true)
                && value.type >= TypedValue.TYPE_FIRST_COLOR_INT
                && value.type <= TypedValue.TYPE_LAST_COLOR_INT) {
            return value.data;
        }
        return fallback;
    }

    private static int dp(Activity host, int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, host.getResources().getDisplayMetrics()));
    }

    private static final class MaxHeightScrollView extends ScrollView {
        MaxHeightScrollView(Activity host) {
            super(host);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int maxHeight = Math.round(getResources().getDisplayMetrics().heightPixels
                    * MAX_HEIGHT_FRACTION);
            int cappedSpec = MeasureSpec.makeMeasureSpec(maxHeight, MeasureSpec.AT_MOST);
            super.onMeasure(widthMeasureSpec, cappedSpec);
        }
    }
}
