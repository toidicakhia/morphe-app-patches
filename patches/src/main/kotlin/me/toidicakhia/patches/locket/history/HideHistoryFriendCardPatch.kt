// patches/src/main/kotlin/me/toidicakhia/patches/locket/history/HideHistoryFriendCardPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Hide History friend-suggestion cards & nagging tooltips

package me.toidicakhia.patches.locket.history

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
 * Hides "Add Friends" suggestion cards injected into the History feed and marks QR discovery and
 * add-by-username tips as already dismissed for a clean, distraction-free History stream.
 */
@Suppress("unused")
val hideHistoryFriendCardPatch = bytecodePatch(
    name = "Hide History friend suggestions",
    description = "Removes injected friend-suggestion cards from the History feed and dismisses nagging QR & username discovery tooltips. [Toggle in Settings: Restart]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_FEED_PRIVACY)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.HIDE_HISTORY_FRIEND_CARD)

        queueBundleMutations(
            "Hide History friend suggestions",
            HermesMutation.GuardWithRNFBConfig(
                functionName = "androidHistoryFriendCardEnabled",
                configKey = "android_history_friend_card_enabled",
                stubReturnOpcode = HbcOpcodes.OP_LOAD_CONST_FALSE,
            ),
            HermesMutation.GuardWithRNFBConfig(
                functionName = "androidUsernameTipEnabled",
                configKey = "android_history_friend_card_enabled",
                stubReturnOpcode = HbcOpcodes.OP_LOAD_CONST_FALSE,
            ),
            HermesMutation.GuardWithRNFBConfig(
                functionName = "getDismissedHomeQrCodeDiscoveryTooltip",
                configKey = "android_history_friend_card_enabled",
                stubReturnOpcode = HbcOpcodes.OP_LOAD_CONST_TRUE,
            ),
            HermesMutation.GuardWithRNFBConfig(
                functionName = "getDismissedProfileQrCodeDiscoveryTooltip",
                configKey = "android_history_friend_card_enabled",
                stubReturnOpcode = HbcOpcodes.OP_LOAD_CONST_TRUE,
            ),
            HermesMutation.GuardWithRNFBConfig(
                functionName = "getDismissedAddByUsernameTip",
                configKey = "android_history_friend_card_enabled",
                stubReturnOpcode = HbcOpcodes.OP_LOAD_CONST_TRUE,
            ),
        )
    }
}
