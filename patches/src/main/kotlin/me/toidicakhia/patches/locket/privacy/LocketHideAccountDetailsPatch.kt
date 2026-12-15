package me.toidicakhia.patches.locket.privacy

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

// Compose settings row composable (`wzf.c`) rendering EMAIL / PHONE subtitles.
private object SettingsRowComposableFingerprint : Fingerprint(
    definingClass = "Lwzf;",
    name = "c",
    parameters = listOf(
        "Lzyf;",
        "I",
        "F",
        "F",
        "Lkotlin/jvm/functions/Function1;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "J",
        "Z",
        "Z",
        "Ltl6;",
        "I",
        "I"
    ),
    returnType = "V"
)

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"
private const val ACCOUNT_PRIVACY =
    "Lme/toidicakhia/extension/locket/privacy/LocketAccountPrivacy;"

@Suppress("unused")
val locketHideAccountDetailsPatch = bytecodePatch(
    name = "[Indev] Hide email & phone in settings",
    description = "[Indev] Covers your email address and phone number on the stock settings " +
        "screen. Controlled by a Locket Extra switch (off by default).",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.PRIVACY)
    dependsOn(locketExtraMenuPatch)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(0, "invoke-static {p0}, $SETTINGS->init(Landroid/content/Context;)V")
            addInstruction(1, "invoke-static {}, $SETTINGS->markHideAccountDetailsPatchApplied()V")
        }

        SettingsRowComposableFingerprint.matchSingle().method.addInstructions(
            0,
            """
                invoke-static/range {p0 .. p0}, $ACCOUNT_PRIVACY->isSensitiveSettingItem(Ljava/lang/Object;)Z
                move-result v0
                if-eqz v0, :hide_account_keep
                invoke-static/range {p5 .. p5}, $ACCOUNT_PRIVACY->maskSettingValue(Ljava/lang/String;)Ljava/lang/String;
                move-result-object v0
                move-object/from16 p5, v0
                :hide_account_keep
                nop
            """.trimIndent()
        )

        LocketMainActivityOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(1, "invoke-static {p0}, $ACCOUNT_PRIVACY->apply(Landroid/app/Activity;)V")
        }
    }
}
