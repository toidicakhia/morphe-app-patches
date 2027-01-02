/*
 * Copyright (C) 2026 toidicakhia
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
// Search in chat.

package me.toidicakhia.patches.locket.chat

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import me.toidicakhia.patches.locket.LocketCategories
import me.toidicakhia.patches.locket.LocketMainApplicationOnCreateFingerprint
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val SEARCH = "Lme/toidicakhia/extension/locket/chat/LocketChatSearch;"
private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"

private object DirectConversationSearchFingerprint : Fingerprint(
    definingClass = "Lkj4;",
    name = "a",
    parameters = listOf(
        "Ltf4;", "Ljava/lang/String;", "Ljava/lang/String;", "Lkotlin/jvm/functions/Function0;",
        "Lkotlin/jvm/functions/Function1;", "Ljava/lang/String;", "Ljava/lang/String;",
        "Lkotlin/jvm/functions/Function1;", "Z", "Ldc3;", "Z", "Z", "Z", "Ldc3;",
        "Ljava/lang/String;", "Z", "Z", "Z", "Lso6;", "I",
    ),
    returnType = "V",
)

private object GroupConversationSearchFingerprint : Fingerprint(
    definingClass = "Ld97;",
    name = "a",
    parameters = listOf(
        "Ld87;", "Lkotlin/jvm/functions/Function0;", "Lkotlin/jvm/functions/Function1;",
        "Lkotlin/jvm/functions/Function1;", "Ljava/lang/String;", "Lso6;", "I",
    ),
    returnType = "V",
)

@Suppress("unused")
val locketChatSearchPatch = patch(
    name = "Search in chat",
    description = "Adds a search button in the chat screen to find text in loaded direct and group messages " +
        "and to load older ones while searching. A Locket Extra switch controls it. Applies immediately.",
    default = false,
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CHAT)
    dependsOn(locketExtraMenuPatch)
    extendWith("extensions/extension.mpe")

    execute {
        // 🐉 chat-search-patch-7f2d64
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.addInstruction(
            1, "invoke-static {}, $SETTINGS->markChatSearchPatchApplied()V",
        )
        DirectConversationSearchFingerprint.matchSingle().method.bindChatSearch(
            stateField = "Ltf4;->h:Lzhc;", viewModel = 4, composer = 10,
        )
        GroupConversationSearchFingerprint.matchSingle().method.bindChatSearch(
            stateField = "Ld87;->p:Lzhc;", viewModel = 2, composer = 7,
        )
    }
}

/**
 * Installs the search action alongside the conversation state observer, before the state
 * field is read. Safe to combine with the chat export hook at the same instruction.
 */
internal fun MutableMethod.bindChatSearch(stateField: String, viewModel: Int, composer: Int) {
    val body = instructions.toList()
    val index = body.indexOfFirst {
        it.opcode == Opcode.IGET_OBJECT && (it as ReferenceInstruction).reference.toString() == stateField
    }
    val state = body.getOrNull(index) as? TwoRegisterInstruction
    if (state == null || state.registerB != viewModel) {
        throw PatchException("Search in chat: unexpected conversation composition.")
    }
    addInstruction(
        index,
        "invoke-static {v$viewModel, v$composer}, $SEARCH->bind(Ljava/lang/Object;Ljava/lang/Object;)V",
    )
}
