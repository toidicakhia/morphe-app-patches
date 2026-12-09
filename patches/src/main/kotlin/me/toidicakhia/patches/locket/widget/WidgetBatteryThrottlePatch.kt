// patches/src/main/kotlin/me/toidicakhia/patches/locket/widget/WidgetBatteryThrottlePatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Battery-aware home-screen widget refresh throttle

package me.toidicakhia.patches.locket.widget

import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_SYSTEM_TOOLS
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication

@Suppress("unused")
val widgetBatteryThrottlePatch = bytecodePatch(
    name = "Battery-aware widget refresh throttle",
    description = "Automatically relaxes home-screen widget background polling to 60 minutes when Android Battery Saver is active or battery drops to <=15%, without mutating your saved refresh interval. [Toggle in Settings: Live]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_SYSTEM_TOOLS)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch, widgetControlPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.WIDGET_BATTERY_THROTTLE)
    }
}
