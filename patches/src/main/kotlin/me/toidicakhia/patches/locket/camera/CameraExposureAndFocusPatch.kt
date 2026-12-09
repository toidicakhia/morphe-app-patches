// patches/src/main/kotlin/me/toidicakhia/patches/locket/camera/CameraExposureAndFocusPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Hardware EV Exposure Bias, Tap-to-Focus Reticle & Dual-Lens Filters

package me.toidicakhia.patches.locket.camera
import me.toidicakhia.patches.locket.shared.classDef

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.opcode
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.intOption
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.stringOption
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_CAMERA_MEDIA
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.LOCKET_CAMERA_PRO_CONTROLLER_CLASS
import me.toidicakhia.patches.locket.shared.MAIN_ACTIVITY_CLASS
import me.toidicakhia.patches.locket.shared.PREVIEW_VIEW_MANAGER_CLASS
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.PatchOptionId
import me.toidicakhia.patches.locket.shared.applyPatchDefaultInMainApplication
import me.toidicakhia.patches.locket.shared.ensureMainActivityTouchHooked
import me.toidicakhia.patches.locket.shared.ensurePreviewGridDrawableHooked
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication
import com.android.tools.smali.dexlib2.Opcode

private val ALLOWED_FRONT_FILTERS = setOf(
    "same", "none", "ios_vivid", "fuji_classic", "golden_hour", "cool_tokyo",
    "bw_noir", "pastel_dream", "kodak_90s", "moody_night", "peach_glow",
    "cpm35", "d_classic", "grd_r", "soft_pink", "cine_teal", "disposable",
)

private val nitroCameraControllerSetZoomFingerprint = Fingerprint(
    name = "setZoom",
    parameters = listOf("D"),
    returnType = "Lcom/margelo/nitro/core/Promise;",
    filters = listOf(opcode(Opcode.NEW_INSTANCE)),
)

/**
 * Attachment: Concrete VisionCamera Nitro `HybridCameraControllerSpec` (`<init>` & `focusTo`) +
 * idempotent `LocketGridDrawable` viewfinder overlay attachment.
 * Mechanism:
 * 1. Captures a weak reference to the active Nitro camera controller on creation, detects
 *    `CameraPosition.FRONT` vs `BACK` to auto-switch dual-lens filter presets, and applies
 *    hardware exposure compensation (`setExposureBias(double)` clamped to sensor range).
 * 2. Intercepts `focusTo(HybridMeteringPointSpec, FocusOptions)` to draw an animated iOS-gold
 *    Tap-to-Focus reticle right where the user tapped on the viewfinder.
 * 3. Adds a live EV quick-cycle button inside the camera viewfinder drawer.
 */
@Suppress("unused")
val cameraExposureAndFocusPatch = bytecodePatch(
    name = "Pro exposure (EV), focus ring & dual-lens filters",
    description = "Adds live hardware EV exposure compensation (-2.0..+2.0 EV), a viewfinder EV button, an animated golden Tap-to-Focus reticle, and separate Front vs Back camera filter presets. [Toggle in Settings: Live]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_CAMERA_MEDIA)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    val defaultExposureEvTenths by intOption(
        key = "defaultExposureEvTenths",
        default = 0,
        title = "Default exposure bias (0.1 EV steps)",
        description = "Hardware EV exposure compensation in tenths (-20 = -2.0 EV .. 0 = Auto .. +20 = +2.0 EV).",
        required = false,
    ) { value -> value != null && value in -20..20 }

    val showExposureButton by booleanOption(
        key = "showExposureButton",
        default = true,
        title = "Show viewfinder EV exposure button",
        description = "Displays an EV exposure cycle button inside the camera viewfinder drawer.",
        required = false,
    )

    val showFocusRingHud by booleanOption(
        key = "showFocusRingHud",
        default = true,
        title = "Show golden Tap-to-Focus reticle",
        description = "Draws an animated iOS-style golden focus square when tapping the viewfinder.",
        required = false,
    )

    val frontCameraFilterPreset by stringOption(
        key = "frontCameraFilterPreset",
        default = "same",
        values = mapOf(
            "Same as active filter (Default)" to "same",
            "Original (Off on selfie)" to "none",
            "Peach Glow" to "peach_glow",
            "Soft Pink" to "soft_pink",
            "iOS Vivid" to "ios_vivid",
            "Pastel Dream" to "pastel_dream",
            "CPM35 Film" to "cpm35",
            "D Classic" to "d_classic",
        ),
        title = "Front (selfie) camera filter preset",
        description = "Optional dedicated filter applied automatically when switching to the front camera.",
        required = false,
    ) { value -> value in ALLOWED_FRONT_FILTERS }

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.CAMERA_EXPOSURE_FOCUS)

        val resolvedEv = (defaultExposureEvTenths ?: 0).coerceIn(-20, 20)
        val resolvedFront = (frontCameraFilterPreset ?: "same").takeIf { it in ALLOWED_FRONT_FILTERS } ?: "same"
        applyPatchDefaultInMainApplication(PatchOptionId.CAMERA_EXPOSURE_EV_TENTHS, resolvedEv.toString())
        applyPatchDefaultInMainApplication(PatchOptionId.EXPOSURE_QUICK_TOGGLE, (showExposureButton ?: true).toString())
        applyPatchDefaultInMainApplication(PatchOptionId.FOCUS_RING_HUD, (showFocusRingHud ?: true).toString())
        applyPatchDefaultInMainApplication(PatchOptionId.FRONT_CAMERA_FILTER_PRESET, resolvedFront)

        // 1. Dynamically hook concrete Nitro HybridCameraControllerSpec <init> & focusTo.
        val controllerClassType = nitroCameraControllerSetZoomFingerprint.classDef.type
        val controllerClass = mutableClassDefBy(controllerClassType)

        val ctor = controllerClass.methods.firstOrNull { it.name == "<init>" }
            ?: throw PatchException("Could not locate <init> on $controllerClassType.")
        val hookedCtor = me.toidicakhia.patches.shared.insertSafeReturnVoidHook(
            ctor,
            "invoke-static {p0}, $LOCKET_CAMERA_PRO_CONTROLLER_CLASS->onControllerCreated(Ljava/lang/Object;)V",
            "LocketCamera/ControllerCtor",
            0,
        )
        if (hookedCtor == 0) {
            throw PatchException("Expected return-void in $controllerClassType.<init>.")
        }

        val focusMethod = controllerClass.methods.firstOrNull { m ->
            m.name == "focusTo" && m.parameterTypes.size == 2
        } ?: throw PatchException("Could not locate focusTo(*, *) on $controllerClassType.")
        focusMethod.addInstructions(
            0,
            "invoke-static {p0, p1}, $LOCKET_CAMERA_PRO_CONTROLLER_CLASS->onFocusTriggered(Ljava/lang/Object;Ljava/lang/Object;)V",
        )

        // 2. Ensure LocketGridDrawable + MainActivity touch dispatch are attached (idempotent).
        ensurePreviewGridDrawableHooked(mutableClassDefBy(PREVIEW_VIEW_MANAGER_CLASS))
        ensureMainActivityTouchHooked(mutableClassDefBy(MAIN_ACTIVITY_CLASS))
    }
}
