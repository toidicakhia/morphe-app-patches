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
// Tests for Locket camera self-timer layout math.

package me.toidicakhia.extension.locket.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LocketTimerTest {

    @Test
    void rightMarginMeasuresDistanceFromDecorRightEdge() {
        // 1080px screen, decor at x=0, preview right edge at 1040px, 36px inset -> rightMargin = 76px
        assertEquals(76, LocketTimer.computeRightMargin(1080, 0, 1040, 36));
        // Clamped non-negative if preview exceeds decor
        assertEquals(0, LocketTimer.computeRightMargin(1080, 0, 1120, 12));
    }

    @Test
    void rightMarginAccountsForNonZeroDecorOffset() {
        // Split-screen right half: decorWidth=540, decorLocX=540, previewRight=1060, margin=16 -> 36px
        assertEquals(36, LocketTimer.computeRightMargin(540, 540, 1060, 16));
    }

    @Test
    void computeEndMarginMirrorsInRtl() {
        assertEquals(76, LocketTimer.computeEndMargin(1080, 0, 40, 1040, 36, false));
        assertEquals(76, LocketTimer.computeEndMargin(1080, 0, 40, 1040, 36, true));
    }

    @Test
    void countdownSessionCanStartBeCancelledAndRestarted() {
        LocketTimer.CountdownSession session = new LocketTimer.CountdownSession();
        assertFalse(session.isRunning());
        assertTrue(session.start());
        assertTrue(session.isRunning());
        assertFalse(session.start(), "Duplicate start while running must be ignored");

        assertTrue(session.shouldUpdateDisplayedSeconds(3));
        assertFalse(session.shouldUpdateDisplayedSeconds(3), "Same second should not re-announce");
        assertTrue(session.shouldUpdateDisplayedSeconds(2));

        assertTrue(session.cancel());
        assertFalse(session.isRunning());
        assertTrue(session.isCancelled());
        assertFalse(session.cancel(), "Second cancel when idle returns false");

        assertTrue(session.start(), "Restart after cancel succeeds");
        assertTrue(session.shouldUpdateDisplayedSeconds(3));
        session.complete();
        assertFalse(session.isRunning());
    }

    @Test
    void nextDurationSecondsCyclesThreeFiveTen() {
        assertEquals(5, LocketTimer.nextDurationSeconds(3));
        assertEquals(10, LocketTimer.nextDurationSeconds(5));
        assertEquals(3, LocketTimer.nextDurationSeconds(10));
        assertEquals(3, LocketTimer.nextDurationSeconds(99));
    }
}
