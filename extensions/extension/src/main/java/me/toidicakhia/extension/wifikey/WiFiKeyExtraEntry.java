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

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/** Process-start preference binding and the settings-row click entry for WiFi Master Extra. */
public final class WiFiKeyExtraEntry {
    private static final String TAG = "WiFiKeyExtra";

    private WiFiKeyExtraEntry() {}

    /** Injected into {@code WifiApp.onCreate()} to bind the Extra preferences early. */
    public static void install(Context context) {
        WiFiKeyExtraPreferences.init(context);
    }

    /** Opens the WiFi Master Extra screen from the App Settings preference row. */
    public static void open(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        try {
            WiFiKeyExtraPreferences.init(activity);
            activity.startActivity(new Intent(activity, WiFiKeyExtraActivity.class));
        } catch (Throwable t) {
            Log.w(TAG, "Unable to open WiFi Master Extra settings", t);
        }
    }
}
