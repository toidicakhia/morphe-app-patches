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
package me.toidicakhia.extension.locket.extra;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import me.toidicakhia.extension.locket.LocketSettings;

import org.junit.jupiter.api.Test;

class LocketExtraDialogValidationTest {

    @Test
    void timeSpoofValidationEnforcesStrictCalendarAndFormat() {
        assertNull(LocketExtraDialog.validateTimeSpoofInput(""));
        assertNull(LocketExtraDialog.validateTimeSpoofInput("   "));
        assertNull(LocketExtraDialog.validateTimeSpoofInput(null));
        assertEquals(0L, LocketExtraDialog.parseTimeSpoofMillis(""));

        assertNull(LocketExtraDialog.validateTimeSpoofInput("2026-12-25 09:30"));
        long parsed = LocketExtraDialog.parseTimeSpoofMillis("2026-12-25 09:30");
        assertTrue(parsed > 0L);
        assertEquals("2026-12-25 09:30", LocketExtraDialog.formatTimeSpoofInput(parsed));

        // Leap year valid vs non-leap year rejected by lenient=false
        assertNull(LocketExtraDialog.validateTimeSpoofInput("2024-02-29 23:59"));
        assertNotNull(LocketExtraDialog.validateTimeSpoofInput("2025-02-29 12:00"));
        assertNotNull(LocketExtraDialog.validateTimeSpoofInput("2026-13-01 10:00"));
        assertNotNull(LocketExtraDialog.validateTimeSpoofInput("2026-04-31 10:00"));
        assertNotNull(LocketExtraDialog.validateTimeSpoofInput("2026-12-25 25:00"));
        assertNotNull(LocketExtraDialog.validateTimeSpoofInput("2026-12-25 09:60"));

        // Malformed strings and trailing garbage must be rejected without silent 0 reset
        assertNotNull(LocketExtraDialog.validateTimeSpoofInput("2026-12-25"));
        assertNotNull(LocketExtraDialog.validateTimeSpoofInput("2026-12-25 09:30abc"));
        assertNotNull(LocketExtraDialog.validateTimeSpoofInput("not a date"));
        assertNotNull(LocketExtraDialog.validateTimeSpoofInput("1969-12-31 00:00"));

        assertThrows(IllegalArgumentException.class,
                () -> LocketExtraDialog.parseTimeSpoofMillis("2026-02-30 12:00"));
    }

    @Test
    void streakDaysValidationRejectsInvalidAndOutOfRangeValues() {
        assertNull(LocketExtraDialog.validateStreakDaysInput(""));
        assertNull(LocketExtraDialog.validateStreakDaysInput("   "));
        assertEquals(0, LocketExtraDialog.parseStreakDays(""));

        assertNull(LocketExtraDialog.validateStreakDaysInput("0"));
        assertEquals(0, LocketExtraDialog.parseStreakDays("0"));
        assertNull(LocketExtraDialog.validateStreakDaysInput("365"));
        assertEquals(365, LocketExtraDialog.parseStreakDays("365"));
        assertNull(LocketExtraDialog.validateStreakDaysInput("36500"));
        assertEquals(36500, LocketExtraDialog.parseStreakDays("36500"));

        assertNotNull(LocketExtraDialog.validateStreakDaysInput("-1"));
        assertNotNull(LocketExtraDialog.validateStreakDaysInput("36501"));
        assertNotNull(LocketExtraDialog.validateStreakDaysInput("9999999999999"));
        assertNotNull(LocketExtraDialog.validateStreakDaysInput("12.5"));
        assertNotNull(LocketExtraDialog.validateStreakDaysInput("abc"));

        assertThrows(IllegalArgumentException.class,
                () -> LocketExtraDialog.parseStreakDays("abc"));
    }

