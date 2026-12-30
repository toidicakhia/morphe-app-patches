package me.toidicakhia.extension.t2s;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

class T2sRuleSearchTest {

    static final class FakeRule {
        final String a;
        final String b;
        final Object c;

        FakeRule(String a, String b, Object c) {
            this.a = a;
            this.b = b;
            this.c = c;
        }
    }

    static final class FakeEntity {
        final String e;
        final String f;

        FakeEntity(String e, String f) {
            this.e = e;
            this.f = f;
        }
    }

    @Test
    void filterCustomMatchesMatchAndReplaceTextCaseInsensitively() {
        List<Object> rules = Arrays.asList(
                new FakeRule("Hello world", "Xin chào", null),
                new FakeRule("Goodbye", "Tạm biệt", null));

        List<Object> byMatch = T2sRuleSearch.filterCustom(rules, "  HELLO ");
        assertEquals(1, byMatch.size());
        assertSame(rules.get(0), byMatch.get(0));

        List<Object> byReplace = T2sRuleSearch.filterCustom(rules, "tạm");
        assertEquals(1, byReplace.size());
        assertSame(rules.get(1), byReplace.get(0));

        assertTrue(T2sRuleSearch.filterCustom(rules, "missing").isEmpty());
    }

    @Test
    void filterCustomMatchesRuleEntityText() {
        List<Object> rules = Arrays.asList(
                new FakeRule("", "", new FakeEntity("\\bword\\b", "all usually")),
                new FakeRule("plain", "text", null));

        List<Object> byRule = T2sRuleSearch.filterCustom(rules, "word");
        assertEquals(1, byRule.size());
        assertSame(rules.get(0), byRule.get(0));

        List<Object> byTest = T2sRuleSearch.filterCustom(rules, "USUALLY");
        assertEquals(1, byTest.size());
        assertSame(rules.get(0), byTest.get(0));
    }

    @Test
    void blankQueryLeavesListUntouched() {
        List<Object> rules = Arrays.asList(new FakeRule("a", "b", null));
        assertSame(rules, T2sRuleSearch.filterCustom(rules, null));
        assertSame(rules, T2sRuleSearch.filterCustom(rules, "  "));
        assertFalse(T2sRuleSearch.hasQuery("  "));
        assertTrue(T2sRuleSearch.hasQuery(" x "));
    }
}
