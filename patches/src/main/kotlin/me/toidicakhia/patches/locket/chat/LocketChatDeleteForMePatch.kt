/*
 * Copyright (C) 2026 toidicakhia
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
// Delete messages for me (local).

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
import me.toidicakhia.patches.locket.LocketDirectConversationComposedFingerprint
import me.toidicakhia.patches.locket.LocketGroupConversationComposedFingerprint
import me.toidicakhia.patches.locket.LocketMainApplicationOnCreateFingerprint
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val DELETE_FOR_ME = "Lme/toidicakhia/extension/locket/chat/LocketChatDeleteForMe;"
private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"
private const val DIRECT_STATE_TRANSFORM = "Ltf4;->n(Ldg4;)Ldg4;"
private const val GROUP_STATE_TRANSFORM = "Ld87;->q(Lz07;)Lz07;"
private const val DIRECT_MENU_CALLBACK_INIT = "Lti4;-><init>(ZLxg4;ZLgi7;)V"
private const val ACTION_SNAPSHOT = "Lkotlin/collections/a;->a(Lf89;)Lf89;"

private object DirectConversationStateTransformFingerprint : Fingerprint(
    definingClass = "Ltf4;",
    name = "n",
    parameters = listOf("Ldg4;"),
    returnType = "Ldg4;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
)

private object GroupConversationStateTransformFingerprint : Fingerprint(
    definingClass = "Ld87;",
    name = "q",
    parameters = listOf("Lz07;"),
    returnType = "Lz07;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
)

private object DirectInboxStatePreviewFingerprint : Fingerprint(
    definingClass = "Lkg4;",
    name = "<init>",
    parameters = listOf("Ljava/util/List;", "Z", "Z", "Lhx3;", "Z"),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR),
)

private object GroupInboxRowPreviewFingerprint : Fingerprint(
    definingClass = "Lk68;",
    name = "<init>",
    parameters = listOf(
        "Ljava/lang/String;", "Lob7;", "Ljava/lang/String;", "Ljava/lang/String;", "Lxhe;",
        "J", "J", "Ljava/util/List;", "Z", "Z", "Ljava/lang/String;", "Ljava/lang/String;",
        "Lm27;", "Lh68;", "Ljava/lang/String;",
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR),
)

private object GroupRecordPreviewFingerprint : Fingerprint(
    definingClass = "Lm7f;",
    name = "X",
    parameters = listOf("Lf77;", "Ljava/lang/String;", "Z"),
    returnType = "Lcb7;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL),
)

private object InboxStateBuilderFingerprint : Fingerprint(
    definingClass = "Le68;",
    name = "j",
    parameters = emptyList(),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
)

private object DeleteForMeGroupConversationContentFingerprint : Fingerprint(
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
val locketChatDeleteForMePatch = patch(
    name = "Delete for me (local)",
    description = "Adds Delete for me to direct and group message menus and masks hidden newest messages in " +
        "the chat list preview. Hidden messages are removed from this device only; Locket's servers and other " +
        "members keep them. A Locket Extra switch controls it.",
    default = true,
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CHAT)
    dependsOn(locketExtraMenuPatch)
    extendWith("extensions/extension.mpe")

    execute {
        // 🐉 delete-for-me-patch-5a8c1e
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.addInstruction(
            1, "invoke-static {}, $SETTINGS->markDeleteForMePatchApplied()V",
        )

        LocketDirectConversationComposedFingerprint.matchSingle().method.addInstruction(
            0, "invoke-static/range {p0 .. p0}, $DELETE_FOR_ME->captureDirectVm(Ljava/lang/Object;)V",
        )
        LocketGroupConversationComposedFingerprint.matchSingle().method.addInstruction(
            0, "invoke-static/range {p0 .. p0}, $DELETE_FOR_ME->captureGroupVm(Ljava/lang/Object;)V",
        )

        DirectConversationStateTransformFingerprint.matchSingle().method.apply {
            addInstructions(
                0,
                """
                    invoke-static/range {p0 .. p1}, $DELETE_FOR_ME->filterDirectState(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
                    move-result-object p1
                    check-cast p1, Ldg4;
                """.trimIndent(),
            )
        }
        GroupConversationStateTransformFingerprint.matchSingle().method.apply {
            addInstructions(
                0,
                """
                    invoke-static/range {p0 .. p1}, $DELETE_FOR_ME->filterGroupState(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
                    move-result-object p1
                    check-cast p1, Lz07;
                """.trimIndent(),
            )
        }

        LocketDirectConversationComposedFingerprint.matchSingle().method.hookDirectDeleteMenu()
        DeleteForMeGroupConversationContentFingerprint.matchSingle().method.hookGroupDeleteForMeAction()

        // Keep the inbox chat list previews in sync with hidden newest messages.
        DirectInboxStatePreviewFingerprint.matchSingle().method.hookDirectInboxPreview()
        GroupInboxRowPreviewFingerprint.matchSingle().method.hookGroupInboxPreview()
        GroupRecordPreviewFingerprint.matchSingle().method.hookGroupLatestPreview()
        InboxStateBuilderFingerprint.matchSingle().method.addInstruction(
            0, "invoke-static/range {p0 .. p0}, $DELETE_FOR_ME->captureInboxVm(Ljava/lang/Object;)V",
        )
    }
}

/** Direct inbox state (`Lkg4.<init>`): mask the chat list preview of hidden newest messages. */
internal fun MutableMethod.hookDirectInboxPreview() {
    addInstructions(
        0,
        """
            invoke-static/range {p1 .. p1}, $DELETE_FOR_ME->maskDirectInbox(Ljava/lang/Object;)Ljava/lang/Object;
            move-result-object p1
            check-cast p1, Ljava/util/List;
        """.trimIndent(),
    )
}

