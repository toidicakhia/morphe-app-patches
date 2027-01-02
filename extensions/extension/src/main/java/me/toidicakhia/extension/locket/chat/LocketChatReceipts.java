/*
 * Copyright (C) 2026 toidicakhia
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package me.toidicakhia.extension.locket.chat;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.LocketStrings;
import me.toidicakhia.extension.locket.debug.LocketLogger;
import me.toidicakhia.extension.locket.ui.LocketComposeBridge;
import me.toidicakhia.extension.shared.reflect.Reflect;
import me.toidicakhia.extension.shared.reflect.ReflectField;
import me.toidicakhia.extension.shared.reflect.ReflectMethod;

/**
 * Shows Locket's direct conversation read/delivery markers (other_last_read_message_created_at and
 * other_last_delivered_message_created_at) next to the latest own direct message that reached
 * them. Group chats have no such markers and are untouched.
 */
@SuppressWarnings("unused")
public final class LocketChatReceipts {
    private static final String TAG = "LocketChatReceipts";
    private static final Map<String, Receipts> RECEIPTS = new ConcurrentHashMap<>();
    private static volatile WeakReference<Object> activeDirectVm = new WeakReference<>(null);

    // Cache for the latest own message id at or before each marker, keyed by the live state.
    private static volatile Object cachedState;
    private static volatile String cachedConversation = "";
    private static volatile String cachedOwnUid = "";
    private static volatile long cachedReadMarker;
    private static volatile long cachedDeliveredMarker;
    private static volatile String cachedSeenId = "";
    private static volatile String cachedDeliveredId = "";

    private LocketChatReceipts() {}

    static final class Receipts {
        final long lastReadAt;
        final long lastReadMessageAt;
        final long lastDeliveredAt;
        final long lastDeliveredMessageAt;

        Receipts(long lastReadAt, long lastReadMessageAt, long lastDeliveredAt, long lastDeliveredMessageAt) {
            this.lastReadAt = lastReadAt;
            this.lastReadMessageAt = lastReadMessageAt;
            this.lastDeliveredAt = lastDeliveredAt;
            this.lastDeliveredMessageAt = lastDeliveredMessageAt;
        }

        boolean sameAs(Receipts other) {
            return other != null
                    && lastReadAt == other.lastReadAt
                    && lastReadMessageAt == other.lastReadMessageAt
                    && lastDeliveredAt == other.lastDeliveredAt
                    && lastDeliveredMessageAt == other.lastDeliveredMessageAt;
        }
    }

    /** Hooked on the direct conversation composable to remember the open chat ViewModel. */
    public static void captureDirectVm(Object vm) {
        if (vm != null) activeDirectVm = new WeakReference<>(vm);
    }

    /**
     * Hooked where the inbox mapper builds the DirectConversationRecord row
     * (`Lvq5.invoke`). Keeps the peer's read/delivery markers Locket decodes but drops from
     * its UI model, and invalidates direct chat rows when they change.
     */
    public static void onConversationRecord(String conversationId, String peerUid, Object record) {
        try {
            if (conversationId == null || conversationId.isEmpty() || record == null) return;
            Receipts receipts = new Receipts(
                    timestampMillis(readField(record, "h")),
                    timestampMillis(readField(record, "i")),
                    timestampMillis(readField(record, "j")),
                    timestampMillis(readField(record, "k")));
            Receipts previous = RECEIPTS.put(conversationId, receipts);
            if (previous == null || !previous.sameAs(receipts)) {
                invalidateCache();
                if (LocketSettings.READ_RECEIPTS.isActive()) {
                    LocketComposeBridge.notifySettingsChanged();
                }
            }
        } catch (Throwable error) {
            LocketLogger.w(TAG, "Could not read conversation receipts", error);
        }
    }

    /** Hooked on `sfa.g` after the stock timestamp-visibility flag is loaded. */
    public static boolean shouldShowTimestamp(boolean stockVisible, Object message) {
        try {
            if (stockVisible) return true;
            if (!LocketSettings.READ_RECEIPTS.isActive()) return false;
            LocketComposeBridge.observeSettingsTick();
            return statusFor(message) != 0;
        } catch (Throwable ignored) {
            return stockVisible;
        }
    }

    /** Hooked on `sfa.g` after `me0.X(...)` formats the row timestamp. */
    public static String decorateTimestamp(String formatted, Object message) {
        try {
            if (!LocketSettings.READ_RECEIPTS.isActive()) return formatted;
            LocketComposeBridge.observeSettingsTick();
            int status = statusFor(message);
            if (status == 0) return formatted;
            String label = status == 1
                    ? LocketStrings.t("locket.receipt_seen")
                    : LocketStrings.t("locket.receipt_delivered");
            if (label == null || label.isEmpty() || label.equals("locket.receipt_seen")
                    || label.equals("locket.receipt_delivered")) {
                label = status == 1 ? "Seen" : "Delivered";
            }
            return formatted + " · " + label;
        } catch (Throwable error) {
            LocketLogger.w(TAG, "Could not decorate direct chat timestamp", error);
            return formatted;
        }
    }

