// patches/src/main/kotlin/me/toidicakhia/patches/locket/settings/LocketSettingsMenuPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Locket Widget in-app Settings UI & single-pass bundle flush

package me.toidicakhia.patches.locket.settings

import org.w3c.dom.Element

import app.morphe.patcher.patch.resourcePatch

import me.toidicakhia.patches.locket.shared.hermes.HbcDocument
import me.toidicakhia.patches.locket.shared.method

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.stringOption
import me.toidicakhia.patches.locket.extra.locketSettingsMenuPatchManifestPatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_SETTINGS
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.LOCKET_BRIDGE_DISPATCHER_CLASS
import me.toidicakhia.patches.locket.shared.LOCKET_PATCHES_ENTRY_CLASS
import me.toidicakhia.patches.locket.shared.LOCKET_PATCHES_RUNTIME_CLASS
import me.toidicakhia.patches.locket.shared.LOCKET_PATCHES_SETTINGS_CLASS
import me.toidicakhia.patches.locket.shared.LOCKET_RESULT_ACTIVITY_NAME
import me.toidicakhia.patches.locket.shared.LocketBundleSession
import me.toidicakhia.patches.locket.shared.MAIN_ACTIVITY_CLASS
import me.toidicakhia.patches.locket.shared.VOLUME_BUTTON_MODULE_CLASS
import me.toidicakhia.patches.locket.shared.ensureActivity
import me.toidicakhia.patches.locket.shared.ensureMainActivityTouchHooked
import me.toidicakhia.patches.locket.shared.hermes.HbcOpcodes
import me.toidicakhia.patches.locket.shared.hermes.HermesMutation
import me.toidicakhia.patches.locket.shared.indexAfterSuperCall
import me.toidicakhia.patches.locket.shared.localRegisterCount
import me.toidicakhia.patches.locket.shared.mainActivityOnCreateFingerprint
import me.toidicakhia.patches.locket.shared.mainActivityOnNewIntentFingerprint
import me.toidicakhia.patches.locket.shared.mainActivityOnResumeFingerprint
import me.toidicakhia.patches.locket.shared.mainApplicationOnCreateFingerprint
import me.toidicakhia.patches.locket.shared.queueBundleMutations
import me.toidicakhia.patches.locket.shared.rnfbConfigGetConstantsFingerprint
import me.toidicakhia.patches.locket.shared.smaliRegisterName

/**
 * Base dependency of all toggleable patches: registers the bridge dispatcher hooks and
 * flushes all queued Hermes bundle mutations in one pass during `finalize`. Toggle UI lives
 * in this repo's Locket Extra menu; no separate settings sheet is injected.
 *
 * Attachment: `MainApplication.onCreate`, `MainActivity.onResume` / `onNewIntent`, and
 * `ReactNativeFirebaseConfigModule.getConstants()` in DEX/HBC v96.
 * Mechanism: Publishes live toggle flags into `RNFBConfigModule` constants, intercepts
 * tab/schedule deep links natively before React Native handles them, and applies all
 * dependent patches' queued Hermes mutations in a single `finalize` bundle write.
 * Constraint: Base dependency of all toggleable patches; requires `locketSpoofFirebaseCertPatch`.
 */
@Suppress("unused")

