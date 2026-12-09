// patches/src/main/kotlin/me/toidicakhia/patches/locket/ui/DefaultStartTabPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Locket Widget configurable default start tab patch

package me.toidicakhia.patches.locket.ui

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.stringOption
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_GOLD_APPEARANCE
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.PatchOptionId
import me.toidicakhia.patches.locket.shared.applyPatchDefaultInMainApplication
import me.toidicakhia.patches.locket.shared.hermes.HermesMutation
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication
import me.toidicakhia.patches.locket.shared.queueBundleMutations

internal val VALID_START_TABS = setOf("camera", "history", "chat")

/**
 * Attachment:
 * - DEX (`locketSettingsMenuPatch` `MainActivity.onCreate`): records plain cold launcher starts
 *   and publishes `coldStart` via `LocketPatchesRuntime`.
 * - HBC (`HomeTabs` `fn#49659` Navigator props + `Home` mount `useEffect` `fn#52261`): opens
 *   directly into `ConversationStack` (Chat) or invokes `scrollToHistory()` (History) once on a
 *   plain cold launcher start without hijacking widget taps, notifications, or deep links.
 * Constraint: Restart to apply target tab changes (read once on cold start).
 */
@Suppress("unused")
val defaultStartTabPatch = bytecodePatch(
    name = "Default start tab",
    description = "Lets you choose whether a plain launcher cold start opens Camera, History, or Chat without affecting widget taps, notifications, or deep links. [Toggle in Settings: Restart]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_GOLD_APPEARANCE)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    val defaultTab by stringOption(
        key = "defaultTab",
        default = "camera",
        values = mapOf(
            "Camera (Stock)" to "camera",
            "History feed" to "history",
            "Chat" to "chat",
        ),
        title = "Default start tab",
        description = "Initial tab opened on a plain launcher cold start (can also be changed anytime in Locket Patches settings).",
        required = true,
    ) { value -> value in VALID_START_TABS }

    execute {
        val resolvedTab = defaultTab ?: "camera"
        if (resolvedTab !in VALID_START_TABS) {
            throw PatchException("defaultTab must be one of $VALID_START_TABS (got '$resolvedTab').")
        }

        markFeatureAppliedInMainApplication(PatchFeatureId.DEFAULT_START_TAB)
        applyPatchDefaultInMainApplication(PatchOptionId.DEFAULT_START_TAB_TARGET, resolvedTab)

        queueBundleMutations(
            "Default start tab",
            HermesMutation.DefaultStartTab(
                configKey = "initialRoute",
                coldStartKey = "coldStart",
                targetValueKey = "initialPage",
            ),
        )
    }
}
