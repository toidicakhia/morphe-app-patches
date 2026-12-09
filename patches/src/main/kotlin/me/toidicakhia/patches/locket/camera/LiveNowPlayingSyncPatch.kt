// patches/src/main/kotlin/me/toidicakhia/patches/locket/camera/LiveNowPlayingSyncPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Real-Time YouTube Music, ReVanced, Spotify & SoundCloud Now-Playing Sync

package me.toidicakhia.patches.locket.camera

import org.w3c.dom.Element

import app.morphe.patcher.patch.resourcePatch

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_CAMERA_MEDIA
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.LOCKET_NOW_PLAYING_LISTENER_SERVICE_NAME
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.PatchOptionId
import me.toidicakhia.patches.locket.shared.applyPatchDefaultInMainApplication
import me.toidicakhia.patches.locket.shared.ensureNotificationListenerService
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication

/**
 * Registers the standard Non-Root `LocketNowPlayingListenerService` (`NotificationListenerService` +
 * `MediaSessionManager.getActiveSessions`) in `AndroidManifest.xml` and wires live `CommandChannel`
 * `"song_title"` updates into Locket's native "Now Playing" decoration button (<1 ms response, zero
 * restart) for YouTube Music, ReVanced/RVX YT Music, Spotify, SoundCloud, Apple Music & Zing MP3
 * (resolves GitHub Issue #12).
 */
@Suppress("unused")
internal val liveNowPlayingSyncPatchManifestPatch = resourcePatch {
    compatibleWith(COMPATIBILITY_LOCKET)
    execute {
        document("AndroidManifest.xml").use { document ->
            val application = document.getElementsByTagName("application").item(0) as? Element
                ?: throw PatchException("AndroidManifest.xml does not contain an <application> element.")
            application.ensureNotificationListenerService(
                serviceName = LOCKET_NOW_PLAYING_LISTENER_SERVICE_NAME,
                label = "Locket Now Playing Sync",
            )
        }
    }
}

val liveNowPlayingSyncPatch = bytecodePatch(
    name = "Live Now-Playing Auto-Sync (YT Music / Spotify)",
    description = "Automatically reads real playing songs from YouTube Music, ReVanced YT Music, Spotify, SoundCloud & Zing MP3 via non-root MediaSession/Broadcasts and populates Locket's Now Playing decoration live (<1 ms). [Toggle in Settings: Live]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_CAMERA_MEDIA)

    dependsOn(liveNowPlayingSyncPatchManifestPatch, locketSpoofFirebaseCertPatch, locketSettingsMenuPatch, musicCaptionSpooferPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.LIVE_NOW_PLAYING_SYNC)
        applyPatchDefaultInMainApplication(PatchOptionId.NOW_PLAYING_AUTO_SYNC, "true")
        applyPatchDefaultInMainApplication(PatchOptionId.NOW_PLAYING_SYNC_BADGE, "true")

    }
}
