/*
 * Copyright (C) 2026 toidicakhia
 *
 * This file is part of morphe-app-patches.
 *
 * morphe-app-patches is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package me.toidicakhia.extension.locket.reply;

import android.content.Context;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.LocketStrings;
import me.toidicakhia.extension.locket.settings.LocketPreferences;
import me.toidicakhia.extension.locket.ui.LocketModal;
import me.toidicakhia.extension.locket.ui.LocketToggleView;
import me.toidicakhia.extension.locket.ui.LocketUiKit;

/** Independent, default-off owned switches; no generated settings model is required. */
public final class LocketReplySettings {
    public static final String EDITOR = "locket_reply_reference_editor";
    public static final String CAPTURE = "locket_reply_capture_routes";
    public static final String HANDOFF = "locket_reply_photo_handoff";
    public static final long MAX_CACHE_BYTES = 24L * 1024 * 1024;
    public static final int MAX_DECODE_DIMENSION = 4096;
    public static final long MAX_TIMESTAMP_MILLIS = 4102444800000L;

    private LocketReplySettings() {}

    public static void init(Context context) {
        LocketPreferences.init(context);
    }

    /** The patcher sets this only when the corresponding catalog entry is selected. */
    public static void markApplied(String featureId) {
        if (!isKnown(featureId)) throw new IllegalArgumentException("Unknown Reply capability");
        LocketSettings.markApplied(featureId);
    }

    public static void setEnabled(String featureId, boolean enabled) {
        if (!isKnown(featureId)) throw new IllegalArgumentException("Unknown Reply capability");
        if (enabled && !isApplied(featureId)) throw new IllegalStateException("Catalog entry not applied");
        LocketPreferences.get().edit().putBoolean(featureId, enabled).apply();
    }

    static boolean isApplied(String featureId) {
        return LocketSettings.isApplied(featureId);
    }

    public static boolean isEnabled(String featureId) {
        return isKnown(featureId) && isApplied(featureId) && LocketPreferences.get() != null
            && !LocketSettings.isPaused()
            && LocketPreferences.get().getBoolean(featureId, false);
    }

    private static boolean isKnown(String featureId) {
        return EDITOR.equals(featureId) || CAPTURE.equals(featureId) || HANDOFF.equals(featureId);
    }

    public static boolean editorEnabled() { return isEnabled(EDITOR); }
    public static boolean captureEnabled() { return isEnabled(CAPTURE); }
    public static boolean handoffEnabled() { return isEnabled(HANDOFF); }
    public static boolean isReferenceEnabled() { return editorEnabled(); }
    public static boolean isCaptureEnabled() { return captureEnabled(); }
    public static boolean isHandoffEnabled() { return handoffEnabled(); }

    public static int editorEnabledValue() { return editorEnabled() ? 0 : 1; }
    public static int captureEnabledValue() { return captureEnabled() ? 0 : 1; }
    public static int handoffEnabledValue() { return handoffEnabled() ? 0 : 1; }

    public static LinearLayout buildSettingsView(Context context) {
        return buildSwitches(context);
    }

    /** Each switch uses the same preference key that the parent's generated model must use. */
    public static LinearLayout buildSwitches(Context context) {
        init(context);
        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        addSwitch(container, EDITOR, LocketStrings.t("locket.local_reply_title"),
                LocketStrings.t("locket.reply_routes.reference_detail"));
        addSwitch(container, CAPTURE, LocketStrings.t("locket.reply_routes.capture_title"),
                LocketStrings.t("locket.reply_routes.capture_detail"));
        addSwitch(container, HANDOFF, LocketStrings.t("locket.reply_routes.handoff_title"),
                LocketStrings.t("locket.reply_routes.handoff_detail"));
        return container;
    }

    private static void addSwitch(LinearLayout parent, String key, String title, String detail) {
        Context context = parent.getContext();
        LocketToggleView toggle = new LocketToggleView(context, isEnabled(key));
        toggle.setOnToggleListener(checked -> {
            if (!isApplied(key)) {
                toggle.setChecked(false, true);
                Toast.makeText(context,
                    LocketStrings.t("locket.reply_routes.apply_patch"),
                    Toast.LENGTH_LONG).show();
                return;
            }
            try {
                setEnabled(key, checked);
            } catch (RuntimeException error) {
                toggle.setChecked(!checked, true);
                android.util.Log.w("LocketReplySettings", "Could not update capability", error);
            }
        });
        parent.addView(LocketModal.toggleRow(context, title, toggle), new LinearLayout.LayoutParams(-1, -2));
        TextView description = LocketUiKit.createModalSubtitle(context, detail);
        description.setTextSize(13f);
        description.setPaddingRelative(0, 0, 0, LocketUiKit.dp(context, 8));
        parent.addView(description, new LinearLayout.LayoutParams(-1, -2));
    }
}
