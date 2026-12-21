package me.toidicakhia.patches.ezviz

import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.returnEarly
import me.toidicakhia.patches.shared.Constants.EZVIZ_COMPATIBILITY
import me.toidicakhia.patches.shared.Constants.EZVIZ_XAPK_COMPATIBILITY

@Suppress("unused")
val ezvizHideMallTabPatch = bytecodePatch(
    name = "Hide Mall tab",
    description = "Hides the Mall tab from the bottom navigation bar.",
    default = true,
) {
    compatibleWith(EZVIZ_COMPATIBILITY, EZVIZ_XAPK_COMPATIBILITY)

    execute {
        EzvizMallShopTabFingerprint.match().method.returnEarly(false)
        EzvizShowMallTabFingerprint.match().method.returnEarly()
    }
}
