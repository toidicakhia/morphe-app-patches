// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "bypass-ssl-pinning-5da34a": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.patches.locket.network

import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.util.returnEarly
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private val trustUserCertificatesPatch = resourcePatch(
    description = "Trust user-added CA certificates"
) {
    execute {
        trustUserCertificates()
    }
}

@Suppress("unused")
val locketBypassSslPinningPatch = bytecodePatch(
    name = "Bypass SSL pinning",
    description = "Trusts user certificates and disables pinning and hostname checks for TLS inspection.",
    default = false
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.NETWORK)
    dependsOn(trustUserCertificatesPatch)
    dependsOn(locketExtraMenuPatch)

    execute {
        LocketCertificatePinnerCheckFingerprint.match().method.returnEarly()
        LocketOkHostnameVerifierFingerprint.match().method.returnEarly(true)
    }
}
