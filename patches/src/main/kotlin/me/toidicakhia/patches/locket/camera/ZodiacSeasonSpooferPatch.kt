// patches/src/main/kotlin/me/toidicakhia/patches/locket/camera/ZodiacSeasonSpooferPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / 12-Zodiac Year-Round Star Sign Caption Spoofer

package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.stringOption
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

private val ALLOWED_ZODIAC_SIGNS = setOf(
    "auto",
    "aries",
    "taurus",
    "gemini",
    "cancer",
    "leo",
    "virgo",
    "libra",
    "scorpio",
    "sagittarius",
    "capricorn",
    "aquarius",
    "pisces",
)

/**
 * Overrides `getStarSignSeason()`'s computed `month * 100 + day` value via a compact Hermes
 * trampoline so users can display any of the 12 native Locket Star Sign caption cards all year.
 */
@Suppress("unused")
val zodiacSeasonSpooferPatch = bytecodePatch(
    name = "12-Zodiac Star Sign spoofer",
    description = "Lets you switch Locket's native Star Sign caption card to any of the 12 Zodiac signs all year round (instead of being locked to the current calendar month). [Toggle in Settings: Restart]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_CAMERA_MEDIA)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch, pollStreakZodiacCaptionsPatch)

    val zodiacOverrideSign by stringOption(
        key = "zodiacOverrideSign",
        default = "auto",
        values = mapOf(
            "Auto (Current Season)" to "auto",
            "Aries ♈" to "aries",
            "Taurus ♉" to "taurus",
            "Gemini ♊" to "gemini",
            "Cancer ♋" to "cancer",
            "Leo ♌" to "leo",
            "Virgo ♍" to "virgo",
            "Libra ♎" to "libra",
            "Scorpio ♏" to "scorpio",
            "Sagittarius ♐" to "sagittarius",
            "Capricorn ♑" to "capricorn",
            "Aquarius ♒" to "aquarius",
            "Pisces ♓" to "pisces",
        ),
        title = "Default Zodiac Star Sign",
        description = "Choose any of the 12 Zodiac signs (or Auto for today's date).",
        required = false,
    ) { value -> value in ALLOWED_ZODIAC_SIGNS }

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.ZODIAC_SEASON_SPOOFER)

        val resolvedSign = (zodiacOverrideSign ?: "auto")
            .takeIf { it in ALLOWED_ZODIAC_SIGNS } ?: "auto"
        applyPatchDefaultInMainApplication(PatchOptionId.ZODIAC_OVERRIDE_SIGN, resolvedSign)

        queueBundleMutations(
            "12-Zodiac Star Sign spoofer",
            HermesMutation.SpoofStarSignSeason(
                configKey = "star_sign",
                valueKey = "star_sign_caption_image_url",
            ),
        )
    }
}
