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
package me.toidicakhia.extension.patchesmenu;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SettingsRowsTest {

    @Test
    void buildRowAccessibilityTextMergesTitleBadgeAndDescriptionCleanly() {
        assertEquals(
                "Unlock Locket Gold",
                SettingsRows.buildRowAccessibilityText("Unlock Locket Gold", "", null)
        );
        assertEquals(
                "Unlock Locket Gold. Treats this account as Gold.",
                SettingsRows.buildRowAccessibilityText(
                        "Unlock Locket Gold", "Treats this account as Gold.", null)
        );
        assertEquals(
                "Unlock Locket Gold, Restart. Treats this account as Gold.",
                SettingsRows.buildRowAccessibilityText(
                        "Unlock Locket Gold", "Treats this account as Gold.", "Restart")
        );
        assertEquals(
                "High refresh rate, Live",
                SettingsRows.buildRowAccessibilityText("High refresh rate", null, "Live")
        );
    }

    @Test
    void withAlphaClampsOutOfRangeValues() {
        assertEquals(0x00E8B84B, SettingsStyle.withAlpha(0xFFE8B84B, -0.5f));
        assertEquals(0xFFE8B84B, SettingsStyle.withAlpha(0xFF000000 | 0xE8B84B, 1.5f));
        assertEquals(0x80E8B84B, SettingsStyle.withAlpha(0xFFE8B84B, 0.5f));
    }
}
