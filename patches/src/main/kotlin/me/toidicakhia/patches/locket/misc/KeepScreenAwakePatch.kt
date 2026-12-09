// patches/src/main/kotlin/me/toidicakhia/patches/locket/misc/KeepScreenAwakePatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Live toggle to keep screen awake while Locket is open

package me.toidicakhia.patches.locket.misc

import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_SYSTEM_TOOLS
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication

/**
 * Applies `WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON` on `MainActivity` whenever enabled in
 * Locket Patches settings so the screen never dims during framing, self-timer countdowns, or chats.
 */
@Suppress("unused")
val keepScreenAwakePatch = bytecodePatch(
    name = "Keep screen awake",
    description = "Prevents the screen from dimming or sleeping while Locket is open (ideal for framing shots, self-timers, or reading History). [Toggle in Settings: Live, default OFF]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_SYSTEM_TOOLS)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.KEEP_SCREEN_AWAKE)
    }
}
