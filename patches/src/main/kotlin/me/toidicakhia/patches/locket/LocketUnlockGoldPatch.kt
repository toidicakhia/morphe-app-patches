package me.toidicakhia.patches.locket

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"
private const val RUNTIME = "Lme/toidicakhia/extension/locket/LocketRuntime;"

/**
 * Makes Locket's own Remote Config getters return the Extra "Unlock Locket
 * Gold" and "Force feature gates" switches.
 *
 * <p>Locket 1.247.3 ships React Native Firebase. Its native config module sends
 * the whole config cache to JavaScript as constants, and the JS
 * {@code remoteConfig().getBoolean(key)} reads from that map. The hook below
 * replaces the two override entries while the constants map is built, so the
 * existing Hermes getters do not need to be stubbed.
 *
 * <p>MainApplication.onCreate is hooked first so the switches are available
 * before React Native fetches Remote Config. When Extra is paused, both values
 * are forced to false.
 */
@Suppress("unused")
val locketUnlockGoldPatch = bytecodePatch(
    name = "Unlock Locket Gold",
    description = "Makes the app treat the signed-in account as a Locket Gold subscriber, " +
        "enabling the Gold-only feature gates and replacing the paywall with subscription " +
        "management. The runtime switches live in Locket Extra. Client-side only: features " +
        "validated by Locket's servers still need a real subscription.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    dependsOn(locketExtraMenuPatch)
    extendWith("extensions/extension.mpe")

    execute {
        // Initialize settings before the React Native bridge builds Remote Config.
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.addInstruction(
            2,
            "invoke-static {p0}, $SETTINGS->init(Landroid/content/Context;)V"
        )

        // RNFirebaseConfigModule builds this map for every fetch/activate. Add
        // the override values just before the map is returned to JavaScript.
        LocketRemoteConfigConstantsFingerprint.matchSingle().method.apply {
            addInstruction(
                instructions.count() - 1,
                "invoke-static {v0}, $RUNTIME->overrideConfigValues(Ljava/util/Map;)V"
            )
        }
    }
}
