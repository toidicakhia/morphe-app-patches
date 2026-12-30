// Runtime hooks for the streak / location / time spoof patches.
package me.toidicakhia.extension.locket.spoof;

import android.location.Location;
import me.toidicakhia.extension.locket.LocketSettings;

@SuppressWarnings("unused")
public final class LocketSpoofs {

    private LocketSpoofs() {}

    /**
     * PastMomentStreak.count deserialization hook (m1b.c).
     */
    public static double spoofStreakCount(double original) {
        if (!LocketSettings.STREAK_SPOOF_ENABLED.isActive()) {
            return original;
        }
        int days = LocketSettings.STREAK_SPOOF_DAYS.get();
        return days > 0 ? days : original;
    }

    /**
     * Display-layer streak hook for widget, profile/journal and streak-ring
     * counts, including cached/offline state where the deserializer hook never runs.
     */
    public static long spoofStreakCount(long original) {
        if (!LocketSettings.STREAK_SPOOF_ENABLED.isActive()) {
            return original;
        }
        int days = LocketSettings.STREAK_SPOOF_DAYS.get();
        return days > 0 ? days : original;
    }

    /**
     * Clock-reference hook: every System.currentTimeMillis callable ref.
     */
    public static long nowMillis() {
        if (LocketSettings.TIME_SPOOF_ENABLED.isActive()) {
            long spoofed = LocketSettings.TIME_SPOOF_MILLIS.get();
            if (spoofed > 0L) {
                return spoofed;
            }
        }
        return System.currentTimeMillis();
    }

    /** Hook: a location the app is about to use gets the chosen coordinates when the toggle is on. */
    public static void spoofLocation(Object value) {
        if (value instanceof Location && LocketSettings.LOCATION_SPOOF_ENABLED.isActive()
                && LocketSettings.hasSpoofCoordinates()) {
            Location location = (Location) value;
            location.setLatitude(LocketSettings.getSpoofLatitude());
            location.setLongitude(LocketSettings.getSpoofLongitude());
        }
    }
}
