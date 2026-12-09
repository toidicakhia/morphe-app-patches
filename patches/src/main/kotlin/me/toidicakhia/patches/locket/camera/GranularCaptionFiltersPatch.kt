// patches/src/main/kotlin/me/toidicakhia/patches/locket/camera/GranularCaptionFiltersPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Granular Per-Category Caption Overlay Picker Filters

package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_CAMERA_MEDIA
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.PatchOptionId
import me.toidicakhia.patches.locket.shared.applyPatchDefaultInMainApplication
import me.toidicakhia.patches.locket.shared.hermes.HermesMutation
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication
import me.toidicakhia.patches.locket.shared.queueBundleMutations

/**
 * Lets users individually show or hide Music (Now Playing), Weather, Location, Star Review,
 * Clock Time, and Decorative/Holiday caption cards inside Locket's camera overlay picker, cleanly
 * decluttering the caption tray without disabling `Unlock all caption overlays`.
 */
@Suppress("unused")
val granularCaptionFiltersPatch = bytecodePatch(
    name = "Granular caption overlay filters",
    description = "Individually show or hide Music (Now Playing), Weather, Location, Star Review, Clock Time, and Decorative/Holiday caption cards in Locket's camera overlay drawer. [Toggle in Settings: Restart]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_CAMERA_MEDIA)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch, unlockOverlaysPatch)

    val showMusicCaption by booleanOption(
        key = "showMusicCaption",
        default = true,
        title = "Show Music (Now Playing) caption",
        description = "Includes the Now Playing Music caption card in the camera overlay drawer.",
        required = false,
    )

    val showWeatherCaption by booleanOption(
        key = "showWeatherCaption",
        default = true,
        title = "Show Weather caption",
        description = "Includes the live Weather condition & temperature card in the overlay drawer.",
        required = false,
    )

    val showLocationCaption by booleanOption(
        key = "showLocationCaption",
        default = true,
        title = "Show Location caption",
        description = "Includes the Location place-tag card in the overlay drawer.",
        required = false,
    )

    val showReviewCaption by booleanOption(
        key = "showReviewCaption",
        default = true,
        title = "Show Star Review caption",
        description = "Includes the 5-star Review rating card in the overlay drawer.",
        required = false,
    )

    val showTimeCaption by booleanOption(
        key = "showTimeCaption",
        default = true,
        title = "Show Clock Time caption",
        description = "Includes the live Clock Time stamp card in the overlay drawer.",
        required = false,
    )

    val showDecorativeCaptions by booleanOption(
        key = "showDecorativeCaptions",
        default = true,
        title = "Show Decorative & Holiday captions",
        description = "Includes Locket's Decorative / Seasonal cards (Party Time, Good morning, Goodnight, OOTD, Miss you).",
        required = false,
    )

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.GRANULAR_CAPTION_FILTERS)

        applyPatchDefaultInMainApplication(PatchOptionId.CAPTION_SHOW_MUSIC, (showMusicCaption ?: true).toString())
        applyPatchDefaultInMainApplication(PatchOptionId.CAPTION_SHOW_WEATHER, (showWeatherCaption ?: true).toString())
        applyPatchDefaultInMainApplication(
            PatchOptionId.CAPTION_SHOW_LOCATION,
            (showLocationCaption ?: true).toString(),
        )
        applyPatchDefaultInMainApplication(PatchOptionId.CAPTION_SHOW_REVIEW, (showReviewCaption ?: true).toString())
        applyPatchDefaultInMainApplication(PatchOptionId.CAPTION_SHOW_TIME, (showTimeCaption ?: true).toString())
        applyPatchDefaultInMainApplication(
            PatchOptionId.CAPTION_SHOW_DECORATIVE,
            (showDecorativeCaptions ?: true).toString(),
        )

        queueBundleMutations(
            "Granular caption overlay filters",
            HermesMutation.InjectVietnameseCaptionPresets(
                configKey = "overlay_items",
            ),
        )
    }
}
