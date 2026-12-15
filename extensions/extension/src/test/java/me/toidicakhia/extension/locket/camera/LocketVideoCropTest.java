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
// Tests for LocketVideoCrop BitratePlan atomic consumption.

package me.toidicakhia.extension.locket.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

class LocketVideoCropTest {

    @AfterEach
    void clearPendingPlan() throws Exception {
        setPendingPlan(null);
    }

    @Test
    void consumesVideoAndAudioBitrateExactlyOnceThenClearsPlan() throws Exception {
        stageTestPlan(1_500_000, 192_000);

        assertEquals(1_500_000, LocketVideoCrop.consumePendingBitrateBps());
        assertEquals(0, LocketVideoCrop.consumePendingBitrateBps());
        assertNotNull(getPendingPlan());

        assertEquals(192_000, LocketVideoCrop.consumePendingAudioBitrateBps());
        assertEquals(0, LocketVideoCrop.consumePendingAudioBitrateBps());
        assertNull(getPendingPlan());
    }

    @Test
    void concurrentConsumptionGrantsEachTrackAtMostOnce() throws Exception {
        int threadsPerTrack = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threadsPerTrack * 2);
        try {
            for (int round = 0; round < 50; round++) {
                stageTestPlan(2_000_000, 128_000);
                CountDownLatch start = new CountDownLatch(1);
                AtomicInteger videoWins = new AtomicInteger();
                AtomicInteger audioWins = new AtomicInteger();
                List<Future<?>> futures = new ArrayList<>();

                for (int i = 0; i < threadsPerTrack; i++) {
                    futures.add(pool.submit(() -> {
                        start.await();
                        int bps = LocketVideoCrop.consumePendingBitrateBps();
                        if (bps == 2_000_000) {
                            videoWins.incrementAndGet();
                        } else {
                            assertEquals(0, bps);
                        }
                        return null;
                    }));
                    futures.add(pool.submit(() -> {
                        start.await();
                        int bps = LocketVideoCrop.consumePendingAudioBitrateBps();
                        if (bps == 128_000) {
                            audioWins.incrementAndGet();
                        } else {
                            assertEquals(0, bps);
                        }
                        return null;
                    }));
                }

                start.countDown();
                for (Future<?> future : futures) {
                    future.get(10, TimeUnit.SECONDS);
                }

                assertEquals(1, videoWins.get(), "Video bitrate must be consumed exactly once");
                assertEquals(1, audioWins.get(), "Audio bitrate must be consumed exactly once");
                assertNull(getPendingPlan(), "Plan must be cleared after both tracks are consumed");
            }
        } finally {
            pool.shutdownNow();
        }
    }

    private static void stageTestPlan(int videoBps, int audioBps) throws Exception {
        Class<?> planClass = Class.forName(
                "me.toidicakhia.extension.locket.camera.LocketVideoCrop$BitratePlan");
        Constructor<?> ctor = planClass.getDeclaredConstructor(
                int.class, int.class, int.class, int.class,
                int.class, int.class, int.class, long.class);
        ctor.setAccessible(true);
        Object plan = ctor.newInstance(
                videoBps, audioBps, 720, 720, 720, 720, 720, System.nanoTime() / 1_000_000L);
        setPendingPlan(plan);
    }

    private static void setPendingPlan(Object plan) throws Exception {
        Field field = LocketVideoCrop.class.getDeclaredField("pendingPlan");
        field.setAccessible(true);
        field.set(null, plan);
    }

    private static Object getPendingPlan() throws Exception {
        Field field = LocketVideoCrop.class.getDeclaredField("pendingPlan");
        field.setAccessible(true);
        return field.get(null);
    }
}
