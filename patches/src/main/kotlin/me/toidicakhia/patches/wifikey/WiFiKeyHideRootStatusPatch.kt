package me.toidicakhia.patches.wifikey

import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.returnEarly
import me.toidicakhia.patches.shared.Constants.WIFIMASTER_COMPATIBILITY

@Suppress("unused")
val wifiKeyHideRootStatusPatch = bytecodePatch(
    name = "Hide root status",
    description = "Reports the device as not rooted, skipping su binary detection sent in analytics and server parameters.",
    default = true,
) {
    compatibleWith(WIFIMASTER_COMPATIBILITY)
    dependsOn(wifiKeySignatureCheckPatch)

    execute {
        WiFiKeyRootCheckFingerprint.matchSingle().method.returnEarly(false)
    }
}
