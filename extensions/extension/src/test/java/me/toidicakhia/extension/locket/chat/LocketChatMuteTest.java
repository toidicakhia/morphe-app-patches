/*
 * Copyright (C) 2026 toidicakhia
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package me.toidicakhia.extension.locket.chat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import me.toidicakhia.extension.locket.InMemorySharedPreferences;
import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.settings.LocketPreferences;
import me.toidicakhia.extension.shared.reflect.Reflect;
import me.toidicakhia.extension.shared.reflect.ReflectField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LocketChatMuteTest {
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
        LocketSettings.unmarkApplied(LocketSettings.MUTE_CHAT.featureId());
    }

    @AfterEach
    void tearDown() throws ReflectiveOperationException {
        LocketSettings.unmarkApplied(LocketSettings.MUTE_CHAT.featureId());
        cachedPreferences.set(null, previousPreferences);
    }

    @Test
    void muteListTogglesAndPersists() {
        assertFalse(LocketChatMute.isMuted("conv-1"));
        assertTrue(LocketChatMute.setMuted("conv-1", true));
        assertTrue(LocketChatMute.isMuted("conv-1"));
        assertTrue(LocketChatMute.mutedChats().containsAll(Set.of("conv-1")));

        assertFalse(LocketChatMute.toggle("conv-1"));
        assertFalse(LocketChatMute.isMuted("conv-1"));
        assertTrue(LocketChatMute.toggle("group-1"));
        assertTrue(LocketChatMute.isMuted("group-1"));
        assertTrue(LocketChatMute.mutedChats().contains("group-1"));

        assertFalse(LocketChatMute.setMuted("", true));
        assertFalse(LocketChatMute.isMuted(null));
    }

    @Test
    void dropsMutedDirectAndGroupChatPushesOnly() {
        LocketSettings.markChatMutePatchApplied();
        LocketChatMute.setMuted("conv-1", true);
        LocketChatMute.setMuted("group-1", true);

        assertTrue(LocketChatMute.shouldDropPush(push("chat-message", "conversationId", "conv-1")));
        assertTrue(LocketChatMute.shouldDropPush(push("chat-reaction", "conversationId", "conv-1")));
        assertTrue(LocketChatMute.shouldDropPush(push("group-chat-message", "groupId", "group-1")));
        assertTrue(LocketChatMute.shouldDropPush(push("group-chat-reaction", "groupId", "group-1")));

        // Unmuted chats and other push types still arrive.
        assertFalse(LocketChatMute.shouldDropPush(push("chat-message", "conversationId", "conv-2")));
        assertFalse(LocketChatMute.shouldDropPush(push("group-chat-message", "groupId", "group-2")));
        assertFalse(LocketChatMute.shouldDropPush(push("moment", "conversationId", "conv-1")));
        assertFalse(LocketChatMute.shouldDropPush(push("friend-request", "groupId", "group-1")));
        assertFalse(LocketChatMute.shouldDropPush(new HashMap<>()));
        assertFalse(LocketChatMute.shouldDropPush(null));
        assertFalse(LocketChatMute.shouldDropPush("not a map"));
    }

    @Test
    void inactiveOrDisabledFeatureNeverDropsPushes() {
        LocketChatMute.setMuted("conv-1", true);
        assertFalse(LocketChatMute.shouldDropPush(push("chat-message", "conversationId", "conv-1")));

        LocketSettings.markChatMutePatchApplied();
        assertTrue(LocketChatMute.shouldDropPush(push("chat-message", "conversationId", "conv-1")));

        preferences.edit().putBoolean(LocketSettings.MUTE_CHAT.key(), false).apply();
        assertFalse(LocketChatMute.shouldDropPush(push("chat-message", "conversationId", "conv-1")));

        preferences.edit().putBoolean(LocketSettings.MUTE_CHAT.key(), true).apply();
        LocketSettings.PAUSED.set(preferences, true);
        assertFalse(LocketChatMute.shouldDropPush(push("chat-message", "conversationId", "conv-1")));
    }

    private static Map<String, Object> push(String type, String idKey, String id) {
        Map<String, Object> map = new HashMap<>();
        map.put("type", type);
        map.put(idKey, id);
        map.put("notification_title", "Alice");
        map.put("notification_body", "Hi");
        return map;
    }
}
