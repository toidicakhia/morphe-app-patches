/*
 * Copyright (C) 2026 toidicakhia
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
// Five quick reactions.

package me.toidicakhia.patches.locket.chat

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction35c
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference
import me.toidicakhia.patches.locket.LocketCategories
import me.toidicakhia.patches.locket.LocketMainApplicationOnCreateFingerprint
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val REACTIONS = "Lme/toidicakhia/extension/locket/chat/LocketChatQuickReactions;"
private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"
private const val TAKE_LIST = "Lkotlin/collections/CollectionsKt;->o0(Ljava/lang/Iterable;I)Ljava/util/List;"

private object DirectReactionShortcutFingerprint : Fingerprint(
    definingClass = "Lqf4;",
    name = "d",
    parameters = listOf("Ljava/lang/Object;", "Lem3;"),
    returnType = "Ljava/lang/Object;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
)

private object ComposerQuickReactionFingerprint : Fingerprint(
    definingClass = "Lf1a;",
    name = "b",
    parameters = listOf(
        "Z", "Z", "Ljava/util/List;", "Lkotlin/jvm/functions/Function1;",
        "Lkotlin/jvm/functions/Function0;", "Lkotlin/jvm/functions/Function0;",
        "Z", "Z", "La5a;", "Lke3;", "Lso6;", "I",
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL),
)

@Suppress("unused")
val locketChatQuickReactionsPatch = patch(
    name = "Five quick reactions",
    description = "Shows up to five emojis in the chat composer quick-reaction row instead of Locket's " +
        "hardcoded three. A Locket Extra switch controls it. Applies immediately.",
    default = true,
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CHAT)
    dependsOn(locketExtraMenuPatch)
    extendWith("extensions/extension.mpe")

    execute {
        // 🐉 quick-reactions-5-patch-b4e9c1
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.addInstruction(
            1, "invoke-static {}, $SETTINGS->markQuickReactions5PatchApplied()V",
        )
        DirectReactionShortcutFingerprint.matchSingle().method.hookQuickReactionLimit(
            limitRegister = 6, listRegister = 1, label = "direct reaction shortcuts",
        )
        ComposerQuickReactionFingerprint.matchSingle().method.hookQuickReactionLimit(
            limitRegister = 2, listRegister = 3, label = "composer quick reactions",
        )
    }
}

/**
 * Replaces the stock `const/4 vX, 0x3` immediately before the
 * `CollectionsKt.take(list, vX)` slice with a call to the live limit (3 or 5).
 */
internal fun MutableMethod.hookQuickReactionLimit(limitRegister: Int, listRegister: Int, label: String) {
    val body = instructions.toList()
    val index = body.indices.singleOrNull { index ->
        val instruction = body[index]
        val literal = instruction as? NarrowLiteralInstruction
        val next = body.getOrNull(index + 1) as? FiveRegisterInstruction
        instruction.opcode == Opcode.CONST_4 &&
            (instruction as OneRegisterInstruction).registerA == limitRegister &&
            literal?.narrowLiteral == 3 &&
            next?.opcode == Opcode.INVOKE_STATIC &&
            (next as? ReferenceInstruction)?.reference?.toString() == TAKE_LIST &&
            next.registerC == listRegister &&
            next.registerD == limitRegister
    } ?: throw PatchException("Five quick reactions: $label take(list, 3) call missing.")
    val implementation = implementation
        ?: throw PatchException("Five quick reactions: $label has no mutable implementation.")
    implementation.replaceInstruction(
        index,
        BuilderInstruction35c(
            Opcode.INVOKE_STATIC,
            0,
            0,
            0,
            0,
            0,
            0,
            ImmutableMethodReference(REACTIONS, "limit", emptyList(), "I"),
        ),
    )
    addInstruction(index + 1, "move-result v$limitRegister")
}
