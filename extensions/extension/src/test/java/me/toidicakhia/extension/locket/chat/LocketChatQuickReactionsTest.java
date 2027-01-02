/*
 * Copyright (C) 2026 toidicakhia
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package me.toidicakhia.extension.locket.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import me.toidicakhia.extension.locket.InMemorySharedPreferences;
import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.settings.LocketPreferences;
import me.toidicakhia.extension.shared.reflect.Reflect;
import me.toidicakhia.extension.shared.reflect.ReflectField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LocketChatQuickReactionsTest {
    private InMemorySharedPreferences preferences;
    private ReflectField cachedPreferences;
    private Object previousPreferences;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        preferences = new InMemorySharedPreferences();
        cachedPreferences = Reflect.declaredField(LocketPreferences.class, "cachedPreferences");
        previousPreferences = cachedPreferences.get(null);
        cachedPreferences.set(null, preferences);
        LocketSettings.PAUSED.set(preferences, false);
        LocketSettings.unmarkApplied(LocketSettings.QUICK_REACTIONS_5.featureId());
    }

    @AfterEach
    void tearDown() throws ReflectiveOperationException {
        LocketSettings.unmarkApplied(LocketSettings.QUICK_REACTIONS_5.featureId());
        cachedPreferences.set(null, previousPreferences);
    }

    @Test
    void limitFollowsAppliedToggleAndPauseState() {
        assertEquals(3, LocketChatQuickReactions.limit());

        LocketSettings.markQuickReactions5PatchApplied();
        assertEquals(5, LocketChatQuickReactions.limit());

        preferences.edit().putBoolean(LocketSettings.QUICK_REACTIONS_5.key(), false).apply();
        assertEquals(3, LocketChatQuickReactions.limit());

        preferences.edit().putBoolean(LocketSettings.QUICK_REACTIONS_5.key(), true).apply();
        assertEquals(5, LocketChatQuickReactions.limit());

        LocketSettings.PAUSED.set(preferences, true);
        assertEquals(3, LocketChatQuickReactions.limit());
    }
}
