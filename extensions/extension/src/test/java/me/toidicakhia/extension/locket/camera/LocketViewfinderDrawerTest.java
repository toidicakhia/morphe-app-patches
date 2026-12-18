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
// Unit tests for LocketViewfinderDrawer tool ordering, responsive layout scale, badges, and EV cycling.

package me.toidicakhia.extension.locket.camera;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

class LocketViewfinderDrawerTest {

    // ------------------------------------------------------------------
    // 1. Ordered visible tool list respecting per-icon & patch toggles
    // ------------------------------------------------------------------

    @Test
    void visibleToolsMaintainBottomToTopOrderWhenAllEnabled() {
        int[] icons = LocketViewfinderDrawer.resolveVisibleIcons(
                true,  // drawerApplied
                false, // paused
                true,  // iconsVisible
                true,  // showExposure
                true,  // gridApplied
                true,  // showGrid
                true,  // timerApplied
                true,  // showTimer
                true,  // micApplied
                true,  // showMic
                true,  // draftsActive
                true   // showDrafts
        );
        assertArrayEquals(new int[]{
                LocketViewfinderDrawer.BTN_EXPOSURE,
                LocketViewfinderDrawer.BTN_GRID,
                LocketViewfinderDrawer.BTN_TIMER,
                LocketViewfinderDrawer.BTN_MIC,
                LocketViewfinderDrawer.BTN_DRAFTS
        }, icons);
    }

    @Test
    void visibleToolsRespectPerIconTogglesAndPatchAppliedGates() {
        // Disable Exposure & Mic toggles; Timer patch not applied -> only Grid & Drafts remain.
        int[] icons = LocketViewfinderDrawer.resolveVisibleIcons(
                true,  // drawerApplied
                false, // paused
                true,  // iconsVisible
                false, // showExposure
                true,  // gridApplied
                true,  // showGrid
                false, // timerApplied
                true,  // showTimer
                true,  // micApplied
                false, // showMic
                true,  // draftsActive
                true   // showDrafts
        );
        assertArrayEquals(new int[]{
                LocketViewfinderDrawer.BTN_GRID,
                LocketViewfinderDrawer.BTN_DRAFTS
        }, icons);

        // Drafts inactive hides Drafts even when toggle is true.
        int[] withoutDrafts = LocketViewfinderDrawer.resolveVisibleIcons(
                true, false, true,
                true, true, true, true, true, true, true, false, true
        );
        assertArrayEquals(new int[]{
                LocketViewfinderDrawer.BTN_EXPOSURE,
                LocketViewfinderDrawer.BTN_GRID,
                LocketViewfinderDrawer.BTN_TIMER,
                LocketViewfinderDrawer.BTN_MIC
        }, withoutDrafts);
    }

    @Test
    void visibleToolsEmptyWhenPausedOrMasterHiddenOrUnapplied() {
        assertEquals(0, LocketViewfinderDrawer.resolveVisibleIcons(
                false, false, true, true, true, true, true, true, true, true, true, true).length);
        assertEquals(0, LocketViewfinderDrawer.resolveVisibleIcons(
                true, true, true, true, true, true, true, true, true, true, true, true).length);
        assertEquals(0, LocketViewfinderDrawer.resolveVisibleIcons(
                true, false, false, true, true, true, true, true, true, true, true, true).length);
        assertEquals(0, LocketViewfinderDrawer.resolveVisibleIcons(
                true, false, true, false, true, false, true, false, true, false, true, false).length);
    }

    @Test
    void draftsIconVisibilityMatchesSuppressionGate() {
        assertTrue(LocketViewfinderDrawer.isDraftsIconVisible(true, false, true, true, true));
        assertFalse(LocketViewfinderDrawer.isDraftsIconVisible(false, false, true, true, true));
        assertFalse(LocketViewfinderDrawer.isDraftsIconVisible(true, true, true, true, true));
        assertFalse(LocketViewfinderDrawer.isDraftsIconVisible(true, false, false, true, true));
        assertFalse(LocketViewfinderDrawer.isDraftsIconVisible(true, false, true, false, true));
        assertFalse(LocketViewfinderDrawer.isDraftsIconVisible(true, false, true, true, false));
    }

    // ------------------------------------------------------------------
    // 2. Responsive layout scale & geometry (tall vs compact/tight cover)
    // ------------------------------------------------------------------