    @Test
    void spoofCoordinatesValidationEnforcesBoundsAndSyntax() {
        assertNull(LocketExtraDialog.validateSpoofCoordinatesInput(""));
        assertNull(LocketExtraDialog.validateSpoofCoordinatesInput("  "));
        assertNull(LocketExtraDialog.parseSpoofCoordinates(""));

        assertNull(LocketExtraDialog.validateSpoofCoordinatesInput("35.6762, 139.6503"));
        assertArrayEquals(
                new double[]{35.6762, 139.6503},
                LocketExtraDialog.parseSpoofCoordinates("35.6762, 139.6503"),
                1e-6
        );
        assertNull(LocketExtraDialog.validateSpoofCoordinatesInput("-90 180"));
        assertNull(LocketExtraDialog.validateSpoofCoordinatesInput("90, -180"));

        assertNotNull(LocketExtraDialog.validateSpoofCoordinatesInput("35.6762"));
        assertNotNull(LocketExtraDialog.validateSpoofCoordinatesInput("35.6762, 139.6503, 10"));
        assertNotNull(LocketExtraDialog.validateSpoofCoordinatesInput(", 35.6762, 139.6503"));
        assertNotNull(LocketExtraDialog.validateSpoofCoordinatesInput("90.1, 0"));
        assertNotNull(LocketExtraDialog.validateSpoofCoordinatesInput("-90.1, 0"));
        assertNotNull(LocketExtraDialog.validateSpoofCoordinatesInput("0, 180.1"));
        assertNotNull(LocketExtraDialog.validateSpoofCoordinatesInput("0, -180.1"));
        assertNotNull(LocketExtraDialog.validateSpoofCoordinatesInput("NaN, 0"));
        assertNotNull(LocketExtraDialog.validateSpoofCoordinatesInput("Infinity, 0"));
        assertNotNull(LocketExtraDialog.validateSpoofCoordinatesInput("tokyo, japan"));

        assertThrows(IllegalArgumentException.class,
                () -> LocketExtraDialog.parseSpoofCoordinates("91, 0"));
    }

    @Test
    void zoomTapStopsValidationEnforcesRangeCountAndTokens() {
        assertNull(LocketExtraDialog.validateZoomTapStopsInput(""));
        assertNull(LocketExtraDialog.validateZoomTapStopsInput("0.5 1 2 3 5"));
        assertNull(LocketExtraDialog.validateZoomTapStopsInput("0.5x, 1x, 2X, 10"));
        assertEquals(
                Arrays.asList(0.5f, 1.0f, 2.0f, 10.0f),
                LocketSettings.parseZoomTapStops(
                        LocketExtraDialog.normalizeZoomTapStopsInput("0.5x, 1x, 2X, 10"))
        );
        assertEquals("", LocketExtraDialog.normalizeZoomTapStopsInput(null));
        assertNull(LocketExtraDialog.validateZoomTapStopsInput("0.1 0.5 1 1.5 2 3 5 20"));

        // Duplicates don't exceed unique count of 8
        assertNull(LocketExtraDialog.validateZoomTapStopsInput("1 1 2 2 3"));

        // 9 unique stops exceeds max 8
        assertNotNull(LocketExtraDialog.validateZoomTapStopsInput("0.5 1 1.5 2 2.5 3 4 5 6"));
        // Out of range / malformed tokens
        assertNotNull(LocketExtraDialog.validateZoomTapStopsInput("0 1 2"));
        assertNotNull(LocketExtraDialog.validateZoomTapStopsInput("0.05 1"));
        assertNotNull(LocketExtraDialog.validateZoomTapStopsInput("1 25"));
        assertNotNull(LocketExtraDialog.validateZoomTapStopsInput("1 abc 2"));
        assertNotNull(LocketExtraDialog.validateZoomTapStopsInput("x"));
        assertNotNull(LocketExtraDialog.validateZoomTapStopsInput(",,,"));
    }

