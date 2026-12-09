// patches/src/main/kotlin/me/toidicakhia/patches/locket/ui/CustomAppNamePatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Opt-in custom launcher app label for Locket

package me.toidicakhia.patches.locket.ui

import app.morphe.patcher.patch.resourcePatch

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.stringOption
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_GOLD_APPEARANCE
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication
import org.w3c.dom.Element

/**
 * Sets a custom launcher display name on `AndroidManifest.xml`'s `<application android:label>`
 * without altering the package name or breaking Firebase requests. Opt-in (`default = false`).
 */
private var pendingCustomAppName: String? = null

internal val customAppNameManifestPatch = resourcePatch {
    compatibleWith(COMPATIBILITY_LOCKET)

    finalize {
        val resolved = pendingCustomAppName
            ?: throw PatchException("Custom app name was not resolved by the bytecode patch.")
        document("AndroidManifest.xml").use { manifest ->
            val application = manifest.getElementsByTagName("application").item(0) as? Element
                ?: throw PatchException("AndroidManifest.xml has no <application> element.")
            application.setAttribute("android:label", resolved)
            // Also rewrite explicit android:label on launcher <activity> and <activity-alias> entries
            // so custom app icons / launchers never display the stock "Locket" label instead.
            for (tag in listOf("activity", "activity-alias")) {
                val nodes = application.getElementsByTagName(tag)
                for (i in 0 until nodes.length) {
                    val el = nodes.item(i) as? Element ?: continue
                    if (el.hasAttribute("android:label")) {
                        el.setAttribute("android:label", resolved)
                    }
                }
            }
        }
    }
}

@Suppress("unused")
val customAppNamePatch = bytecodePatch(
    name = "Custom app name",
    description = "Changes Locket's home-screen launcher name (for example 'Locket Patches' or 'Locket Gold') without changing the package ID. [Patch-time opt-in]",
    default = false,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_GOLD_APPEARANCE)

    dependsOn(customAppNameManifestPatch, locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    val appName by stringOption(
        key = "appName",
        default = "Locket Patches",
        title = "Launcher app name",
        description = "Custom display name shown under the Locket icon on your home screen.",
        required = true,
    ) { value -> !value.isNullOrBlank() && value.trim().length <= 40 }

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.CUSTOM_APP_NAME)

        val resolved = appName?.trim()
            ?.takeIf { it.isNotEmpty() && it.length <= 40 }
            ?: throw PatchException("App name must be between 1 and 40 characters.")

        pendingCustomAppName = resolved
    }
}
