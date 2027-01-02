/*
 * Copyright (C) 2026 toidicakhia
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package me.toidicakhia.extension.locket.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import me.toidicakhia.extension.locket.InMemorySharedPreferences;
import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.settings.LocketPreferences;
import me.toidicakhia.extension.shared.reflect.Reflect;
import me.toidicakhia.extension.shared.reflect.ReflectField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LocketChatDeleteForMeTest {
    private InMemorySharedPreferences preferences;
    private ReflectField cachedPreferences;
    private Object previousPreferences;

    public static final class FakeMessage {
        public String a;

        FakeMessage(String a) {
            this.a = a;
        }
    }

    public static final class FakeFlow {
        public Object value;

        FakeFlow(Object value) {
            this.value = value;
        }

        public Object getValue() {
            return value;
        }

        public boolean m(Object expected, Object next) {
            value = next;
            return true;
        }
    }

    public static final class FakeDirectVm {
        public String e = "conv-1";
        public FakeFlow g;
    }

    public static final class FakeGroupVm {
        public String b = "group-1";
        public FakeFlow o;
    }

    public static final class FakeQi4 {
        public Object a;

        FakeQi4(Object a) {
            this.a = a;
        }

        public static FakeQi4 a(Object self, Object state, Object p2, Object p3, boolean p4, Object p5,
                boolean p6, boolean p7, boolean p8, boolean p9, Object p10, Object p11, boolean p12,
                boolean p13, Object p14, Object p15, Object p16, Object p17, Object p18, Object p19, int mask) {
            if (mask != 524286) throw new AssertionError("Unexpected direct state mask: " + mask);
            return new FakeQi4(state);
        }
    }

    public static final class FakeCallback {
        public Object b;

        FakeCallback(Object vm) {
            this.b = vm;
        }
    }

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        preferences = new InMemorySharedPreferences();
        cachedPreferences = Reflect.declaredField(LocketPreferences.class, "cachedPreferences");
        previousPreferences = cachedPreferences.get(null);
        cachedPreferences.set(null, preferences);
        LocketSettings.PAUSED.set(preferences, false);
        LocketSettings.unmarkApplied(LocketSettings.DELETE_FOR_ME.featureId());
    }

    @AfterEach
    void tearDown() throws ReflectiveOperationException {
        LocketSettings.unmarkApplied(LocketSettings.DELETE_FOR_ME.featureId());
        cachedPreferences.set(null, previousPreferences);
    }

    @Test
    void hidesSelectedMessageAndKeepsOtherMessages() {
        List<Object> messages = new ArrayList<>(Arrays.asList(
                new FakeMessage("m1"), new FakeMessage("m2"), new FakeMessage("m3")));
        assertTrue(preferences.getStringSet("locket_extra_deleted_messages", null) == null);
        assertTrue(LocketChatDeleteForMe.hideEntry("conv-1", "m2"));
        assertTrue(!LocketChatDeleteForMe.hideEntry("conv-1", "m2"));

        Set<String> entries = LocketChatDeleteForMe.loadEntries();
        assertNotNull(entries);
        List<Object> filtered = LocketChatDeleteForMe.filterMessages(messages, entries, "conv-1");
        assertEquals(List.of("m1", "m3"), ids(filtered));
        // Different conversation is unaffected by the same message id.
        assertNull(LocketChatDeleteForMe.filterMessages(messages, entries, "conv-2"));
    }

    @Test
    void filtersDirectAndGroupStateThroughTheirCopyHelpers() throws Exception {
        LocketSettings.markDeleteForMePatchApplied();
        FakeDirectVm directVm = new FakeDirectVm();
        List<Object> directMessages = new ArrayList<>(Arrays.asList(
                new FakeMessage("d1"), new FakeMessage("d2")));
        Object directState = directState(directMessages);
        LocketChatDeleteForMe.hideEntry("conv-1", "d2");
        Object filteredDirect = LocketChatDeleteForMe.filterDirectState(directVm, directState);
        assertNotNull(filteredDirect);
        assertTrue(filteredDirect != directState);
        assertEquals(List.of("d1"), ids((List<?>) fieldValue(filteredDirect, "a")));

        FakeGroupVm groupVm = new FakeGroupVm();
        List<Object> groupMessages = new ArrayList<>(Arrays.asList(
                new FakeMessage("g1"), new FakeMessage("g2")));
        Object groupState = groupState("group-meta", groupMessages);
        LocketChatDeleteForMe.hideEntry("group-1", "g2");
        Object filteredGroup = LocketChatDeleteForMe.filterGroupState(groupVm, groupState);
        assertNotNull(filteredGroup);
        assertTrue(filteredGroup != groupState);
        assertEquals(List.of("g1"), ids((List<?>) fieldValue(filteredGroup, "b")));
        assertEquals("group-meta", fieldValue(filteredGroup, "a"));
    }

    @Test
    void inactiveSettingLeavesStatesUnchanged() throws Exception {
        LocketSettings.markDeleteForMePatchApplied();
        preferences.edit().putBoolean(LocketSettings.DELETE_FOR_ME.key(), false).apply();
        Object directState = directState(new ArrayList<>(List.of(new FakeMessage("d1"))));
        Object groupState = groupState("group-meta", new ArrayList<>(List.of(new FakeMessage("g1"))));
        assertSame(directState, LocketChatDeleteForMe.filterDirectState(new FakeDirectVm(), directState));
        assertSame(groupState, LocketChatDeleteForMe.filterGroupState(new FakeGroupVm(), groupState));
    }

    @Test
    void hideAndRefreshDirectUpdatesEmitsFilteredState() throws Exception {
        LocketSettings.markDeleteForMePatchApplied();
        FakeDirectVm vm = new FakeDirectVm();
        Object initial = directState(new ArrayList<>(new ArrayList<>(Arrays.asList(
                new FakeMessage("m1"), new FakeMessage("m2")))));
        vm.g = new FakeFlow(new FakeQi4(initial));
        LocketChatDeleteForMe.hideAndRefreshDirect(vm, "conv-1", "m2");
        FakeQi4 updated = (FakeQi4) vm.g.value;
        assertTrue(updated.a != initial);
        assertEquals(List.of("m1"), ids((List<?>) fieldValue(updated.a, "a")));
    }

    @Test
    void hideAndRefreshGroupUpdatesEmitsFilteredState() throws Exception {
        LocketSettings.markDeleteForMePatchApplied();
        FakeGroupVm vm = new FakeGroupVm();
        Object initial = groupState("group-meta", new ArrayList<>(new ArrayList<>(Arrays.asList(
                new FakeMessage("g1"), new FakeMessage("g2")))));
        vm.o = new FakeFlow(initial);
        LocketChatDeleteForMe.hideAndRefreshGroup(vm, "group-1", "g2");
        Object updated = vm.o.value;
        assertTrue(updated != initial);
        assertEquals(List.of("g1"), ids((List<?>) fieldValue(updated, "b")));
    }

    @Test
    void decoratesDirectMenuWithDeleteForMeAction() throws Exception {
        LocketSettings.markDeleteForMePatchApplied();
        FakeDirectVm vm = new FakeDirectVm();
        List<Object> existing = new ArrayList<>();
        @SuppressWarnings("unchecked")
        List<Object> decorated = (List<Object>) LocketChatDeleteForMe.decorateDirectMenu(
                existing, new FakeMessage("m1"), new FakeCallback(vm));
        assertEquals(1, decorated.size());
        assertTrue(decorated != existing);
        Object action = decorated.get(0);
        assertEquals("delete_for_me", Reflect.declaredField(action.getClass(), "a").get(action));
        assertEquals("Delete for me", Reflect.declaredField(action.getClass(), "c").get(action));
        assertTrue((Boolean) Reflect.declaredField(action.getClass(), "d").get(action));
    }

    @Test
    void addsGroupActionForReceivedAndOwnButSkipsSystem() throws Exception {
        LocketSettings.markDeleteForMePatchApplied();
        LocketChatDeleteForMe.captureGroupVm(new FakeGroupVm());
        List<Object> builder = new ArrayList<>();
        LocketChatDeleteForMe.addGroupAction(builder, new FakeMessage("m1"));
        assertEquals(1, builder.size());
        Object action = builder.get(0);
        assertEquals("delete_for_me", Reflect.declaredField(action.getClass(), "a").get(action));

        List<Object> systemBuilder = new ArrayList<>();
        LocketChatDeleteForMe.addGroupAction(systemBuilder, new SystemMessage());
        assertEquals(0, systemBuilder.size());
    }

    public static final class SystemMessage {
        public String a = "system-1";
        public boolean f = true;
    }

    public static final class FakeTime {}

    public static final class FakeLatest {
        public final String a;
        public final String b;
        public final String c;
        public final FakeTime d;
        public final String e;
        public final String f;
        public final String g;
        public final List<Object> h;
        public final Object i;
        public final boolean j;
        public final boolean k;

        public FakeLatest(String a, String b, String c, FakeTime d, String e, String f, String g,
                List<Object> h, Object i, boolean j, boolean k) {
            this.a = a;
            this.b = b;
            this.c = c;
            this.d = d;
            this.e = e;
            this.f = f;
            this.g = g;
            this.h = h;
            this.i = i;
            this.j = j;
            this.k = k;
        }
    }

    public static final class FakeConversation {
        public final String a;
        public final String b;
        public final FakeLatest c;
        public final long d;
        public final boolean e;
        public final ArrayList<Object> f;

        public FakeConversation(String a, String b, FakeLatest c, long d, boolean e, ArrayList<Object> f) {
            this.a = a;
            this.b = b;
            this.c = c;
            this.d = d;
            this.e = e;
            this.f = f;
        }
    }

    public static final class FakeInboxState {
        public final List<Object> a;
        public final boolean b;
        public final boolean c;
        public final Object d;
        public final boolean e;

        public FakeInboxState(List<Object> a, boolean b, boolean c, Object d, boolean e) {
            this.a = a;
            this.b = b;
            this.c = c;
            this.d = d;
            this.e = e;
        }

        public static FakeInboxState a(FakeInboxState self, ArrayList list, int mask) {
            List<Object> next = (mask & 1) != 0 ? self.a : list;
            boolean fromCache = (mask & 4) != 0 ? self.c : true;
            boolean listenerDown = (mask & 16) != 0 ? self.e : true;
            return new FakeInboxState(next, self.b, fromCache, self.d, listenerDown);
        }
    }

    public static final class FakeInboxVm {
        public Object u;
        public int rebuilds;

        public void j() {
            rebuilds++;
        }
    }

    public static final class FakeLastGroupMessage {
        public final String a;

        public FakeLastGroupMessage(String a) {
            this.a = a;
        }
    }

    public static final class FakeGroupDoc {
        public final Object g;

        public FakeGroupDoc(Object g) {
            this.g = g;
        }
    }

    @Test
    void masksDirectInboxPreviewOfHiddenNewestMessage() throws Exception {
        LocketSettings.markDeleteForMePatchApplied();
        LocketChatDeleteForMe.hideEntry("conv-1", "m-2");

        FakeTime time = new FakeTime();
        List<Object> reactions = new ArrayList<>();
        ArrayList<Object> alerts = new ArrayList<>();
        FakeLatest hidden = new FakeLatest("m-2", "peer-1", "secret text", time, "snap", "thumb",
                "reply", reactions, "replyRef", true, true);
        ArrayList<Object> visibleAlerts = new ArrayList<>();
        FakeConversation conversation1 = new FakeConversation("conv-1", "peer-1", hidden, 1234L, true, visibleAlerts);
        FakeLatest shown = new FakeLatest("m-9", "peer-2", "hello", new FakeTime(), null, null,
                null, new ArrayList<>(), null, false, false);
        FakeConversation conversation2 = new FakeConversation("conv-2", "peer-2", shown, 99L, false, new ArrayList<>());
        List<Object> list = new ArrayList<>(Arrays.asList(conversation1, conversation2));

        Object masked = LocketChatDeleteForMe.maskDirectInbox(list);
        assertTrue(masked instanceof ArrayList<?>);
        assertTrue(masked != list);
        List<?> rows = (List<?>) masked;
        assertEquals(2, rows.size());
        assertTrue(rows.get(1) == conversation2);
        Object first = rows.get(0);
        assertTrue(first instanceof FakeConversation && first != conversation1);
        assertEquals("conv-1", fieldValue(first, "a"));
        assertEquals("peer-1", fieldValue(first, "b"));
        assertEquals(1234L, fieldValue(first, "d"));
        assertEquals(true, fieldValue(first, "e"));
        assertTrue(fieldValue(first, "f") == visibleAlerts);
        Object latest = fieldValue(first, "c");
        assertTrue(latest instanceof FakeLatest && latest != hidden);
        assertEquals("m-2", fieldValue(latest, "a"));
        assertEquals("peer-1", fieldValue(latest, "b"));
        assertEquals(LocketChatDeleteForMe.hiddenPreview(), fieldValue(latest, "c"));
        assertTrue(fieldValue(latest, "d") == time);
        assertNull(fieldValue(latest, "e"));
        assertNull(fieldValue(latest, "f"));
        assertNull(fieldValue(latest, "g"));
        assertTrue(fieldValue(latest, "h") == reactions);
        assertNull(fieldValue(latest, "i"));
        assertEquals(false, fieldValue(latest, "j"));
        assertEquals(false, fieldValue(latest, "k"));

        // Already masked rows are left untouched.
        assertSame(masked, LocketChatDeleteForMe.maskDirectInbox(masked));
        // Hiding an older (non-latest) message id never masks the newest preview.
        LocketChatDeleteForMe.hideEntry("conv-2", "older");
        List<?> again = (List<?>) LocketChatDeleteForMe.maskDirectInbox(list);
        assertTrue(again != list);
        assertTrue(again.get(1) == conversation2);
        assertEquals("hello", fieldValue(fieldValue(again.get(1), "c"), "c"));
    }

    @Test
    void masksGroupInboxPreviewOnlyWhileTheNewestMessageIsHidden() {
        LocketSettings.markDeleteForMePatchApplied();
        Object doc = new FakeGroupDoc(new FakeLastGroupMessage("g-3"));
        LocketChatDeleteForMe.rememberGroupLatest(doc, "group-1", false);
        assertEquals("hello", LocketChatDeleteForMe.maskGroupPreview("group-1", "hello"));
        assertEquals("", LocketChatDeleteForMe.maskGroupPreview("group-1", null));

        LocketChatDeleteForMe.hideEntry("group-1", "g-3");
        assertEquals(LocketChatDeleteForMe.hiddenPreview(),
                LocketChatDeleteForMe.maskGroupPreview("group-1", "hello"));
        assertEquals("Message hidden", LocketChatDeleteForMe.hiddenPreview());

        // A newer group message shows normally again.
        LocketChatDeleteForMe.rememberGroupLatest(new FakeGroupDoc(new FakeLastGroupMessage("g-4")),
                "group-1", false);
        assertEquals("goodbye", LocketChatDeleteForMe.maskGroupPreview("group-1", "goodbye"));

        // Clearing the group's last message drops the tracked id.
        LocketChatDeleteForMe.rememberGroupLatest(doc, "group-1", true);
        LocketChatDeleteForMe.hideEntry("group-1", "g-4");
        assertEquals("goodbye", LocketChatDeleteForMe.maskGroupPreview("group-1", "goodbye"));
    }

    @Test
    void groupPreviewMaskingRespectsInactiveSwitch() {
        LocketSettings.markDeleteForMePatchApplied();
        LocketChatDeleteForMe.rememberGroupLatest(new FakeGroupDoc(new FakeLastGroupMessage("g-3")),
                "group-1", false);
        LocketChatDeleteForMe.hideEntry("group-1", "g-3");
        preferences.edit().putBoolean(LocketSettings.DELETE_FOR_ME.key(), false).apply();
        assertEquals("hello", LocketChatDeleteForMe.maskGroupPreview("group-1", "hello"));

        ArrayList<Object> list = new ArrayList<>();
        list.add(new FakeConversation("conv-1", "peer-1",
                new FakeLatest("m-2", "peer-1", "secret", new FakeTime(), null, null, null,
                        new ArrayList<>(), null, false, false), 1L, true, new ArrayList<>()));
        LocketChatDeleteForMe.hideEntry("conv-1", "m-2");
        assertSame(list, LocketChatDeleteForMe.maskDirectInbox(list));
    }

    @Test
    void hidingLatestMessageRefreshesTheInboxList() {
        LocketSettings.markDeleteForMePatchApplied();
        FakeConversation visible = new FakeConversation("conv-2", "peer-2",
                new FakeLatest("m-9", "peer-2", "hello", new FakeTime(), null, null, null,
                        new ArrayList<>(), null, false, false), 1L, false, new ArrayList<>());
        FakeConversation hidden = new FakeConversation("conv-1", "peer-1",
                new FakeLatest("m-2", "peer-1", "secret", new FakeTime(), null, null, null,
                        new ArrayList<>(), null, false, false), 2L, true, new ArrayList<>());
        List<Object> rows = new ArrayList<>(Arrays.asList(hidden, visible));
        FakeInboxState original = new FakeInboxState(rows, true, false, "failure", true);
        FakeInboxVm inbox = new FakeInboxVm();
        inbox.u = original;
        LocketChatDeleteForMe.captureInboxVm(inbox);

        LocketChatDeleteForMe.hideAndRefreshGroup(null, "group-1", "g-3");
        assertEquals(1, inbox.rebuilds);
        assertSame(original, inbox.u);

        LocketChatDeleteForMe.hideAndRefreshDirect(null, "conv-1", "m-2");
        assertTrue(inbox.u instanceof FakeInboxState && inbox.u != original);
        FakeInboxState updated = (FakeInboxState) inbox.u;
        assertEquals(true, updated.b);
        assertEquals(false, updated.c);
        assertEquals("failure", updated.d);
        assertEquals(true, updated.e);
        assertEquals(2, updated.a.size());
        assertEquals(LocketChatDeleteForMe.hiddenPreview(),
                fieldValue(fieldValue(updated.a.get(0), "c"), "c"));
        assertTrue(updated.a.get(1) == visible);
        assertEquals(2, inbox.rebuilds);
    }

    private static Object directState(List<Object> messages) throws ReflectiveOperationException {
        return Reflect.constructor(Reflect.loadClass("dg4"), List.class).newInstance(messages);
    }

    private static Object groupState(String meta, List<Object> messages) throws ReflectiveOperationException {
        return Reflect.constructor(Reflect.loadClass("z07"), Object.class, List.class, boolean.class, boolean.class,
                Object.class).newInstance(meta, messages, true, false, "extra");
    }

    private static Object fieldValue(Object target, String name) {
        return Reflect.field(target.getClass(), name).get(target);
    }

    private static List<String> ids(List<?> messages) {
        List<String> result = new ArrayList<>();
        for (Object message : messages) {
            result.add(String.valueOf((Object) Reflect.findDeclaredField(message.getClass(), "a").get(message)));
        }
        return result;
    }
}
