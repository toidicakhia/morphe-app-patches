// patches/src/main/kotlin/me/toidicakhia/patches/locket/privacy/AccountExportAndLinkPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Locket Widget Account export & copy link patch

package me.toidicakhia.patches.locket.privacy

import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_FEED_PRIVACY
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.hermes.HbcOpcodes
import me.toidicakhia.patches.locket.shared.hermes.HermesMutation
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication
import me.toidicakhia.patches.locket.shared.queueBundleMutations

/**
 * Attachment: `androidUserDataExportEnabled` and `androidCopyLinkEnabled`.
 * Mechanism: Unlocks Locket's hidden Account Data Export workflow inside `AccountManagement` /
 * `PrivacyAndDataSheet` and enables direct 1-tap Copy Profile Link inside the Share/Invite sheet.
 * Constraint: Toggleable via `Locket Patches` Settings (Restart).
 */
@Suppress("unused")
val accountExportAndLinkPatch = bytecodePatch(
    name = "Account export & copy link",
    description = "Unlocks Account Data Export in Privacy settings and 1-tap Copy Profile Link in the Invite sheet. [Toggle in Settings: Restart]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_FEED_PRIVACY)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.ACCOUNT_EXPORT_LINK)

        queueBundleMutations(
            "Account export & copy link",
            HermesMutation.GuardWithRNFBConfig(
                functionName = "androidUserDataExportEnabled",
                configKey = "android_user_data_export_enabled",
                stubReturnOpcode = HbcOpcodes.OP_LOAD_CONST_TRUE,
            ),
            HermesMutation.GuardWithRNFBConfig(
                functionName = "androidCopyLinkEnabled",
                configKey = "android_user_data_export_enabled",
                stubReturnOpcode = HbcOpcodes.OP_LOAD_CONST_TRUE,
            ),
        )
    }
}
