/*
 * Copyright (C) 2026 toidicakhia
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
// Persistent chat drafts.

package me.toidicakhia.patches.locket.chat

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.matchSingle
import com.android.tools.smali.dexlib2.AccessFlags
import me.toidicakhia.patches.locket.LocketCategories
import me.toidicakhia.patches.locket.LocketChatViewModelInitFingerprint
import me.toidicakhia.patches.locket.LocketDirectChatViewModelInitFingerprint
import me.toidicakhia.patches.locket.LocketDirectConversationComposedFingerprint
import me.toidicakhia.patches.locket.LocketGroupConversationComposedFingerprint
import me.toidicakhia.patches.locket.LocketMainApplicationOnCreateFingerprint
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.locket.lastReturnVoidIndex
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val DRAFTS = "Lme/toidicakhia/extension/locket/chat/LocketChatDrafts;"
private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"

private object ChatComposerFingerprint : Fingerprint(
    definingClass = "Lf1a;",
    name = "d",
    parameters = listOf(
        "Ljava/lang/String;",
        "Lkotlin/jvm/functions/Function1;",
        "Lkotlin/jvm/functions/Function0;",
        "Z",
        "Ljava/lang/String;",
        "La5a;",
        "Ljava/util/List;",
        "Lkotlin/jvm/functions/Function1;",
        "Lkotlin/jvm/functions/Function0;",
        "Z",
        "Z",
        "Z",
        "F",
        "Z",
        "Z",
        "Lkotlin/jvm/functions/Function0;",
        "Lke3;",
        "Lso6;",
        "I",
        "I",
        "I",
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL),
)

@Suppress("unused")
val locketChatDraftsPatch = patch(
    name = "Save chat drafts",
    description = "Keeps unsent text per direct or group conversation and restores it when you reopen the chat. " +
        "A Locket Extra switch controls it. Applies immediately.",
    default = false,
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CHAT)
    dependsOn(locketExtraMenuPatch)
    extendWith("extensions/extension.mpe")

    execute {
        // 🐉 chat-drafts-patch-9e3a2d
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.addInstruction(
            1, "invoke-static {}, $SETTINGS->markChatDraftsPatchApplied()V",
        )

        LocketDirectConversationComposedFingerprint.matchSingle().method.addInstruction(
            0, "invoke-static/range {p0 .. p0}, $DRAFTS->captureDirectVm(Ljava/lang/Object;)V",
        )
        LocketGroupConversationComposedFingerprint.matchSingle().method.addInstruction(
            0, "invoke-static/range {p0 .. p0}, $DRAFTS->captureGroupVm(Ljava/lang/Object;)V",
        )

        LocketDirectChatViewModelInitFingerprint.matchSingle().method.apply {
            val ret = lastReturnVoidIndex(this, "Ltf4.<init>")
            addInstruction(ret, "invoke-static/range {p0 .. p0}, $DRAFTS->restoreDirect(Ljava/lang/Object;)V")
        }
        LocketChatViewModelInitFingerprint.matchSingle().method.apply {
            val ret = lastReturnVoidIndex(this, "Ld87.<init>")
            addInstruction(ret, "invoke-static/range {p0 .. p0}, $DRAFTS->restoreGroup(Ljava/lang/Object;)V")
        }

        ChatComposerFingerprint.matchSingle().method.apply {
            addInstructions(
                0,
                """
                    invoke-static/range {p0 .. p1}, $DRAFTS->wrapDraftCallback(Ljava/lang/String;Ljava/lang/Object;)Ljava/lang/Object;
                    move-result-object p1
                    check-cast p1, Lkotlin/jvm/functions/Function1;
                """.trimIndent(),
            )
        }
    }
}
