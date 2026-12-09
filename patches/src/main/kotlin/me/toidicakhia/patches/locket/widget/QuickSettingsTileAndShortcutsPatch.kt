// patches/src/main/kotlin/me/toidicakhia/patches/locket/widget/QuickSettingsTileAndShortcutsPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Non-root Android Quick Settings 'Locket Snap' Tile & 4 Dynamic Launcher Shortcuts

package me.toidicakhia.patches.locket.widget

import org.w3c.dom.Element

import app.morphe.patcher.patch.resourcePatch

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_SYSTEM_TOOLS
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.LOCKET_QUICK_SNAP_TILE_SERVICE_NAME
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.ensureQuickSettingsTileService
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication

/**
 * Registers a 100% non-root Android Quick Settings `TileService` (`Locket Snap`) in
 * `AndroidManifest.xml` using Locket's monochrome vector `@drawable/ic_locket_logomark`, and
 * unlocks 4 dynamic Android launcher app-icon shortcuts (Quick Camera, History, Chat, Locket Patches)
 * with direct deep-link tab routing.
 */
@Suppress("unused")
internal val quickSettingsTileAndShortcutsPatchManifestPatch = resourcePatch {
    compatibleWith(COMPATIBILITY_LOCKET)
    execute {
        document("AndroidManifest.xml").use { document ->
            val application = document.getElementsByTagName("application").item(0) as? Element
                ?: throw PatchException("AndroidManifest.xml does not contain an <application> element.")
            application.ensureQuickSettingsTileService(
                serviceName = LOCKET_QUICK_SNAP_TILE_SERVICE_NAME,
                label = "Locket Snap",
                iconRes = "@drawable/ic_locket_logomark",
            )
        }
    }
}

val quickSettingsTileAndShortcutsPatch = bytecodePatch(
    name = "Quick Settings tile & launcher shortcuts",
    description = "Registers a non-root Android Quick Settings 'Locket Snap' tile in the status shade and 4 app-icon long-press shortcuts (Quick Camera, History, Chat, Locket Settings). [Toggle in Settings: Live]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_SYSTEM_TOOLS)

    dependsOn(quickSettingsTileAndShortcutsPatchManifestPatch, locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.QUICK_TILE_SHORTCUTS)

    }
}
