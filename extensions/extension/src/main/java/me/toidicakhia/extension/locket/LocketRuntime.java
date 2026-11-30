package me.toidicakhia.extension.locket;

import android.os.Bundle;

import java.util.Map;

/**
 * Native overrides for Locket's Remote Config constants.
 *
 * <p>React Native Firebase sends the whole config cache to JavaScript as
 * constants, where {@code remoteConfig().getBoolean(key)} reads it. Replacing
 * the two override entries here is enough to make Locket's own
 * {@code androidGoldSubscriptionOverride()} and
 * {@code androidFeatureGatesOverride()} getters follow the Extra switches.
 */
@SuppressWarnings("unused")
public final class LocketRuntime {

    private static final String GOLD_KEY = "android_gold_subscription_override";
    private static final String FEATURE_GATES_KEY = "android_feature_gates_override";

    private LocketRuntime() {
    }

    /** Called from the RNFirebase config constants builder before it returns. */
    public static void overrideConfigValues(Map values) {
        if (values == null) {
            return;
        }

        boolean paused = LocketSettings.isPaused();
        values.put(GOLD_KEY, configValue(!paused && LocketSettings.isUnlockGold()));
        values.put(
                FEATURE_GATES_KEY,
                configValue(!paused && LocketSettings.isForceFeatureGates())
        );
    }

    private static Bundle configValue(boolean enabled) {
        Bundle value = new Bundle(2);
        value.putString("value", enabled ? "true" : "false");
        value.putString("source", "remote");
        return value;
    }
}
