/*
 * Copyright (C) 2026 toidicakhia
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package me.toidicakhia.extension.locket.chat;

import android.content.Context;
import android.content.res.Resources;
import java.util.List;
import kotlin.jvm.functions.Function0;
import kotlin.jvm.functions.Function2;
import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.LocketStrings;
import me.toidicakhia.extension.locket.debug.LocketLogger;
import me.toidicakhia.extension.shared.reflect.Reflect;
import me.toidicakhia.extension.shared.reflect.ReflectConstructor;
import me.toidicakhia.extension.shared.reflect.ReflectField;
import me.toidicakhia.extension.shared.reflect.ReflectMethod;

/**
 * Adds Locket's hidden group {@code deleteMessage} command as an Undo Send action for
 * the signed-in user's own group messages (Locket 2.6.2 group action menu omits it).
 */
@SuppressWarnings("unused")
public final class LocketGroupUnsend {
    private static final String TAG = "LocketGroupUnsend";
    private static final String STOCK_PACKAGE = "com.locket.Locket";
    private static final String ACTION_ID = "group_unsend";
    private static final String ACTION_ICON_NAME = "action_delete";
    private static final String STOCK_LABEL_NAME = "chat_direct_unsend";
    // Locket 2.6.2 R.drawable.action_delete; used only when no Android resources exist.
    private static final int ACTION_ICON_FALLBACK = 0x7f070067;
    private static volatile boolean unitResolved;
    private static volatile Object unitValue;

    private LocketGroupUnsend() {}

    /**
     * Hooked in Ld97.d before the group message action list is snapshotted.
     *
     * @param builder        the mutable Kotlin list builder (Lf89) holding the primary actions
     * @param message        the selected Locket 2.6.2 GroupMessageView (Ll47)
     * @param actionCallback the screen's messageAction Function2 (messageId, GroupMessageAction)
     */
    public static void addAction(Object builder, Object message, Object actionCallback) {
        try {
            if (!LocketSettings.GROUP_UNSEND.isActive()) return;
            if (!(builder instanceof List<?>) || message == null || actionCallback == null) return;
            if (!shouldOfferMessage(message)) return;
            String messageId = messageId(message);
            if (messageId == null || messageId.isEmpty()) return;
            Object deleteAction = findDeleteAction(actionCallback.getClass().getClassLoader());
            if (deleteAction == null) return;
            Context context = LocketSettings.getAppContext();
            String label = actionLabel(context);
            if (label == null || label.isEmpty()) return;
            int icon = actionIcon(context);
            Object action = buildAction(
                    actionCallback.getClass().getClassLoader(), icon, label, messageId, deleteAction, actionCallback);
            if (action == null) return;
            @SuppressWarnings("unchecked")
            List<Object> actions = (List<Object>) builder;
            actions.add(action);
        } catch (Throwable error) {
            LocketLogger.w(TAG, "Could not add group unsend action", error);
        }
    }

    /** Only the user's own non-system group message may be unsent. */
    static boolean shouldOfferMessage(Object message) {
        if (message == null) return false;
        try {
            Object own = readField(message, "e");
            Object system = readField(message, "f");
            return Boolean.TRUE.equals(own) && !Boolean.TRUE.equals(system);
        } catch (Throwable ignored) {
            return false;
        }
    }

    static String messageId(Object message) {
        if (message == null) return null;
        try {
            Object value = readField(message, "a");
            return value instanceof String ? (String) value : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Resolves {@code La47;->DELETE}. In Locket 2.6.2 the DELETE constant has no static
     * field (only REPORT and REMOVE_REACTION do), so values() is the reliable lookup.
     */
    static Object findDeleteAction(ClassLoader loader) {
        try {
            Class<?> actionType = Reflect.findClass("a47", loader);
            if (actionType == null) return null;
            ReflectMethod values = Reflect.findMethod(actionType, "values");
            if (values != null) {
                Object result = values.invoke(null);
                if (result instanceof Object[]) {
                    for (Object constant : (Object[]) result) {
                        if (constant instanceof Enum<?> && "DELETE".equals(((Enum<?>) constant).name())) {
                            return constant;
                        }
                    }
                }
            }
            ReflectMethod valueOf = Reflect.findMethod(actionType, "valueOf", String.class);
            return valueOf != null ? valueOf.invoke(null, "DELETE") : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    static String actionLabel(Context context) {
        if (context != null) {
            try {
                Resources resources = context.getResources();
                int id = resources.getIdentifier(STOCK_LABEL_NAME, "string", context.getPackageName());
                if (id == 0 && !STOCK_PACKAGE.equals(context.getPackageName())) {
                    id = resources.getIdentifier(STOCK_LABEL_NAME, "string", STOCK_PACKAGE);
                }
                if (id != 0) {
                    String value = resources.getString(id);
                    if (value != null && !value.trim().isEmpty()) return value;
                }
            } catch (Throwable ignored) {
            }
        }
        return LocketStrings.t("locket.group_unsend_action");
    }

    static int actionIcon(Context context) {
        if (context != null) {
            try {
                int id = context.getResources().getIdentifier(
                        ACTION_ICON_NAME, "drawable", context.getPackageName());
                if (id != 0) return id;
            } catch (Throwable ignored) {
            }
        }
        return ACTION_ICON_FALLBACK;
    }

    private static Object buildAction(ClassLoader loader, int icon, String label, String messageId,
            Object deleteAction, Object actionCallback) {
        try {
            Class<?> actionType = Reflect.findClass("qz9", loader);
            if (actionType == null) return null;
            ReflectConstructor ctor = Reflect.findConstructor(actionType,
                    String.class, int.class, String.class, boolean.class, boolean.class, Function0.class);
            if (ctor == null) return null;
            Function0<Object> click = new UnsendClick(actionCallback, messageId, deleteAction);
            return ctor.newInstance(ACTION_ID, icon, label, true, true, click);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Object readField(Object target, String name) {
        ReflectField field = Reflect.findDeclaredField(target.getClass(), name);
        return field == null ? null : field.get(target);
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

    private static final class UnsendClick implements Function0<Object> {
        private final Object callback;
        private final String messageId;
        private final Object deleteAction;

        UnsendClick(Object callback, String messageId, Object deleteAction) {
            this.callback = callback;
            this.messageId = messageId;
            this.deleteAction = deleteAction;
        }

        @Override
        @SuppressWarnings("unchecked")
        public Object invoke() {
            try {
                ((Function2<Object, Object, Object>) callback).invoke(messageId, deleteAction);
            } catch (Throwable error) {
                LocketLogger.w(TAG, "Group unsend click failed", error);
            }
            return resolveKotlinUnit();
        }
    }
}