    @Test
    void layoutScaleIsUnscaledOnTallViewfinderAndShrinksOnCoverScreens() {
        float density = 3f;

        // Standard 390dp tall viewfinder with 5 tools: unscaled full height = 233dp,
        // available = 390 - (17 + 68) = 305dp -> scale = 1.0f.
        assertEquals(1.0f, LocketViewfinderDrawer.computeDrawerLayoutScale(390f * density, density, 5), 0.0001f);

        // Medium short viewfinder (280dp, > 260dp): available = 280 - 85 = 195dp < 233dp -> shrinks in [0.55..1.0).
        float mediumScale = LocketViewfinderDrawer.computeDrawerLayoutScale(280f * density, density, 5);
        assertTrue(mediumScale < 1.0f && mediumScale >= 0.55f,
                "Expected medium scale in [0.55, 1.0), got " + mediumScale);
        assertEquals(195f / 233f, mediumScale, 0.001f);

        // Compact cover viewfinder (250dp, <= 260dp): bottom = 12dp, available = 250 - 80 = 170dp -> 170/233.
        float compactScale = LocketViewfinderDrawer.computeDrawerLayoutScale(250f * density, density, 5);
        assertEquals(170f / 233f, compactScale, 0.001f);
        assertTrue(compactScale < mediumScale, "Compact cover screen should shrink further than medium screen");

        // Tight cover viewfinder (160dp, <= 225dp): available = 160 - 80 = 80dp -> 80/233 = 0.343 -> clamps to 0.40f.
        float tightScale = LocketViewfinderDrawer.computeDrawerLayoutScale(160f * density, density, 5);
        assertEquals(0.40f, tightScale, 0.0001f);

        // Zero tools defaults to 1.0f.
        assertEquals(1.0f, LocketViewfinderDrawer.computeDrawerLayoutScale(200f * density, density, 0), 0.0001f);
    }

    @Test
    void collapsedAnchorAdaptsMarginsAndSizeOnCompactAndTightViewfinders() {
        float d = 2f;
        // Normal (380dp): size 34dp, right 24dp, bottom 17dp
        float[] normal = LocketViewfinderDrawer.computeDrawerAnchorRect(380f * d, 380f * d, d);
        assertEquals(4, normal.length);
        assertEquals(34f * d, normal[2] - normal[0], 0.01f);
        assertEquals((380f - 24f) * d, normal[2], 0.01f);
        assertEquals((380f - 17f) * d, normal[3], 0.01f);

        // Compact (250dp <= 260dp): size 34dp, right 14dp, bottom 12dp
        float[] compact = LocketViewfinderDrawer.computeDrawerAnchorRect(250f * d, 250f * d, d);
        assertEquals(4, compact.length);
        assertEquals(34f * d, compact[2] - compact[0], 0.01f);
        assertEquals((250f - 14f) * d, compact[2], 0.01f);
        assertEquals((250f - 12f) * d, compact[3], 0.01f);

        // Tight (210dp <= 225dp): size 28dp, right 8dp, bottom 12dp
        float[] tight = LocketViewfinderDrawer.computeDrawerAnchorRect(210f * d, 210f * d, d);
        assertEquals(4, tight.length);
        assertEquals(28f * d, tight[2] - tight[0], 0.01f);
        assertEquals((210f - 8f) * d, tight[2], 0.01f);
        assertEquals((210f - 12f) * d, tight[3], 0.01f);
    }

    @Test
    void expandedCapsuleGrowsUpwardAndStacksToolSlotsBottomToTop() {
        float d = 3f;
        float w = 390f * d;
        float h = 390f * d;
        float[] collapsed = LocketViewfinderDrawer.computeDrawerCapsuleRect(w, h, d, 5, 0f);
        float[] expanded = LocketViewfinderDrawer.computeDrawerCapsuleRect(w, h, d, 5, 1f);

        // Bottom stays pinned to collapsed anchor bottom; top expands upward and clears 68dp Zoom zone.
        assertEquals(collapsed[3], expanded[3], 0.01f);
        assertTrue(expanded[1] < collapsed[1], "Capsule must expand upward");
        assertTrue(expanded[1] >= 68f * d, "Expanded capsule must clear top 68dp Zoom pill");
        assertEquals(40f * d, expanded[2] - expanded[0], 0.01f);

        // Index 0 (Exposure) sits lower (higher Y) than index 4 (Drafts) at the top.
        float[] slot0 = LocketViewfinderDrawer.computeDrawerIconRect(w, h, d, 0, 5, 1f);
        float[] slot4 = LocketViewfinderDrawer.computeDrawerIconRect(w, h, d, 4, 5, 1f);
        float[] handle = LocketViewfinderDrawer.computeDrawerHandleRect(w, h, d, 5, 1f);
        assertTrue(slot4[1] < slot0[1], "Higher icon index must sit higher in the capsule");
        assertTrue(slot0[3] < handle[1], "Lowest tool icon must sit above the bottom handle");
    }

    // ------------------------------------------------------------------
    // 3. Active-tool badge detection
    // ------------------------------------------------------------------

