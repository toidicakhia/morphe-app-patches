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
    void historyPillTopCentersVisuallyOnCph2873PortraitScreen() {
        int statusBar = 120;
        int navBar = 48;
        int screenW = 1080;
        int screenH = 2374;
        float density = 3.0f;
        int pillH = 104;

        int top = LocketQuickActionPill.computeHistoryPillTopPx(
                statusBar, navBar, screenW, screenH, pillH, density);

        int friendsVisualBottom = statusBar + Math.round(58f * density);
        int minSafeTop = statusBar + Math.round(62f * density);
        assertTrue(top >= minSafeTop,
                "Expected history pill top (" + top + ") >= statusBar + 62dp (" + minSafeTop + ")");

        int headerContainerBottom = statusBar + Math.round(72f * density);
        int availableH = screenH - headerContainerBottom - (navBar + Math.round(158f * density));
        int contentH = screenW + Math.round(screenW * 0.04f) + Math.round(24f * density);
        int cardTopPx = headerContainerBottom + Math.max(0, availableH - contentH) / 2;
        assertTrue(top + pillH < cardTopPx,
                "Expected history pill bottom (" + (top + pillH) + ") < cardTopPx (" + cardTopPx + ")");

        int topGapPx = top - friendsVisualBottom;
        int bottomGapPx = cardTopPx - (top + pillH);
        assertTrue(Math.abs(topGapPx - bottomGapPx) <= 6,
                "Expected pill centered visually between All Friends (" + friendsVisualBottom
                        + ") and cardTop (" + cardTopPx + "), got topGap=" + topGapPx
                        + "px bottomGap=" + bottomGapPx + "px");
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

        int friendsVisualBottom = statusBar + Math.round(58f * density);
        int minAllowedTop = friendsVisualBottom + Math.round(4f * density);
        assertTrue(top >= minAllowedTop,
                "Expected history pill top (" + top + ") >= statusBar + 58dp + 4dp (" + minAllowedTop + ")");

        int headerContainerBottom = statusBar + Math.round(72f * density);
        int availableH = screenH - headerContainerBottom - (navBar + Math.round(158f * density));
        int contentH = screenW + Math.round(screenW * 0.04f) + Math.round(24f * density);
        int cardTopPx = headerContainerBottom + Math.max(0, availableH - contentH) / 2;
        assertTrue(top + pillH < cardTopPx,
                "Expected history pill bottom (" + (top + pillH) + ") < cardTopPx (" + cardTopPx + ")");

        int topGapPx = top - friendsVisualBottom;
        int bottomGapPx = cardTopPx - (top + pillH);
        assertTrue(Math.abs(topGapPx - bottomGapPx) <= 6,
                "Expected balanced visual gaps on 1080x2400, got topGap=" + topGapPx
                        + "px bottomGap=" + bottomGapPx + "px");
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

        int compactVisualBottom = statusBar + Math.round(41f * density);
        int minCompactTop = compactVisualBottom + Math.round(4f * density);
        int regularVisualBottom = statusBar + Math.round(58f * density);
        assertTrue(top >= minCompactTop,
                "Expected compact history pill top (" + top + ") >= " + minCompactTop);
        assertTrue(top < regularVisualBottom,
                "Expected compact aspect (<1.8) to use 41dp visual header bottom rather than 58dp");
    }

    @Test
    void historyPillTopHandlesTallPortraitAndSixteenByNineAndDegenerateInputs() {
        float d = 3.0f;
        int pillH = Math.round(35f * d);

        int tallStatus = 108;
        int tallNav = 72;
        int tallW = 1080;
        int tallH = 2640;
        int tallTop = LocketQuickActionPill.computeHistoryPillTopPx(tallStatus, tallNav, tallW, tallH, pillH, d);
        int tallVisualBottom = tallStatus + Math.round(58f * d);
        int tallMin = tallVisualBottom + Math.round(4f * d);
        assertTrue(tallTop >= tallMin);
        int tallHeaderBottom = tallStatus + Math.round(72f * d);
        int tallAvailH = tallH - tallHeaderBottom - (tallNav + Math.round(158f * d));
        int tallContentH = tallW + Math.round(tallW * 0.04f) + Math.round(24f * d);
        int tallCardTop = tallHeaderBottom + Math.max(0, tallAvailH - tallContentH) / 2;
        int tallTopGap = tallTop - tallVisualBottom;
        int tallBottomGap = tallCardTop - (tallTop + pillH);
        assertTrue(Math.abs(tallTopGap - tallBottomGap) <= 6,
                "Expected balanced visual gaps on tall portrait, got topGap=" + tallTopGap
                        + "px bottomGap=" + tallBottomGap + "px");

        // 1920 / 1080 = 1.778 < 1.8 -> compact 41dp visual bottom (+ 4dp safety pad)
        int shortTop = LocketQuickActionPill.computeHistoryPillTopPx(72, 144, 1080, 1920, pillH, d);
        int shortMin = 72 + Math.round(41f * d) + Math.round(4f * d);
        assertTrue(shortTop >= shortMin);

        // Degenerate values should not throw and stay above compact safety floor (41 + 4 = 45)
        int safeTop = LocketQuickActionPill.computeHistoryPillTopPx(-10, -5, 0, 0, -1, 0f);
        assertTrue(safeTop >= 45);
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
