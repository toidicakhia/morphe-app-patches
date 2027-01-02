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
    description = "Adds Delete for me to direct and group message menus. Hidden messages are removed from this " +
        "device only; Locket's servers and other members keep them. A Locket Extra switch controls it.",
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
    }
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
