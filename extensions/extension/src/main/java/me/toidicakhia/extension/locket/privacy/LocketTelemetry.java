// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "telemetry-8decfa": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.extension.locket.privacy;

import android.content.Context;

import me.toidicakhia.extension.locket.LocketSettings;

@SuppressWarnings("unused")
public final class LocketTelemetry {

    private LocketTelemetry() {
    }

    public static void apply(Context context) {
        LocketSettings.init(context);
        boolean enabled = !LocketSettings.isTelemetryBlocked();
        setFirebaseAnalytics(context, enabled);
        setCrashlytics(enabled);
        setPerformance(enabled);
    }

    public static Boolean disabledSessionEnabled() {
        return Boolean.FALSE;
    }

    public static Double disabledSessionSamplingRate() {
        return 0.0d;
    }

    public static Object nullResult() {
        return null;
    }

    private static void setFirebaseAnalytics(Context context, boolean enabled) {
        try {
            Class<?> clazz = Class.forName("com.google.firebase.analytics.FirebaseAnalytics");
            Object instance = clazz.getMethod("getInstance", Context.class).invoke(null, context);
            try {
                clazz.getMethod("e", boolean.class).invoke(instance, enabled);
            } catch (NoSuchMethodException ignored) {
                clazz.getMethod("setAnalyticsCollectionEnabled", boolean.class)
                        .invoke(instance, enabled);
            }
        } catch (Throwable ignored) {

        }
    }

    private static void setCrashlytics(boolean enabled) {
        try {
            Class<?> clazz = Class.forName("com.google.firebase.crashlytics.FirebaseCrashlytics");
            Object instance = clazz.getMethod("getInstance").invoke(null);
            clazz.getMethod("setCrashlyticsCollectionEnabled", boolean.class)
                    .invoke(instance, enabled);
        } catch (Throwable ignored) {

        }
    }

    private static void setPerformance(boolean enabled) {
        try {

            Class<?> clazz = Class.forName("Pd.e");
            Object instance = clazz.getMethod("c").invoke(null);
            clazz.getMethod("g", Boolean.class).invoke(instance, enabled);
        } catch (Throwable ignored) {

        }
    }
}
