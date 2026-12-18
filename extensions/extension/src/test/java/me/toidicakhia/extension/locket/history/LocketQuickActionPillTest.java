/*
 * Copyright (C) 2026 toidicakhia, RyuuseiAkira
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import me.toidicakhia.extension.locket.camera.LocketCameraControls;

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

    @Test
    void ghostViewMaskIsReservedAndScopedToFriendsHistoryMoments() {
        assertEquals(1 << 3, LocketQuickActionPill.MASK_GHOST_VIEW);

        int viewfinderMask = LocketQuickActionPill.computeVisibleButtons(
                false, true, true, true, true, true, false, true);
        assertEquals(
                LocketQuickActionPill.MASK_BOOKMARK | LocketQuickActionPill.MASK_SEARCH,
                viewfinderMask);

        int historyFriendMask = LocketQuickActionPill.computeVisibleButtons(
                true, true, true, true, true, true, false, true);
        assertEquals(
                LocketQuickActionPill.MASK_BOOKMARK
                        | LocketQuickActionPill.MASK_SEARCH
                        | LocketQuickActionPill.MASK_VIP
                        | LocketQuickActionPill.MASK_GHOST_VIEW,
                historyFriendMask);

        int historyOwnMask = LocketQuickActionPill.computeVisibleButtons(
                true, true, true, true, true, true, true, true);
        assertEquals(
                LocketQuickActionPill.MASK_BOOKMARK | LocketQuickActionPill.MASK_SEARCH,
                historyOwnMask);

        int ghostOnlyFriend = LocketQuickActionPill.computeVisibleButtons(
                true, false, false, false, false, false, false, true);
        assertEquals(LocketQuickActionPill.MASK_GHOST_VIEW, ghostOnlyFriend);

        int ghostOffFriend = LocketQuickActionPill.computeVisibleButtons(
                true, false, false, false, false, false, false, false);
        assertEquals(0, ghostOffFriend);
    }

    @Test
    void historyPillTopClearsHeaderAndStaysAboveCardOnPortraitPhone() {
        int statusBar = 108;
        int navBar = 72;
        int screenW = 1080;
        int screenH = 2400;
        float density = 3.0f;
        int pillH = Math.round(35f * density);

        int top = LocketQuickActionPill.computeHistoryPillTopPx(
                statusBar, navBar, screenW, screenH, pillH, density);

        int headerHeight = Math.round(72f * density);
        int minAllowedTop = statusBar + headerHeight + Math.round(4f * density);
        assertTrue(top >= minAllowedTop,
                "Expected history pill top (" + top + ") >= statusBar + 72dp + 4dp (" + minAllowedTop + ")");

        int friendsBottom = statusBar + headerHeight;
        int availableH = screenH - friendsBottom - (navBar + Math.round(158f * density));
        int contentH = screenW + Math.round(screenW * 0.04f) + Math.round(24f * density);
        int cardTopPx = friendsBottom + Math.max(0, availableH - contentH) / 2;
        assertTrue(top + pillH <= cardTopPx,
                "Expected history pill bottom (" + (top + pillH) + ") <= cardTopPx (" + cardTopPx + ")");
    }

    @Test
    void historyPillTopUsesCompactHeaderOnCoverAndShortAspectScreens() {
        int statusBar = 48;
        int navBar = 32;
        int screenW = 720;
        int screenH = 748;
        float density = 2.0f;
        int pillH = Math.round(35f * density);

        int top = LocketQuickActionPill.computeHistoryPillTopPx(
                statusBar, navBar, screenW, screenH, pillH, density);

        int compactHeader = Math.round(45f * density);
        int minCompactTop = statusBar + compactHeader + Math.round(4f * density);
        int regularHeader = Math.round(72f * density);
        assertTrue(top >= minCompactTop,
                "Expected compact history pill top (" + top + ") >= " + minCompactTop);
        assertTrue(top < statusBar + regularHeader,
                "Expected compact aspect (<1.8) to use 45dp header rather than 72dp");
    }

    @Test
    void historyPillTopHandlesTallPortraitAndSixteenByNineAndDegenerateInputs() {
        float d = 3.0f;
        int pillH = Math.round(35f * d);

        int tallTop = LocketQuickActionPill.computeHistoryPillTopPx(108, 72, 1080, 2640, pillH, d);
        int tallMin = 108 + Math.round(72f * d) + Math.round(4f * d);
        assertTrue(tallTop >= tallMin);

        // 1920 / 1080 = 1.778 < 1.8 -> compact 45dp header
        int shortTop = LocketQuickActionPill.computeHistoryPillTopPx(72, 144, 1080, 1920, pillH, d);
        int shortMin = 72 + Math.round(45f * d) + Math.round(4f * d);
        assertTrue(shortTop >= shortMin);

        // Degenerate values should not throw and stay non-negative
        int safeTop = LocketQuickActionPill.computeHistoryPillTopPx(-10, -5, 0, 0, -1, 0f);
        assertTrue(safeTop >= 49);
    }

    @Test
    void cameraControlsDetectsReviewScreenFlashStateAndFlashCallback() {
        AtomicInteger flashClicks = new AtomicInteger();
        FakeFn0 flashCallback = flashClicks::incrementAndGet;
        try {
            hm2 viewfinderState = new hm2(false, true);
            lk2 flashLambda = new lk2((byte) 0, viewfinderState, flashCallback);
            nb3 flashContent = new nb3(1392318011, flashLambda);

            LocketCameraControls.onCameraControlVisibility(true, flashContent);
            assertFalse(LocketCameraControls.isReviewScreen());
            assertTrue(LocketCameraControls.isFlashEnabled());
            assertTrue(LocketCameraControls.isControlsVisible());
            assertTrue(LocketCameraControls.invokeStockFlashToggle());
            assertEquals(1, flashClicks.get());

            hm2 reviewState = new hm2(true, false);
            lk2 reviewLambda = new lk2((byte) 0, reviewState, flashCallback);
            nb3 reviewContent = new nb3(1392318011, reviewLambda);

            LocketCameraControls.onCameraControlVisibility(true, reviewContent);
            assertTrue(LocketCameraControls.isReviewScreen());
            assertFalse(LocketCameraControls.isFlashEnabled());
            assertFalse(LocketCameraControls.isControlsVisible());
        } finally {
            hm2 resetState = new hm2(false, false);
            lk2 resetLambda = new lk2((byte) 0, resetState, null);
            nb3 resetContent = new nb3(1392318011, resetLambda);
            LocketCameraControls.onCameraControlVisibility(true, resetContent);
            LocketCameraControls.captureFlashToggleCallback(null);
        }
    }

    @SuppressWarnings("unused")
    private interface FakeFn0 {
        void invoke();
    }

    @SuppressWarnings("unused")
    private static final class hm2 {
        public final boolean a;
        public final boolean f;

        hm2(boolean reviewScreen, boolean flashEnabled) {
            this.a = reviewScreen;
            this.f = flashEnabled;
        }
    }

    @SuppressWarnings("unused")
    private static final class lk2 {
        public final byte a;
        public final hm2 b;
        public final Object e;

        lk2(byte tag, hm2 uiState, Object callback) {
            this.a = tag;
            this.b = uiState;
            this.e = callback;
        }
    }

    @SuppressWarnings("unused")
    private static final class nb3 {
        public final int a;
        public final Object c;

        nb3(int key, Object lambda) {
            this.a = key;
            this.c = lambda;
        }
    }
}
