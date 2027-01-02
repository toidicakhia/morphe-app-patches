/*
 * Copyright (C) 2026 toidicakhia
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package me.toidicakhia.extension.locket.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import kotlin.jvm.functions.Function0;
import kotlin.jvm.functions.Function2;
import me.toidicakhia.extension.locket.InMemorySharedPreferences;
import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.settings.LocketPreferences;
import me.toidicakhia.extension.shared.reflect.Reflect;
import me.toidicakhia.extension.shared.reflect.ReflectField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LocketGroupUnsendTest {
    private InMemorySharedPreferences preferences;
    private ReflectField cachedPreferences;
    private Object previousPreferences;

    public static final class FakeMessage {
        public String a;
        public boolean e;
        public boolean f;

        FakeMessage(String a, boolean own, boolean system) {
            this.a = a;
            this.e = own;
            this.f = system;
        }
    }

    public static final class MissingFields {}

    public static final class Callback implements Function2<Object, Object, Object> {
        Object action;
        String messageId;

        @Override
        public Object invoke(Object messageId, Object action) {
            this.messageId = (String) messageId;
            this.action = action;
            return null;
        }
    }

    @BeforeEach
    void bindPreferences() throws ReflectiveOperationException {
        preferences = new InMemorySharedPreferences();
        cachedPreferences = Reflect.declaredField(LocketPreferences.class, "cachedPreferences");
        previousPreferences = cachedPreferences.get(null);
        cachedPreferences.set(null, preferences);
        LocketSettings.PAUSED.set(preferences, false);
    }

    @AfterEach
    void restore() throws ReflectiveOperationException {
        LocketSettings.unmarkApplied(LocketSettings.GROUP_UNSEND.featureId());
        cachedPreferences.set(null, previousPreferences);
    }

    @Test
    void onlyOwnNonSystemMessagesAreOffered() {
        assertTrue(LocketGroupUnsend.shouldOfferMessage(new FakeMessage("m1", true, false)));
        assertFalse(LocketGroupUnsend.shouldOfferMessage(new FakeMessage("m1", false, false)));
        assertFalse(LocketGroupUnsend.shouldOfferMessage(new FakeMessage("m1", true, true)));
        assertFalse(LocketGroupUnsend.shouldOfferMessage(new MissingFields()));
        assertFalse(LocketGroupUnsend.shouldOfferMessage(null));
        assertEquals("m1", LocketGroupUnsend.messageId(new FakeMessage("m1", true, false)));
        assertNull(LocketGroupUnsend.messageId(new MissingFields()));
        assertNull(LocketGroupUnsend.messageId(null));
    }

    @Test
    void findsDeleteConstantEvenWithoutAStaticField() {
        Object action = LocketGroupUnsend.findDeleteAction(getClass().getClassLoader());
        assertNotNull(action);
        assertEquals("DELETE", ((Enum<?>) action).name());
    }

    @Test
    void addsUndoActionThatCallsTheGroupMessageActionWithDelete() {
        LocketSettings.markGroupUnsendPatchApplied();
        assertTrue(LocketSettings.GROUP_UNSEND.isActive());

        List<Object> builder = new ArrayList<>();
        Callback callback = new Callback();
        FakeMessage message = new FakeMessage("msg-42", true, false);

        LocketGroupUnsend.addAction(builder, message, callback);

        assertEquals(1, builder.size());
        Object action = builder.get(0);
        assertEquals("qz9", action.getClass().getName());
        assertEquals("group_unsend", Reflect.declaredField(action.getClass(), "a").get(action));
        assertEquals(0x7f070067, ((Number) Reflect.declaredField(action.getClass(), "b").get(action)).intValue());
        assertEquals("Undo Send", Reflect.declaredField(action.getClass(), "c").get(action));
        assertTrue((Boolean) Reflect.declaredField(action.getClass(), "d").get(action));
        assertTrue((Boolean) Reflect.declaredField(action.getClass(), "e").get(action));
        Function0<?> click = (Function0<?>) Reflect.declaredField(action.getClass(), "f").get(action);
        Object result = click.invoke();
        assertNotNull(result);

        assertEquals("msg-42", callback.messageId);
        assertTrue(callback.action instanceof Enum<?>);
        assertEquals("DELETE", ((Enum<?>) callback.action).name());
    }

    @Test
    void skipsActionWhenDisabledPausedUnappliedOrNotOwn() {
        List<Object> builder = new ArrayList<>();
        Callback callback = new Callback();

        // Not applied yet.
        LocketGroupUnsend.addAction(builder, new FakeMessage("m1", true, false), callback);
        assertEquals(0, builder.size());

        LocketSettings.markGroupUnsendPatchApplied();
        preferences.edit().putBoolean(LocketSettings.GROUP_UNSEND.key(), false).apply();
        LocketGroupUnsend.addAction(builder, new FakeMessage("m1", true, false), callback);
        assertEquals(0, builder.size());

        preferences.edit().putBoolean(LocketSettings.GROUP_UNSEND.key(), true).apply();
        LocketSettings.PAUSED.set(preferences, true);
        LocketGroupUnsend.addAction(builder, new FakeMessage("m1", true, false), callback);
        assertEquals(0, builder.size());

        LocketSettings.PAUSED.set(preferences, false);
        LocketGroupUnsend.addAction(builder, new FakeMessage("m2", false, false), callback);
        LocketGroupUnsend.addAction(builder, new FakeMessage("m3", true, true), callback);
        assertEquals(0, builder.size());
    }
}
