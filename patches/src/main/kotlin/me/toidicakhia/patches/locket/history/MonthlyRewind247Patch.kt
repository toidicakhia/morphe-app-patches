// patches/src/main/kotlin/me/toidicakhia/patches/locket/history/MonthlyRewind247Patch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Unlock Monthly Rewind video recap 24/7

package me.toidicakhia.patches.locket.history

import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_FEED_PRIVACY
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.hermes.HermesMutation
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication
import me.toidicakhia.patches.locket.shared.queueBundleMutations

/**
 * Unlocks Locket's time-gated Monthly Rewind video recap 24/7/365 by feeding a schema-validated
 * dynamic monthly schedule into `androidWidgetRewindMonthlySchedule` (`RewindScheduleJsonCodec`)
 * whose active window spans the entire current calendar month with zero boundary overlap.
 */
@Suppress("unused")
val monthlyRewind247Patch = bytecodePatch(
    name = "Monthly Rewind 24/7",
    description = "Unlocks Locket's Monthly Rewind video recap generator and Journal banner every day of the month instead of only during the brief end-of-month window. [Toggle in Settings: Restart]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_FEED_PRIVACY)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.MONTHLY_REWIND_247)

        queueBundleMutations(
            "Monthly Rewind 24/7",
            HermesMutation.UnlockMonthlyRewind247(
                configKey = "widget_rewind_monthly_schedule",
            ),
        )
    }
}
