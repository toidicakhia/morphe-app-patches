// patches/src/main/kotlin/me/toidicakhia/patches/locket/camera/MusicCaptionSpooferPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Now Playing Music Caption Spoofer & Custom Song Studio

package me.toidicakhia.patches.locket.camera

import org.w3c.dom.Element

import app.morphe.patcher.patch.resourcePatch

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.stringOption
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_CAMERA_MEDIA
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.PatchOptionId
import me.toidicakhia.patches.locket.shared.applyPatchDefaultInMainApplication
import me.toidicakhia.patches.locket.shared.ensureNotificationListenerService
import me.toidicakhia.patches.locket.shared.hermes.HermesMutation
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication
import me.toidicakhia.patches.locket.shared.queueBundleMutations

private const val LOCKET_MEDIA_LISTENER_SERVICE_NAME =
    "me.toidicakhia.extension.patchesui.LocketMediaListenerService"
private val ALLOWED_MUSIC_PROVIDERS = setOf("spotify", "apple_music", "youtube_music")

/**
 * Intercepts Locket's native "Now Playing" button (`t5` on `NowPlayingButton.onPress`) and
 * rendered music pill (`t4` on `MusicInfo.onPress`) inside `MusicCaptionOverlayWritePath`,
 * bridging live to `LocketOverlayFallback` / `LocketLiveMusicReader` so YouTube Music, Spotify,
 * Apple Music, SoundCloud, Zing MP3 & custom spoofed tracks inject natively without restart, and
 * extends `isValidMusicUrl` to trust HTTPS YouTube Music and SoundCloud links.
 */
@Suppress("unused")
internal val musicCaptionSpooferPatchManifestPatch = resourcePatch {
    compatibleWith(COMPATIBILITY_LOCKET)
    execute {
        document("AndroidManifest.xml").use { document ->
            val application = document.getElementsByTagName("application").item(0) as? Element
                ?: throw PatchException("AndroidManifest.xml does not contain an <application> element.")
            application.ensureNotificationListenerService(
                serviceName = LOCKET_MEDIA_LISTENER_SERVICE_NAME,
                label = "Locket Live Now Playing",
            )
        }
    }
}

val musicCaptionSpooferPatch = bytecodePatch(
    name = "Now Playing Music spoofer",
    description = "Auto-detects live Now Playing tracks from YouTube Music, Spotify, SoundCloud, Zing MP3 & more (with HD album art & 30s audio preview) plus instant custom song spoofing in Settings Studio. [Toggle in Settings: Live]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_CAMERA_MEDIA)

    dependsOn(musicCaptionSpooferPatchManifestPatch, 
        locketSpoofFirebaseCertPatch,
        locketSettingsMenuPatch,
        unlockOverlaysPatch,
        fixWeatherLocationOverlaysPatch,
    )

    val musicSpoofProvider by stringOption(
        key = "musicSpoofProvider",
        default = "spotify",
        values = mapOf(
            "Spotify (Default)" to "spotify",
            "Apple Music" to "apple_music",
            "YouTube Music" to "youtube_music",
        ),
        title = "Spoofed music platform",
        description = "Default streaming service badge shown in spoofed Now Playing music cards.",
        required = false,
    ) { value -> value in ALLOWED_MUSIC_PROVIDERS }

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.MUSIC_CAPTION_SPOOFER)

        val resolvedProvider = (musicSpoofProvider ?: "spotify")
            .takeIf { it in ALLOWED_MUSIC_PROVIDERS } ?: "spotify"
        applyPatchDefaultInMainApplication(PatchOptionId.MUSIC_SPOOF_PROVIDER, resolvedProvider)


        queueBundleMutations(
            "Now Playing Music spoofer",
            HermesMutation.SpoofMusicCaption(
                configKey = "musicCaptionData",
                payloadKey = "song_title",
            ),
        )
    }
}
