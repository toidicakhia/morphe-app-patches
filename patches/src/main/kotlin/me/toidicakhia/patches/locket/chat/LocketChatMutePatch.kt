/*
 * Copyright (C) 2026 toidicakhia
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
// Mute chat notifications.

package me.toidicakhia.patches.locket.chat

import app.morphe.patcher.patch.patch
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.locket.LocketCategories
import me.toidicakhia.patches.locket.LocketMainApplicationOnCreateFingerprint
import me.toidicakhia.patches.locket.LocketWidgetPushHandlerFingerprint
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.locket.requireLocalRegisters
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val MUTE = "Lme/toidicakhia/extension/locket/chat/LocketChatMute;"
private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"

@Suppress("unused")
val locketChatMutePatch = patch(
    name = "Mute chat notifications",
    description = "Lets you mute push notifications for individual direct chats from the chat preview. " +
        "A Locket Extra switch controls it. Applies immediately.",
    default = true,
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CHAT)
    dependsOn(locketExtraMenuPatch, locketChatPreviewPatch)
    extendWith("extensions/extension.mpe")

    execute {
        // 🐉 chat-mute-patch-3c8f5a
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.addInstruction(
            1, "invoke-static {}, $SETTINGS->markChatMutePatchApplied()V",
        )

        LocketWidgetPushHandlerFingerprint.matchSingle().method.hookMutedChatPush()
    }
}

/**
 * WidgetPushService.d(Map) has .locals 19, so the Map parameter is p1 = v20 and needs the
 * range invoke form. Drop muted chat pushes before Locket posts a notification.
 */
internal fun MutableMethod.hookMutedChatPush() {
    requireLocalRegisters(this, 1, "WidgetPushService.d")
    addInstructions(
        0,
        """
            invoke-static/range {p1 .. p1}, $MUTE->shouldDropPush(Ljava/lang/Object;)Z
            move-result v0
            if-eqz v0, :chat_mute_keep
            return-void
            :chat_mute_keep
            nop
        """.trimIndent(),
    )
}
