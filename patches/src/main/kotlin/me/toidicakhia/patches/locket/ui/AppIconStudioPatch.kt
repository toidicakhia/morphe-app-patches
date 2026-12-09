// patches/src/main/kotlin/me/toidicakhia/patches/locket/ui/AppIconStudioPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / 35-Icon App Icon Studio & anti-reset lock

package me.toidicakhia.patches.locket.ui
import me.toidicakhia.patches.locket.shared.method

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_GOLD_APPEARANCE
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.LOCKET_APP_ICON_MANAGER_CLASS
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.localRegisterCount
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication

private val changeIconFingerprint = Fingerprint(
    definingClass = "Lcom/locket/Locket/Modules/ChangeIconModule;",
    name = "changeIcon",
    parameters = listOf("Ljava/lang/String;"),
    returnType = "Ljava/lang/String;",
)

/**
 * Attachment: `com.locket.Locket.Modules.ChangeIconModule.changeIcon(String)String`.
 * Mechanism: Exposes all 35 built-in `MainActivity*` launcher icon aliases inside Locket Patches'
 * visual `LocketAppIconDialog` and prevents Locket's JS `ChangeAppIconSheet` from silently
 * resetting a user-locked custom icon back to `"Default"` on startup.
 */
@Suppress("unused")
val appIconStudioPatch = bytecodePatch(
    name = "App icon studio (35 icons)",
    description = "Adds a visual 35-icon launcher picker (Gold, 3D Pastel, Neon, Waves, Flowers, Gems & Year of the Horse) inside Settings and prevents automatic icon resets. [Toggle in Settings: Live]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_GOLD_APPEARANCE)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.APP_ICON_STUDIO)

        val method = changeIconFingerprint.method
        if (method.localRegisterCount() < 1) {
            throw PatchException("ChangeIconModule.changeIcon needs >= 1 local register for anti-reset guard.")
        }
        method.addInstructionsWithLabels(
            0,
            """
                invoke-static {p1}, $LOCKET_APP_ICON_MANAGER_CLASS->shouldBlockStockReset(Ljava/lang/String;)Z
                move-result v0
                if-eqz v0, :cond_allow_change_icon
                return-object p1
                :cond_allow_change_icon
            """.trimIndent(),
        )
    }
}