val locketSettingsMenuPatch = bytecodePatch(
    name = "Settings menu",
    description = "Adds a Locket-styled 'Locket Patches' bottom sheet inside Locket's Support settings to toggle patches live or on restart, plus a master Pause all patches switch.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_SETTINGS)

    dependsOn(locketSettingsMenuPatchManifestPatch, locketSpoofFirebaseCertPatch)

    extendWith("extensions/extension.mpe")

    val defaultLogMode by stringOption(
        key = "defaultLogMode",
        default = "standard",
        values = mapOf(
            "Off (No bug logs or crash recording)" to "off",
            "Standard (Default)" to "standard",
            "Detailed (Verbose hook, bridge & video traces)" to "detailed",
        ),
        title = "Default diagnostic logging mode",
        description = "Initial logging level on first launch (can also be changed live anytime in Locket Patches settings).",
        required = true,
    ) { value -> value in setOf("off", "standard", "detailed") }

    execute {
        LocketBundleSession.reset()

        val logMode = defaultLogMode ?: "standard"
        if (logMode !in setOf("off", "standard", "detailed")) {
            throw PatchException("defaultLogMode must be one of off, standard, detailed (got '$logMode').")
        }

        val onCreateMethod = mainApplicationOnCreateFingerprint.method
        if (onCreateMethod.localRegisterCount() < 1) {
            throw PatchException("MainApplication.onCreate has no spare local register for setDefaultLogMode.")
        }
        onCreateMethod.addInstructions(
            onCreateMethod.indexAfterSuperCall("onCreate"),
            """
                const-string v0, "$logMode"
                invoke-static {v0}, $LOCKET_PATCHES_SETTINGS_CLASS->setDefaultLogMode(Ljava/lang/String;)V
                invoke-static {p0}, $LOCKET_PATCHES_SETTINGS_CLASS->init(Landroid/content/Context;)V
            """.trimIndent(),
        )

        val onCreateActivityMethod = mainActivityOnCreateFingerprint.method
        onCreateActivityMethod.addInstructions(
            onCreateActivityMethod.indexAfterSuperCall("onCreate"),
            "invoke-static {p0, p1}, $LOCKET_PATCHES_SETTINGS_CLASS->recordLaunchIntent(Landroid/app/Activity;Landroid/os/Bundle;)V",
        )
        // Inspect Quick Settings Tile / launcher shortcut URIs BEFORE super.onCreate() boots React Native,
        // so RNFBConfigModule.getConstants() on cold launch always receives oneShotShortcutTab in time.
        onCreateActivityMethod.addInstructions(
            0,
            "invoke-static {p0}, $LOCKET_PATCHES_ENTRY_CLASS->preHandleLaunchIntent(Landroid/app/Activity;)V",
        )

        val onResumeMethod = mainActivityOnResumeFingerprint.method
        onResumeMethod.addInstructions(
            onResumeMethod.indexAfterSuperCall("onResume"),
            "invoke-static {p0}, $LOCKET_PATCHES_ENTRY_CLASS->install(Landroid/app/Activity;)V",
        )

        mainActivityOnNewIntentFingerprint.method.addInstructions(
            0,
            "invoke-static {p0, p1}, $LOCKET_PATCHES_ENTRY_CLASS->handleIntent(Landroid/app/Activity;Landroid/content/Intent;)V",
        )

        val getConstantsMethod = rnfbConfigGetConstantsFingerprint.method
        val returnIndex = getConstantsMethod.instructions.indexOfLast {
            it.opcode == Opcode.RETURN_OBJECT
        }
        if (returnIndex < 0) {
            throw PatchException("Expected return-object in ReactNativeFirebaseConfigModule.getConstants().")
        }
        val returnReg = (getConstantsMethod.instructions[returnIndex] as? OneRegisterInstruction)?.registerA
            ?: throw PatchException("Unable to inspect return register in ReactNativeFirebaseConfigModule.getConstants().")
        val regName = getConstantsMethod.smaliRegisterName(returnReg)
        getConstantsMethod.addInstructions(
            returnIndex,
            "invoke-static {$regName}, $LOCKET_PATCHES_RUNTIME_CLASS->addConfigConstants(Ljava/util/Map;)V",
        )

        // Tagged JS->Native bridge over VolumeButtonModule (0 local registers required on both methods).
        val volumeModuleClass = mutableClassDefBy(VOLUME_BUTTON_MODULE_CLASS)
        val addListenerMethod = volumeModuleClass.methods.firstOrNull { method ->
            method.name == "addListener" &&
                method.returnType == "V" &&
                method.parameterTypes.size == 1 &&
                method.parameterTypes[0].toString() == "Ljava/lang/String;" &&
                method.implementation != null
        } ?: throw PatchException(
            "Could not locate addListener(String)V on $VOLUME_BUTTON_MODULE_CLASS.",
        )
        addListenerMethod.addInstructions(
            0,
            "invoke-static {p0, p1}, $LOCKET_BRIDGE_DISPATCHER_CLASS->onAddListener(Ljava/lang/Object;Ljava/lang/String;)V",
        )

        val consumeEventsMethod = volumeModuleClass.methods.firstOrNull { method ->
            method.name == "consumeEvents" &&
                method.returnType == "V" &&
                method.parameterTypes.size == 1 &&
                method.parameterTypes[0].toString() == "Z" &&
                method.implementation != null
        } ?: throw PatchException(
            "Could not locate consumeEvents(Z)V on $VOLUME_BUTTON_MODULE_CLASS.",
        )
        consumeEventsMethod.addInstructions(
            0,
            "invoke-static {p0, p1}, $LOCKET_BRIDGE_DISPATCHER_CLASS->onConsumeEvents(Ljava/lang/Object;Z)V",
        )

        // Passive MainActivity.dispatchTouchEvent observer for avatar long-press + grid quick toggle.
        ensureMainActivityTouchHooked(mutableClassDefBy(MAIN_ACTIVITY_CLASS))

        // Register transparent proxy activity for SAF backup/restore & API 26-28 credential confirm.

        queueBundleMutations(
            "Settings menu",
            // Adaptation: kazexor also queued RemoteConfigReturnConst(betaFeaturesEnabled)
            // here, but this repo's LocketExtraEntryPatch (pulled in by the Firebase spoof
            // dependency) already stubs betaFeaturesEnabled() to true in finalize, leaving
            // no Call2 site for the guarded mutation to patch.
            // The settings-row injection from the ported patch set is omitted:
            // its toggles are merged into this repo's Locket Extra menu instead
            // of a second settings sheet.
            HermesMutation.CommandChannel,
        )
    }

}
