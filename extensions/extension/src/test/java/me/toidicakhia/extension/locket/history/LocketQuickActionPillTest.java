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
package me.toidicakhia.extension.locket.history;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class LocketQuickActionPillTest {

    @Test
    void viewfinderPillShowsBookmarkAndSearchOnly() {
        int mask = LocketQuickActionPill.computeVisibleButtons(
                false, true, true, true, true, true, false);
        assertEquals(LocketQuickActionPill.MASK_BOOKMARK | LocketQuickActionPill.MASK_SEARCH, mask);

        int searchOnly = LocketQuickActionPill.computeVisibleButtons(
                false, true, false, true, true, true, false);
        assertEquals(LocketQuickActionPill.MASK_SEARCH, searchOnly);

        int noneApplied = LocketQuickActionPill.computeVisibleButtons(
                false, false, true, true, true, true, false);
        assertEquals(0, noneApplied);
    }

    @Test
    void historyPillShowsAllThreeForFriendAndHidesVipForOwnMoment() {
        int friendMask = LocketQuickActionPill.computeVisibleButtons(
                true, true, true, true, true, true, false);
        assertEquals(
                LocketQuickActionPill.MASK_BOOKMARK
                        | LocketQuickActionPill.MASK_SEARCH
                        | LocketQuickActionPill.MASK_VIP,
                friendMask);

        int ownMask = LocketQuickActionPill.computeVisibleButtons(
                true, true, true, true, true, true, true);
        assertEquals(LocketQuickActionPill.MASK_BOOKMARK | LocketQuickActionPill.MASK_SEARCH, ownMask);

        int vipToggleOff = LocketQuickActionPill.computeVisibleButtons(
                true, true, true, true, true, false, false);
        assertEquals(LocketQuickActionPill.MASK_BOOKMARK | LocketQuickActionPill.MASK_SEARCH, vipToggleOff);

        int vipOnly = LocketQuickActionPill.computeVisibleButtons(
                true, false, true, true, true, true, false);
        assertEquals(LocketQuickActionPill.MASK_VIP, vipOnly);
    }
}
