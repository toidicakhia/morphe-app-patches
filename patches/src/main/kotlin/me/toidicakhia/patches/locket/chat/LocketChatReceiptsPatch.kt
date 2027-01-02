/*
 * Copyright (C) 2026 toidicakhia
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
// Read receipts in direct chat.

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
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import me.toidicakhia.patches.locket.LocketCategories
import me.toidicakhia.patches.locket.LocketDirectConversationComposedFingerprint
import me.toidicakhia.patches.locket.LocketMainApplicationOnCreateFingerprint
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val RECEIPTS = "Lme/toidicakhia/extension/locket/chat/LocketChatReceipts;"
private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"
private const val XG4_CTOR =
    "Lxg4;-><init>(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Lxj4;Ljava/lang/String;" +
        "Ljava/lang/String;Ljava/lang/String;Ljava/util/List;Lwh4;ZI)V"
private const val DIRECT_TIMESTAMP = "Lme0;->X(JJLso6;I)Ljava/lang/String;"

private object DirectBubbleRowFingerprint : Fingerprint(
    definingClass = "Lsfa;",
    name = "g",
    parameters = listOf(
        "Lxg4;", "Lpi4;", "Lxg4;", "Z",
        "Ljava/lang/String;", "Ljava/lang/String;", "Ljava/lang/String;", "Ljava/lang/String;", "Ljava/lang/String;",
        "Lkotlin/jvm/functions/Function0;", "Lkotlin/jvm/functions/Function0;", "Lkotlin/jvm/functions/Function1;",
        "Ldc3;", "Z", "J", "La5a;", "Lkotlin/jvm/functions/Function1;", "Z", "Z",
        "Lso6;", "I", "I", "I",
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL),
)

private object DirectInboxRecordMapperFingerprint : Fingerprint(
    definingClass = "Lvq5;",
    name = "invoke",
    parameters = listOf("Ljava/lang/Object;", "Ljava/lang/Object;"),
    returnType = "Ljava/lang/Object;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
)

@Suppress("unused")
val locketChatReceiptsPatch = patch(
    name = "Read receipts in direct chat",
    description = "Shows Seen or Delivered next to your latest own direct message when Locket reports the " +
        "other person's read or delivery marker. A Locket Extra switch controls it. Applies immediately.",
    default = false,
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CHAT)
    dependsOn(locketExtraMenuPatch)
    extendWith("extensions/extension.mpe")

    execute {
        // 🐉 chat-receipts-patch-4f1b7c
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.addInstruction(
            1, "invoke-static {}, $SETTINGS->markReadReceiptsPatchApplied()V",
        )
        LocketDirectConversationComposedFingerprint.matchSingle().method.addInstruction(
            0, "invoke-static/range {p0 .. p0}, $RECEIPTS->captureDirectVm(Ljava/lang/Object;)V",
        )
        DirectInboxRecordMapperFingerprint.matchSingle().method.hookConversationReceipts()
        DirectBubbleRowFingerprint.matchSingle().method.hookDirectBubbleReceipts()
    }
}

/** Keeps the peer read/delivery markers when the inbox maps a DirectConversationRecord. */
internal fun MutableMethod.hookConversationReceipts() {
    val body = instructions.toList()
    val constructor = body.indices.singleOrNull { index ->
        (body[index] as? ReferenceInstruction)?.reference?.toString() == XG4_CTOR
    } ?: throw PatchException("Read receipts: expected one conversation latest-message constructor.")
    addInstructions(
        constructor + 1,
        "invoke-static {v1, v3, v8}, $RECEIPTS->onConversationRecord(Ljava/lang/String;Ljava/lang/String;Ljava/lang/Object;)V",
    )
}

/**
 * Decorates the direct bubble timestamp with the peer receipt status and forces the
 * timestamp line to render for the message that holds the Seen/Delivered marker.
 */
internal fun MutableMethod.hookDirectBubbleReceipts() {
    val body = instructions.toList()
    val flagIndex = body.indices.singleOrNull { index ->
        val instruction = body[index]
        instruction.opcode == Opcode.IGET_BOOLEAN &&
            (instruction as? OneRegisterInstruction)?.registerA == 11 &&
            (instruction as? ReferenceInstruction)?.reference?.toString() == "Lpi4;->a:Z"
    } ?: throw PatchException("Read receipts: direct bubble timestamp flag missing.")
    val flagRegister = (body[flagIndex] as OneRegisterInstruction).registerA

    val timestampIndex = body.indices.singleOrNull { index ->
        (body[index] as? ReferenceInstruction)?.reference?.toString() == DIRECT_TIMESTAMP
    } ?: throw PatchException("Read receipts: direct bubble timestamp formatter call missing.")
    val result = body.getOrNull(timestampIndex + 1)
    if (result?.opcode != Opcode.MOVE_RESULT_OBJECT) {
        throw PatchException("Read receipts: direct bubble timestamp result missing.")
    }
    val resultRegister = (result as OneRegisterInstruction).registerA
    // Insert the higher index first so the flag index stays valid.
    addInstructions(
        timestampIndex + 2,
        """
            invoke-static {v$resultRegister, v0}, $RECEIPTS->decorateTimestamp(Ljava/lang/String;Ljava/lang/Object;)Ljava/lang/String;
            move-result-object v$resultRegister
        """.trimIndent(),
    )
    addInstructions(
        flagIndex + 1,
        """
            invoke-static {v$flagRegister, v0}, $RECEIPTS->shouldShowTimestamp(ZLjava/lang/Object;)Z
            move-result v$flagRegister
        """.trimIndent(),
    )
}
