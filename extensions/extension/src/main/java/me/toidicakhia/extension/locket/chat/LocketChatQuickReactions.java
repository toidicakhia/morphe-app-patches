/*
 * Copyright (C) 2026 toidicakhia
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package me.toidicakhia.extension.locket.chat;

import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.ui.LocketComposeBridge;

/**
 * Raises the chat quick-reaction shortcut limit from Locket's hardcoded 3 to 5, matching
 * the 5 reactions the message action sheet already shows and the 5 stock defaults in
 * quick_reaction_params.
 */
@SuppressWarnings("unused")
public final class LocketChatQuickReactions {
    private LocketChatQuickReactions() {}

    /** Hooked before both CollectionsKt.take(list, limit) calls in the chat UI. */
    public static int limit() {
        if (!LocketSettings.QUICK_REACTIONS_5.isActive()) return 3;
        LocketComposeBridge.observeSettingsTick();
        return 5;
    }
}
