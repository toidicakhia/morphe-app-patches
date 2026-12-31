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
package me.toidicakhia.extension.wifikey;

import android.widget.LinearLayout;
import me.toidicakhia.extension.shared.ui.ExtraSettingsActivity;

/**
 * WiFi Master Extra settings screen: runtime switches for the patched WiFi
 * Master features (ads, telemetry, prompts, updates, identifiers and dark mode).
 */
public final class WiFiKeyExtraActivity extends ExtraSettingsActivity {

    @Override
    protected String screenTitle() {
        return "WiFi Master Extra";
    }

    @Override
    protected int backgroundColor() {
        return 0xFFF5F7FA;
    }

    @Override
    protected int cardStrokeColor() {
        return 0xFFE2E6EE;
    }

    @Override
    protected int textPrimaryColor() {
        return 0xFF1B1C20;
    }

    @Override
    protected int textSecondaryColor() {
        return 0xFF5C5F6A;
    }

    @Override
    protected int accentColor() {
        return 0xFF2F8FEB;
    }

    @Override
    protected void buildContent(LinearLayout content) {
        WiFiKeyExtraPreferences.init(this);

        addSection(content, "Ads & tracking");
        addToggle(content, "Remove ads",
                "Removes splash, interstitial, banner and native ads, including WebView-triggered ads.",
                WiFiKeyExtraSettings.REMOVE_ADS);
        addToggle(content, "Disable analytics / telemetry",
                "Stops the app's analytics agent and telemetry uploads. Firebase collection stays disabled by the patched manifest.",
                WiFiKeyExtraSettings.DISABLE_ANALYTICS);
        addToggle(content, "Block installed-app list upload",
                "Stops the installed-app list from being uploaded through analytics event 005022.",
                WiFiKeyExtraSettings.BLOCK_APP_LIST_UPLOAD);

        addSection(content, "Privacy & security");
        addToggle(content, "Block Wi-Fi password upload",
                "Stops ShareApTask from sending the connected Wi-Fi password to the cloud share endpoint.",
                WiFiKeyExtraSettings.BLOCK_KEY_SHARE);
        addToggle(content, "Spoof device identifiers",
                "Returns constant Android ID, Wi-Fi MAC, IMEI and empty cell tower identifiers.",
                WiFiKeyExtraSettings.SPOOF_DEVICE_IDENTIFIERS);
        addToggle(content, "Hide root status",
                "Reports the device as not rooted, skipping su binary detection.",
                WiFiKeyExtraSettings.HIDE_ROOT_STATUS);
        addToggle(content, "Save Wi-Fi passwords to system settings",
                "Offers Android's add-network prompt after a successful connection so the password is stored in system settings.",
                WiFiKeyExtraSettings.SAVE_PASSWORD_TO_SYSTEM);

        addSection(content, "Prompts & updates");
        addToggle(content, "Disable in-app update check",
                "Skips the Play Core update check and update prompts on startup, resume and Latest Version.",
                WiFiKeyExtraSettings.DISABLE_UPDATE_CHECK);
        addToggle(content, "Skip rating and in-app review prompts",
                "Suppresses the automatic Play Store rating / in-app review prompt after connecting.",
                WiFiKeyExtraSettings.SKIP_REVIEW_PROMPTS);
        addToggle(content, "Skip region check",
                "Reports a non-CN region immediately instead of probing the region endpoint.",
                WiFiKeyExtraSettings.SKIP_REGION_CHECK);
        addToggle(content, "Skip foreground splash screen",
                "Skips the ad splash activity shown when returning to the app.",
                WiFiKeyExtraSettings.SKIP_HOT_SPLASH);
        addToggle(content, "Disable push notifications",
                "Drops incoming Firebase push messages, token refreshes and local random push scheduling.",
                WiFiKeyExtraSettings.DISABLE_PUSH_NOTIFICATIONS);

        addSection(content, "Appearance & extras");
        addToggle(content, "Follow system dark mode",
                "Uses a dark Compose palette and recolours native views while the system is in night mode. Restart WiFi Master after changing this switch.",
                WiFiKeyExtraSettings.FOLLOW_SYSTEM_DARK_MODE);
        addToggle(content, "Spoof purchase success",
                "Reports a successful purchase to the WebView pay page without Play billing. The entitlement is verified by the app's server.",
                WiFiKeyExtraSettings.SPOOF_PURCHASE);

        addResetSection(content,
                "Restores every WiFi Master Extra switch to its default (on). Features take effect the next time the app checks them.",
                () -> WiFiKeyExtraSettings.reset(this));
    }
}
