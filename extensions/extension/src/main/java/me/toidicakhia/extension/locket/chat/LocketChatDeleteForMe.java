/*
 * Copyright (C) 2026 toidicakhia
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package me.toidicakhia.extension.locket.chat;

import android.content.Context;
import android.content.SharedPreferences;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import kotlin.jvm.functions.Function0;
import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.LocketStrings;
import me.toidicakhia.extension.locket.debug.LocketLogger;
import me.toidicakhia.extension.locket.settings.LocketPreferences;
import me.toidicakhia.extension.shared.reflect.Reflect;
import me.toidicakhia.extension.shared.reflect.ReflectConstructor;
import me.toidicakhia.extension.shared.reflect.ReflectField;
import me.toidicakhia.extension.shared.reflect.ReflectMethod;

/**
 * Local "Delete for me": hides selected direct and group chat messages on this device across
 * state reloads. Nothing is sent to Locket's servers; other members keep the messages.
 */
@SuppressWarnings("unused")
public final class LocketChatDeleteForMe {
    private static final String TAG = "LocketDeleteForMe";
    private static final String PREFERENCES_KEY = "locket_extra_deleted_messages";
    private static final String ENTRY_SEPARATOR = "\n";
    private static final String ACTION_ID = "delete_for_me";
    private static final String ACTION_ICON_NAME = "action_delete";
    private static final int ACTION_ICON_FALLBACK = 0x7f070067;
    private static final int DIRECT_STATE_MASK = 524286;
    private static final int GROUP_STATE_MASK = 509;

    private static volatile WeakReference<Object> activeDirectVm = new WeakReference<>(null);
    private static volatile WeakReference<Object> activeGroupVm = new WeakReference<>(null);
    private static volatile boolean unitResolved;
    private static volatile Object unitValue;

    private LocketChatDeleteForMe() {}

    /** Hooked on the direct conversation composable to remember the visible chat ViewModel. */
    public static void captureDirectVm(Object vm) {
        if (vm != null) activeDirectVm = new WeakReference<>(vm);
    }

    /** Hooked on the group conversation composable to remember the visible chat ViewModel. */
    public static void captureGroupVm(Object vm) {
        if (vm != null) activeGroupVm = new WeakReference<>(vm);
    }

    /**
     * Hooked at the start of the direct state transform (`Ltf4.n(Ldg4;)Ldg4;`).
     *
     * @param vm    direct chat ViewModel (`Ltf4`)
     * @param state direct conversation state (`Ldg4`)
     */
    public static Object filterDirectState(Object vm, Object state) {
        try {
            if (!LocketSettings.DELETE_FOR_ME.isActive() || vm == null || state == null) return state;
            captureDirectVm(vm);
            String conversationId = readString(vm, "e");
            if (conversationId == null || conversationId.isEmpty()) return state;
            return filterState(state, "a", conversationId);
        } catch (Throwable error) {
            LocketLogger.w(TAG, "Could not filter direct chat state", error);
            return state;
        }
    }

    /**
     * Hooked at the start of the group state transform (`Ld87.q(Lz07;)Lz07;`).
     *
     * @param vm    group chat ViewModel (`Ld87`)
     * @param state group conversation state (`Lz07`)
     */
    public static Object filterGroupState(Object vm, Object state) {
        try {
            if (!LocketSettings.DELETE_FOR_ME.isActive() || vm == null || state == null) return state;
            captureGroupVm(vm);
            String groupId = readString(vm, "b");
            if (groupId == null || groupId.isEmpty()) return state;
            return filterState(state, "b", groupId);
        } catch (Throwable error) {
            LocketLogger.w(TAG, "Could not filter group chat state", error);
            return state;
        }
    }

