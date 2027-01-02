package me.toidicakhia.patches.iqchess

import app.morphe.patcher.patch.*
import me.toidicakhia.patches.shared.Constants.IQCHESS_COMPATIBILITY
import me.toidicakhia.patches.util.removePermissions
import me.toidicakhia.patches.util.trustUserCertificatesConfig
import org.w3c.dom.Document

private const val ANDROID_MANIFEST = "AndroidManifest.xml"

internal val IQCHESS_AD_ID_PERMISSIONS = setOf(
    "com.google.android.gms.permission.AD_ID",
    "android.permission.ACCESS_ADSERVICES_AD_ID",
    "android.permission.ACCESS_ADSERVICES_ATTRIBUTION",
    "android.permission.ACCESS_ADSERVICES_CUSTOM_AUDIENCE",
    "android.permission.ACCESS_ADSERVICES_TOPICS",
    "android.permission.AD_SERVICES_CONFIG",
    "com.google.android.finsky.permission.BIND_GET_INSTALL_REFERRER_SERVICE",
)

private fun countAdIdPermissions(manifest: Document): Int {
    val permissions = manifest.getElementsByTagName("uses-permission")
    var count = 0
    for (index in 0 until permissions.length) {
        val name = permissions.item(index).attributes?.getNamedItem("android:name")?.nodeValue
        if (name in IQCHESS_AD_ID_PERMISSIONS) count++
    }
    return count
}

/**
 * IQChess ships no network security config and has no CertificatePinner in
 * its Java code. Its native SDK and WebView traffic use the platform trust
 * manager, so a config that trusts user certificates lets a debugging proxy
 * inspect those Java HTTPS connections. Dart's own BoringSSL trust store
 * (used by the Flutter engine for API and AI traffic) still reads the system
 * CA store only.
 */
@Suppress("unused")
val iqChessTrustUserCertificatesPatch = patch(
    name = "Trust user certificates",
    description = "Trusts user-installed certificates for native Java/WebView HTTPS traffic so it can be inspected. Dart/Flutter HTTP traffic still uses the system CA store.",
    default = false,
) {
    compatibleWith(IQCHESS_COMPATIBILITY)
    dependsOn(iqChessBypassPairIpPatch)

    execute {
        trustUserCertificatesConfig("network_security_config")
    }
}

/**
 * Removes the advertising ID, Ad Services and Play Install Referrer
 * permissions declared by the Firebase Analytics/measurement and ad SDK
 * dependencies.
 */
@Suppress("unused")
val iqChessRemoveAdIdPermissionsPatch = patch(
    name = "Remove ad ID permissions",
    description = "Removes advertising ID, ad-services and Play install-referrer permissions.",
    default = true,
) {
    compatibleWith(IQCHESS_COMPATIBILITY)
    dependsOn(iqChessBypassPairIpPatch)

    execute {
        var removed = 0
        document(ANDROID_MANIFEST).use { manifest ->
            val before = countAdIdPermissions(manifest)
            manifest.removePermissions(IQCHESS_AD_ID_PERMISSIONS)
            removed = before - countAdIdPermissions(manifest)
        }
        if (removed == 0) {
            throw PatchException("IQChess Remove ad ID permissions: no ad ID permissions found in AndroidManifest.xml")
        }
    }
}
