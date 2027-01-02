package me.toidicakhia.patches.iqchess

import app.morphe.patcher.patch.*
import me.toidicakhia.patches.shared.Constants.IQCHESS_COMPATIBILITY
import me.toidicakhia.patches.util.addMetaData
import org.w3c.dom.Element

private const val PATCH_NAME = "IQChess Disable analytics / telemetry"
private const val ANDROID_MANIFEST = "AndroidManifest.xml"

/**
 * Firebase, Crashlytics, Sessions and the Facebook SDK read these switches
 * from the manifest before the Flutter app or the native plugins run any
 * code, so they stay effective for re-signed builds too.
 *
 * `firebase_crashlytics_collection_enabled` and `firebase_sessions_enabled`
 * are read by Crashlytics' `tz0` initializer and the Sessions settings
 * provider (`gw2`). The Facebook flags are read by `FacebookSdk` (`o0`).
 */
internal val IQCHESS_TELEMETRY_META_DATA = mapOf(
    "firebase_data_collection_default_enabled" to "false",
    "firebase_analytics_collection_enabled" to "false",
    "google_analytics_adid_collection_enabled" to "false",
    "google_analytics_ssaid_collection_enabled" to "false",
    "google_analytics_automatic_screen_reporting_enabled" to "false",
    "firebase_crashlytics_collection_enabled" to "false",
    "firebase_sessions_enabled" to "false",
    "com.facebook.sdk.AutoLogAppEventsEnabled" to "false",
    "com.facebook.sdk.AdvertiserIDCollectionEnabled" to "false",
)

/**
 * Measurement components declared by the Firebase Analytics dependency. They
 * are removed while Firebase Messaging, Installations and Transport (needed
 * by FCM push) stay registered.
 */
private val TELEMETRY_COMPONENTS = setOf(
    "com.google.android.gms.measurement.AppMeasurementReceiver",
    "com.google.android.gms.measurement.AppMeasurementService",
    "com.google.android.gms.measurement.AppMeasurementJobService",
)

/**
 * Analytics Connector only bridges Google Analytics with Firebase. It is not
 * used by FCM and is dropped from ComponentDiscoveryService metadata.
 */
private const val ANALYTICS_COMPONENT_DISCOVERY_SERVICE =
    "com.google.firebase.components.ComponentDiscoveryService"
private const val ANALYTICS_CONNECTOR_REGISTRAR_KEY =
    "com.google.firebase.components:com.google.firebase.analytics.connector.internal.AnalyticsConnectorRegistrar"

@Suppress("unused")
val iqChessDisableAnalyticsPatch = patch(
    name = "Disable analytics / telemetry",
    description = "Disables Firebase Analytics, Crashlytics and Sessions collection, removes the AppMeasurement " +
        "upload services and drops Analytics Connector while keeping Firebase Messaging (FCM) push notifications. " +
        "Also turns off Facebook automatic app events and advertising-ID collection; rewarded ad mediation is kept.",
    default = true,
) {
    compatibleWith(IQCHESS_COMPATIBILITY)
    dependsOn(iqChessBypassPairIpPatch)

    execute {
        var removedComponents = 0
        var removedRegistrars = 0
        document(ANDROID_MANIFEST).use { manifest ->
            IQCHESS_TELEMETRY_META_DATA.forEach { (name, value) -> manifest.addMetaData(name, value) }

            val application = manifest.getElementsByTagName("application").item(0) as? Element
                ?: throw PatchException("$PATCH_NAME: AndroidManifest.xml has no application element")
            val children = (0 until application.childNodes.length)
                .mapNotNull { application.childNodes.item(it) as? Element }
            for (child in children) {
                val name = child.getAttribute("android:name")
                if (child.tagName in setOf("activity", "activity-alias", "service", "receiver", "provider") &&
                    name in TELEMETRY_COMPONENTS
                ) {
                    application.removeChild(child)
                    removedComponents++
                    continue
                }
                if (child.tagName == "service" && name == ANALYTICS_COMPONENT_DISCOVERY_SERVICE) {
                    val metas = (0 until child.childNodes.length)
                        .mapNotNull { child.childNodes.item(it) as? Element }
                        .filter {
                            it.tagName == "meta-data" &&
                                it.getAttribute("android:name") == ANALYTICS_CONNECTOR_REGISTRAR_KEY
                        }
                    for (meta in metas) {
                        child.removeChild(meta)
                        removedRegistrars++
                    }
                }
            }
        }
        if (removedComponents == 0) {
            throw PatchException("$PATCH_NAME: measurement components not found in AndroidManifest.xml")
        }
        if (removedRegistrars == 0) {
            throw PatchException("$PATCH_NAME: Analytics Connector registrar not found in AndroidManifest.xml")
        }
    }
}
