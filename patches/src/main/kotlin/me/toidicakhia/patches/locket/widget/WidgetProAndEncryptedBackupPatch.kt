// patches/src/main/kotlin/me/toidicakhia/patches/locket/widget/WidgetProAndEncryptedBackupPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / 1-Tap Widget Memory Shuffle, Quick Settings Blur Tile & AES-256-GCM .lp-backup Archive

package me.toidicakhia.patches.locket.widget

import org.w3c.dom.Element

import app.morphe.patcher.patch.resourcePatch

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_SYSTEM_TOOLS
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.LOCKET_WIDGET_ACTION_RECEIVER_NAME
import me.toidicakhia.patches.locket.shared.LOCKET_WIDGET_PRIVACY_TILE_SERVICE_NAME
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.PatchOptionId
import me.toidicakhia.patches.locket.shared.applyPatchDefaultInMainApplication
import me.toidicakhia.patches.locket.shared.ensureQuickSettingsTileService
import me.toidicakhia.patches.locket.shared.ensureReceiverWithAction
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication

/**
 * Registers `LocketWidgetActionReceiver` (1-tap Home Screen Widget memory shuffle) and
 * `LocketWidgetPrivacyTileService` (Quick Settings "Blur Widget" tile) in `AndroidManifest.xml`,
 * and unlocks AES-256-GCM + PBKDF2WithHmacSHA256 `.lp-backup` All-in-One archive backup/restore inside
 * `LocketBackupDialog` (bundling Settings JSON + custom `.cube` LUT + custom `.ttf/.otf` Font).
 */
@Suppress("unused")
internal val widgetProAndEncryptedBackupPatchManifestPatch = resourcePatch {
    compatibleWith(COMPATIBILITY_LOCKET)
    execute {
        document("AndroidManifest.xml").use { document ->
            val application = document.getElementsByTagName("application").item(0) as? Element
                ?: throw PatchException("AndroidManifest.xml does not contain an <application> element.")
            application.ensureReceiverWithAction(
                receiverName = LOCKET_WIDGET_ACTION_RECEIVER_NAME,
                actionName = "me.toidicakhia.extension.patchesui.WIDGET_SHUFFLE_MEMORY",
                exported = false,
            )
            application.ensureQuickSettingsTileService(
                serviceName = LOCKET_WIDGET_PRIVACY_TILE_SERVICE_NAME,
                label = "Locket Blur",
                iconRes = "@drawable/ic_locket_logomark",
            )
        }
    }
}

val widgetProAndEncryptedBackupPatch = bytecodePatch(
    name = "Widget Shuffle, Privacy Blur Tile & .lp-backup Backup",
    description = "Adds 1-tap Home Widget memory shuffle, a Quick Settings 'Blur Widget' privacy tile, and passphrase-encrypted AES-256-GCM .lp-backup All-in-One archive backup bundling Settings, custom LUTs & Fonts. [Toggle in Settings: Live]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_SYSTEM_TOOLS)

    dependsOn(widgetProAndEncryptedBackupPatchManifestPatch, locketSpoofFirebaseCertPatch, locketSettingsMenuPatch, vipWidgetStudioPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.WIDGET_PRO_ENCRYPTED_BACKUP)
        applyPatchDefaultInMainApplication(PatchOptionId.WIDGET_TAP_SHUFFLE, "false")
        applyPatchDefaultInMainApplication(PatchOptionId.WIDGET_PRIVACY_BLUR, "false")
        applyPatchDefaultInMainApplication(PatchOptionId.WIDGET_BLUR_STRENGTH, "70")

    }
}
