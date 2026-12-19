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
// Tests for Locket camera self-timer shutter interception, countdown timing, and HUD geometry.

package me.toidicakhia.extension.locket.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import android.view.Gravity;
import android.view.View;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import me.toidicakhia.extension.locket.ui.LocketUiKit;

import org.junit.jupiter.api.Test;

class LocketTimerTest {

    interface FakeFunction1 {
        Object invoke(Object arg);
    }

    private static final class FakeCaptureUi {
        @SuppressWarnings("unused") final boolean a;
        @SuppressWarnings("unused") final boolean d;
        @SuppressWarnings("unused") final boolean m;
        @SuppressWarnings("unused") final boolean n;

        FakeCaptureUi(boolean a, boolean d, boolean m, boolean n) {
            this.a = a;
            this.d = d;
            this.m = m;
            this.n = n;
        }
    }

    private enum FakeTrigger {
        SOFTWARE_TAP,
        SOFTWARE_LONG_PRESS
    }

    @Test
    void rightMarginMeasuresDistanceFromDecorRightEdge() {
        assertEquals(76, LocketTimer.computeRightMargin(1080, 0, 1040, 36));
        assertEquals(0, LocketTimer.computeRightMargin(1080, 0, 1120, 12));
    }

    @Test
    void rightMarginAccountsForNonZeroDecorOffset() {
        assertEquals(36, LocketTimer.computeRightMargin(540, 540, 1060, 16));
    }

    @Test
    void timerVisibilityLayoutAndLabelGuardsSkipRedundantMutations() {
        assertEquals(View.VISIBLE, LocketTimer.desiredButtonVisibility(true, true));
        assertEquals(View.GONE, LocketTimer.desiredButtonVisibility(false, true));
        assertEquals(View.GONE, LocketTimer.desiredButtonVisibility(true, false));

        assertEquals(View.VISIBLE, LocketTimer.desiredStandaloneBadgeVisibility(
                true, true, false, false, false, true));
        assertEquals(View.GONE, LocketTimer.desiredStandaloneBadgeVisibility(
                false, true, false, false, false, true));
        assertEquals(View.GONE, LocketTimer.desiredStandaloneBadgeVisibility(
                true, false, false, false, false, true));
        assertEquals(View.GONE, LocketTimer.desiredStandaloneBadgeVisibility(
                true, true, true, false, false, true));
        assertEquals(View.GONE, LocketTimer.desiredStandaloneBadgeVisibility(
                true, true, false, true, false, true));
        assertEquals(View.GONE, LocketTimer.desiredStandaloneBadgeVisibility(
                true, true, false, false, true, true));
        assertEquals(View.GONE, LocketTimer.desiredStandaloneBadgeVisibility(
                true, true, false, false, false, false));

        int expectedGravity = Gravity.START | Gravity.TOP;
        assertFalse(LocketTimer.shouldUpdateButtonLayoutParams(
                View.GONE, expectedGravity, expectedGravity, 12, 100, 12, 240));
        assertFalse(LocketTimer.shouldUpdateLabel(View.GONE, "3s", "5s"));
        assertFalse(LocketTimer.shouldUpdateLabel(View.GONE, null, "3s"));

        assertFalse(LocketTimer.shouldUpdateButtonLayoutParams(
                View.VISIBLE, expectedGravity, expectedGravity, 76, 520, 76, 520));
        assertTrue(LocketTimer.shouldUpdateButtonLayoutParams(
                View.VISIBLE, expectedGravity, expectedGravity, 76, 520, 76, 540));
        assertTrue(LocketTimer.shouldUpdateButtonLayoutParams(
                View.VISIBLE, expectedGravity, expectedGravity, 76, 520, 80, 520));
        assertTrue(LocketTimer.shouldUpdateButtonLayoutParams(
                View.VISIBLE, Gravity.END | Gravity.TOP, expectedGravity, 76, 520, 76, 520));

        assertFalse(LocketTimer.shouldUpdateLabel(View.VISIBLE, "3s", "3s"));
        assertFalse(LocketTimer.shouldUpdateLabel(View.VISIBLE, new StringBuilder("5s"), "5s"));
        assertTrue(LocketTimer.shouldUpdateLabel(View.VISIBLE, "3s", "10s"));
        assertTrue(LocketTimer.shouldUpdateLabel(View.VISIBLE, null, "3s"));
        assertFalse(LocketTimer.shouldUpdateLabel(View.VISIBLE, "3s", null));
    }

