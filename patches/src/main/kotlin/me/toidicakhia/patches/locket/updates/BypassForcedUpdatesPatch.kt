// patches/src/main/kotlin/me/toidicakhia/patches/locket/updates/BypassForcedUpdatesPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Locket Widget Bypass forced updates patch

package me.toidicakhia.patches.locket.updates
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

private val appUpdateStartUpdateFingerprint = Fingerprint(
    definingClass = "Lcom/locket/Locket/AppUpdateModule;",
    name = "startUpdate",
    parameters = listOf("I"),
    returnType = "V",
)

@Suppress("unused")
val bypassForcedUpdatesPatch = bytecodePatch(
    name = "Bypass forced updates",
    description = "Prevents forced update dialogs, Google Play in-app update flows, and automatic review prompts. [Toggle in Settings: Live (native Play update flow)]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_FEED_PRIVACY)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.BYPASS_UPDATES)

        queueBundleMutations(
            "Bypass forced updates",
            HermesMutation.GeneratorEarlyReturn(
                functionName = "?anon_0_",
                requiredStrings = listOf(
                    "forceUpgradeVersionPattern",
                    "recommendUpgradeVersionPattern",
                ),
                returnOpcode = HbcOpcodes.OP_LOAD_CONST_UNDEFINED,
            ),
            HermesMutation.GeneratorEarlyReturn(
                functionName = "?anon_0_",
                requiredStrings = listOf(
                    "currentUser",
                    "getNumSentLockets",
                ),
                returnOpcode = HbcOpcodes.OP_LOAD_CONST_FALSE,
            ),
            HermesMutation.GeneratorEarlyReturn(
                functionName = "?anon_0_",
                requiredStrings = listOf(
                    "logPromptedForStoreReview",
                    "requestReview",
                ),
                returnOpcode = HbcOpcodes.OP_LOAD_CONST_UNDEFINED,
            ),
        )

        appUpdateStartUpdateFingerprint.method.guardVoidEarly(PatchFeatureId.BYPASS_UPDATES)
    }
}
