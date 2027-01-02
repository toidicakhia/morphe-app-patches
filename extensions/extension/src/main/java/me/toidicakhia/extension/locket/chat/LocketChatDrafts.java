/*
 * Copyright (C) 2026 toidicakhia
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package me.toidicakhia.extension.locket.chat;

import android.content.SharedPreferences;
import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import kotlin.jvm.functions.Function1;
import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.debug.LocketLogger;
import me.toidicakhia.extension.locket.settings.LocketPreferences;
import me.toidicakhia.extension.shared.reflect.Reflect;
import me.toidicakhia.extension.shared.reflect.ReflectField;
import me.toidicakhia.extension.shared.reflect.ReflectMethod;

/**
 * Keeps unsent chat text per conversation for Locket 2.6.2 direct (Ltf4) and group (Ld87)
 * chats, and restores it into the chat state when the conversation opens again.
 */
@SuppressWarnings("unused")
public final class LocketChatDrafts {
    private static final String TAG = "LocketChatDrafts";
    private static final String PREFERENCES_KEY = "locket_extra_chat_drafts_store";
    private static final String SEPARATOR = "\n";
    // Keeps every qi4 field except the draft (bit 0x2).
    private static final int DIRECT_DRAFT_MASK = 524285;

    private static volatile WeakReference<Object> activeDirectVm = new WeakReference<>(null);
    private static volatile WeakReference<Object> activeGroupVm = new WeakReference<>(null);
    private static final Map<Object, DraftCallback> CALLBACK_WRAPPERS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private LocketChatDrafts() {}

    /** Hooked at the direct conversation composable entry. */
    public static void captureDirectVm(Object vm) {
        if (vm == null) return;
        activeDirectVm = new WeakReference<>(vm);
        activeGroupVm = new WeakReference<>(null);
    }

    /** Hooked at the group conversation composable entry. */
    public static void captureGroupVm(Object vm) {
        if (vm == null) return;
        activeGroupVm = new WeakReference<>(vm);
        activeDirectVm = new WeakReference<>(null);
    }

    /** Hooked at the end of the direct chat ViewModel constructor (`Ltf4.<init>`). */
    public static void restoreDirect(Object vm) {
        try {
            if (!LocketSettings.CHAT_DRAFTS.isActive() || vm == null) return;
            String key = directKey(vm);
            if (key == null) return;
            String draft = savedDraft(key);
            if (draft == null || draft.isEmpty()) return;
            Object flow = readField(vm, "g");
            if (flow == null) return;
            ReflectMethod getValue = Reflect.findMethod(flow.getClass(), "getValue");
            if (getValue == null) return;
            Object state = getValue.invoke(flow);
            if (state == null) return;
            Class<?> stateClass = state.getClass();
            ReflectMethod copy = Reflect.findMethodMatching(stateClass, "a",
                    method -> method.isStatic() && method.getParameterCount() == 21
                            && method.getReturnType() == stateClass);
            if (copy == null) return;
            Object updated = copy.invoke(null, state, null, draft, null, false, null, false, false, false,
                    false, null, null, false, false, null, null, null, null, null, null, DIRECT_DRAFT_MASK);
            if (updated == null) return;
            Reflect.method(flow.getClass(), "m", Object.class, Object.class).invoke(flow, null, updated);
        } catch (Throwable error) {
            LocketLogger.w(TAG, "Could not restore direct draft", error);
        }
    }

    /** Hooked at the end of the group chat ViewModel constructor (`Ld87.<init>`). */
    public static void restoreGroup(Object vm) {
        try {
            if (!LocketSettings.CHAT_DRAFTS.isActive() || vm == null) return;
            String key = groupKey(vm);
            if (key == null) return;
            String draft = savedDraft(key);
            if (draft == null || draft.isEmpty()) return;
            Object flow = readField(vm, "v");
            if (flow == null) return;
            Reflect.method(flow.getClass(), "m", Object.class, Object.class).invoke(flow, null, draft);
        } catch (Throwable error) {
            LocketLogger.w(TAG, "Could not restore group draft", error);
        }
    }

