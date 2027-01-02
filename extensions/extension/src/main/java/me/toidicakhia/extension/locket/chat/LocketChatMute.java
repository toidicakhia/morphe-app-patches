/*
 * Copyright (C) 2026 toidicakhia
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package me.toidicakhia.extension.locket.chat;

import android.content.SharedPreferences;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.debug.LocketLogger;
import me.toidicakhia.extension.locket.settings.LocketPreferences;

/**
 * Mutes Locket push notifications for selected direct conversations and groups. The mute
 * list lives on this device; Locket's unread counts and the other person's view are unchanged.
 */
@SuppressWarnings("unused")
public final class LocketChatMute {
    private static final String TAG = "LocketChatMute";
    private static final String PREFERENCES_KEY = "locket_extra_muted_chats";
    private static final String[] CHAT_TYPES = {
        "chat-message", "chat-reaction", "group-chat-message", "group-chat-reaction",
    };

    private LocketChatMute() {}

    /**
     * Hooked at the start of Locket's push handler (`WidgetPushService.d(Map)`): returns true
     * when the push belongs to a muted conversation so the handler drops it silently.
     */
    public static boolean shouldDropPush(Object map) {
        try {
            if (!LocketSettings.MUTE_CHAT.isActive() || !(map instanceof Map<?, ?>)) return false;
            Object type = ((Map<?, ?>) map).get("type");
            if (!(type instanceof String) || !isChatType((String) type)) return false;
            String conversationId = string(((Map<?, ?>) map).get("conversationId"));
            if (isMuted(conversationId)) return true;
            String groupId = string(((Map<?, ?>) map).get("groupId"));
            return isMuted(groupId);
        } catch (Throwable error) {
            LocketLogger.w(TAG, "Could not check muted chat push", error);
            return false;
        }
    }

    static boolean isChatType(String type) {
        for (String candidate : CHAT_TYPES) {
            if (candidate.equals(type)) return true;
        }
        return false;
    }

    static String string(Object value) {
        if (!(value instanceof String)) return null;
        String trimmed = ((String) value).trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static boolean isMuted(String id) {
        if (id == null || id.isEmpty()) return false;
        try {
            SharedPreferences preferences = LocketPreferences.get();
            if (preferences == null) return false;
            Set<String> stored = preferences.getStringSet(PREFERENCES_KEY, null);
            return stored != null && stored.contains(id);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean setMuted(String id, boolean muted) {
        if (id == null || id.isEmpty()) return false;
        try {
            SharedPreferences preferences = LocketPreferences.get();
            if (preferences == null) return false;
            Set<String> stored = preferences.getStringSet(PREFERENCES_KEY, null);
            HashSet<String> next = stored == null ? new HashSet<>() : new HashSet<>(stored);
            boolean changed = muted ? next.add(id) : next.remove(id);
            if (!changed) return muted;
            if (next.isEmpty()) {
                preferences.edit().remove(PREFERENCES_KEY).apply();
            } else {
                preferences.edit().putStringSet(PREFERENCES_KEY, next).apply();
            }
            return muted;
        } catch (Throwable error) {
            LocketLogger.w(TAG, "Could not save muted chat", error);
            return muted;
        }
    }

    public static boolean toggle(String id) {
        return setMuted(id, !isMuted(id));
    }

    public static Set<String> mutedChats() {
        try {
            SharedPreferences preferences = LocketPreferences.get();
            if (preferences == null) return Collections.emptySet();
            Set<String> stored = preferences.getStringSet(PREFERENCES_KEY, null);
            return stored == null ? Collections.emptySet() : new HashSet<>(stored);
        } catch (Throwable ignored) {
            return Collections.emptySet();
        }
    }
}
