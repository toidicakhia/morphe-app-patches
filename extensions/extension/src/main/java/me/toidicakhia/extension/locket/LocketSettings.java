package me.toidicakhia.extension.locket;

import android.content.Context;
import android.content.SharedPreferences;

/** Persistent switches for the Locket Extra menu. */
public final class LocketSettings {

    private static final String PREFERENCES_NAME = "morphe_extra";

    public static final String KEY_UNLOCK_GOLD = "locket_extra_unlock_gold";
    public static final String KEY_FEATURE_GATES = "locket_extra_feature_gates";
    public static final String KEY_FAST_CAMERA = "locket_extra_fast_camera";
    public static final String KEY_DISABLE_TELEMETRY = "locket_extra_disable_telemetry";
    public static final String KEY_PAUSED = "locket_extra_paused";

    private static volatile Context appContext;
    private static volatile boolean goldPatchApplied;
    private static volatile boolean fastCameraPatchApplied;
    private static volatile boolean telemetryPatchApplied;

    private LocketSettings() {
    }

    public static void init(Context context) {
        Context application = context.getApplicationContext();
        appContext = application != null ? application : context;
    }

    /** Called only by the Unlock Locket Gold patch. */
    public static void markGoldPatchApplied() {
        goldPatchApplied = true;
    }

    /** Whether the Gold hooks exist in this APK. */
    public static boolean isGoldPatchApplied() {
        return goldPatchApplied;
    }

    /** Called only by the Faster camera shutter patch. */
    public static void markFastCameraPatchApplied() {
        fastCameraPatchApplied = true;
    }

    /** Whether the camera-capture hooks exist in this APK. */
    public static boolean isFastCameraPatchApplied() {
        return fastCameraPatchApplied;
    }

    /** Called only by the Disable all telemetry patch. */
    public static void markTelemetryPatchApplied() {
        telemetryPatchApplied = true;
    }

    /** Whether the telemetry hooks exist in this APK. */
    public static boolean isTelemetryPatchApplied() {
        return telemetryPatchApplied;
    }

    public static boolean isPaused(Context context) {
        init(context);
        return isPaused();
    }

    public static boolean isPaused() {
        SharedPreferences preferences = preferences();
        return preferences != null && preferences.getBoolean(KEY_PAUSED, false);
    }

    public static boolean isUnlockGold() {
        SharedPreferences preferences = preferences();
        return preferences == null || preferences.getBoolean(KEY_UNLOCK_GOLD, true);
    }

    public static void setUnlockGold(Context context, boolean enabled) {
        setBoolean(context, KEY_UNLOCK_GOLD, enabled);
    }

    public static boolean isForceFeatureGates() {
        SharedPreferences preferences = preferences();
        return preferences == null || preferences.getBoolean(KEY_FEATURE_GATES, true);
    }

    public static void setForceFeatureGates(Context context, boolean enabled) {
        setBoolean(context, KEY_FEATURE_GATES, enabled);
    }

    public static boolean isFastCamera() {
        SharedPreferences preferences = preferences();
        return preferences == null || preferences.getBoolean(KEY_FAST_CAMERA, true);
    }

    public static void setFastCamera(Context context, boolean enabled) {
        setBoolean(context, KEY_FAST_CAMERA, enabled);
    }

    public static boolean isTelemetryDisabled(Context context) {
        init(context);
        return isTelemetryDisabled();
    }

    public static boolean isTelemetryDisabled() {
        SharedPreferences preferences = preferences();
        return preferences == null || preferences.getBoolean(KEY_DISABLE_TELEMETRY, true);
    }

    /** True when the telemetry hooks should block their SDK. Pausing Extra restores stock behaviour. */
    public static boolean isTelemetryBlocked() {
        return !isPaused() && isTelemetryDisabled();
    }

    public static void setTelemetryDisabled(Context context, boolean disabled) {
        setBoolean(context, KEY_DISABLE_TELEMETRY, disabled);
    }

    public static void setPaused(Context context, boolean paused) {
        setBoolean(context, KEY_PAUSED, paused);
    }

    private static void setBoolean(Context context, String key, boolean value) {
        init(context);
        SharedPreferences preferences = preferences();
        if (preferences != null) {
            preferences.edit().putBoolean(key, value).apply();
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
