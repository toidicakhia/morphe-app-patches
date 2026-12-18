package me.toidicakhia.extension.patchesmenu;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

import me.toidicakhia.extension.locket.ui.LocketUiKit;

/**
 * Builds the rows of a compact patches menu: sections, cards, switches, actions,
 * badges, and info rows with merged TalkBack semantics and RTL-safe layout.
 */
public final class SettingsRows {

    public static final int BADGE_NEUTRAL = 0;
    public static final int BADGE_LIVE = 1;
    public static final int BADGE_RESTART = 2;
    public static final int BADGE_BETA = 3;

    private static final int ROW_MIN_HEIGHT_DP = 64;
    private static final int ROW_VERTICAL_PADDING_DP = 14;
    private static final int ICON_MARGIN_DP = 16;
    private static final int DESCRIPTION_TOP_PADDING_DP = 3;
    private static final int SECTION_TOP_PADDING_DP = 28;
    private static final int SECTION_BOTTOM_PADDING_DP = 10;
    private static final int SECTION_START_PADDING_DP = 4;
    private static final int CHEVRON_SIZE_DP = 20;

    private static final Map<View, RowMeta> ROW_META =
            Collections.synchronizedMap(new WeakHashMap<>());

    private final Context context;
    private final SettingsStyle style;
    private final ColorStateList switchThumbTint;
    private final ColorStateList switchTrackTint;

