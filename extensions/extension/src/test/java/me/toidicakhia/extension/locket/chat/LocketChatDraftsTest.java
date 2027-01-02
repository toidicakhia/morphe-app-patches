/*
 * Copyright (C) 2026 toidicakhia
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package me.toidicakhia.extension.locket.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import kotlin.jvm.functions.Function1;
import me.toidicakhia.extension.locket.InMemorySharedPreferences;
import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.settings.LocketPreferences;
import me.toidicakhia.extension.shared.reflect.Reflect;
import me.toidicakhia.extension.shared.reflect.ReflectField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LocketChatDraftsTest {
    private InMemorySharedPreferences preferences;
    private ReflectField cachedPreferences;
    private Object previousPreferences;

    public static final class FakeFlow {
        Object value;

        FakeFlow(Object value) {
            this.value = value;
        }

        public Object getValue() {
            return value;
        }

        public boolean m(Object expected, Object next) {
            if (expected != null && !expected.equals(value)) return false;
            value = next;
            return true;
        }
    }

    public static final class FakeDirectVm {
        public String d = "peer-1";
        public String e = "conv-1";
        public FakeFlow g = initialFlow();
    }

    public static final class FakeNewDirectVm {
        public String d = "peer-2";
        public String e;
        public FakeFlow g = initialFlow();
    }

    public static final class FakeGroupVm {
        public String b = "group-1";
        public FakeFlow v = new FakeFlow("");
    }

    public static final class RecordedCallback implements Function1<Object, Object> {
        Object last;
        int calls;

        @Override
        public Object invoke(Object value) {
            last = value;
            calls++;
            return null;
        }
    }

    private static FakeFlow initialFlow() {
        try {
            Class<?> stateClass = Reflect.loadClass("qi4");
            Object state = Reflect.constructor(stateClass,
                    Object.class, String.class, Object.class, boolean.class, Object.class,
                    boolean.class, boolean.class, boolean.class, boolean.class, Object.class,
                    String.class, boolean.class, boolean.class, String.class, String.class,
                    Object.class, Object.class, Object.class, Object.class).newInstance(
                    null, "", null, false, null, false, false, false, false, null, null,
                    false, false, null, null, null, null, null, null);
            return new FakeFlow(state);
        } catch (Throwable error) {
            throw new RuntimeException(error);
        }
    }

    private static String stateDraft(Object state) {
        try {
            return (String) Reflect.field(state.getClass(), "b").get(state);
        } catch (Throwable error) {
            throw new RuntimeException(error);
        }
    }

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        preferences = new InMemorySharedPreferences();
        cachedPreferences = Reflect.declaredField(LocketPreferences.class, "cachedPreferences");
        previousPreferences = cachedPreferences.get(null);
        cachedPreferences.set(null, preferences);
        LocketSettings.PAUSED.set(preferences, false);
        LocketSettings.unmarkApplied(LocketSettings.CHAT_DRAFTS.featureId());
        LocketChatDrafts.captureDirectVm(null);
        LocketChatDrafts.captureGroupVm(null);
    }

    @AfterEach
    void tearDown() throws ReflectiveOperationException {
        LocketSettings.unmarkApplied(LocketSettings.CHAT_DRAFTS.featureId());
        cachedPreferences.set(null, previousPreferences);
        LocketChatDrafts.captureDirectVm(null);
        LocketChatDrafts.captureGroupVm(null);
    }

    @Test
    void savesReadsAndClearsDraftsPerKey() {
        LocketSettings.markChatDraftsPatchApplied();
        LocketChatDrafts.saveDraft("d:conv-1", "hello");
        LocketChatDrafts.saveDraft("g:group-1", "group text");
        assertEquals("hello", LocketChatDrafts.savedDraft("d:conv-1"));
        assertEquals("group text", LocketChatDrafts.savedDraft("g:group-1"));
        assertEquals("", LocketChatDrafts.savedDraft("d:other"));

        LocketChatDrafts.saveDraft("d:conv-1", "updated");
        assertEquals("updated", LocketChatDrafts.savedDraft("d:conv-1"));

        LocketChatDrafts.saveDraft("d:conv-1", "   ");
        assertEquals("", LocketChatDrafts.savedDraft("d:conv-1"));
        assertEquals("group text", LocketChatDrafts.savedDraft("g:group-1"));
        LocketChatDrafts.removeDraft("g:group-1");
        assertEquals("", LocketChatDrafts.savedDraft("g:group-1"));
        assertFalse(preferences.contains("locket_extra_chat_drafts_store"));
    }

    @Test
    void restoresDirectDraftIntoTheStateFlow() {
        LocketSettings.markChatDraftsPatchApplied();
        FakeDirectVm vm = new FakeDirectVm();
        LocketChatDrafts.saveDraft("d:conv-1", "unsent text");
        LocketChatDrafts.restoreDirect(vm);
        assertEquals("unsent text", stateDraft(vm.g.value));

        FakeNewDirectVm newVm = new FakeNewDirectVm();
        LocketChatDrafts.saveDraft("p:peer-2", "new chat draft");
        LocketChatDrafts.restoreDirect(newVm);
        assertEquals("new chat draft", stateDraft(newVm.g.value));
    }

    @Test
    void restoresGroupDraftIntoTheDraftFlow() {
        LocketSettings.markChatDraftsPatchApplied();
        FakeGroupVm vm = new FakeGroupVm();
        LocketChatDrafts.saveDraft("g:group-1", "group unsent");
        LocketChatDrafts.restoreGroup(vm);
        assertEquals("group unsent", vm.v.value);
    }

    @Test
    void wrapsDraftCallbackAndSavesTypedTextUnderActiveChat() {
        LocketSettings.markChatDraftsPatchApplied();
        RecordedCallback callback = new RecordedCallback();
        LocketChatDrafts.captureDirectVm(new FakeDirectVm());
        Object wrapped = LocketChatDrafts.wrapDraftCallback("", callback);
        assertTrue(wrapped instanceof Function1<?, ?>);
        assertTrue(wrapped != callback);
        // Empty initial draft clears any old entry.
        assertEquals("", LocketChatDrafts.savedDraft("d:conv-1"));

        ((Function1<Object, Object>) wrapped).invoke("typed draft");
        assertEquals("typed draft", LocketChatDrafts.savedDraft("d:conv-1"));
        assertEquals("typed draft", callback.last);
        assertEquals(1, callback.calls);

        // Same callback reused while the same chat is active.
        assertSame(wrapped, LocketChatDrafts.wrapDraftCallback("typed draft", callback));

        // Deleting all text clears the stored draft.
        ((Function1<Object, Object>) wrapped).invoke("");
        assertEquals("", LocketChatDrafts.savedDraft("d:conv-1"));

        // Group chat uses its group key.
        LocketChatDrafts.captureGroupVm(new FakeGroupVm());
        Object groupWrapped = LocketChatDrafts.wrapDraftCallback("", callback);
        ((Function1<Object, Object>) groupWrapped).invoke("group draft");
        assertEquals("group draft", LocketChatDrafts.savedDraft("g:group-1"));
    }

    @Test
    void inactiveFeatureLeavesDraftsUntouched() {
        RecordedCallback callback = new RecordedCallback();
        FakeDirectVm vm = new FakeDirectVm();
        LocketChatDrafts.captureDirectVm(vm);
        LocketChatDrafts.saveDraft("d:conv-1", "kept");
        assertEquals("kept", LocketChatDrafts.savedDraft("d:conv-1"));

        // Unapplied patch: callback untouched and no restore.
        FakeDirectVm fresh = new FakeDirectVm();
        LocketChatDrafts.restoreDirect(fresh);
        assertEquals("", stateDraft(fresh.g.value));
        assertSame(callback, LocketChatDrafts.wrapDraftCallback("", callback));

        LocketSettings.markChatDraftsPatchApplied();
        preferences.edit().putBoolean(LocketSettings.CHAT_DRAFTS.key(), false).apply();
        LocketChatDrafts.restoreDirect(fresh);
        assertEquals("", stateDraft(fresh.g.value));
        assertSame(callback, LocketChatDrafts.wrapDraftCallback("", callback));
        assertEquals("kept", LocketChatDrafts.savedDraft("d:conv-1"));
    }
}
