/*
 * Copyright (C) 2026 toidicakhia
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
// Unsend group messages.

package me.toidicakhia.patches.locket.chat

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.BuilderOffsetInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import me.toidicakhia.patches.locket.LocketCategories
import me.toidicakhia.patches.locket.LocketMainApplicationOnCreateFingerprint
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val GROUP_UNSEND = "Lme/toidicakhia/extension/locket/chat/LocketGroupUnsend;"
private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"
private const val ACTION_SNAPSHOT = "Lkotlin/collections/a;->a(Lf89;)Lf89;"

/**
 * Group conversation content composable in Locket 2.6.2 (`Ld97.d`). Its 12th argument
 * (`p11`) is the `messageAction(messageId, GroupMessageAction)` callback, kept in v2 by
 * the prologue. `v4` is the selected `GroupMessageView` and `v6` is the primary action
 * list builder while the message action sheet is built.
 */
private object GroupConversationContentFingerprint : Fingerprint(
    definingClass = "Ld97;",
    name = "d",
    parameters = listOf(
        "Lz07;",
        "Ljava/util/Map;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Z",
        "Lkotlin/jvm/functions/Function0;",
        "Lkotlin/jvm/functions/Function0;",
        "Lkotlin/jvm/functions/Function1;",
        "Lkotlin/jvm/functions/Function0;",
        "Lkotlin/jvm/functions/Function1;",
        "Lkotlin/jvm/functions/Function2;",
        "Lkotlin/jvm/functions/Function2;",
        "Lkotlin/jvm/functions/Function0;",
        "Lkotlin/jvm/functions/Function0;",
        "Ljava/lang/String;",
        "Ljava/util/List;",
        "Ljava/util/List;",
        "Z",
        "Lkotlin/jvm/functions/Function2;",
        "Lkotlin/jvm/functions/Function1;",
        "Lkotlin/jvm/functions/Function2;",
        "Lkotlin/jvm/functions/Function1;",
        "Lkotlin/jvm/functions/Function1;",
        "Z",
        "Lso6;",
        "I",
        "I",
        "I",
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL),
)

@Suppress("unused")
val locketGroupUnsendPatch = patch(
    name = "Unsend group messages",
    description = "Shows Undo Send for your own messages in group chats by calling Locket's hidden " +
        "group deleteMessage command. A Locket Extra switch can turn it off. Experimental: the server " +
        "may still refuse older messages.",
    default = false,
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CHAT)
    dependsOn(locketExtraMenuPatch)
    extendWith("extensions/extension.mpe")

    execute {
        // 🐉 group-unsend-patch-7d2a4c
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.addInstruction(
            1, "invoke-static {}, $SETTINGS->markGroupUnsendPatchApplied()V",
        )
        GroupConversationContentFingerprint.matchSingle().method.hookGroupUnsendAction()
    }
}

internal fun MutableMethod.hookGroupUnsendAction() {
    val body = instructions.toList()
    val snapshotIndex = body.indices.singleOrNull { index ->
        (body[index] as? ReferenceInstruction)?.reference?.toString() == ACTION_SNAPSHOT
    } ?: throw PatchException("Group unsend: expected one group message action list snapshot.")
    val snapshot = body[snapshotIndex]
    // :goto_52 is attached to the snapshot instruction itself, so inserting before the
    // snapshot only covers the standalone-moment fallthrough. The copy-action path jumps
    // over it; hook that path before its `goto :goto_52` too.
    val copyJump = body.indices.singleOrNull { index ->
        val insn = body[index]
        insn.opcode == Opcode.GOTO &&
            (insn as? BuilderOffsetInstruction)?.target?.location?.instruction === snapshot
    } ?: throw PatchException("Group unsend: expected the copy-action jump to the action list snapshot.")
    if (implementation?.registerCount != 86) {
        throw PatchException(
            "Group unsend: unexpected group conversation register count " +
                "${implementation?.registerCount} (expected 86).",
        )
    }
    // v7 is dead on both paths until the next `iget-boolean v7, v4, Ll47;->e:Z`, so it
    // carries p11 (the group messageAction callback) into the hook.
    val hook = """
        move-object/from16 v7, p11
        invoke-static {v6, v4, v7}, $GROUP_UNSEND->addAction(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V
    """.trimIndent()
    // Insert the higher index first so the copy jump index stays valid.
    addInstructions(snapshotIndex, hook)
    addInstructions(copyJump, hook)
}
