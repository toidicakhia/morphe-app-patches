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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.concurrent.atomic.AtomicInteger;

import me.toidicakhia.extension.locket.camera.LocketCameraControls;
import me.toidicakhia.extension.locket.ui.LocketComposeBridge;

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

    @Test
    void capsuleWidthMatchesExpectedDpForViewfinderAndHistory() {
        assertEquals(0f, LocketQuickActionPill.computeCapsuleWidthDp(false, 0), 0.001f);
        assertEquals(0f, LocketQuickActionPill.computeCapsuleWidthDp(false, -1), 0.001f);
        assertEquals(0f, LocketQuickActionPill.computeCapsuleWidthDp(true, 0), 0.001f);

        // Viewfinder: 2*10 + n*26 + (n-1)*10
        assertEquals(46f, LocketQuickActionPill.computeCapsuleWidthDp(false, 1), 0.001f);
        assertEquals(82f, LocketQuickActionPill.computeCapsuleWidthDp(false, 2), 0.001f);
        assertEquals(118f, LocketQuickActionPill.computeCapsuleWidthDp(false, 3), 0.001f);
        assertEquals(154f, LocketQuickActionPill.computeCapsuleWidthDp(false, 4), 0.001f);

        // History: 2*18 + n*19 + (n-1)*22
        assertEquals(55f, LocketQuickActionPill.computeCapsuleWidthDp(true, 1), 0.001f);
        assertEquals(96f, LocketQuickActionPill.computeCapsuleWidthDp(true, 2), 0.001f);
        assertEquals(137f, LocketQuickActionPill.computeCapsuleWidthDp(true, 3), 0.001f);
        assertEquals(178f, LocketQuickActionPill.computeCapsuleWidthDp(true, 4), 0.001f);
    }

    @Test
    void buttonOffsetsAndTopCenterPaddingAreSymmetricAndNonOverlappingForOneToFourButtons() {
        assertEquals(0, LocketQuickActionPill.computeButtonCenterOffsetsDp(false, 0).length);
        assertEquals(0, LocketQuickActionPill.computeButtonCenterOffsetsDp(true, 0).length);

        for (boolean isHistory : new boolean[]{false, true}) {
            float touchSize = LocketQuickActionPill.computeButtonTouchSizeDp(isHistory);
            for (int count = 1; count <= 4; count++) {
                float capsuleW = LocketQuickActionPill.computeCapsuleWidthDp(isHistory, count);
                float[] offsets = LocketQuickActionPill.computeButtonCenterOffsetsDp(isHistory, count);
                assertEquals(count, offsets.length);

                float sum = 0f;
                for (int i = 0; i < count; i++) {
                    float dx = offsets[i];
                    sum += dx;

                    // Exact horizontal symmetry around capsule center
                    assertEquals(-offsets[count - 1 - i], dx, 0.0001f,
                            "Offsets must be symmetric for isHistory=" + isHistory + " count=" + count);

                    // Touch target fits cleanly inside capsule width
                    float halfCap = capsuleW * 0.5f;
                    assertTrue(Math.abs(dx) + touchSize * 0.5f <= halfCap + 0.0001f,
                            "Button " + i + " overflows capsule for isHistory=" + isHistory
                                    + " count=" + count);

                    // Zero overlap with next button (strict positive clearance between touch targets)
                    if (i + 1 < count) {
                        float gap = (offsets[i + 1] - offsets[i]) - touchSize;
                        assertTrue(gap > 0f,
                                "Adjacent buttons overlap for isHistory=" + isHistory
                                        + " count=" + count + " gap=" + gap);
                    }

                    // Exact Compose Box(TopCenter) shift math: (start - end) / 2 == dx
                    float startPad = LocketQuickActionPill.computeTopCenterStartPaddingDp(dx);
                    float endPad = LocketQuickActionPill.computeTopCenterEndPaddingDp(dx);
                    assertTrue(startPad >= 0f && endPad >= 0f);
                    assertTrue(startPad == 0f || endPad == 0f,
                            "At least one horizontal padding must be zero for dx=" + dx);
                    assertEquals(dx, (startPad - endPad) * 0.5f, 0.0001f,
                            "Compose TopCenter shift mismatch for dx=" + dx);
                }
                assertEquals(0f, sum, 0.0001f);
            }
        }
    }

    @Test
    void refreshIsSafeNoOpWithoutAndroidLooperAndAdvancesComposeTick() {
        int before = LocketComposeBridge.observeStateTick();
        assertDoesNotThrow(LocketQuickActionPill::refresh);
        int after = LocketComposeBridge.observeStateTick();
        assertEquals(before + 1, after);
    }

    @Test
    void captureUiDetectsReviewVideoReviewBusyAndRecordingFields() {
        assertFalse(LocketQuickActionPill.isCaptureUiReviewScreen(null));
        assertFalse(LocketQuickActionPill.isCaptureUiRecordingOrBusy(null));
        assertFalse(LocketQuickActionPill.isCaptureUiReviewScreen(new Object()));
        assertFalse(LocketQuickActionPill.isCaptureUiRecordingOrBusy(new Object()));

        FakeCaptureUi idle = new FakeCaptureUi(false, false, false, false);
        assertFalse(LocketQuickActionPill.isCaptureUiReviewScreen(idle));
        assertFalse(LocketQuickActionPill.isCaptureUiRecordingOrBusy(idle));

        // a = review
        FakeCaptureUi photoReview = new FakeCaptureUi(true, false, false, false);
        assertTrue(LocketQuickActionPill.isCaptureUiReviewScreen(photoReview));
        assertFalse(LocketQuickActionPill.isCaptureUiRecordingOrBusy(photoReview));

        // n = videoReview
        FakeCaptureUi videoReview = new FakeCaptureUi(false, false, false, true);
        assertTrue(LocketQuickActionPill.isCaptureUiReviewScreen(videoReview));
        assertFalse(LocketQuickActionPill.isCaptureUiRecordingOrBusy(videoReview));

        // d = busy
        FakeCaptureUi busy = new FakeCaptureUi(false, true, false, false);
        assertFalse(LocketQuickActionPill.isCaptureUiReviewScreen(busy));
        assertTrue(LocketQuickActionPill.isCaptureUiRecordingOrBusy(busy));

        // m = recording
        FakeCaptureUi recording = new FakeCaptureUi(false, false, true, false);
        assertFalse(LocketQuickActionPill.isCaptureUiReviewScreen(recording));
        assertTrue(LocketQuickActionPill.isCaptureUiRecordingOrBusy(recording));
    }

    @Test
    void activePodIsIsolatedToActiveFilterButtonsOnly() {
        // Neither filter active -> no pods anywhere
        assertFalse(LocketQuickActionPill.shouldShowActivePod(
                LocketQuickActionPill.ICON_BOOKMARK, false, false));
        assertFalse(LocketQuickActionPill.shouldShowActivePod(
                LocketQuickActionPill.ICON_SEARCH, false, false));
        assertFalse(LocketQuickActionPill.shouldShowActivePod(
                LocketQuickActionPill.ICON_VIP, false, false));
        assertFalse(LocketQuickActionPill.shouldShowActivePod(
                LocketQuickActionPill.ICON_GHOST_VIEW, false, false));

        // Bookmarks mode active -> ONLY Bookmark gets pod; Search stays unhighlighted
        assertTrue(LocketQuickActionPill.shouldShowActivePod(
                LocketQuickActionPill.ICON_BOOKMARK, true, false));
        assertFalse(LocketQuickActionPill.shouldShowActivePod(
                LocketQuickActionPill.ICON_SEARCH, true, false));
        assertFalse(LocketQuickActionPill.shouldShowActivePod(
                LocketQuickActionPill.ICON_VIP, true, false));
        assertFalse(LocketQuickActionPill.shouldShowActivePod(
                LocketQuickActionPill.ICON_GHOST_VIEW, true, false));

        // Search mode active -> ONLY Search gets pod; Bookmark stays unhighlighted
        assertFalse(LocketQuickActionPill.shouldShowActivePod(
                LocketQuickActionPill.ICON_BOOKMARK, false, true));
        assertTrue(LocketQuickActionPill.shouldShowActivePod(
                LocketQuickActionPill.ICON_SEARCH, false, true));

        // Both active -> both Bookmark and Search get independent pods; VIP & Ghost never do
        assertTrue(LocketQuickActionPill.shouldShowActivePod(
                LocketQuickActionPill.ICON_BOOKMARK, true, true));
        assertTrue(LocketQuickActionPill.shouldShowActivePod(
                LocketQuickActionPill.ICON_SEARCH, true, true));
        assertFalse(LocketQuickActionPill.shouldShowActivePod(
                LocketQuickActionPill.ICON_VIP, true, true));
        assertFalse(LocketQuickActionPill.shouldShowActivePod(
                LocketQuickActionPill.ICON_GHOST_VIEW, true, true));
    }

    @Test
    void bookmarkThreeStateSemanticsAndSearchStrokeBoldeningMatchSpec() {
        // State 1: Filter OFF + unbookmarked moment -> outline, no pod
        assertFalse(LocketQuickActionPill.shouldFillBookmarkIcon(false, false));
        assertFalse(LocketQuickActionPill.shouldShowActivePod(
                LocketQuickActionPill.ICON_BOOKMARK, false, false));

        // State 2: Filter OFF + bookmarked moment -> solid filled gold ribbon, NO pod
        assertTrue(LocketQuickActionPill.shouldFillBookmarkIcon(false, true));
        assertFalse(LocketQuickActionPill.shouldShowActivePod(
                LocketQuickActionPill.ICON_BOOKMARK, false, false));

        // State 3: Filter ON -> solid filled gold ribbon + warm-amber pod (even if moment unbookmarked)
        assertTrue(LocketQuickActionPill.shouldFillBookmarkIcon(true, false));
        assertTrue(LocketQuickActionPill.shouldFillBookmarkIcon(true, true));
        assertTrue(LocketQuickActionPill.shouldShowActivePod(
                LocketQuickActionPill.ICON_BOOKMARK, true, false));

        // Pod geometry & scale curve
        assertEquals(26f, LocketQuickActionPill.computePodDiameterDp(false), 0.001f);
        assertEquals(28f, LocketQuickActionPill.computePodDiameterDp(true), 0.001f);
        assertEquals(0.78f, LocketQuickActionPill.computePodScale(0f), 0.001f);
        assertEquals(0.89f, LocketQuickActionPill.computePodScale(0.5f), 0.001f);
        assertEquals(1.0f, LocketQuickActionPill.computePodScale(1f), 0.001f);
        assertEquals(0.78f, LocketQuickActionPill.computePodScale(-1f), 0.001f);
        assertEquals(1.0f, LocketQuickActionPill.computePodScale(2f), 0.001f);
        assertEquals(0.78f, LocketQuickActionPill.computePodScale(Float.NaN), 0.001f);

        // Search stroke boldens from idle to active on both Viewfinder & History
        assertEquals(1.65f, LocketQuickActionPill.computeSearchStrokeWidthDp(false, 0f), 0.001f);
        assertEquals(1.85f, LocketQuickActionPill.computeSearchStrokeWidthDp(false, 1f), 0.001f);
        assertEquals(1.80f, LocketQuickActionPill.computeSearchStrokeWidthDp(true, 0f), 0.001f);
        assertEquals(2.00f, LocketQuickActionPill.computeSearchStrokeWidthDp(true, 1f), 0.001f);
    }

    @Test
    void interpolateColorAlphaScalesAlphaAndPreservesRgbChannels() {
        int podFill = 0x38FFB800; // alpha = 0x38 (56)
        assertEquals(0x00FFB800, LocketQuickActionPill.interpolateColorAlpha(podFill, 0f));
        assertEquals(0x1CFFB800, LocketQuickActionPill.interpolateColorAlpha(podFill, 0.5f));
        assertEquals(0x38FFB800, LocketQuickActionPill.interpolateColorAlpha(podFill, 1f));

        // Clamping & NaN safety
        assertEquals(0x00FFB800, LocketQuickActionPill.interpolateColorAlpha(podFill, -0.5f));
        assertEquals(0x38FFB800, LocketQuickActionPill.interpolateColorAlpha(podFill, 3.0f));
        assertEquals(0x00FFB800, LocketQuickActionPill.interpolateColorAlpha(podFill, Float.NaN));

        // Pod stroke (0x73FFB800, alpha = 115)
        int podStroke = 0x73FFB800;
        assertEquals(0x73FFB800, LocketQuickActionPill.interpolateColorAlpha(podStroke, 1f));
        int halfStroke = LocketQuickActionPill.interpolateColorAlpha(podStroke, 0.5f);
        assertEquals(0x00FFB800, halfStroke & 0x00FFFFFF);
        assertEquals(58, (halfStroke >>> 24) & 0xFF);
    }

    @Test
    void emptyStateCopyHandlesBookmarksOnlySearchQueryMediaDateAndVaultCta() {
        // 1. Bookmarks-only with empty vault -> no secondary CTA
        LocketHistoryEmptyState.EmptyStateCopy bmEmptyVault =
                LocketHistoryEmptyState.resolveEmptyStateCopy(true, false, "", 0);
        assertTrue(bmEmptyVault.showBookmarkEmblem);
        assertEquals("No bookmarked moments", bmEmptyVault.headline);
        assertEquals("Tap the bookmark icon on any moment to save it here.", bmEmptyVault.subtitle);
        assertEquals("Show all moments", bmEmptyVault.primaryCtaLabel);
        assertFalse(bmEmptyVault.hasSecondaryCta());
        assertNull(bmEmptyVault.secondaryCtaLabel);

        // 2. Bookmarks-only with offline bookmarks in Vault -> shows Open Bookmarks Vault CTA
        LocketHistoryEmptyState.EmptyStateCopy bmWithVault =
                LocketHistoryEmptyState.resolveEmptyStateCopy(true, false, "", 5);
        assertTrue(bmWithVault.showBookmarkEmblem);
        assertEquals("No bookmarked moments", bmWithVault.headline);
        assertTrue(bmWithVault.hasSecondaryCta());
        assertEquals("Open Bookmarks Vault", bmWithVault.secondaryCtaLabel);

        // 3. Search with short text query -> Search emblem, quoted query, no Vault CTA
        LocketHistoryEmptyState.EmptyStateCopy searchQuery =
                LocketHistoryEmptyState.resolveEmptyStateCopy(false, true, "  matcha latte  ", 12);
        assertFalse(searchQuery.showBookmarkEmblem);
        assertEquals("No matching moments", searchQuery.headline);
        assertEquals("No moments matched \"matcha latte\".", searchQuery.subtitle);
        assertEquals("Show all moments", searchQuery.primaryCtaLabel);
        assertFalse(searchQuery.hasSecondaryCta());

        // 4. Search with long query (> 26 chars) -> ellipsized cleanly to <= 26 chars
        String longQuery = "a very long caption search query from last summer";
        LocketHistoryEmptyState.EmptyStateCopy searchLong =
                LocketHistoryEmptyState.resolveEmptyStateCopy(false, true, longQuery, 0);
        assertFalse(searchLong.showBookmarkEmblem);
        assertEquals("No matching moments", searchLong.headline);
        String ellipsized = LocketHistoryEmptyState.ellipsizeQuery(longQuery, 26);
        assertTrue(ellipsized.length() <= 26, "Expected ellipsized length <= 26, got " + ellipsized.length());
        assertTrue(ellipsized.endsWith("\u2026"));
        assertEquals("No moments matched \"" + ellipsized + "\".", searchLong.subtitle);

        // Exactly 26 chars is NOT truncated
        String exact26 = "12345678901234567890123456";
        assertEquals(exact26, LocketHistoryEmptyState.ellipsizeQuery(exact26, 26));

        // 5. Search with media/date filter only (no text query)
        LocketHistoryEmptyState.EmptyStateCopy filterOnly =
                LocketHistoryEmptyState.resolveEmptyStateCopy(false, true, "", 0);
        assertFalse(filterOnly.showBookmarkEmblem);
        assertEquals("No matching moments", filterOnly.headline);
        assertEquals("No moments matched your active filters.", filterOnly.subtitle);
        assertFalse(filterOnly.hasSecondaryCta());

        // 6. Combined Bookmarks + Search with Vault items -> Search copy + conditional Vault CTA
        LocketHistoryEmptyState.EmptyStateCopy combinedWithVault =
                LocketHistoryEmptyState.resolveEmptyStateCopy(true, true, "coffee", 3);
        assertFalse(combinedWithVault.showBookmarkEmblem);
        assertEquals("No matching moments", combinedWithVault.headline);
        assertEquals("No moments matched \"coffee\".", combinedWithVault.subtitle);
        assertTrue(combinedWithVault.hasSecondaryCta());
        assertEquals("Open Bookmarks Vault", combinedWithVault.secondaryCtaLabel);
    }

    @Test
    void centerVerticalShiftPaddingWidthClampAndTextWrappingStayBounded() {
        for (float dy : new float[]{-120f, -16f, 0f, 24.5f, 98f}) {
            float topPad = LocketHistoryEmptyState.computeCenterTopPaddingDp(dy);
            float bottomPad = LocketHistoryEmptyState.computeCenterBottomPaddingDp(dy);
            assertTrue(topPad >= 0f && bottomPad >= 0f);
            assertTrue(topPad == 0f || bottomPad == 0f);
            assertEquals(dy, (topPad - bottomPad) * 0.5f, 0.0001f);
        }

        // Narrow-width clamping prevents overflow on <220dp containers while keeping 300dp cap on phones
        assertEquals(300f, LocketHistoryEmptyState.computeContentWidthDp(360f), 0.001f);
        assertEquals(300f, LocketHistoryEmptyState.computeContentWidthDp(0f), 0.001f);
        assertEquals(232f, LocketHistoryEmptyState.computeContentWidthDp(280f), 0.001f);
        assertEquals(184f, LocketHistoryEmptyState.computeContentWidthDp(200f), 0.001f);
        assertEquals(144f, LocketHistoryEmptyState.computeContentWidthDp(160f), 0.001f);
        assertEquals(120f, LocketHistoryEmptyState.computeContentWidthDp(110f), 0.001f);

        // Accessible secondary CTA touch target (>= 44dp)
        assertTrue(LocketHistoryEmptyState.EMPTY_SECONDARY_CTA_HEIGHT_DP >= 44f,
                "Secondary CTA touch height must be >= 44dp");

        // Single-line (maxLines <= 1) ellipsizes overflowing headlines cleanly
        LocketHistoryEmptyState.TextWidthMeasurer fixedCharWidth = s -> s.length() * 10f;
        String[] singleFit = LocketHistoryEmptyState.wrapTextLines(
                "No bookmarked moments", 300f, fixedCharWidth, 1);
        assertEquals(1, singleFit.length);
        assertEquals("No bookmarked moments", singleFit[0]);

        String[] singleOverflow = LocketHistoryEmptyState.wrapTextLines(
                "No bookmarked moments", 140f, fixedCharWidth, 1);
        assertEquals(1, singleOverflow.length);
        assertTrue(singleOverflow[0].endsWith("\u2026"));
        assertTrue(fixedCharWidth.measure(singleOverflow[0]) <= 140f);

        // Subtitle wrapping caps cleanly at 2 lines with ellipsis on overflow
        String[] shortLines = LocketHistoryEmptyState.wrapTextLines(
                "No moments matched.", 300f, fixedCharWidth, 2);
        assertEquals(1, shortLines.length);
        assertEquals("No moments matched.", shortLines[0]);

        String[] twoLines = LocketHistoryEmptyState.wrapTextLines(
                "Tap the bookmark icon on any moment to save it here.", 280f, fixedCharWidth, 2);
        assertEquals(2, twoLines.length);
        assertTrue(fixedCharWidth.measure(twoLines[0]) <= 280f);
        assertTrue(fixedCharWidth.measure(twoLines[1]) <= 280f);

        String[] overflowLines = LocketHistoryEmptyState.wrapTextLines(
                "wordone wordtwo wordthree wordfour wordfive wordsix wordseven", 140f, fixedCharWidth, 2);
        assertEquals(2, overflowLines.length);
        assertTrue(overflowLines[1].endsWith("\u2026"));
        assertTrue(fixedCharWidth.measure(overflowLines[1]) <= 140f);
    }

    @Test
    void composeHistoryEmptyStatePublicContractExistsAndIsNullSafe() throws NoSuchMethodException {
        Method m = LocketQuickActionPill.class.getMethod(
                "composeHistoryEmptyState", Object.class, Object.class);
        assertNotNull(m);
        assertTrue(Modifier.isPublic(m.getModifiers()));
        assertTrue(Modifier.isStatic(m.getModifiers()));
        assertEquals(void.class, m.getReturnType());

        assertDoesNotThrow(() -> LocketQuickActionPill.composeHistoryEmptyState(null, null));
        assertDoesNotThrow(() -> LocketHistoryEmptyState.composeHistoryEmptyState(null, null));
    }

    @SuppressWarnings("unused")
    private static final class FakeCaptureUi {
        public final boolean a; // review
        public final boolean d; // busy
        public final boolean m; // recording
        public final boolean n; // videoReview

        FakeCaptureUi(boolean review, boolean busy, boolean recording, boolean videoReview) {
            this.a = review;
            this.d = busy;
            this.m = recording;
            this.n = videoReview;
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
