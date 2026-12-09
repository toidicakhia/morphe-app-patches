// patches/src/main/kotlin/me/toidicakhia/patches/locket/camera/VietnameseCaptionPresetsPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Vietnamese Gen Z Viral Caption Pack + custom gradient cards

package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.stringOption
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_CAMERA_MEDIA
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.hermes.HermesMutation
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication
import me.toidicakhia.patches.locket.shared.queueBundleMutations
import me.toidicakhia.patches.locket.shared.setPatchCustomPresetsInMainApplication

/**
 * Adds a dedicated `🇻🇳 Trend VN` section with 12 Vietnamese Gen Z gradient caption cards
 * (Slay quá trời, Cà phê chill, Trà sữa thôi, Đi ăn thui, Leo rank nè, Đêm khuya rồi, Đang trên
 * đường, Xinh xỉu lun, Đi ngủ thui, Cháy phố, Chill nhạc, Nhớ người ấy) plus optional custom
 * user-configured cards, seamlessly coexisting with `Extra caption presets` via `LocketPatchesRuntime`.
 */
@Suppress("unused")
val vietnameseCaptionPresetsPatch = bytecodePatch(
    name = "Vietnamese viral caption pack",
    description = "Adds 12 Vietnamese Gen Z gradient caption cards (🇻🇳 Trend VN) and optional custom gradient caption cards to Locket's caption picker alongside Extra caption presets. [Toggle in Settings: Restart]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_CAMERA_MEDIA)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    val customPresets by stringOption(
        key = "customPresets",
        default = "",
        title = "Custom gradient captions (optional)",
        description = "Semicolon-separated custom cards using 'emoji|Text|#fromHex|#toHex' (e.g. '🚀|Bay cao|#0F2027|#2C5364;🧋|Trà đào'). Leave blank for default Trend VN pack.",
        required = false,
    )

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.VIETNAMESE_CAPTION_PRESETS)

        val custom = customPresets?.trim().orEmpty()
        if (custom.isNotEmpty()) {
            setPatchCustomPresetsInMainApplication(custom)
        }

        queueBundleMutations(
            "Vietnamese viral caption pack",
            HermesMutation.InjectVietnameseCaptionPresets(
                configKey = "overlay_items",
            ),
        )
    }
}