    @Test
    void computeEndAndStartMarginsMirrorInRtl() {
        assertEquals(76, LocketTimer.computeEndMargin(1080, 0, 40, 1040, 36, false));
        assertEquals(76, LocketTimer.computeEndMargin(1080, 0, 40, 1040, 36, true));

        assertEquals(76, LocketTimer.computeStartMargin(1080, 0, 40, 1040, 36, false));
        assertEquals(76, LocketTimer.computeStartMargin(1080, 0, 40, 1040, 36, true));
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
    void nextDurationSecondsAndBadgeCycleMatchExpectedStops() {
        assertEquals(5, LocketTimer.nextDurationSeconds(3));
        assertEquals(10, LocketTimer.nextDurationSeconds(5));
        assertEquals(3, LocketTimer.nextDurationSeconds(10));
        assertEquals(3, LocketTimer.nextDurationSeconds(99));

        assertEquals(3, LocketTimer.cycleBadgeDurationSeconds(0));
        assertEquals(5, LocketTimer.cycleBadgeDurationSeconds(3));
        assertEquals(10, LocketTimer.cycleBadgeDurationSeconds(5));
        assertEquals(0, LocketTimer.cycleBadgeDurationSeconds(10));
    }

    @Test
    void shutterInterceptionGateHandlesPhotoVideoReviewRecordingAndLongPress() {
        // Photo shutter tap when timer armed -> intercept
        assertTrue(LocketTimer.shouldInterceptShutter(true, 3, false, false, false, false, true));
        // Video shutter tap when timer armed -> intercept
        assertTrue(LocketTimer.shouldInterceptShutter(true, 5, false, true, false, false, true));
        // Video hold-to-record long press -> never intercept
        assertFalse(LocketTimer.shouldInterceptShutter(true, 5, false, true, false, true, true));
        // Timer off / zero seconds / already running / blocked (review/busy/recording) / no activity -> pass through
        assertFalse(LocketTimer.shouldInterceptShutter(false, 3, false, false, false, false, true));
        assertFalse(LocketTimer.shouldInterceptShutter(true, 0, false, false, false, false, true));
        assertFalse(LocketTimer.shouldInterceptShutter(true, 3, true, false, false, false, true));
        assertFalse(LocketTimer.shouldInterceptShutter(true, 3, false, false, true, false, true));
        assertFalse(LocketTimer.shouldInterceptShutter(true, 3, false, true, true, false, true));
        assertFalse(LocketTimer.shouldInterceptShutter(true, 3, false, false, false, false, false));
    }

    @Test
    void captureBlockedAndLongPressTriggerDetectionWorkWithoutHostDex() {
        LocketCameraControls.setControlsVisible(true);
        assertFalse(LocketTimer.isCaptureBlocked(null));
        assertFalse(LocketTimer.isCaptureBlocked(new FakeCaptureUi(false, false, false, false)));
        assertTrue(LocketTimer.isCaptureBlocked(new FakeCaptureUi(true, false, false, false)));
        assertTrue(LocketTimer.isCaptureBlocked(new FakeCaptureUi(false, true, false, false)));
        assertTrue(LocketTimer.isCaptureBlocked(new FakeCaptureUi(false, false, true, false)));
        assertTrue(LocketTimer.isCaptureBlocked(new FakeCaptureUi(false, false, false, true)));

        assertFalse(LocketTimer.isLongPressTrigger(null));
        assertFalse(LocketTimer.isLongPressTrigger(FakeTrigger.SOFTWARE_TAP));
        assertTrue(LocketTimer.isLongPressTrigger(FakeTrigger.SOFTWARE_LONG_PRESS));
    }

    @Test
    void shutterWrapperPreservesComposeReferenceStabilityAndForwardsWhenIdle() {
        assertNull(LocketTimer.wrapPhotoShutter(null, null));
        assertNull(LocketTimer.wrapVideoShutter(null, null));

        AtomicReference<Object> seenArg = new AtomicReference<>();
        FakeFunction1 rawPhoto = arg -> {
            seenArg.set(arg);
            return "OK";
        };
        FakeCaptureUi ui1 = new FakeCaptureUi(false, false, false, false);
        FakeCaptureUi ui2 = new FakeCaptureUi(false, false, true, false);

        Object wrapped1 = LocketTimer.wrapPhotoShutter(ui1, rawPhoto);
        Object wrapped2 = LocketTimer.wrapPhotoShutter(ui2, rawPhoto);
        Object wrappedSelf = LocketTimer.wrapPhotoShutter(ui2, wrapped1);
        assertSame(wrapped1, wrapped2, "Same raw lambda must reuse cached proxy for Compose skip-equality");
        assertSame(wrapped1, wrappedSelf, "Wrapping an already-wrapped proxy must be idempotent");
        assertTrue(wrapped1 instanceof FakeFunction1);
        assertEquals(wrapped1, wrapped1);
        assertNotSame(wrapped1, rawPhoto);

        // When timer is off (default), invoking wrapper forwards directly to delegate.
        Object result = ((FakeFunction1) wrapped1).invoke(FakeTrigger.SOFTWARE_TAP);
        assertEquals("OK", result);
        assertEquals(FakeTrigger.SOFTWARE_TAP, seenArg.get());

        // Cache values must be WeakReferences so proxy->delegate->key never pins raw lambdas in memory.
        try {
            Field photoCacheField = LocketTimer.class.getDeclaredField("PHOTO_WRAPPERS");
            photoCacheField.setAccessible(true);
            Map<?, ?> photoCache = (Map<?, ?>) photoCacheField.get(null);
            Object entry = photoCache.get(rawPhoto);
            assertTrue(entry instanceof WeakReference,
                    "PHOTO_WRAPPERS must store WeakReference values to prevent WeakHashMap value-holds-key leak");
            assertSame(wrapped1, ((WeakReference<?>) entry).get());
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void countdownHudPositionsCenterInViewfinderAndClearsModeSwitcher() {
        // Screen 1080x2400 @ 3x density, viewfinder y=[450..1530] (height 1080px = 360dp, center 990)
        int centerY = LocketTimer.computeCountdownCenterY(2400, 0, true, 450, 1530);
        assertEquals(540, LocketTimer.computeCountdownCenterX(1080, 0, true, 0, 1080));
        assertEquals(990, centerY);

        // Null/absent preview falls back to upper-middle (42% of decor height), never bottom edge
        assertEquals(540, LocketTimer.computeCountdownCenterX(1080, 0, false, 0, 0));
        assertEquals(Math.round(2400 * 0.42f), LocketTimer.computeCountdownCenterY(2400, 0, false, 0, 0));

        // 132dp dial = 396px, 48dp cancel touch = 144px, 14dp gap = 42px, 60dp top = 180px, 68dp bottom = 204px
        int dialTop = LocketTimer.computeDialTopY(
                2400, 0, centerY, 396, true, 450, 1530, 180, 204, 144, 42);
        int dialBottom = dialTop + 396;
        int cancelTop = LocketTimer.computeCancelPillTopY(
                2400, 0, true, 450, 1530, dialBottom, 144, 48, 42);
        int cancelBottom = cancelTop + 144;

        assertTrue(dialTop >= 450 + 180, "Dial must clear top viewfinder chrome");
        assertEquals(dialBottom + 42, cancelTop, "Cancel pill anchors directly below countdown dial");
        assertTrue(cancelBottom <= 1530 - 204,
                "Cancel pill bottom (" + cancelBottom + ") must clear bottom-center Photo/Video switcher ("
                        + (1530 - 204) + ")");

        // Compact cover screen gracefully clamps cancel pill inside decor bounds
        int compactCancelTop = LocketTimer.computeCancelPillTopY(
                750, 0, true, 60, 660, 620, 144, 48, 42);
        assertEquals(750 - 144 - 48, compactCancelTop);
    }

    @Test
    void nextTickDelayAlignsToExactSecondBoundaries() {
        assertEquals(0L, LocketTimer.computeNextTickDelayMs(0L));
        assertEquals(0L, LocketTimer.computeNextTickDelayMs(-50L));
        assertEquals(1000L, LocketTimer.computeNextTickDelayMs(3000L));
        assertEquals(250L, LocketTimer.computeNextTickDelayMs(2250L));
        assertEquals(999L, LocketTimer.computeNextTickDelayMs(999L));
        assertEquals(1L, LocketTimer.computeNextTickDelayMs(1L));
    }

    @Test
    void activeTimerBadgeContrastPassesWcagAaOverWhiteAndBlack() {
        // Gold #FFB800 over 0xB3000000 translucent scrim composited on pure white (#FFFFFF)
        int scrimOnWhite = LocketUiKit.compositeOver(LocketTimer.COLOR_BADGE_BG, 0xFFFFFF);
        double ratioOnWhite = LocketUiKit.contrastRatio(LocketTimer.COLOR_BADGE_GOLD, scrimOnWhite);
        assertTrue(ratioOnWhite >= 4.5d,
                "Active timer badge gold text must meet WCAG AA >= 4.5:1 even over white, got " + ratioOnWhite);

        int scrimOnBlack = LocketUiKit.compositeOver(LocketTimer.COLOR_BADGE_BG, 0x000000);
        double ratioOnBlack = LocketUiKit.contrastRatio(LocketTimer.COLOR_BADGE_GOLD, scrimOnBlack);
        assertTrue(ratioOnBlack >= 4.5d,
                "Active timer badge gold text must meet WCAG AA >= 4.5:1 over dark scene, got " + ratioOnBlack);
    }
}
