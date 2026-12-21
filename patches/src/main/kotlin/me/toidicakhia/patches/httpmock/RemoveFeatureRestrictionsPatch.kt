package me.toidicakhia.patches.httpmock

import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.shared.Constants.HTTPMOCK_COMPATIBILITY

@Suppress("unused")
val removeFeatureRestrictionsPatch = bytecodePatch(
    name = "Remove feature restrictions",
    description = "Unlocks pro-only features such as request forwarding, cURL copy, bulk domain rules and decrypt tools.",
    default = true,
) {
    compatibleWith(HTTPMOCK_COMPATIBILITY)
    dependsOn(bypassPairIpPatch)
    dependsOn(httpMockPayloadWorkspacePatch)

    execute {
        HttpMockPayloadWorkspace.enableProFeatures()
    }
}
