package me.toidicakhia.patches.proxyman

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.*
import me.toidicakhia.patches.shared.Constants.PROXYMAN_COMPATIBILITY

@Suppress("unused")
val proxymanExtraPatch = patch(
    name = "Proxyman Extra",
    description = "Adds a Proxyman Extra entry to the More tab with runtime switches for telemetry, onboarding, Pro upsell, billing dialogs, auto paywall and rating prompt.",
    default = true,
) {
    compatibleWith(PROXYMAN_COMPATIBILITY)
    dependsOn(proxymanBypassPairIpPatch)
    extendWith("extensions/extension.mpe")

    execute {
        // Register the current Activity and initialize the Extra preferences.
        val onCreate = MainActivityOnCreateFingerprint.match().method
        onCreate.addInstructions(
            0,
            "invoke-static {p0}, $PROXYMAN_RUNTIME->install(Landroid/app/Activity;)V",
        )

        // Append the Proxyman Extra row to the More tab main list.
        val moreRows = ProxymanMoreRowsFingerprint.match().method
        val listBuilderIndex = moreRows.requireMethodCall("Ld7/d;", "A")
        val moveResultIndex = moreRows.requireMoveResultAfter(listBuilderIndex)
        moreRows.addInstructions(
            moveResultIndex + 1,
            """
                invoke-static {v14}, $PROXYMAN_RUNTIME->appendExtraRow(Ljava/util/List;)Ljava/util/List;
                move-result-object v14
            """.trimIndent(),
        )

        // Intercept the row click before the action switch opens another route.
        val rowClick = ProxymanMoreRowClickFingerprint.match().method
        rowClick.addInstructions(
            0,
            """
                invoke-static {p0}, $PROXYMAN_RUNTIME->maybeOpenExtra(Ljava/lang/Object;)Z
                move-result v0
                if-eqz v0, :proxyman_continue_row_click
                sget-object v0, Lqc/y;->a:Lqc/y;
                return-object v0
                :proxyman_continue_row_click
            """.trimIndent(),
        )
    }
}
