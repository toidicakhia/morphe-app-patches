package me.toidicakhia.extension.locket.reactions;

import org.junit.jupiter.api.Test;
import java.util.Collections;
import static org.junit.jupiter.api.Assertions.*;

public class ScopedReactionSelectionTest {
    private ScopedReactionTarget alice(String uid) {
        return new ScopedReactionTarget(uid, "author-alice", "Alice", false);
    }
    private ScopedReactionSelection.Editor enabled() {
        return new ScopedReactionSelection().edit().setEnabled(true);
    }

    @Test public void momentThenFriendThenGlobalThenStock() {
        ScopedReactionTarget moment = alice("m1");
        ScopedReactionSelection rules = enabled().setGlobalReaction("❤️")
                .setFriendReaction("author-alice", "🔥").setMomentReaction(moment, "😂").build();
        assertEquals("😂", ScopedReactionDecision.of(rules, moment, "👍").reaction);
        assertEquals("🔥", ScopedReactionDecision.of(rules, alice("m2"), "👍").reaction);
        ScopedReactionSelection noMoment = rules.edit().clearMomentReaction(moment).build();
        assertEquals("🔥", ScopedReactionDecision.of(noMoment, moment, "👍").reaction);
        ScopedReactionSelection global = noMoment.edit().clearFriendReaction("author-alice").build();
        assertEquals("❤️", ScopedReactionDecision.of(global, moment, "👍").reaction);
        assertEquals("👍", ScopedReactionDecision.of(global.edit().clearGlobalReaction().build(), moment, "👍").reaction);
    }

    @Test public void momentRequiresBothIdsAndFriendsAreIndependent() {
        ScopedReactionTarget moment = alice("m1");
        ScopedReactionTarget other = new ScopedReactionTarget("m2", "author-bob", "Bob", false);
        ScopedReactionSelection rules = enabled().setFriendReaction("author-alice", "🔥")
                .setMomentReaction(moment, "😂").setMomentReaction(other, "🎉").build();
        assertEquals("🎉", ScopedReactionDecision.of(rules, other, "❤️").reaction);
        ScopedReactionTarget wrongAuthor = new ScopedReactionTarget("m1", "author-bob", "Alice", false);
        assertEquals("❤️", ScopedReactionDecision.of(rules, wrongAuthor, "👍").reaction);
        assertEquals("🔥", ScopedReactionDecision.of(rules, alice("m3"), "❤️").reaction);
        assertNull(rules.getFriendReaction("Alice"));
        assertEquals("❤️", ScopedReactionDecision.of(rules,
                new ScopedReactionTarget("m", "Alice", "Alice", false), "❤️").reaction);
    }

    @Test public void ownMomentNeverOverridesEvenForTamperedPreferences() {
        ScopedReactionTarget own = new ScopedReactionTarget("mine", "me", "Me", true);
        ScopedReactionSelection rules = new ScopedReactionSelection(true, "🔥",
                Collections.singletonMap("me", "😂"), Collections.singletonMap("4:mine:me", "🔥"));
        assertEquals(ScopedReactionDecision.Source.OWN_MOMENT,
                ScopedReactionDecision.of(rules, own, "👍").source);
        assertEquals("👍", ScopedReactionDecision.of(rules, own, "👍").reaction);
        try { enabled().setMomentReaction(own, "🔥"); fail("own moment rule accepted"); }
        catch (IllegalArgumentException expected) { assertTrue(expected.getMessage().contains("non-own")); }
    }

    @Test public void noBlankIdentityCanBeConfiguredOrResolved() {
        String[] blank = {null, "", "  \n"};
        for (String value : blank) {
            try { new ScopedReactionTarget(value, "author", "Alice", false); fail("blank uid"); }
            catch (IllegalArgumentException expected) {}
            try { new ScopedReactionTarget("moment", value, "Alice", false); fail("blank author"); }
            catch (IllegalArgumentException expected) {}
            try { enabled().setFriendReaction(value, "🔥"); fail("blank friend key"); }
            catch (IllegalArgumentException expected) { /* rejected as required */ }
        }
        try { enabled().setMomentReaction(null, "🔥"); fail("null moment"); }
        catch (IllegalArgumentException expected) { /* captured target required */ }
    }

    @Test public void malformedDataCannotMaskFallbackRules() {
        for (String invalid : new String[]{null, "", "{broken", "null", "[]"}) {
            assertEquals(new ScopedReactionSelection(), ScopedReactionSelection.fromJson(invalid));
        }
        ScopedReactionSelection parsed = ScopedReactionSelection.fromJson(
                "{\"enabled\":true,\"global\":\"❤️\",\"friends\":[[\"\",\"🔥\"],"
                        + "[\"author-alice\",\"   \"],[\"author-alice\",null],[\"author-alice\",1],[1,\"\"]],"
                        + "\"moments\":[[\"m1\",\"\"],[\"2:m1author-alice\",\"\"],"
                        + "[\"2147483647:m1:author-alice\",\"😂\"],[\"2:m1:author-alice\",\"\\n\"],"
                        + "[\"2:m2:author-alice\",\"😂\"]]}");
        assertEquals("❤️", ScopedReactionDecision.of(parsed, alice("m1"), "👍").reaction);
        assertEquals("😂", ScopedReactionDecision.of(parsed, alice("m2"), "👍").reaction);
        assertEquals("❤️", ScopedReactionDecision.of(parsed,
                new ScopedReactionTarget("m3", "1", "Other", false), "👍").reaction);
        assertTrue(parsed.getFriendReactions().isEmpty());
        assertEquals(Collections.singletonMap("2:m2:author-alice", "😂"), parsed.getMomentReactions());

        ScopedReactionSelection malformedGlobal = ScopedReactionSelection.fromJson(
                "{\"enabled\":true,\"global\":123}");
        assertEquals("👍", ScopedReactionDecision.of(malformedGlobal, alice("m1"), "👍").reaction);
    }

    @Test public void editorRejectsMalformedRulesRatherThanSavingStockOverrides() {
        for (String invalid : new String[]{null, "   ", "🔥\n", new String(new char[65]).replace('\0', 'x')}) {
            ScopedReactionSelection.Editor editor = enabled();
            assertThrows(IllegalArgumentException.class, () -> editor.setGlobalReaction(invalid));
            assertThrows(IllegalArgumentException.class, () -> editor.setFriendReaction("author-alice", invalid));
            assertThrows(IllegalArgumentException.class, () -> editor.setMomentReaction(alice("m1"), invalid));
        }
    }

    @Test public void parsingRoundTripsUnicodeEscapesAndExactIds() {
        ScopedReactionTarget special = new ScopedReactionTarget(
                "m\\n \\\" 空", "a:b\n key", "名", false);
        ScopedReactionSelection rules = enabled().setGlobalReaction("❤️")
                .setFriendReaction(special.authorUid, "🔥").setMomentReaction(special, "😂").build();
        ScopedReactionSelection restored = ScopedReactionSelection.fromJson(rules.toJson());
        assertEquals(rules, restored);
        assertEquals("😂", ScopedReactionDecision.of(restored, special, "👍").reaction);
        assertEquals(ScopedReactionDecision.Source.MOMENT,
                ScopedReactionDecision.of(restored, special, "👍").source);
        assertNotEquals(rules, restored.edit().clearMomentReaction(special).build());
    }
}
