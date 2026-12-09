// patches/src/main/kotlin/me/toidicakhia/patches/locket/camera/QuickCaptionTemplatesPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Curated Bilingual Caption Templates, Kaomojis & Custom Snippets Studio

package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_CAMERA_MEDIA
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication

/**
 * Unlocks the Caption Templates & Snippets Studio inside Locket Patches settings, featuring 35+
 * curated Vietnamese/English caption templates, kaomojis, and unlimited custom user snippets with
 * 1-tap clipboard copy.
 */
@Suppress("unused")
val quickCaptionTemplatesPatch = bytecodePatch(
    name = "Quick caption templates & snippets studio",
    description = "Adds a curated bilingual caption templates, aesthetic kaomojis, and custom saved snippets studio with 1-tap clipboard copy inside Locket settings. [Toggle in Settings: Live]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_CAMERA_MEDIA)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.CAPTION_TEMPLATES_STUDIO)
    }
}
