package me.toidicakhia.patches.locket

import app.morphe.patcher.patch.resourcePatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

/**
 * Hermes bytecode of `androidHistoryAdsEnabled()` in the Locket 1.247.3
 * bundle:
 *
 *   GetEnvironment r0
 *   LoadFromEnvironment r0, r0, 2
 *   GetByIdShort r1, r0, 1, "default"
 *   LoadConstUndefined r0
 *   Call1 r2, r1, r0
 *   GetById r1, r2, 2, "getBoolean"
 *   LoadConstString r0, "android_history_ads_enabled"
 *   Call2 r0, r1, r2, r0
 *   Ret r0
 *
 * The bundled default is false, but the value comes from Remote Config, so
 * Locket can turn History feed ads on after install. The getter is stubbed to
 * false; the other History-ad getters (debug mode, reporting, interval, test
 * ad) are left untouched.
 */
private val HISTORY_ADS_ENABLED_GETTER =
    "2900002e000002360100015c76005102010037010202c56d7300d77253000102005c00".hexToByteArray()

@Suppress("unused")
val locketDisableHistoryAdsPatch = resourcePatch(
    name = "Disable History ads",
    description = "Forces Locket's History feed ads off so Remote Config cannot turn them on.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)

    // Runs in finalize so the Gold badge patch still sees the untouched
    // bundle SHA-1 in its execute block.
    finalize {
        val bundle = get(HERMES_BUNDLE_PATH)
        val bytecode = bundle.readBytes()
        bytecode.requireHermes96(HERMES_BUNDLE_PATH)

        bytecode.stubHermesBoolGetter(
            HISTORY_ADS_ENABLED_GETTER,
            value = false,
            label = "androidHistoryAdsEnabled()"
        )

        bundle.writeBytes(bytecode)
    }
}
