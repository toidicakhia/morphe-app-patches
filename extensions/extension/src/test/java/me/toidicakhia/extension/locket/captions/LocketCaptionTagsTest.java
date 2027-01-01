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
package me.toidicakhia.extension.locket.captions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.TimeZone;
import me.toidicakhia.extension.locket.LocketStrings;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LocketCaptionTagsTest {

    @BeforeEach
    void useEnglish() {
        LocketStrings.setLanguage(LocketStrings.LANG_EN);
    }

    @Test
    void fillsTimeDateAndStreakAtFixedZone() {
        long millis = Instant.parse("2024-01-02T03:04:05Z").toEpochMilli();
        assertEquals("03:04 · 02/01/2024 · 365 days",
                LocketCaptionTags.fillAt("{time} · {date} · {streak}", millis, 365,
                        TimeZone.getTimeZone("UTC")));
        assertEquals("03:04 / 02/01/2024 / ?",
                LocketCaptionTags.fillAt("{time} / {date} / {streak}", millis, 0,
                        TimeZone.getTimeZone("UTC")));
        assertNull(LocketCaptionTags.fillAt(null, millis, 1, TimeZone.getTimeZone("UTC")));
    }

    @Test
    void detectsEveryDynamicPlaceholder() {
        assertTrue(LocketCaptionTags.hasPlaceholder("hi {battery}"));
        assertTrue(LocketCaptionTags.hasPlaceholder("{time}"));
        assertTrue(LocketCaptionTags.hasPlaceholder("on {date}"));
        assertTrue(LocketCaptionTags.hasPlaceholder("{streak} days"));
        assertFalse(LocketCaptionTags.hasPlaceholder("plain caption"));
        assertFalse(LocketCaptionTags.hasPlaceholder(null));
    }

    @Test
    void formatsUnknownAndKnownStreak() {
        assertEquals("?", LocketCaptionTags.formatStreak(0));
        assertEquals("365 days", LocketCaptionTags.formatStreak(365));
    }
}
