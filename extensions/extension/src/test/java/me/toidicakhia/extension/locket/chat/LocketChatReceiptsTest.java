/*
 * Copyright (C) 2026 toidicakhia
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package me.toidicakhia.extension.locket.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import me.toidicakhia.extension.locket.InMemorySharedPreferences;
import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.LocketStrings;
import me.toidicakhia.extension.locket.settings.LocketPreferences;
import me.toidicakhia.extension.shared.reflect.Reflect;
import me.toidicakhia.extension.shared.reflect.ReflectField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LocketChatReceiptsTest {
    private InMemorySharedPreferences preferences;
    private ReflectField cachedPreferences;
    private Object previousPreferences;

    public static final class FakeTimestamp {
        public long a;
        public long b;

        FakeTimestamp(long seconds, long nanos) {
            this.a = seconds;
            this.b = nanos;
        }
    }

    public static final class FakePresent {
        public Object a;

        FakePresent(Object a) {
            this.a = a;
        }
    }

    public static final class FakeRecord {
        public Object h;
        public Object i;
        public Object j;
        public Object k;
    }

    public static final class FakeMessageTime {
        private final long millis;

        FakeMessageTime(long millis) {
            this.millis = millis;
        }

        public long c() {
            return millis;
        }
    }

    public static final class FakeMessage {
        public String a;
        public String b;
        public Object d;

        FakeMessage(String id, String sender, long sentAt) {
            this.a = id;
            this.b = sender;
            this.d = new FakeMessageTime(sentAt);
        }
    }

    public static final class FakeState {
        public List<Object> a;

        FakeState(List<Object> a) {
            this.a = a;
        }
    }

    public static final class FakeQi4 {
        public Object a;

        FakeQi4(Object a) {
            this.a = a;
        }
    }

    public static final class FakeFlow {
        private final Object value;

        FakeFlow(Object value) {
            this.value = value;
        }

        public Object getValue() {
            return value;
        }
    }

    public static final class FakeDirectVm {
        public String c = "me";
        public String d = "peer";
        public String e = "conv-1";
        public Object g;
    }

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        preferences = new InMemorySharedPreferences();
        cachedPreferences = Reflect.declaredField(LocketPreferences.class, "cachedPreferences");
        previousPreferences = cachedPreferences.get(null);
        cachedPreferences.set(null, preferences);
        LocketSettings.PAUSED.set(preferences, false);
        LocketSettings.unmarkApplied(LocketSettings.READ_RECEIPTS.featureId());
        LocketStrings.setLanguage(LocketStrings.LANG_EN);
    }

    @AfterEach
    void tearDown() throws ReflectiveOperationException {
        LocketSettings.unmarkApplied(LocketSettings.READ_RECEIPTS.featureId());
        cachedPreferences.set(null, previousPreferences);
        LocketChatReceipts.captureDirectVm(null);
    }

    @Test
    void convertsPresentAndAbsentFirestoreTimestamps() {
        assertEquals(1_700_000_000_123L,
                LocketChatReceipts.timestampMillis(new FakePresent(new FakeTimestamp(1_700_000_000L, 123_000_000L))));
        assertEquals(0L, LocketChatReceipts.timestampMillis(null));
        assertEquals(0L, LocketChatReceipts.timestampMillis(new Object()));
    }

    @Test
    void showsSeenAndDeliveredOnTheLatestOwnMessageOnly() {
        LocketSettings.markReadReceiptsPatchApplied();
        FakeDirectVm vm = new FakeDirectVm();
        long now = 1_700_000_100_000L;
        List<Object> messages = new ArrayList<>();
        messages.add(new FakeMessage("m3", "me", now));
        messages.add(new FakeMessage("m2", "me", now - 10_000L));
        messages.add(new FakeMessage("m1", "me", now - 20_000L));
        vm.g = new FakeFlow(new FakeQi4(new FakeState(messages)));
        LocketChatReceipts.captureDirectVm(vm);

        FakeRecord record = new FakeRecord();
        record.i = new FakePresent(new FakeTimestamp(now / 1000L, 0L));
        record.k = new FakePresent(new FakeTimestamp((now - 10_000L) / 1000L, 0L));
        LocketChatReceipts.onConversationRecord("conv-1", "peer", record);

        Object newest = messages.get(0);
        Object middle = messages.get(1);
        Object oldest = messages.get(2);
        assertTrue(LocketChatReceipts.shouldShowTimestamp(false, newest));
        assertFalse(LocketChatReceipts.shouldShowTimestamp(false, middle));
        assertEquals("10:30 · Seen", LocketChatReceipts.decorateTimestamp("10:30", newest));
        assertEquals("10:30", LocketChatReceipts.decorateTimestamp("10:30", middle));
        assertEquals("10:30", LocketChatReceipts.decorateTimestamp("10:30", oldest));

        // Peer delivered but has not read the newer message yet.
        FakeRecord deliveredOnly = new FakeRecord();
        deliveredOnly.k = new FakePresent(new FakeTimestamp(now / 1000L, 0L));
        LocketChatReceipts.onConversationRecord("conv-1", "peer", deliveredOnly);
        assertEquals("10:30 · Delivered", LocketChatReceipts.decorateTimestamp("10:30", newest));
        assertEquals("10:30", LocketChatReceipts.decorateTimestamp("10:30", middle));
    }

    @Test
    void stockVisibleTimestampsPassThroughAndInactiveFeatureDoesNothing() {
        FakeDirectVm vm = new FakeDirectVm();
        List<Object> messages = new ArrayList<>();
        messages.add(new FakeMessage("m1", "me", 1_700_000_000_000L));
        vm.g = new FakeFlow(new FakeQi4(new FakeState(messages)));
        LocketChatReceipts.captureDirectVm(vm);
        FakeRecord record = new FakeRecord();
        record.i = new FakePresent(new FakeTimestamp(1_700_000_000L, 0L));
        LocketChatReceipts.onConversationRecord("conv-1", "peer", record);

        assertTrue(LocketChatReceipts.shouldShowTimestamp(true, messages.get(0)));
        assertEquals("10:30", LocketChatReceipts.decorateTimestamp("10:30", messages.get(0)));
        assertFalse(LocketChatReceipts.shouldShowTimestamp(false, messages.get(0)));

        LocketSettings.markReadReceiptsPatchApplied();
        preferences.edit().putBoolean(LocketSettings.READ_RECEIPTS.key(), false).apply();
        assertFalse(LocketChatReceipts.shouldShowTimestamp(false, messages.get(0)));
        assertEquals("10:30", LocketChatReceipts.decorateTimestamp("10:30", messages.get(0)));
    }

    @Test
    void ignoresReceivedMessagesAndMissingMarkers() {
        LocketSettings.markReadReceiptsPatchApplied();
        FakeDirectVm vm = new FakeDirectVm();
        List<Object> messages = new ArrayList<>();
        messages.add(new FakeMessage("m1", "peer", 1_700_000_000_000L));
        vm.g = new FakeFlow(new FakeQi4(new FakeState(messages)));
        LocketChatReceipts.captureDirectVm(vm);
        FakeRecord record = new FakeRecord();
        record.i = new FakePresent(new FakeTimestamp(1_700_000_000L, 0L));
        LocketChatReceipts.onConversationRecord("conv-1", "peer", record);
        assertFalse(LocketChatReceipts.shouldShowTimestamp(false, messages.get(0)));
        assertEquals("10:30", LocketChatReceipts.decorateTimestamp("10:30", messages.get(0)));

        LocketChatReceipts.onConversationRecord("conv-1", "peer", new FakeRecord());
        assertFalse(LocketChatReceipts.shouldShowTimestamp(false, messages.get(0)));
    }
}