/**
 * Group inbox row (`Lk68.<init>`): mask the preview text when the newest group message is hidden.
 * The constructor has no locals, so parameter registers are plain `v1` (group id) and `v4`.
 */
internal fun MutableMethod.hookGroupInboxPreview() {
    if (implementation?.registerCount != 18) {
        throw PatchException(
            "Delete for me: unexpected group inbox row register count " +
                "${implementation?.registerCount} (expected 18).",
        )
    }
    addInstructions(
        0,
        """
            invoke-static {v1, v4}, $DELETE_FOR_ME->maskGroupPreview(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;
            move-result-object v4
        """.trimIndent(),
    )
}

/** Group record mapper (`Lm7f.X`): remember the group's newest message id for preview masking. */
internal fun MutableMethod.hookGroupLatestPreview() {
    addInstructions(
        0,
        "invoke-static/range {p0 .. p2}, $DELETE_FOR_ME->rememberGroupLatest(Ljava/lang/Object;Ljava/lang/String;Z)V",
    )
}

/**
 * Direct chat message action menu: right after the reaction callback `Lti4` is built, the
 * message (`v8`), action list (`v5`) and callback (`v18`) are still live. Wraps the list
 * with the extra "Delete for me" action.
 */
internal fun MutableMethod.hookDirectDeleteMenu() {
    val body = instructions.toList()
    val initIndex = body.indices.singleOrNull { index ->
        (body[index] as? ReferenceInstruction)?.reference?.toString() == DIRECT_MENU_CALLBACK_INIT
    } ?: throw PatchException("Delete for me: expected one direct message action-list callback init.")
    if (implementation?.registerCount != 92) {
        throw PatchException(
            "Delete for me: unexpected direct conversation register count " +
                "${implementation?.registerCount} (expected 92).",
        )
    }
    addInstructions(
        initIndex + 1,
        """
            move-object/from16 v0, v18
            invoke-static {v5, v8, v0}, $DELETE_FOR_ME->decorateDirectMenu(Ljava/util/List;Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/List;
            move-result-object v5
        """.trimIndent(),
    )
}

/**
 * Group chat message action menu: same two anchors as the group unsend hook. The action list
 * builder is `v6` and the selected message is `v4`.
 */
internal fun MutableMethod.hookGroupDeleteForMeAction() {
    val body = instructions.toList()
    val snapshotIndex = body.indices.singleOrNull { index ->
        (body[index] as? ReferenceInstruction)?.reference?.toString() == ACTION_SNAPSHOT
    } ?: throw PatchException("Delete for me: expected one group message action list snapshot.")
    val snapshot = body[snapshotIndex]
    val copyJump = body.indices.singleOrNull { index ->
        val insn = body[index]
        insn.opcode == Opcode.GOTO &&
            (insn as? BuilderOffsetInstruction)?.target?.location?.instruction === snapshot
    } ?: throw PatchException("Delete for me: expected the copy-action jump to the action list snapshot.")
    if (implementation?.registerCount != 86) {
        throw PatchException(
            "Delete for me: unexpected group conversation register count " +
                "${implementation?.registerCount} (expected 86).",
        )
    }
    val hook = "invoke-static {v6, v4}, $DELETE_FOR_ME->addGroupAction(Ljava/lang/Object;Ljava/lang/Object;)V"
    addInstructions(snapshotIndex, hook)
    addInstructions(copyJump, hook)
}