    @Test
    void activeToolDetectionTracksOnlyVisibleTools() {
        int[] all = {
                LocketViewfinderDrawer.BTN_EXPOSURE,
                LocketViewfinderDrawer.BTN_GRID,
                LocketViewfinderDrawer.BTN_TIMER,
                LocketViewfinderDrawer.BTN_MIC,
                LocketViewfinderDrawer.BTN_DRAFTS
        };
        // Completely idle -> false
        assertFalse(LocketViewfinderDrawer.hasAnyActiveTool(all, 0, false, 0, false, 0));

        // Each active tool individually triggers gold badge
        assertTrue(LocketViewfinderDrawer.hasAnyActiveTool(all, 5, false, 0, false, 0));
        assertTrue(LocketViewfinderDrawer.hasAnyActiveTool(all, -10, false, 0, false, 0));
        assertTrue(LocketViewfinderDrawer.hasAnyActiveTool(all, 0, true, 0, false, 0));
        assertTrue(LocketViewfinderDrawer.hasAnyActiveTool(all, 0, false, 3, false, 0));
        assertTrue(LocketViewfinderDrawer.hasAnyActiveTool(all, 0, false, 0, true, 0));
        assertTrue(LocketViewfinderDrawer.hasAnyActiveTool(all, 0, false, 0, false, 2));

        // Active state on hidden tool must NOT trigger collapsed badge
        int[] onlyGrid = {LocketViewfinderDrawer.BTN_GRID};
        assertFalse(LocketViewfinderDrawer.hasAnyActiveTool(onlyGrid, 15, false, 10, true, 4));
        assertTrue(LocketViewfinderDrawer.hasAnyActiveTool(onlyGrid, 0, true, 0, false, 0));
    }

    // ------------------------------------------------------------------
    // 4. EV step cycling, formatting & CameraX Ls02 reflective control
    // ------------------------------------------------------------------

    @Test
    void exposureStepCyclingMatchesExactSequenceAndWrapsToZero() {
        int[] expected = {5, 10, 15, 20, -20, -15, -10, -5, 0};
        int cur = 0;
        for (int exp : expected) {
            cur = LocketViewfinderDrawer.cycleNextExposureTenths(cur);
            assertEquals(exp, cur);
        }
        // Unknown EV recovers to +0.5
        assertEquals(5, LocketViewfinderDrawer.cycleNextExposureTenths(7));

        assertEquals("EV", LocketViewfinderDrawer.formatEvCompact(0));
        assertEquals("+0.5", LocketViewfinderDrawer.formatEvCompact(5));
        assertEquals("+2.0", LocketViewfinderDrawer.formatEvCompact(20));
        assertEquals("-1.5", LocketViewfinderDrawer.formatEvCompact(-15));

        assertEquals("0.0 EV", LocketViewfinderDrawer.formatEvLabel(0));
        assertEquals("+1.0 EV", LocketViewfinderDrawer.formatEvLabel(10));
        assertEquals("-2.0 EV", LocketViewfinderDrawer.formatEvLabel(-20));
    }

    @Test
    void evStopsConvertToClampedCompensationIndex() {
        // Step 1/3 EV, range [-12..12]: symmetric rounding across positive and negative stops
        assertEquals(0, LocketViewfinderDrawer.evStopsToCompensationIndex(0.0, 1.0 / 3.0, -12, 12));
        assertEquals(2, LocketViewfinderDrawer.evStopsToCompensationIndex(0.5, 1.0 / 3.0, -12, 12));
        assertEquals(-2, LocketViewfinderDrawer.evStopsToCompensationIndex(-0.5, 1.0 / 3.0, -12, 12));
        assertEquals(3, LocketViewfinderDrawer.evStopsToCompensationIndex(1.0, 1.0 / 3.0, -12, 12));
        assertEquals(5, LocketViewfinderDrawer.evStopsToCompensationIndex(1.5, 1.0 / 3.0, -12, 12));
        assertEquals(-5, LocketViewfinderDrawer.evStopsToCompensationIndex(-1.5, 1.0 / 3.0, -12, 12));
        assertEquals(6, LocketViewfinderDrawer.evStopsToCompensationIndex(2.0, 1.0 / 3.0, -12, 12));
        assertEquals(-6, LocketViewfinderDrawer.evStopsToCompensationIndex(-2.0, 1.0 / 3.0, -12, 12));

        // Clamps to narrow hardware range [-4..4]
        assertEquals(4, LocketViewfinderDrawer.evStopsToCompensationIndex(2.0, 1.0 / 3.0, -4, 4));
        assertEquals(-4, LocketViewfinderDrawer.evStopsToCompensationIndex(-2.0, 1.0 / 3.0, -4, 4));
    }

    public static final class FakeLs02Controller {
        final List<Integer> appliedIndices = new ArrayList<>();

        public Object k(int index) {
            appliedIndices.add(index);
            return null;
        }
    }

    public static final class FakeCameraXController {
        final List<Integer> appliedIndices = new ArrayList<>();

