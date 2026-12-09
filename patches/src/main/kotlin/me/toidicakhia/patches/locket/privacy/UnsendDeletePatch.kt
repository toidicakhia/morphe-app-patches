// patches/src/main/kotlin/me/toidicakhia/patches/locket/privacy/UnsendDeletePatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Locket Widget Unsend & delete patch

package me.toidicakhia.patches.locket.privacy

import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_FEED_PRIVACY
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.PatchOptionId
import me.toidicakhia.patches.locket.shared.applyPatchDefaultInMainApplication
import me.toidicakhia.patches.locket.shared.hermes.HbcOpcodes
import me.toidicakhia.patches.locket.shared.hermes.HermesMutation
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication
import me.toidicakhia.patches.locket.shared.queueBundleMutations

/**
 * Attachment: `androidUnsendMessageEnabled`, `ConversationScreen` DM long-press menu (`t25`),
 * `GroupConversation` long-press menu + destructive handler (`_t0`), `createGroupsClient.deleteMessage`,
 * `useCurrentHistoryMoment`, and (optionally) DM/History confirmation modals.
 * Mechanism: Wires Locket's hidden Group Chat `deleteMessage` RPC into the long-press menu with
 * immediate local sync, removes the 24h DM unsend cutoff and Remote Config kill-switch, and unlocks
 * deleting unmerged/stuck History moments.
 * Constraint: Toggleable via `Locket Patches` Settings (Restart); `skipConfirmation` defaults OFF.
 */
@Suppress("unused")
val unsendDeletePatch = bytecodePatch(
    name = "Unsend & delete",
    description = "Unlocks Group Chat message unsend, removes the 24-hour DM unsend limit, and enables deleting any History moment. [Toggle in Settings: Restart]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_FEED_PRIVACY)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    val skipConfirmation by booleanOption(
        key = "skipConfirmation",
        default = false,
        title = "Skip confirmation prompts",
        description = "Unsend messages and delete moments immediately on tap without showing a confirmation dialog.",
        required = false,
    )

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.UNSEND_DELETE)

        val skipConfirm = skipConfirmation ?: false
        applyPatchDefaultInMainApplication(PatchOptionId.UNSEND_SKIP_CONFIRMATION, skipConfirm.toString())

        queueBundleMutations(
            "Unsend & delete",
            // Adaptation: the GuardWithRNFBConfig(androidUnsendMessageEnabled)
            // mutation from kazexor is dropped — this repo's Enable unsend /
            // Unsend any message patches already rewrite that config getter,
            // leaving no valid Call2 site for the guard. Group-chat unsend and
            // delete-any-moment below remain this patch's own contribution.
            HermesMutation.UnlockUnsendAndDelete(
                configKey = "android_unsend_message_enabled",
                skipConfirmation = skipConfirm,
            ),
        )
    }
}
