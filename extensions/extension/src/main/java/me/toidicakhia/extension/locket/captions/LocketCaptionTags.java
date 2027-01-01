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
// Dynamic caption placeholders: {battery}, {time}, {date} and {streak}.

package me.toidicakhia.extension.locket.captions;

import android.app.Activity;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.LocketStrings;
import me.toidicakhia.extension.locket.camera.LocketCaptureBridge;
import me.toidicakhia.extension.locket.camera.LocketStreakKeeper;
import me.toidicakhia.extension.locket.spoof.LocketSpoofs;

/** Replaces caption placeholders at capture time; values stay fixed for that capture. */
@SuppressWarnings("unused")
public final class LocketCaptionTags {

    static final String TIME_PLACEHOLDER = "{time}";
    static final String DATE_PLACEHOLDER = "{date}";
    static final String STREAK_PLACEHOLDER = "{streak}";

    private static final Runnable LISTENER = () -> onCapture(LocketCaptureBridge.draftId() != null);
    private static volatile boolean reviewing;
    private static volatile long capturedMillis = -1L;
    private static volatile long capturedStreak = -1L;

    private LocketCaptionTags() {}

    /** Hook: MainActivity.onCreate. */
    public static void apply(Activity activity) {
        LocketCaptureBridge.addListener(LISTENER);
    }

    private static void onCapture(boolean underReview) {
        if (underReview && reviewing) {
            return;
        }
        reviewing = underReview;
        if (underReview) {
            capturedMillis = LocketSpoofs.nowMillis();
            capturedStreak = currentStreakDays();
        } else {
            capturedMillis = -1L;
            capturedStreak = -1L;
        }
        LocketCaptionPresets.refreshBattery();
    }

    /** True when the text uses any dynamic placeholder. */
    static boolean hasPlaceholder(String text) {
        if (text == null) {
            return false;
        }
        return text.contains(LocketBatteryTag.PLACEHOLDER)
                || text.contains(TIME_PLACEHOLDER)
                || text.contains(DATE_PLACEHOLDER)
                || text.contains(STREAK_PLACEHOLDER);
    }

    /** Fills battery and, when the dynamic-tag patch is active, time/date/streak. */
    static String fill(String text) {
        if (text == null) {
            return null;
        }
        String result = LocketBatteryTag.fill(text);
        if (!LocketSettings.CAPTION_TAGS.isActive()) {
            return result;
        }
        long millis = capturedMillis > 0L ? capturedMillis : LocketSpoofs.nowMillis();
        long streak = capturedStreak >= 0L ? capturedStreak : currentStreakDays();
        return fillAt(result, millis, streak, TimeZone.getDefault());
    }

    /** Pure placeholder replacement for tests. */
    static String fillAt(String text, long epochMillis, long streakDays, TimeZone zone) {
        if (text == null) {
            return null;
        }
        String result = text;
        if (result.contains(TIME_PLACEHOLDER)) {
            result = result.replace(TIME_PLACEHOLDER, format("HH:mm", epochMillis, zone));
        }
        if (result.contains(DATE_PLACEHOLDER)) {
            result = result.replace(DATE_PLACEHOLDER, format("dd/MM/yyyy", epochMillis, zone));
        }
        if (result.contains(STREAK_PLACEHOLDER)) {
            result = result.replace(STREAK_PLACEHOLDER, formatStreak(streakDays));
        }
        return result;
    }

    static String format(String pattern, long epochMillis, TimeZone zone) {
        SimpleDateFormat format = new SimpleDateFormat(pattern, Locale.US);
        format.setTimeZone(zone);
        return format.format(new Date(epochMillis));
    }

    static String formatStreak(long days) {
        return days > 0L ? LocketStrings.t("locket.d_days", days) : "?";
    }

    private static long currentStreakDays() {
        long real = LocketStreakKeeper.currentStreakDays();
        long shown = LocketSpoofs.spoofStreakCount(real);
        return shown > 0L ? shown : real;
    }
}
