// patches/src/main/kotlin/me/toidicakhia/patches/locket/ui/HideUpgradePromptsPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Locket Widget Hide upgrade and invite prompts patch

package me.toidicakhia.patches.locket.ui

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

@Suppress("unused")
val hideUpgradePromptsPatch = bytecodePatch(
    name = "Hide upgrade and invite prompts",
    description = "Hides Gold subscription banners, feature discovery popups, settings upsells, and rewarded referral prompts. [Toggle in Settings: Restart]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_FEED_PRIVACY)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.HIDE_UPSELLS)

        queueBundleMutations(
            "Hide upgrade and invite prompts",
            HermesMutation.GuardWithRNFBConfig(
                functionName = "androidSubscribeGoldButtonEnabled",
                configKey = "android_subscribe_gold_button_enabled",
                stubReturnOpcode = HbcOpcodes.OP_LOAD_CONST_FALSE,
            ),
            HermesMutation.GuardWithRNFBConfig(
                functionName = "getFeatureDiscoveryPopupConfig",
                configKey = "android_subscribe_gold_button_enabled",
                stubReturnOpcode = HbcOpcodes.OP_LOAD_CONST_NULL,
                requiredStrings = listOf("feature_discovery_popup_config"),
            ),
            HermesMutation.GuardWithRNFBConfig(
                functionName = "settingsUpsellFeatures",
                configKey = "android_subscribe_gold_button_enabled",
                stubReturnOpcode = HbcOpcodes.OP_NEW_OBJECT,
                requiredStrings = listOf("android_upsell_features"),
            ),
            HermesMutation.GuardWithRNFBConfig(
                functionName = "rewardedReferralsConfig",
                configKey = "android_subscribe_gold_button_enabled",
                stubReturnOpcode = HbcOpcodes.OP_LOAD_CONST_NULL,
                requiredStrings = listOf("rewarded_referrals_popup_config"),
            ),
            HermesMutation.GuardWithRNFBConfig(
                functionName = "linkReferralsEnabled",
                configKey = "android_subscribe_gold_button_enabled",
                stubReturnOpcode = HbcOpcodes.OP_LOAD_CONST_FALSE,
                requiredStrings = listOf("rewardedReferralsConfig", "gold"),
            ),
            HermesMutation.GuardWithRNFBConfig(
                functionName = "isEligibleForRewardedReferralsPopup",
                configKey = "android_subscribe_gold_button_enabled",
                stubReturnOpcode = HbcOpcodes.OP_LOAD_CONST_FALSE,
                requiredStrings = listOf("linkReferralsEnabled", "isPaidGoldSubscriber"),
            ),
        )
    }
}