    /**
     * Hooked before the direct message action list is handed to the message action sheet.
     * Appends "Delete for me" and returns the decorated list.
     */
    public static Object decorateDirectMenu(Object list, Object message, Object actionCallback) {
        try {
            if (!LocketSettings.DELETE_FOR_ME.isActive() || !(list instanceof List<?>) || message == null) {
                return list;
            }
            String messageId = messageId(message);
            if (messageId == null || messageId.isEmpty()) return list;
            Object vm = directVmFromCallback(actionCallback);
            if (vm == null) vm = activeDirectVm.get();
            if (vm == null) return list;
            String conversationId = readString(vm, "e");
            if (conversationId == null || conversationId.isEmpty()) return list;
            Object action = buildAction(
                    message.getClass().getClassLoader(),
                    new DirectDeleteClick(new WeakReference<>(vm), conversationId, messageId));
            if (action == null) return list;
            ArrayList<Object> decorated = new ArrayList<>((List<?>) list);
            decorated.add(action);
            return decorated;
        } catch (Throwable error) {
            LocketLogger.w(TAG, "Could not decorate direct chat menu", error);
            return list;
        }
    }

    /**
     * Hooked before the group message action list is snapshotted. Appends "Delete for me" for
     * non-system messages into the mutable list builder.
     */
    public static void addGroupAction(Object builder, Object message) {
        try {
            if (!LocketSettings.DELETE_FOR_ME.isActive()) return;
            if (!(builder instanceof List<?>) || message == null || isSystem(message)) return;
            String messageId = messageId(message);
            if (messageId == null || messageId.isEmpty()) return;
            Object vm = activeGroupVm.get();
            if (vm == null) return;
            String groupId = readString(vm, "b");
            if (groupId == null || groupId.isEmpty()) return;
            Object action = buildAction(
                    message.getClass().getClassLoader(),
                    new GroupDeleteClick(new WeakReference<>(vm), groupId, messageId));
            if (action == null) return;
            @SuppressWarnings("unchecked")
            List<Object> actions = (List<Object>) builder;
            actions.add(action);
        } catch (Throwable error) {
            LocketLogger.w(TAG, "Could not add group delete-for-me action", error);
        }
    }

    /**
     * Hides every cached copy of a message for this conversation and emits a filtered state
     * so the open chat updates immediately.
     */
    static void hideAndRefreshDirect(Object vm, String conversationId, String messageId) {
        if (conversationId == null || conversationId.isEmpty() || messageId == null || messageId.isEmpty()) return;
        hideEntry(conversationId, messageId);
        refreshDirect(vm);
    }

    static void hideAndRefreshGroup(Object vm, String groupId, String messageId) {
        if (groupId == null || groupId.isEmpty() || messageId == null || messageId.isEmpty()) return;
        hideEntry(groupId, messageId);
        refreshGroup(vm);
    }

    private static void refreshDirect(Object vm) {
        if (vm == null) return;
        try {
            ReflectField flowField = Reflect.findDeclaredField(vm.getClass(), "g");
            if (flowField == null) return;
            Object flow = flowField.get(vm);
            if (flow == null) return;
            Object current = Reflect.findMethod(flow.getClass(), "getValue").invoke(flow);
            if (current == null) return;
            ReflectField stateField = Reflect.findDeclaredField(current.getClass(), "a");
            Object state = stateField == null ? null : stateField.get(current);
            if (state == null) return;
            Object filtered = filterDirectState(vm, state);
            if (filtered == state) return;
            Class<?> qiClass = current.getClass();
            ReflectMethod copy = Reflect.findMethodMatching(qiClass, "a",
                    (Predicate<ReflectMethod>) method -> method.isStatic() && method.getParameterCount() == 21
                            && method.getReturnType() == qiClass);
            if (copy == null) return;
            Object updated = copy.invoke(null, current, filtered, null, null, false, null, false, false, false,
                    false, null, null, false, false, null, null, null, null, null, null, DIRECT_STATE_MASK);
            Reflect.method(flow.getClass(), "m", Object.class, Object.class).invoke(flow, null, updated);
        } catch (Throwable error) {
            LocketLogger.w(TAG, "Could not refresh direct chat state", error);
        }
    }

