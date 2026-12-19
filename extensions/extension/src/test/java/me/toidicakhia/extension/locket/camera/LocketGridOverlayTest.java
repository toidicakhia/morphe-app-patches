/*
 * Copyright (C) 2026 toidicakhia
 * Copyright (C) 2026 RyuuseiAkira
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
// Unit tests for LocketGridOverlay legacy fallback gating.

package me.toidicakhia.extension.locket.camera;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LocketGridOverlayTest {

    @Test
    void legacyOverlayDisabledWheneverDrawerPatchIsApplied() {
        assertFalse(LocketGridOverlay.shouldUseLegacyOverlay(true, false, true));
        assertFalse(LocketGridOverlay.shouldUseLegacyOverlay(true, true, true));
        assertFalse(LocketGridOverlay.shouldUseLegacyOverlay(true, false, false));
    }

    @Test
    void legacyOverlayOnlyActiveInStandaloneUnpausedEnabledMode() {
        assertTrue(LocketGridOverlay.shouldUseLegacyOverlay(false, false, true));
        assertFalse(LocketGridOverlay.shouldUseLegacyOverlay(false, true, true));
        assertFalse(LocketGridOverlay.shouldUseLegacyOverlay(false, false, false));
    }
}