        public Object setExposureCompensationIndex(int index) {
            appliedIndices.add(index);
            return null;
        }
    }

    @Test
    void reflectiveExposureAppliesToBothObfuscatedLs02AndStandardCameraX() {
        FakeLs02Controller ls02 = new FakeLs02Controller();
        assertTrue(LocketViewfinderDrawer.applyExposureToController(ls02, 10));
        assertTrue(LocketViewfinderDrawer.applyExposureToController(ls02, 0));
        assertEquals(2, ls02.appliedIndices.size());
        assertEquals(3, ls02.appliedIndices.get(0));
        assertEquals(0, ls02.appliedIndices.get(1));

        FakeCameraXController standard = new FakeCameraXController();
        assertTrue(LocketViewfinderDrawer.applyExposureToController(standard, -15));
        assertEquals(1, standard.appliedIndices.size());
        assertEquals(-5, standard.appliedIndices.get(0));
    }

    // ------------------------------------------------------------------
    // 5. Grid style cycling, Timer cycling, Auto-hide & Animation easing
    // ------------------------------------------------------------------

    @Test
    void gridStyleAndTimerCycleAndHoldBehaveCorrectly() {
        assertEquals(LocketViewfinderDrawer.STYLE_GRID4,
                LocketViewfinderDrawer.cycleNextGridStyle(LocketViewfinderDrawer.STYLE_THIRDS));
        assertEquals(LocketViewfinderDrawer.STYLE_GOLDEN,
                LocketViewfinderDrawer.cycleNextGridStyle(LocketViewfinderDrawer.STYLE_GRID4));
        assertEquals(LocketViewfinderDrawer.STYLE_CROSSHAIR,
                LocketViewfinderDrawer.cycleNextGridStyle(LocketViewfinderDrawer.STYLE_GOLDEN));
        assertEquals(LocketViewfinderDrawer.STYLE_THIRDS,
                LocketViewfinderDrawer.cycleNextGridStyle(LocketViewfinderDrawer.STYLE_CROSSHAIR));

        assertEquals(16, LocketViewfinderDrawer.computeGuideSegments("thirds", 300f, 300f).length);
        assertEquals(24, LocketViewfinderDrawer.computeGuideSegments("grid4", 400f, 400f).length);
        assertEquals(16, LocketViewfinderDrawer.computeGuideSegments("golden", 300f, 300f).length);
        assertEquals(16, LocketViewfinderDrawer.computeGuideSegments("crosshair", 300f, 300f).length);

        assertEquals(3, LocketViewfinderDrawer.cycleNextTimerSec(0));
        assertEquals(5, LocketViewfinderDrawer.cycleNextTimerSec(3));
        assertEquals(10, LocketViewfinderDrawer.cycleNextTimerSec(5));
        assertEquals(0, LocketViewfinderDrawer.cycleNextTimerSec(10));

        assertEquals(0, LocketViewfinderDrawer.toggleTimerHoldSec(5, 5));
        assertEquals(10, LocketViewfinderDrawer.toggleTimerHoldSec(0, 10));
        assertEquals(3, LocketViewfinderDrawer.toggleTimerHoldSec(0, 0));
    }

    @Test
    void autoHideGateAndCubicEaseOutAnimationRespectAllConditions() {
        assertTrue(LocketViewfinderDrawer.shouldShowDrawer(true, false, true, false, false, true, 3));
        assertFalse(LocketViewfinderDrawer.shouldShowDrawer(false, false, true, false, false, true, 3));
        assertFalse(LocketViewfinderDrawer.shouldShowDrawer(true, true, true, false, false, true, 3));
        assertFalse(LocketViewfinderDrawer.shouldShowDrawer(true, false, false, false, false, true, 3));
        assertFalse(LocketViewfinderDrawer.shouldShowDrawer(true, false, true, true, false, true, 3));
        assertFalse(LocketViewfinderDrawer.shouldShowDrawer(true, false, true, false, true, true, 3));
        assertFalse(LocketViewfinderDrawer.shouldShowDrawer(true, false, true, false, false, false, 3));
        assertFalse(LocketViewfinderDrawer.shouldShowDrawer(true, false, true, false, false, true, 0));

        // Cubic ease-out: at t=0.5 (100ms of 200ms), 1 - 0.5^3 = 0.875
        assertEquals(0.875f,
                LocketViewfinderDrawer.computeAnimatedProgress(0f, 1f, 1000L, 1100L, true), 0.001f);
        assertEquals(1.0f,
                LocketViewfinderDrawer.computeAnimatedProgress(0f, 1f, 1000L, 1200L, true), 0.001f);
        // Reduce Motion: animators disabled snaps immediately to target
        assertEquals(1.0f,
                LocketViewfinderDrawer.computeAnimatedProgress(0f, 1f, 1000L, 1010L, false), 0.001f);
    }
}