    private static void refreshGroup(Object vm) {
        if (vm == null) return;
        try {
            ReflectField flowField = Reflect.findDeclaredField(vm.getClass(), "o");
            if (flowField == null) return;
            Object flow = flowField.get(vm);
            if (flow == null) return;
            Object current = Reflect.findMethod(flow.getClass(), "getValue").invoke(flow);
            if (current == null) return;
            Object filtered = filterGroupState(vm, current);
            if (filtered == current) return;
            Reflect.method(flow.getClass(), "m", Object.class, Object.class).invoke(flow, null, filtered);
        } catch (Throwable error) {
            LocketLogger.w(TAG, "Could not refresh group chat state", error);
        }
    }

    private static Object filterState(Object state, String listFieldName, String conversationId) {
        ReflectField messagesField = Reflect.findDeclaredField(state.getClass(), listFieldName);
        if (messagesField == null) return state;
        Object rawMessages = messagesField.get(state);
        if (!(rawMessages instanceof List<?>)) return state;
        ArrayList<Object> kept = filterMessages((List<?>) rawMessages, loadEntries(), conversationId);
        if (kept == null) return state;
        Class<?> stateClass = state.getClass();
        ReflectMethod copy = findStateCopy(stateClass);
        if (copy == null) return state;
        Object updated;
        if (copy.getParameterCount() == 2) {
            updated = copy.invoke(null, state, kept);
        } else {
            updated = copy.invoke(null, state, null, kept, null, null, false, false, GROUP_STATE_MASK);
        }
        return updated != null ? updated : state;
    }

    private static ReflectMethod findStateCopy(Class<?> stateClass) {
        if (stateClass == null) return null;
        if ("dg4".equals(stateClass.getName())) {
            return Reflect.findDeclaredMethod(stateClass, "a", stateClass, ArrayList.class);
        }
        if ("z07".equals(stateClass.getName())) {
            ReflectMethod exact = Reflect.findMethodMatching(stateClass, "a",
                    (Predicate<ReflectMethod>) method -> method.isStatic() && method.getParameterCount() == 8
                            && method.getReturnType() == stateClass);
            if (exact != null) return exact;
        }
        return Reflect.findMethodMatching(stateClass, "a",
                (Predicate<ReflectMethod>) method -> method.isStatic()
                        && (method.getParameterCount() == 2 || method.getParameterCount() == 8)
                        && method.getReturnType() == stateClass);
    }

    /** Returns the filtered list, or null when nothing was hidden. */
    static ArrayList<Object> filterMessages(List<?> messages, Set<String> hiddenEntries, String conversationId) {
        if (messages == null || messages.isEmpty() || hiddenEntries == null || hiddenEntries.isEmpty()
                || conversationId == null || conversationId.isEmpty()) {
            return null;
        }
        ArrayList<Object> kept = null;
        for (int index = 0; index < messages.size(); index++) {
            Object message = messages.get(index);
            String id = messageId(message);
            boolean hidden = id != null && !id.isEmpty() && hiddenEntries.contains(entryKey(conversationId, id));
            if (hidden) {
                if (kept == null) {
                    kept = new ArrayList<>(messages.size());
                    for (int copy = 0; copy < index; copy++) {
                        kept.add(messages.get(copy));
                    }
                }
            } else if (kept != null) {
                kept.add(message);
            }
        }
        return kept;
    }

    static boolean hideEntry(String conversationId, String messageId) {
        try {
            SharedPreferences preferences = LocketPreferences.get();
            if (preferences == null) return false;
            Set<String> stored = preferences.getStringSet(PREFERENCES_KEY, null);
            HashSet<String> next = stored == null ? new HashSet<>() : new HashSet<>(stored);
            if (!next.add(entryKey(conversationId, messageId))) return false;
            preferences.edit().putStringSet(PREFERENCES_KEY, next).apply();
            return true;
        } catch (Throwable error) {
            LocketLogger.w(TAG, "Could not save hidden message", error);
            return false;
        }
    }

    static Set<String> loadEntries() {
        try {
            SharedPreferences preferences = LocketPreferences.get();
            if (preferences == null) return null;
            return preferences.getStringSet(PREFERENCES_KEY, null);
        } catch (Throwable ignored) {
            return null;
        }
    }

    static String entryKey(String conversationId, String messageId) {
        return conversationId + ENTRY_SEPARATOR + messageId;
    }

