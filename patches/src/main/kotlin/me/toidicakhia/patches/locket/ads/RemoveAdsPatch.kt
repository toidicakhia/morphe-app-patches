// patches/src/main/kotlin/me/toidicakhia/patches/locket/ads/RemoveAdsPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Locket Widget Remove ads patch

package me.toidicakhia.patches.locket.ads
import me.toidicakhia.patches.locket.shared.method

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_FEED_PRIVACY
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.guardVoidEarly
import me.toidicakhia.patches.locket.shared.hermes.HbcOpcodes
import me.toidicakhia.patches.locket.shared.hermes.HermesMutation
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication
import me.toidicakhia.patches.locket.shared.queueBundleMutations

private val nimbusAdsInitializeFingerprint = Fingerprint(
    definingClass = "Lcom/locket/Locket/Ads/NimbusAdsModule;",
    name = "initialize",
    parameters = emptyList(),
    returnType = "V",
)

@Suppress("unused")
val removeAdsPatch = bytecodePatch(
    name = "Remove ads",
    description = "Disables history feed ads, ad reporting, client-side ad eligibility gates, and Nimbus ad SDK startup. [Toggle in Settings: Restart]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_FEED_PRIVACY)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.REMOVE_ADS)

        // Adaptation: kazexor also queued GuardWithRNFBConfig mutations for
        // android_history_ads_enabled here, but this repo's Disable History ads
        // patch already forces that config off, and its deterministic Hermes
        // rewrite leaves no valid Call2 site for the guard to patch. The
        // Nimbus SDK startup guard below remains this patch's own contribution.

        nimbusAdsInitializeFingerprint.method.guardVoidEarly(PatchFeatureId.REMOVE_ADS)
    }
}
