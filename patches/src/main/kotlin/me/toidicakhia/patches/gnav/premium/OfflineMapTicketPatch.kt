package me.toidicakhia.patches.gnav.premium

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.*
import app.morphe.patcher.patch.PatchException
import com.android.tools.smali.dexlib2.AccessFlags
import me.toidicakhia.patches.gnav.integrity.gnavBypassIntegrityPatch
import me.toidicakhia.patches.gnav.referencesDescriptorSubstring
import me.toidicakhia.patches.gnav.referencesString
import me.toidicakhia.patches.shared.Constants.GNAV_COMPATIBILITY

/**
 * Finds G Navigation's offline map ticket fetcher: `POST /v1/offline/ticket` with a
 * Bearer token that returns `du5` (the `gu5` ticket result) on success.
 */
internal object OfflineTicketFetcherFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "Lgu5;",
    parameters = listOf("Ljava/lang/String;"),
    strings = listOf("/v1/offline/ticket"),
    custom = { method, _ ->
        method.referencesString("Authorization") &&
            method.referencesString("Bearer ") &&
            method.referencesDescriptorSubstring("Ldu5;")
    },
)

/**
 * Makes the offline map ticket fetcher return a local ticket immediately instead of
 * asking the server. G Navigation sends the ticket in the `X-GNav-Offline-Ticket`
 * header when downloading map regions from `tiles.gnavigation.men`, but the tile
 * server does not validate it, and requesting one from `/v1/offline/ticket` requires a
 * Premium account (HTTP 403 `PREMIUM_REQUIRED` for a free account).
 */
internal fun injectOfflineTicketBypass(method: app.morphe.patcher.util.proxy.mutableTypes.MutableMethod): Int {
    val impl = method.implementation
        ?: throw PatchException("Missing implementation in ${method.definingClass}->${method.name}")
    if (impl.registerCount < 2) {
        throw PatchException(
            "Expected at least 2 registers in ${method.definingClass}->${method.name}, found ${impl.registerCount}",
        )
    }
    val smali = """
        new-instance v0, Ldu5;
        const-string v1, "gnav-offline"
        invoke-direct {v0, v1}, Ldu5;-><init>(Ljava/lang/String;)V
        return-object v0
    """.trimIndent()
    method.addInstructions(0, smali)
    return 1
}

@Suppress("unused")
val gnavOfflineMapTicketPatch = patch(
    name = "Offline maps without Premium",
    description = "Lets G Navigation download offline map regions without a Premium account. The app asks " +
        "/v1/offline/ticket for a download ticket, which returns HTTP 403 PREMIUM_REQUIRED for a free account; " +
        "the patch returns a local ticket instead. The tile server does not validate the ticket value, so " +
        "offline region downloads and updates work as before.",
    default = true,
) {
    compatibleWith(GNAV_COMPATIBILITY)

    dependsOn(gnavBypassIntegrityPatch)

    execute {
        val method = OfflineTicketFetcherFingerprint.method
        val injected = injectOfflineTicketBypass(method)
        if (injected != 1) {
            throw PatchException(
                "Offline ticket bypass expected 1 injection site in " +
                    "${method.definingClass}->${method.name}, found $injected",
            )
        }
    }
}
