// patches/src/main/kotlin/me/toidicakhia/patches/locket/camera/OfflineCaptionMusicHistoryPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Offline caption & Now Playing music history LRU

package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_CAMERA_MEDIA
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication

@Suppress("unused")
val offlineCaptionMusicHistoryPatch = bytecodePatch(
    name = "Offline caption & music history",
    description = "Maintains a bounded on-device history of recently used captions and Now Playing song tags for instant offline reuse with zero cloud upload. [Toggle in Settings: Live]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_CAMERA_MEDIA)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.OFFLINE_CAPTION_MUSIC_HISTORY)
    }
}
