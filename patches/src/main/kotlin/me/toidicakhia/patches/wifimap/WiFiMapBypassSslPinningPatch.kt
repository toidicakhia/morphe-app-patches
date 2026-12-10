package me.toidicakhia.patches.wifimap

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.util.returnEarly
import me.toidicakhia.patches.shared.Constants.WIFIMAP_COMPATIBILITY
import org.w3c.dom.Element

private const val NETWORK_SECURITY_CONFIG = "res/xml/network_security_config.xml"

/**
 * Opts the manifest's network security config into user-added certificates,
 * which is what lets the platform trust manager (and therefore OkHttp and
 * WebView) accept a debugging proxy. Android ignores those certificates
 * since API 24 unless the config says otherwise.
 *
 * WiFi Map's config only has a domain-config for ip-api.com and no
 * trust-anchors yet, so a base-config trusting user certificates is added.
 * Cleartext stays permitted to keep matching the manifest flag.
 */
private val trustUserCertificatesPatch = resourcePatch(description = "Trust user-added certificates") {
    execute {
        document(NETWORK_SECURITY_CONFIG).use { config ->
            val root = config.documentElement
                ?: throw PatchException("$NETWORK_SECURITY_CONFIG has no root element")

            var anchors = root.getElementsByTagName("trust-anchors")
            if (anchors.length == 0) {
                val baseConfig = config.createElement("base-config")
                baseConfig.setAttribute("cleartextTrafficPermitted", "true")
                val trustAnchors = config.createElement("trust-anchors")
                baseConfig.appendChild(trustAnchors)
                root.appendChild(baseConfig)
                anchors = root.getElementsByTagName("trust-anchors")
            }

            for (index in 0 until anchors.length) {
                val set = anchors.item(index) as? Element ?: continue
                val certificates = set.getElementsByTagName("certificates")
                val user = (0 until certificates.length)
                    .mapNotNull { certificates.item(it) as? Element }
                    .firstOrNull { it.getAttribute("src") == "user" }
                    ?: config.createElement("certificates").also {
                        it.setAttribute("src", "user")
                        set.appendChild(it)
                    }
                user.setAttribute("overridePins", "true")
            }
        }
    }
}

@Suppress("unused")
val wiFiMapBypassSslPinningPatch = bytecodePatch(
    name = "Bypass SSL pinning",
    description = "Bypasses certificate pinning and trusts user certificates for TLS inspection.",
    default = false
) {
    compatibleWith(WIFIMAP_COMPATIBILITY)
    dependsOn(trustUserCertificatesPatch)

    execute {
        // Bundled OkHttp copies: the app's own client, AppLovin's shadowed
        // client, and the legacy squareup client used by older SDK code.
        listOf(
            OkHttpCertificatePinnerCheckFingerprint,
            OkHttpCertificatePinnerCheckOkHttpFingerprint,
            ApplovinCertificatePinnerCheckFingerprint,
            ApplovinCertificatePinnerCheckOkHttpFingerprint,
            SquareupCertificatePinnerCheckFingerprint,
        ).forEach { fingerprint ->
            fingerprint.match().method.returnEarly()
        }

        listOf(
            OkHttpHostnameVerifierCertificateFingerprint,
            OkHttpHostnameVerifierSessionFingerprint,
            ApplovinHostnameVerifierCertificateFingerprint,
            ApplovinHostnameVerifierSessionFingerprint,
            SquareupHostnameVerifierCertificateFingerprint,
            SquareupHostnameVerifierSessionFingerprint,
        ).forEach { fingerprint ->
            fingerprint.match().method.returnEarly(true)
        }
    }
}
