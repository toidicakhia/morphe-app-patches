// patches/src/main/kotlin/me/toidicakhia/patches/locket/camera/MechanicalShutterSoundPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Procedural Mechanical Film Camera Shutter Sounds

package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.patch.intOption
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.stringOption
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_CAMERA_MEDIA
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.PatchOptionId
import me.toidicakhia.patches.locket.shared.applyPatchDefaultInMainApplication
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication

private val ALLOWED_SHUTTER_PROFILES = setOf("leica_m6", "nikon_f3", "polaroid_sx70", "off")

/**
 * Plays zero-asset procedural 44.1 kHz mechanical film shutter acoustics (Leica M6 cloth curtain,
 * Nikon F3 titanium mirror-slap, Polaroid SX-70 snap + motor whirr) on camera capture. Defaults OFF
 * in Settings and automatically yields when Force-Silent Shutter is enabled.
 */
@Suppress("unused")
val mechanicalShutterSoundPatch = bytecodePatch(
    name = "Mechanical camera shutter sounds",
    description = "Synthesizes realistic 44.1 kHz analog film shutter clicks (Leica M6, Nikon F3, Polaroid SX-70) with live Settings preview; honors Force-Silent Shutter & defaults OFF. [Toggle in Settings: Live]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_CAMERA_MEDIA)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch, liveCameraFiltersPatch)

    val shutterSoundProfile by stringOption(
        key = "shutterSoundProfile",
        default = "leica_m6",
        values = mapOf(
            "Leica M6 (Cloth Focal-Plane)" to "leica_m6",
            "Nikon F3 (Titanium SLR Slap)" to "nikon_f3",
            "Polaroid SX-70 (Snap + Motor Whirr)" to "polaroid_sx70",
            "Muted (Off)" to "off",
        ),
        title = "Mechanical shutter profile",
        description = "Film camera body acoustic model synthesized on capture.",
        required = false,
    ) { value -> value in ALLOWED_SHUTTER_PROFILES }

    val shutterSoundVolumePct by intOption(
        key = "shutterSoundVolumePct",
        default = 75,
        title = "Shutter sound volume (%)",
        description = "Playback volume for procedural shutter acoustics (10–100%).",
        required = false,
    ) { value -> value != null && value in 10..100 }

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.MECHANICAL_SHUTTER_SOUND)

        val resolvedProfile = (shutterSoundProfile ?: "leica_m6")
            .takeIf { it in ALLOWED_SHUTTER_PROFILES } ?: "leica_m6"
        val resolvedVol = (shutterSoundVolumePct ?: 75).coerceIn(10, 100)
        applyPatchDefaultInMainApplication(PatchOptionId.SHUTTER_SOUND_PROFILE, resolvedProfile)
        applyPatchDefaultInMainApplication(PatchOptionId.SHUTTER_SOUND_VOLUME_PCT, resolvedVol.toString())
    }
}
