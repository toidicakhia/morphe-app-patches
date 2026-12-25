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
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import me.toidicakhia.extension.BuildConfig;
import me.toidicakhia.extension.locket.ui.LocketBaseSheetDialog;
import me.toidicakhia.extension.locket.ui.LocketBottomSheetChrome;
import me.toidicakhia.extension.locket.ui.LocketIcons;
import me.toidicakhia.extension.locket.ui.LocketTheme;

/**
 * Bottom-sheet dialog mirroring Locket Extra's About & Credits section so the
 * WARP About row reuses the same card, author spotlight, credit rows and
 * official-source disclaimer styling.
 */
final class WarpAboutSheet extends LocketBaseSheetDialog {
    private static final String SHEET_TITLE = "About";
    private static final String SECTION_TITLE = "ABOUT & CREDITS";

    WarpAboutSheet(Activity host) {
        super(host, new LocketTheme(host));
        buildUi(host);
    }

    @Override
    protected int getTopInsetGapPx() {
        return theme.dp(48);
    }

    @Override
    protected boolean includeImeInsets() {
        return false;
    }

    private void buildUi(Activity host) {
        FrameLayout backdrop = new FrameLayout(host);
        backdrop.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        backdrop.setOnClickListener(v -> dismiss());
        this.backdropView = backdrop;

        LinearLayout sheet = new LinearLayout(host);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setClickable(true);
        sheet.setFocusable(true);
        sheet.setBackground(theme.buildSheetBackground());
        FrameLayout.LayoutParams sheetLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        sheetLp.topMargin = theme.dp(48);
        sheet.setLayoutParams(sheetLp);
        LocketBottomSheetChrome.applyTabletMaxWidth(sheet);
        this.sheetContainer = sheet;

        LinearLayout dragHandle = new LinearLayout(host);
        dragHandle.setOrientation(LinearLayout.VERTICAL);
        dragHandle.addView(ui.buildGrabber());

        LinearLayout header = new LinearLayout(host);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(theme.dp(20), theme.dp(6), theme.dp(12), theme.dp(10));

        TextView title = new TextView(host);
        title.setText(SHEET_TITLE);
        title.setTextColor(LocketTheme.COLOR_WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        title.setTypeface(theme.fontBold);
        title.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(title);
        header.addView(ui.buildCloseButton("Close", this::dismiss));

        dragHandle.addView(header);
        attachSwipeToDismiss(dragHandle);
        sheet.addView(dragHandle);

        ScrollView scroll = new ScrollView(host);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout body = new LinearLayout(host);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(theme.dp(16), theme.dp(4), theme.dp(16), theme.dp(22));
        populateAbout(host, body);
        scroll.addView(body);
        sheet.addView(scroll);

        backdrop.addView(sheet);
        setContentView(backdrop);
    }

    private void populateAbout(Activity host, LinearLayout body) {
        LinearLayout card = ui.buildCard();
        ui.addSection(body, SECTION_TITLE, card);

        float density = theme.density();
        Drawable githubIcon = LocketIcons.buildGitHubDrawable(density, LocketTheme.COLOR_GOLD);
        Drawable kofiIcon = LocketIcons.buildKofiDrawable(density, LocketTheme.COLOR_WHITE);
        ui.addAuthorSpotlightCard(
                card,
                "T",
                WarpAboutSettings.OWNER_NAME,
                WarpAboutSettings.OWNER_ROLE,
                WarpAboutSettings.formatRoleSubtitle(BuildConfig.BUNDLE_VERSION),
                WarpAboutSettings.formatMetaLine(WarpAboutSettings.appVersionName(host)),
                githubIcon,
                "GitHub",
                () -> WarpAboutSettings.openUrl(host, WarpAboutSettings.OWNER_REPO_URL, "GitHub"),
                () -> WarpAboutSettings.copyUrl(host, WarpAboutSettings.OWNER_REPO_URL, "repository URL"),
                kofiIcon,
                "Donate (Ko-fi)",
                () -> WarpAboutSettings.openUrl(host, WarpAboutSettings.DONATION_URL, "Ko-fi"),
                () -> WarpAboutSettings.copyUrl(host, WarpAboutSettings.DONATION_URL, "Ko-fi URL"));

        Drawable badge = LocketIcons.buildGitHubDrawable(density, LocketTheme.COLOR_WHITE_60);
        for (WarpAboutSettings.CreditRow credit : WarpAboutSettings.getCreditRows()) {
            ui.addCompactCreditRow(
                    card,
                    badge,
                    credit.name,
                    credit.subtitle,
                    "ic_chevron_right",
                    () -> WarpAboutSettings.openUrl(host, credit.url, credit.name + " GitHub"),
                    () -> WarpAboutSettings.copyUrl(host, credit.url, credit.copyLabel));
        }

        ui.addActionRow(
                card,
                "ic_shield_verified",
                LocketTheme.COLOR_WHITE_60,
                LocketTheme.COLOR_WHITE_08,
                WarpAboutSettings.DISCLAIMER_TITLE,
                WarpAboutSettings.DISCLAIMER_TEXT,
                LocketTheme.COLOR_WHITE_88,
                null);
    }
}
