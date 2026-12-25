package me.toidicakhia.patches.cloudflare.warp

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.*
import app.morphe.patcher.patch.PatchException

internal object WarpPatchMarker {
    const val BYPASS_SNI_CENSORSHIP = 0
    const val MANAGE_DEVICES_GATE = 1
    const val CUSTOM_DNS_RESOLVER = 2
    const val DISABLE_SSL_PINNING = 3
    const val DISABLE_ANALYTICS = 4
    const val DISABLE_CRASH_REPORTING = 5
    const val DISABLE_UPDATE_NAG = 6
    const val ENDPOINT_OVERRIDES = 7
    const val FAMILIES_BLOCK_TYPE = 8
    const val HIDE_UPSELL = 9
    const val MANAGED_DEVICE_BYPASS = 10
    const val POST_QUANTUM = 11
    const val QUIET_VPN_NOTIFICATION = 12
    const val WARP_PLUS_UI = 13
    const val TUNNEL_PROTOCOL = 14
    const val UNLOCK_CONNECTION_MODES = 15
}

/**
 * Marks a WARP patch as included in the current build by injecting a call
 * into App.onCreate. The Patches info screen reads these startup records to
 * show only the patches that were actually applied.
 */
internal fun markWarpPatchApplied(patchId: Int) {
    val appClass = mutableClassDefBy("Lcom/cloudflare/app/App;")
    val appOnCreate = appClass.methods.firstOrNull {
        it.name == "onCreate" && it.parameterTypes.isEmpty() && it.returnType == "V"
    } ?: throw PatchException("Patches info: App.onCreate() not found")
    appOnCreate.addInstructions(
        0,
        """
            const/16 v0, $patchId
            invoke-static {v0}, Lme/toidicakhia/extension/warp/WarpPatchesInfo;->markApplied(I)V
        """.trimIndent(),
    )
}