    /**
     * Returns 1 when the message is the newest own message the peer has read,
     * 2 when it is the newest own message delivered to them, or 0 otherwise.
     */
    static int statusFor(Object message) {
        if (!LocketSettings.READ_RECEIPTS.isActive() || message == null) return 0;
        try {
            Object vm = activeDirectVm.get();
            if (vm == null) return 0;
            String ownUid = readString(vm, "c");
            String conversationId = readString(vm, "e");
            if (ownUid == null || ownUid.isEmpty() || conversationId == null || conversationId.isEmpty()) return 0;
            String sender = readString(message, "b");
            if (!ownUid.equals(sender)) return 0;
            Receipts receipts = RECEIPTS.get(conversationId);
            if (receipts == null || (receipts.lastReadMessageAt <= 0 && receipts.lastDeliveredMessageAt <= 0)) {
                return 0;
            }
            String id = readString(message, "a");
            if (id == null || id.isEmpty()) return 0;
            String seenId = latestOwnMessageId(vm, conversationId, ownUid, receipts);
            if (id.equals(seenId)) return 1;
            if (id.equals(cachedDeliveredId)) return 2;
            return 0;
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private static synchronized String latestOwnMessageId(Object vm, String conversationId, String ownUid,
            Receipts receipts) {
        try {
            Object flow = readField(vm, "g");
            if (flow == null) return "";
            ReflectMethod getValue = Reflect.findMethod(flow.getClass(), "getValue");
            if (getValue == null) return "";
            Object screen = getValue.invoke(flow);
            if (screen == null) return "";
            Object state = readField(screen, "a");
            if (state == null) return "";
            if (state == cachedState
                    && conversationId.equals(cachedConversation)
                    && ownUid.equals(cachedOwnUid)
                    && receipts.lastReadMessageAt == cachedReadMarker
                    && receipts.lastDeliveredMessageAt == cachedDeliveredMarker) {
                return cachedSeenId;
            }
            String seen = "";
            String delivered = "";
            long bestSeenTime = Long.MIN_VALUE;
            long bestDeliveredTime = Long.MIN_VALUE;
            Object messages = readField(state, "a");
            if (messages instanceof List<?>) {
                for (Object message : (List<?>) messages) {
                    if (message == null) continue;
                    if (!ownUid.equals(readString(message, "b"))) continue;
                    long sentAt = messageTimeMillis(message);
                    if (sentAt <= 0) continue;
                    String id = readString(message, "a");
                    if (id == null || id.isEmpty()) continue;
                    if (receipts.lastReadMessageAt > 0 && sentAt <= receipts.lastReadMessageAt
                            && sentAt >= bestSeenTime) {
                        bestSeenTime = sentAt;
                        seen = id;
                    }
                    if (receipts.lastDeliveredMessageAt > 0 && sentAt <= receipts.lastDeliveredMessageAt
                            && sentAt >= bestDeliveredTime) {
                        bestDeliveredTime = sentAt;
                        delivered = id;
                    }
                }
            }
            cachedState = state;
            cachedConversation = conversationId;
            cachedOwnUid = ownUid;
            cachedReadMarker = receipts.lastReadMessageAt;
            cachedDeliveredMarker = receipts.lastDeliveredMessageAt;
            cachedSeenId = seen;
            // Only show Delivered when it is newer than the read marker; otherwise the newer
            // Seen status already covers this message.
            cachedDeliveredId = bestDeliveredTime > bestSeenTime ? delivered : "";
            return seen;
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static void invalidateCache() {
        cachedState = null;
        cachedConversation = "";
        cachedOwnUid = "";
    }

    /** Reads a Firestore optional timestamp (`hzg` -> `gzg.bw2`) as epoch milliseconds. */
    static long timestampMillis(Object value) {
        if (value == null) return 0L;
        try {
            Object timestamp = value;
            ReflectField present = Reflect.findDeclaredField(value.getClass(), "a");
            if (present != null && !present.isStatic() && !present.getType().isPrimitive()) {
                timestamp = present.get(value);
            }
            if (timestamp == null) return 0L;
            Object seconds = readField(timestamp, "a");
            Object nanos = readField(timestamp, "b");
            if (!(seconds instanceof Number)) return 0L;
            long sec = ((Number) seconds).longValue();
            long nano = nanos instanceof Number ? ((Number) nanos).longValue() : 0L;
            return sec * 1000L + nano / 1_000_000L;
        } catch (Throwable ignored) {
            return 0L;
        }
    }

    private static long messageTimeMillis(Object message) {
        try {
            Object timestamp = readField(message, "d");
            if (timestamp == null) return 0L;
            ReflectMethod c = Reflect.findMethod(timestamp.getClass(), "c");
            if (c != null) {
                Object value = c.invoke(timestamp);
                return value instanceof Number ? ((Number) value).longValue() : 0L;
            }
            Object seconds = readField(timestamp, "a");
            Object nanos = readField(timestamp, "b");
            if (seconds instanceof Number) {
                long sec = ((Number) seconds).longValue();
                long nano = nanos instanceof Number ? ((Number) nanos).longValue() : 0L;
                return sec * 1000L + nano / 1_000_000L;
            }
            return 0L;
        } catch (Throwable ignored) {
            return 0L;
        }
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
}
