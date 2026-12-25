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
package me.toidicakhia.extension.warp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WarpPatchesInfoTest {

    @BeforeEach
    void setUp() {
        WarpPatchesInfo.resetForTests();
    }

    @AfterEach
    void tearDown() {
        WarpPatchesInfo.resetForTests();
    }

    @Test
    void metadataListsEveryWarpPatch() {
        assertEquals(16, WarpPatchesInfo.PATCH_COUNT);
        assertEquals(WarpPatchesInfo.PATCH_COUNT, WarpPatchesInfo.getPatches().size());
        Set<Integer> ids = new HashSet<>();
        Set<String> names = new HashSet<>();
        for (WarpPatchesInfo.PatchInfo patch : WarpPatchesInfo.getPatches()) {
            assertTrue(ids.add(patch.id), "duplicate patch id " + patch.id);
            assertTrue(names.add(patch.name), "duplicate patch name " + patch.name);
            assertFalse(patch.description.isEmpty(), "missing description for " + patch.name);
        }
        assertEquals("Bypass SNI censorship", WarpPatchesInfo.getPatches().get(0).name);
        assertEquals("Unlock managed connection modes",
                WarpPatchesInfo.getPatches().get(15).name);
    }

    @Test
    void markAppliedTracksIncludedPatches() {
        assertEquals(0, WarpPatchesInfo.getAppliedCount());
        assertEquals("0 of 16 patches applied", WarpPatchesInfo.formatSummary());

        WarpPatchesInfo.markApplied(WarpPatchesInfo.PATCH_ID_BYPASS_SNI_CENSORSHIP);
        WarpPatchesInfo.markApplied(WarpPatchesInfo.PATCH_ID_DISABLE_ANALYTICS);
        WarpPatchesInfo.markApplied(WarpPatchesInfo.PATCH_ID_BYPASS_SNI_CENSORSHIP);
        // Out-of-range ids are ignored rather than corrupting the mask.
        WarpPatchesInfo.markApplied(-1);
        WarpPatchesInfo.markApplied(WarpPatchesInfo.PATCH_COUNT);

        assertEquals(2, WarpPatchesInfo.getAppliedCount());
        assertTrue(WarpPatchesInfo.isApplied(WarpPatchesInfo.PATCH_ID_BYPASS_SNI_CENSORSHIP));
        assertTrue(WarpPatchesInfo.isApplied(WarpPatchesInfo.PATCH_ID_DISABLE_ANALYTICS));
        assertFalse(WarpPatchesInfo.isApplied(-1));
        assertFalse(WarpPatchesInfo.isApplied(WarpPatchesInfo.PATCH_COUNT));
        assertEquals("2 of 16 patches applied", WarpPatchesInfo.formatSummary());
    }

    @Test
    void statusLabelsAndEntryTitle() {
        assertEquals("applied", WarpPatchesInfoSettings.formatStatus(true));
        assertEquals("not applied", WarpPatchesInfoSettings.formatStatus(false));
        WarpPatchesInfo.PatchInfo first = WarpPatchesInfo.getPatches().get(0);
        assertEquals("Bypass SNI censorship \u2022 not applied",
                WarpPatchesInfoSettings.formatEntryTitle(first));
        WarpPatchesInfo.markApplied(WarpPatchesInfo.PATCH_ID_BYPASS_SNI_CENSORSHIP);
        assertEquals("Bypass SNI censorship \u2022 applied",
                WarpPatchesInfoSettings.formatEntryTitle(first));
    }
}