    @Test
    void customQuickReactionsValidationEnforcesCountAndTokenLength() {
        assertNull(LocketExtraDialog.validateCustomQuickReactionsInput(""));
        assertNull(LocketExtraDialog.validateCustomQuickReactionsInput("   "));
        assertNull(LocketExtraDialog.validateCustomQuickReactionsInput(
                "\uD83D\uDC9B \uD83D\uDD25 \uD83D\uDE02 \uD83D\uDC4D"));

        // 20 unique tokens allowed
        StringBuilder twenty = new StringBuilder();
        for (int i = 1; i <= 20; i++) {
            if (i > 1) twenty.append(' ');
            twenty.append("e").append(i);
        }
        assertNull(LocketExtraDialog.validateCustomQuickReactionsInput(twenty.toString()));

        // 21 unique tokens rejected
        twenty.append(" e21");
        assertNotNull(LocketExtraDialog.validateCustomQuickReactionsInput(twenty.toString()));

        // Token > 64 chars rejected
        StringBuilder longToken = new StringBuilder();
        for (int i = 0; i < 65; i++) {
            longToken.append('a');
        }
        assertNotNull(LocketExtraDialog.validateCustomQuickReactionsInput(longToken.toString()));

        // Punctuation-only separator input rejected
        assertNotNull(LocketExtraDialog.validateCustomQuickReactionsInput(",,,"));
    }

    @Test
    void pluralFormattingAndFriendlyDisplayNamesAreAccurate() {
        assertEquals("1 second", LocketExtraDialog.formatSeconds(1));
        assertEquals("2 seconds", LocketExtraDialog.formatSeconds(2));
        assertEquals("60 seconds", LocketExtraDialog.formatSeconds(60));

        assertEquals("1 minute", LocketExtraDialog.formatMinutes(1));
        assertEquals("8 minutes", LocketExtraDialog.formatMinutes(8));

        assertEquals("1 day", LocketExtraDialog.formatDays(1));
        assertEquals("100 days", LocketExtraDialog.formatDays(100));

        assertEquals("Immediately", LocketExtraDialog.biometricTimeoutDescription(0));
        assertEquals("30 seconds", LocketExtraDialog.biometricTimeoutDescription(30));
        assertEquals("1 minute", LocketExtraDialog.biometricTimeoutDescription(60));
        assertEquals("5 minutes", LocketExtraDialog.biometricTimeoutDescription(300));

        assertEquals("No overrides \u2014 stock values",
                LocketExtraDialog.formatOverridesDescription(0));
        assertEquals("1 override active", LocketExtraDialog.formatOverridesDescription(1));
        assertEquals("3 overrides active", LocketExtraDialog.formatOverridesDescription(3));

        assertEquals("No saved drafts yet.",
                LocketExtraDialog.formatSavedDraftsDescription(0, 20));
        assertEquals("1 of 20 drafts saved.",
                LocketExtraDialog.formatSavedDraftsDescription(1, 20));
        assertEquals("2 of 20 drafts saved.",
                LocketExtraDialog.formatSavedDraftsDescription(2, 20));

        assertEquals("System", LocketExtraDialog.fontDisplayName(""));
        assertEquals("System", LocketExtraDialog.fontDisplayName(null));
        assertEquals("Sans serif", LocketExtraDialog.fontDisplayName("sans-serif"));
        assertEquals("Condensed", LocketExtraDialog.fontDisplayName("sans-serif-condensed"));
        assertEquals("Light", LocketExtraDialog.fontDisplayName("sans-serif-light"));
        assertEquals("Medium", LocketExtraDialog.fontDisplayName("sans-serif-medium"));
        assertEquals("Monospace", LocketExtraDialog.fontDisplayName("monospace"));
        assertEquals("Serif", LocketExtraDialog.fontDisplayName("serif"));
        assertEquals("Cursive", LocketExtraDialog.fontDisplayName("cursive"));
        assertEquals("custom-font", LocketExtraDialog.fontDisplayName("custom-font"));
    }
}
