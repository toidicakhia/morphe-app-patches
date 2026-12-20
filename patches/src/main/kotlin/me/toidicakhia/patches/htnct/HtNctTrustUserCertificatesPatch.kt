package me.toidicakhia.patches.htnct

import app.morphe.patcher.patch.resourcePatch
import me.toidicakhia.patches.shared.Constants.HTNCT_COMPATIBILITY
import me.toidicakhia.patches.util.addUserTrustAnchors

private const val NETWORK_SECURITY_CONFIG = "res/xml/network_security_config.xml"

/**
 * Adds user-added CAs to the trust anchors of NCT's network security config,
 * which lets the platform trust manager (and therefore OkHttp and WebView)
 * accept a debugging proxy.
 *
 * This build does not pin certificates: the OkHttp CertificatePinner class is
 * present but every client is built without a pinner, and R8 stripped the
 * builder setter, so there is no pin set to bypass. The only barrier for TLS
 * inspection is the shipped config, which lists system anchors only in
 * `base-config` and keeps user anchors behind `debug-overrides`. System
 * anchors are kept alongside the user ones because a `trust-anchors` element
 * makes Android trust only the anchors it contains.
 */
@Suppress("unused")
val htNctTrustUserCertificatesPatch = resourcePatch(
    name = "Trust user certificates",
    description = "Trusts user-added certificates for TLS inspection. NCT does not pin " +
            "certificates, so only the network security config needs to change.",
    default = false
) {
    compatibleWith(HTNCT_COMPATIBILITY)

    execute {
        document(NETWORK_SECURITY_CONFIG).use { config ->
            config.addUserTrustAnchors(createIfMissing = true)
        }
    }
}
