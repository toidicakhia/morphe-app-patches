// patches/src/main/kotlin/me/toidicakhia/patches/locket/camera/PollStreakZodiacCaptionsPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Unlock hidden native Poll, Live Streak & Zodiac Star Sign captions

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
 * Surfaces Locket's hidden native `LocalCaptionType` cards — Interactive 2-emoji Poll creator
 * (`poll`), Live Flame Streak pill (`streak`), and Zodiac Star Sign card (`star_sign`) — inside
 * Locket's camera caption overlay drawer via the unified `overlayItems()` dynamic JSON bridge.
 */
@Suppress("unused")
val pollStreakZodiacCaptionsPatch = bytecodePatch(
    name = "Interactive Poll, Streak & Zodiac captions",
    description = "Unlocks Locket's hidden native 2-emoji interactive Poll creator, Live Flame Streak pill, and Zodiac Star Sign caption cards inside the camera overlay drawer. [Toggle in Settings: Restart]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_CAMERA_MEDIA)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch, unlockOverlaysPatch)

    val includePollCaption by booleanOption(
        key = "includePollCaption",
        default = true,
        title = "Unlock Interactive Poll caption",
        description = "Adds Locket's native 2-emoji interactive voting Poll creator to the caption overlay drawer.",
        required = false,
    )

    val includeStreakCaption by booleanOption(
        key = "includeStreakCaption",
        default = true,
        title = "Unlock Live Streak Flame caption",
        description = "Adds Locket's native live flame streak badge to the caption overlay drawer.",
        required = false,
    )

    val includeStarSignCaption by booleanOption(
        key = "includeStarSignCaption",
        default = true,
        title = "Unlock Zodiac Star Sign caption",
        description = "Adds Locket's seasonal Zodiac star-sign overlay card to the caption overlay drawer.",
        required = false,
    )

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.POLL_STREAK_ZODIAC_CAPTIONS)

        applyPatchDefaultInMainApplication(
            PatchOptionId.CAPTION_INCLUDE_POLL,
            (includePollCaption ?: true).toString(),
        )
        applyPatchDefaultInMainApplication(
            PatchOptionId.CAPTION_INCLUDE_STREAK,
            (includeStreakCaption ?: true).toString(),
        )
        applyPatchDefaultInMainApplication(
            PatchOptionId.CAPTION_INCLUDE_STAR_SIGN,
            (includeStarSignCaption ?: true).toString(),
        )

        queueBundleMutations(
            "Interactive Poll, Streak & Zodiac captions",
            HermesMutation.InjectVietnameseCaptionPresets(
                configKey = "overlay_items",
            ),
        )
    }
}