    /**
     * Hooked at the shared chat composer entry (`Lf1a.d`): wraps the onDraftChange callback
     * so every typed text is stored for the open conversation. An empty draft clears the
     * stored text (send emptied the composer, or the user deleted the draft).
     */
    public static Object wrapDraftCallback(String draft, Object callback) {
        try {
            if (!(callback instanceof Function1<?, ?>)) return callback;
            if (!LocketSettings.CHAT_DRAFTS.isActive()) return callback;
            String key = activeKey();
            if (key == null) return callback;
            if (draft == null || draft.isEmpty()) {
                removeDraft(key);
            }
            synchronized (CALLBACK_WRAPPERS) {
                DraftCallback wrapper = CALLBACK_WRAPPERS.get(callback);
                if (wrapper == null || !wrapper.key.equals(key)) {
                    wrapper = new DraftCallback(key, callback);
                    CALLBACK_WRAPPERS.put(callback, wrapper);
                }
                return wrapper;
            }
        } catch (Throwable error) {
            LocketLogger.w(TAG, "Could not wrap draft callback", error);
            return callback;
        }
    }

    static String activeKey() {
        Object group = activeGroupVm.get();
        if (group != null) return groupKey(group);
        Object direct = activeDirectVm.get();
        if (direct != null) return directKey(direct);
        return null;
    }

    static String directKey(Object vm) {
        String conversationId = readString(vm, "e");
        if (conversationId != null && !conversationId.isEmpty()) return "d:" + conversationId;
        String peerUid = readString(vm, "d");
        if (peerUid != null && !peerUid.isEmpty()) return "p:" + peerUid;
        return null;
    }

    static String groupKey(Object vm) {
        String groupId = readString(vm, "b");
        return groupId != null && !groupId.isEmpty() ? "g:" + groupId : null;
    }

    static void saveDraft(String key, String text) {
        if (key == null || key.isEmpty()) return;
        try {
            if (text == null || text.trim().isEmpty()) {
                removeDraft(key);
                return;
            }
            SharedPreferences preferences = LocketPreferences.get();
            if (preferences == null) return;
            HashSet<String> entries = currentEntries(preferences);
            removeEntriesFor(entries, key);
            entries.add(key + SEPARATOR + text);
            preferences.edit().putStringSet(PREFERENCES_KEY, entries).apply();
        } catch (Throwable error) {
            LocketLogger.w(TAG, "Could not save chat draft", error);
        }
    }

    static void removeDraft(String key) {
        if (key == null || key.isEmpty()) return;
        try {
            SharedPreferences preferences = LocketPreferences.get();
            if (preferences == null) return;
            HashSet<String> entries = currentEntries(preferences);
            if (!removeEntriesFor(entries, key)) return;
            if (entries.isEmpty()) {
                preferences.edit().remove(PREFERENCES_KEY).apply();
            } else {
                preferences.edit().putStringSet(PREFERENCES_KEY, entries).apply();
            }
        } catch (Throwable error) {
            LocketLogger.w(TAG, "Could not clear chat draft", error);
        }
    }

    static String savedDraft(String key) {
        if (key == null || key.isEmpty()) return "";
        try {
            SharedPreferences preferences = LocketPreferences.get();
            if (preferences == null) return "";
            String prefix = key + SEPARATOR;
            for (String entry : currentEntries(preferences)) {
                if (entry.startsWith(prefix)) return entry.substring(prefix.length());
            }
        } catch (Throwable ignored) {
        }
        return "";
    }

    private static boolean removeEntriesFor(HashSet<String> entries, String key) {
        String prefix = key + SEPARATOR;
        boolean removed = false;
        Iterator<String> iterator = entries.iterator();
        while (iterator.hasNext()) {
            if (iterator.next().startsWith(prefix)) {
                iterator.remove();
                removed = true;
            }
        }
        return removed;
    }

    private static HashSet<String> currentEntries(SharedPreferences preferences) {
        HashSet<String> entries = new HashSet<>();
        Set<String> stored = preferences.getStringSet(PREFERENCES_KEY, null);
        if (stored != null) entries.addAll(stored);
        return entries;
    }

    private static Object readField(Object target, String name) {
        if (target == null) return null;
        ReflectField field = Reflect.findDeclaredField(target.getClass(), name);
        return field == null ? null : field.get(target);
    }

    private static String readString(Object target, String name) {
        Object value = readField(target, name);
        return value instanceof String ? (String) value : null;
    }

    private static final class DraftCallback implements Function1<Object, Object> {
        final String key;
        final Function1<Object, Object> delegate;

        @SuppressWarnings("unchecked")
        DraftCallback(String key, Object delegate) {
            this.key = key;
            this.delegate = (Function1<Object, Object>) delegate;
        }

        @Override
        public Object invoke(Object text) {
            String value = text instanceof String ? (String) text : "";
            saveDraft(key, value);
            return delegate.invoke(text);
        }
    }
}
