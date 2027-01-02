/*
 * Copyright (C) 2026 toidicakhia
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package me.toidicakhia.extension.locket.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class LocketChatSearchTest {
    private static LocketChatTranscript.Message message(String id, long second, String text, String caption,
            String kind) {
        return new LocketChatTranscript.Message(id, "sender", Instant.ofEpochSecond(second), text, kind,
                null, caption, List.of());
    }

    @Test
    void findsCaseInsensitiveMatchesNewestFirstAndCapped() {
        List<LocketChatTranscript.Message> messages = List.of(
                message("m1", 10, "Hello World", null, "text"),
                message("m2", 20, "unrelated", null, "text"),
                message("m3", 30, "say hello again", null, "text"),
                message("m4", 40, "HELLO third", null, "text"));

        List<LocketChatTranscript.Message> matches = LocketChatSearch.findMatches(messages, " hello ", 10);
        assertEquals(List.of("m4", "m3", "m1"), List.of(matches.get(0).id(), matches.get(1).id(),
                matches.get(2).id()));

        List<LocketChatTranscript.Message> limited = LocketChatSearch.findMatches(messages, "hello", 2);
        assertEquals(2, limited.size());
        assertEquals("m4", limited.get(0).id());
        assertEquals("m3", limited.get(1).id());
    }

    @Test
    void matchesMomentCaptionsAndIgnoresBlankQueries() {
        List<LocketChatTranscript.Message> messages = List.of(
                message("m1", 10, "", "Summer trip", "moment"),
                message("m2", 20, "plain", null, "text"));

        List<LocketChatTranscript.Message> matches = LocketChatSearch.findMatches(messages, "trip", 5);
        assertEquals(1, matches.size());
        assertEquals("m1", matches.get(0).id());

        assertTrue(LocketChatSearch.findMatches(messages, "   ", 5).isEmpty());
        assertTrue(LocketChatSearch.findMatches(messages, "", 5).isEmpty());
        assertTrue(LocketChatSearch.findMatches(messages, null, 5).isEmpty());
        assertTrue(LocketChatSearch.findMatches(null, "x", 5).isEmpty());
        assertTrue(LocketChatSearch.findMatches(messages, "x", 0).isEmpty());
    }

    @Test
    void displayTextPrefersBodyThenCaptionThenPlaceholder() {
        assertEquals("Hello", LocketChatSearch.displayText(message("m1", 10, " Hello ", "Cap", "text")));
        assertEquals("Cap", LocketChatSearch.displayText(message("m2", 10, "   ", "Cap", "moment")));
        String placeholder = LocketChatSearch.displayText(message("m3", 10, "", null, "moment"));
        assertFalse(placeholder == null || placeholder.isEmpty());
        assertEquals(placeholder, LocketChatSearch.displayText(message("m4", 10, "", null, "removed moment")));
        assertEquals("", LocketChatSearch.displayText(null));
    }
}
