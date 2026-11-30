package me.toidicakhia.extension.locket;

import android.content.Context;
import android.content.SharedPreferences;

/** Persistent switches for the Locket Extra menu. */
public final class LocketSettings {

    private static final String PREFERENCES_NAME = "morphe_extra";

    // Reserved for the runtime hooks added in the next phase.
    public static final String KEY_UNLOCK_GOLD = "locket_extra_unlock_gold";
    public static final String KEY_FEATURE_GATES = "locket_extra_feature_gates";
    public static final String KEY_SPOOF_CERT = "locket_extra_spoof_cert";
    public static final String KEY_BYPASS_PINNING = "locket_extra_bypass_pinning";
    public static final String KEY_FLOATING_BUTTON = "locket_extra_floating_button";
    public static final String KEY_HOTSPOT = "locket_extra_hotspot";
    public static final String KEY_PAUSED = "locket_extra_paused";

    private static volatile Context appContext;

    private LocketSettings() {
    }

    public static void init(Context context) {
        Context application = context.getApplicationContext();
        appContext = application != null ? application : context;
    }

    public static boolean isPaused(Context context) {
        init(context);
        SharedPreferences preferences = preferences();
        return preferences != null && preferences.getBoolean(KEY_PAUSED, false);
    }

    public static void setPaused(Context context, boolean paused) {
        init(context);
        SharedPreferences preferences = preferences();
        if (preferences != null) {
            preferences.edit().putBoolean(KEY_PAUSED, paused).apply();
        }
    }

    public static void resetToDefaults(Context context) {
        init(context);
        SharedPreferences preferences = preferences();
        if (preferences != null) {
            preferences.edit().clear().apply();
        }
    }

    private static SharedPreferences preferences() {
        Context context = appContext;
        return context == null
                ? null
                : context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
    }
}
