package me.toidicakhia.patches.httpmock

import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.shared.Constants.HTTPMOCK_COMPATIBILITY

@Suppress("unused")
val disableAdsPatch = bytecodePatch(
    name = "Disable ads",
    description = "Blocks banner, interstitial and rewarded ads and stops ad requests.",
    default = true,
) {
    compatibleWith(HTTPMOCK_COMPATIBILITY)
    dependsOn(bypassPairIpPatch)
    dependsOn(httpMockPayloadWorkspacePatch)

    execute {
        HttpMockPayloadWorkspace.enableDisableAds()
    }
}