    public SettingsRows(Context context, SettingsStyle style) {
        this.context = context;
        this.style = style;
        // High-contrast off state (>= 4.4:1 thumb vs track on #1C1C1E card).
        switchThumbTint = new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{style.accent, LocketUiKit.COLOR_SWITCH_OFF_THUMB}
        );
        switchTrackTint = new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{
                        SettingsStyle.withAlpha(style.accent, 0.55f),
                        LocketUiKit.COLOR_SWITCH_OFF_TRACK
                }
        );
    }

    public TextView sectionHeader(String title) {
        TextView header = style.sectionHeaderText(title);
        header.setPaddingRelative(
                style.dp(SECTION_START_PADDING_DP),
                style.dp(SECTION_TOP_PADDING_DP),
                style.dp(SECTION_START_PADDING_DP),
                style.dp(SECTION_BOTTOM_PADDING_DP)
        );
        return header;
    }

    public LinearLayout card() {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(style.rounded(style.cardSurface, SettingsStyle.CARD_RADIUS_DP));
        card.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
        card.setClipToOutline(true);
        return card;
    }

    /**
     * Read-only row for a patch that was applied while patching.
     */
    public LinearLayout infoRow(LinearLayout card, int iconRes, String title, String description) {
        return infoRow(card, iconRes, title, description, null, BADGE_NEUTRAL);
    }

    public LinearLayout infoRow(
            LinearLayout card,
            int iconRes,
            String title,
            String description,
            String badgeText,
            int badgeType
    ) {
        LinearLayout row = baseRow(card, iconRes);
        RowMeta meta = addTitleAndDescription(row, title, description, badgeText, badgeType, false);
        ROW_META.put(row, meta);
        row.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        row.setFocusable(true);
        row.setContentDescription(buildRowAccessibilityText(title, description, badgeText));
        return row;
    }

    public LinearLayout switchRow(LinearLayout card,
                                  int iconRes,
                                  String title,
                                  String description,
                                  boolean checked,
                                  OnSwitchChanged listener) {
        return switchRow(card, iconRes, title, description, checked, null, BADGE_NEUTRAL, listener);
    }

    public LinearLayout switchRow(LinearLayout card,
                                  int iconRes,
                                  String title,
                                  String description,
                                  boolean checked,
                                  String badgeText,
                                  int badgeType,
                                  OnSwitchChanged listener) {
        LinearLayout row = baseRow(card, iconRes);
        RowMeta meta = addTitleAndDescription(row, title, description, badgeText, badgeType, true);

        Switch toggle = new Switch(context);
        toggle.setShowText(false);
        toggle.setTextOn(null);
        toggle.setTextOff(null);
        toggle.setChecked(checked);
        toggle.setMinWidth(style.dp(SettingsStyle.BACK_TOUCH_TARGET_DP));
        toggle.setMinHeight(style.dp(SettingsStyle.BACK_TOUCH_TARGET_DP));
        toggle.setThumbTintList(switchThumbTint);
        toggle.setTrackTintList(switchTrackTint);
        // Hide the inner Switch from TalkBack and pointer focus so the entire row
        // acts as a single Switch focus stop with no double-speech or triple-focus.
        toggle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        toggle.setFocusable(false);
        toggle.setClickable(false);

        meta.toggle = toggle;
        meta.switchListener = listener;
        ROW_META.put(row, meta);

        toggle.setOnCheckedChangeListener((button, isChecked) -> {
            if (!meta.suppressSwitchCallback && listener != null) {
                listener.onChanged(isChecked);
            }
        });

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.setMarginStart(style.dp(ICON_MARGIN_DP));
        row.addView(toggle, params);

        row.setBackground(style.ripple(0));
        row.setClickable(true);
        row.setFocusable(true);
        row.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        row.setContentDescription(buildRowAccessibilityText(title, description, badgeText));
        row.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(Switch.class.getName());
                info.setCheckable(true);
                info.setChecked(toggle.isChecked());
            }
        });
        row.setOnClickListener(view -> {
            if (row.isEnabled()) {
                toggle.toggle();
            }
        });
        return row;
    }

    public LinearLayout actionRow(LinearLayout card,
                                  int iconRes,
                                  String title,
                                  String description,
                                  Runnable action) {
        return actionRow(card, iconRes, title, description, null, BADGE_NEUTRAL, action);
    }

    public LinearLayout actionRow(LinearLayout card,
                                  int iconRes,
                                  String title,
                                  String description,
                                  String badgeText,
                                  int badgeType,
                                  Runnable action) {
        LinearLayout row = baseRow(card, iconRes);
        RowMeta meta = addTitleAndDescription(row, title, description, badgeText, badgeType, true);
        ROW_META.put(row, meta);
        addChevron(row);

        row.setBackground(style.ripple(0));
        row.setClickable(true);
        row.setFocusable(true);
        row.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        row.setContentDescription(buildRowAccessibilityText(title, description, badgeText));
        LocketUiKit.setButtonRole(row);
        row.setOnClickListener(view -> {
            if (row.isEnabled() && action != null) {
                action.run();
            }
        });
        return row;
    }

    /** Updates the description line of an existing row and keeps TalkBack contentDescription synced. */
    public void setDescription(LinearLayout row, String description) {
        setDescription((View) row, description);
    }

    /** Updates the description line of an existing row and keeps TalkBack contentDescription synced. */
    public void setDescription(View row, String description) {
        if (row == null) {
            return;
        }
        String safeDesc = description != null ? description : "";
        RowMeta meta = ROW_META.get(row);
        if (meta != null) {
            meta.description = safeDesc;
            if (meta.descriptionView == null && !safeDesc.isEmpty()) {
                TextView body = createDescriptionView(safeDesc);
                meta.labels.addView(body);
                meta.descriptionView = body;
            } else if (meta.descriptionView != null) {
                meta.descriptionView.setText(safeDesc);
                meta.descriptionView.setVisibility(safeDesc.isEmpty() ? View.GONE : View.VISIBLE);
            }
            row.setContentDescription(
                    buildRowAccessibilityText(meta.title, meta.description, meta.badgeText));
            return;
        }

        // Defensive fallback if a row was constructed outside RowMeta tracking.
        if (row instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) row;
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (!(child instanceof LinearLayout)) {
                    continue;
                }
                LinearLayout labels = (LinearLayout) child;
                String titleText = "";
                if (labels.getChildCount() > 0 && labels.getChildAt(0) instanceof TextView) {
                    CharSequence cs = ((TextView) labels.getChildAt(0)).getText();
                    titleText = cs != null ? cs.toString() : "";
                }
                if (labels.getChildCount() > 1 && labels.getChildAt(1) instanceof TextView) {
                    TextView descView = (TextView) labels.getChildAt(1);
                    descView.setText(safeDesc);
                    descView.setVisibility(safeDesc.isEmpty() ? View.GONE : View.VISIBLE);
                    row.setContentDescription(buildRowAccessibilityText(titleText, safeDesc, null));
                    return;
                }
            }
        }
    }

    /** Programmatically updates a switch row's checked state without firing its user listener. */
    public static void setSwitchChecked(View row, boolean checked) {
        if (row == null) {
            return;
        }
        RowMeta meta = ROW_META.get(row);
        if (meta != null && meta.toggle != null) {
            if (meta.toggle.isChecked() != checked) {
                meta.suppressSwitchCallback = true;
                try {
                    meta.toggle.setChecked(checked);
                } finally {
                    meta.suppressSwitchCallback = false;
                }
            }
            return;
        }
        if (row instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) row;
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (child instanceof Switch) {
                    Switch toggle = (Switch) child;
                    if (toggle.isChecked() != checked) {
                        toggle.setChecked(checked);
                    }
                    return;
                }
            }
        }
    }

    /**
     * Enables or disables a row visually (alpha 1.0 vs 0.45) and interactively
     * (for dependent child rows when a parent toggle is OFF).
     */
    public static void setRowEnabled(View row, boolean enabled) {
        if (row == null) {
            return;
        }
        RowMeta meta = ROW_META.get(row);
        row.setEnabled(enabled);
        row.setAlpha(enabled ? 1f : 0.45f);
        if (meta != null) {
            if (meta.interactive) {
                row.setClickable(enabled);
            }
            if (meta.toggle != null) {
                meta.toggle.setEnabled(enabled);
            }
        } else if (row.hasOnClickListeners()) {
            row.setClickable(enabled);
        }
    }

    /** Creates a compact status/meta badge pill ("Live", "Restart", "Beta"). */
    public TextView createBadge(String label, int badgeType) {
        int textColor;
        int bgColor;
        int strokeColor;
        switch (badgeType) {
            case BADGE_LIVE:
                textColor = LocketUiKit.COLOR_SUCCESS;
                bgColor = LocketUiKit.COLOR_SUCCESS_TINT;
                strokeColor = SettingsStyle.withAlpha(LocketUiKit.COLOR_SUCCESS, 0.4f);
                break;
            case BADGE_RESTART:
                textColor = LocketUiKit.COLOR_ACCENT;
                bgColor = LocketUiKit.COLOR_ACCENT_TINT;
                strokeColor = LocketUiKit.COLOR_ACCENT_STROKE;
                break;
            case BADGE_BETA:
                textColor = LocketUiKit.COLOR_INFO;
                bgColor = LocketUiKit.COLOR_INFO_TINT;
                strokeColor = SettingsStyle.withAlpha(LocketUiKit.COLOR_INFO, 0.4f);
                break;
            case BADGE_NEUTRAL:
            default:
                textColor = style.secondaryText;
                bgColor = 0x1FFFFFFF;
                strokeColor = LocketUiKit.COLOR_STROKE;
                break;
        }
        TextView pill = style.text(label, 11f, textColor, style.mediumTypeface);
        pill.setSingleLine(true);
        pill.setGravity(Gravity.CENTER);
        pill.setPaddingRelative(style.dp(7), style.dp(2), style.dp(7), style.dp(2));
        GradientDrawable bg = style.rounded(bgColor, 8, 1, strokeColor);
        pill.setBackground(bg);
        pill.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return pill;
    }

    /** Attaches, replaces, or clears a badge pill on an existing row. */
    public void setBadge(LinearLayout row, String badgeText, int badgeType) {
        if (row == null) {
            return;
        }
        RowMeta meta = ROW_META.get(row);
        if (meta == null) {
            return;
        }
        meta.badgeText = badgeText;
        if (meta.badgeView != null) {
            meta.titleRow.removeView(meta.badgeView);
            meta.badgeView = null;
        }
        if (badgeText != null && !badgeText.isEmpty()) {
            TextView pill = createBadge(badgeText, badgeType);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            lp.setMarginStart(style.dp(8));
            meta.titleRow.addView(pill, lp);
            meta.badgeView = pill;
        }
        row.setContentDescription(
                buildRowAccessibilityText(meta.title, meta.description, meta.badgeText));
    }

    /** Builds clean, non-redundant merged TalkBack text for a settings row. */
    public static String buildRowAccessibilityText(
            String title, String description, String badgeText) {
        StringBuilder sb = new StringBuilder();
        if (title != null && !title.trim().isEmpty()) {
            sb.append(title.trim());
        }
        if (badgeText != null && !badgeText.trim().isEmpty()) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(badgeText.trim());
        }
        if (description != null && !description.trim().isEmpty()) {
            if (sb.length() > 0) {
                sb.append(". ");
            }
            sb.append(description.trim());
        }
        return sb.toString();
    }

    private LinearLayout baseRow(LinearLayout card, int iconRes) {
        if (card.getChildCount() > 0) {
            addDivider(card);
        }

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(style.dp(ROW_MIN_HEIGHT_DP));
        row.setPaddingRelative(
                style.dp(SettingsStyle.SCREEN_INSET_DP),
                style.dp(ROW_VERTICAL_PADDING_DP),
                style.dp(SettingsStyle.SCREEN_INSET_DP),
                style.dp(ROW_VERTICAL_PADDING_DP)
        );

        if (iconRes != 0) {
            ImageView icon = new ImageView(context);
            icon.setImageDrawable(style.icon(iconRes, style.primaryText));
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(
                    style.dp(SettingsStyle.ICON_DP),
                    style.dp(SettingsStyle.ICON_DP)
            );
            iconParams.setMarginEnd(style.dp(ICON_MARGIN_DP));
            row.addView(icon, iconParams);
        }

        card.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        return row;
    }

    private RowMeta addTitleAndDescription(
            LinearLayout row,
            String title,
            String description,
            String badgeText,
            int badgeType,
            boolean interactive
    ) {
        LinearLayout labels = new LinearLayout(context);
        labels.setOrientation(LinearLayout.VERTICAL);
        // Hide inner label hierarchy from TalkBack so the row speaks once cleanly.
        labels.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        row.addView(labels, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout titleRow = new LinearLayout(context);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView titleView = style.text(title, 16.5f, style.primaryText, style.mediumTypeface);
        titleRow.addView(titleView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView badgeView = null;
        if (badgeText != null && !badgeText.isEmpty()) {
            badgeView = createBadge(badgeText, badgeType);
            LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            badgeLp.setMarginStart(style.dp(8));
            titleRow.addView(badgeView, badgeLp);
        }

        labels.addView(titleRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        TextView descView = null;
        if (description != null && !description.isEmpty()) {
            descView = createDescriptionView(description);
            labels.addView(descView);
        }

        RowMeta meta = new RowMeta(
                labels, titleRow, titleView, descView, badgeView,
                title != null ? title : "",
                description != null ? description : "",
                badgeText,
                interactive
        );
        return meta;
    }

    private TextView createDescriptionView(String description) {
        TextView body = style.text(description, 14f, style.secondaryText, null);
        body.setLineSpacing(0f, 1.15f);
        body.setPaddingRelative(0, style.dp(DESCRIPTION_TOP_PADDING_DP), 0, 0);
        return body;
    }

    private void addChevron(LinearLayout row) {
        ImageView chevron = new ImageView(context);
        chevron.setImageDrawable(LocketUiKit.chevronEndDrawable(context, style.secondaryText));
        chevron.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        chevron.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                style.dp(CHEVRON_SIZE_DP),
                style.dp(CHEVRON_SIZE_DP)
        );
        params.setMarginStart(style.dp(12));
        row.addView(chevron, params);
    }

    private void addDivider(LinearLayout card) {
        View divider = new View(context);
        divider.setBackgroundColor(style.divider);
        divider.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                1
        );
        params.setMarginStart(style.dp(
                SettingsStyle.SCREEN_INSET_DP + SettingsStyle.ICON_DP + ICON_MARGIN_DP
        ));
        card.addView(divider, params);
    }

    private static final class RowMeta {
        final LinearLayout labels;
        final LinearLayout titleRow;
        final TextView titleView;
        TextView descriptionView;
        TextView badgeView;
        final String title;
        String description;
        String badgeText;
        final boolean interactive;
        Switch toggle;
        OnSwitchChanged switchListener;
        boolean suppressSwitchCallback;

        RowMeta(LinearLayout labels,
                LinearLayout titleRow,
                TextView titleView,
                TextView descriptionView,
                TextView badgeView,
                String title,
                String description,
                String badgeText,
                boolean interactive) {
            this.labels = labels;
            this.titleRow = titleRow;
            this.titleView = titleView;
            this.descriptionView = descriptionView;
            this.badgeView = badgeView;
            this.title = title;
            this.description = description;
            this.badgeText = badgeText;
            this.interactive = interactive;
        }
    }

    public interface OnSwitchChanged {
        void onChanged(boolean enabled);
    }
}
