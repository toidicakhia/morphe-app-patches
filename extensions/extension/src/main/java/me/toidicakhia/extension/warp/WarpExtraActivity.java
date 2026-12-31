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

import android.app.AlertDialog;
import android.widget.LinearLayout;
import android.widget.TextView;
import me.toidicakhia.extension.shared.ui.ExtraSettingsActivity;

/**
 * 1.1.1.1 Extra settings screen: runtime switches for the patched 1.1.1.1
 * features plus shortcuts to the Custom SNI and Turn-off action settings.
 */
public final class WarpExtraActivity extends ExtraSettingsActivity {

    @Override
    protected String screenTitle() {
        return "1.1.1.1 Extra";
    }

    @Override
    protected int backgroundColor() {
        return 0xFFF9F9FA;
    }

    @Override
    protected int cardStrokeColor() {
        return 0xFFE4E4E9;
    }

    @Override
    protected int textPrimaryColor() {
        return 0xFF1C1C1C;
    }

    @Override
    protected int textSecondaryColor() {
        return 0xFF6B6B70;
    }

    @Override
    protected int accentColor() {
        return 0xFF3372EE;
    }

    @Override
    protected void buildContent(LinearLayout content) {
        WarpExtraPreferences.init(this);

        addSection(content, "Connection");
        addValueRow(
                content,
                "Custom SNI",
                "MASQUE TLS SNI hostname used by the tunnel. Opens the same editor as Settings > Advanced.",
                WarpSniRuntime.getConfiguredHostname(this),
                valueView -> WarpSniSettings.showDialog(this, valueView));
        final TextView turnOffValue = addValueRow(
                content,
                "Turn-off action",
                "Action applied directly when the VPN is switched off.",
                WarpTurnOffSettings.actionLabel(WarpTurnOffSettings.getAction(this)),
                valueView -> showTurnOffDialog(valueView));

        addSection(content, "Runtime switches");
        addToggle(content, "Disable update nag",
                "Skips the Play update prompts from AppUpdateManager.",
                WarpExtraSettings.DISABLE_UPDATE_NAG);
        addToggle(content, "Disable SSL pinning",
                "Bypasses OkHttp certificate pinning for TLS inspection.",
                WarpExtraSettings.DISABLE_SSL_PINNING);
        addToggle(content, "Spoof WARP+ unlimited UI",
                "Shows every account as WARP+ unlimited.",
                WarpExtraSettings.SPOOF_WARP_PLUS);
        addToggle(content, "Hide upsell & referral UI",
                "Hides WARP+ subscribe, invite, refer-friend and share promo UI.",
                WarpExtraSettings.HIDE_UPSELL);
        addToggle(content, "Unlock managed connection modes",
                "Clears the managed/administrator lock fields on AppConfiguration.",
                WarpExtraSettings.UNLOCK_CONNECTION_MODES);
        addToggle(content, "Bypass manage-devices gate",
                "Forces all RolePermissions flags true so parent-device management stays enabled.",
                WarpExtraSettings.BYPASS_MANAGE_DEVICES_GATE);
        addToggle(content, "Managed device posture bypass",
                "Bypasses the tunnel-enable policy gate and reports always-on/switch-locked false.",
                WarpExtraSettings.MANAGED_DEVICE_POSTURE_BYPASS);

        addResetSection(content,
                "Restores every 1.1.1.1 Extra switch to its default (on) and Turn-off action to "
                        + "Ask every time. Custom SNI is left unchanged.",
                () -> {
                    WarpExtraSettings.reset(this);
                    WarpTurnOffSettings.saveAction(this, WarpTurnOffSettings.ACTION_ASK);
                    turnOffValue.setText(WarpTurnOffSettings.actionLabel(WarpTurnOffSettings.ACTION_ASK));
                });
    }

    private void showTurnOffDialog(TextView valueView) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        String current = WarpTurnOffSettings.getAction(this);
        String[] actions = WarpTurnOffSettings.ACTIONS;
        String[] labels = new String[actions.length];
        int checked = 0;
        for (int i = 0; i < actions.length; i++) {
            labels[i] = WarpTurnOffSettings.actionLabel(actions[i]);
            if (actions[i].equals(current)) {
                checked = i;
            }
        }
        new AlertDialog.Builder(this)
                .setTitle("Turn-off action")
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    String selected = actions[which];
                    WarpTurnOffSettings.saveAction(this, selected);
                    valueView.setText(WarpTurnOffSettings.actionLabel(selected));
                    dialog.dismiss();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