    static String messageId(Object message) {
        if (message == null) return null;
        try {
            ReflectField field = Reflect.findDeclaredField(message.getClass(), "a");
            Object value = field == null ? null : field.get(message);
            return value instanceof String ? (String) value : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean isSystem(Object message) {
        try {
            ReflectField field = Reflect.findDeclaredField(message.getClass(), "f");
            return field != null && Boolean.TRUE.equals(field.get(message));
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static Object directVmFromCallback(Object callback) {
        if (callback == null) return null;
        try {
            ReflectField vmField = Reflect.findDeclaredField(callback.getClass(), "b");
            Object candidate = vmField == null ? null : vmField.get(callback);
            if (candidate == null) return null;
            if (Reflect.findDeclaredField(candidate.getClass(), "e") == null) return null;
            if (Reflect.findDeclaredField(candidate.getClass(), "g") == null) return null;
            return candidate;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String readString(Object target, String fieldName) {
        try {
            ReflectField field = Reflect.findDeclaredField(target.getClass(), fieldName);
            Object value = field == null ? null : field.get(target);
            return value instanceof String ? (String) value : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Object buildAction(ClassLoader loader, Function0<Object> click) {
        try {
            String label = LocketStrings.t("locket.delete_for_me_action");
            if (label == null || label.isEmpty() || label.equals("locket.delete_for_me_action")) {
                label = "Delete for me";
            }
            Context context = LocketSettings.getAppContext();
            int icon = ACTION_ICON_FALLBACK;
            if (context != null) {
                try {
                    int resolved = context.getResources().getIdentifier(
                            ACTION_ICON_NAME, "drawable", context.getPackageName());
                    if (resolved != 0) icon = resolved;
                } catch (Throwable ignored) {
                }
            }
            Class<?> actionType = Reflect.findClass("qz9", loader);
            if (actionType == null) return null;
            ReflectConstructor constructor = Reflect.findConstructor(actionType,
                    String.class, int.class, String.class, boolean.class, boolean.class, Function0.class);
            if (constructor == null) return null;
            return constructor.newInstance(ACTION_ID, icon, label, true, true, click);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Object resolveKotlinUnit() {
        if (unitResolved) return unitValue;
        Object resolved = null;
        try {
            Class<?> unitClass = Reflect.loadClass("kotlin.Unit");
            for (String name : new String[] {"a", "INSTANCE"}) {
                try {
                    ReflectField field = Reflect.findDeclaredField(unitClass, name);
                    if (field != null && field.isStatic() && unitClass.isAssignableFrom(field.getType())) {
                        resolved = field.get(null);
                        if (resolved != null) break;
                    }
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
        unitValue = resolved;
        unitResolved = true;
        return resolved;
    }

    private static final class DirectDeleteClick implements Function0<Object> {
        private final WeakReference<Object> vmRef;
        private final String conversationId;
        private final String messageId;

        DirectDeleteClick(WeakReference<Object> vmRef, String conversationId, String messageId) {
            this.vmRef = vmRef;
            this.conversationId = conversationId;
            this.messageId = messageId;
        }

        @Override
        public Object invoke() {
            try {
                Object vm = vmRef.get();
                if (vm == null) vm = activeDirectVm.get();
                hideAndRefreshDirect(vm, conversationId, messageId);
            } catch (Throwable error) {
                LocketLogger.w(TAG, "Direct delete-for-me click failed", error);
            }
            return resolveKotlinUnit();
        }
    }

    private static final class GroupDeleteClick implements Function0<Object> {
        private final WeakReference<Object> vmRef;
        private final String groupId;
        private final String messageId;

        GroupDeleteClick(WeakReference<Object> vmRef, String groupId, String messageId) {
            this.vmRef = vmRef;
            this.groupId = groupId;
            this.messageId = messageId;
        }

        @Override
        public Object invoke() {
            try {
                Object vm = vmRef.get();
                if (vm == null) vm = activeGroupVm.get();
                hideAndRefreshGroup(vm, groupId, messageId);
            } catch (Throwable error) {
                LocketLogger.w(TAG, "Group delete-for-me click failed", error);
            }
            return resolveKotlinUnit();
        }
    }
}
