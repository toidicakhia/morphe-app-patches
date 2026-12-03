package me.toidicakhia.patches.locket

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.proxy.mutableTypes.MutableClass
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod.Companion.toMutable
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY
import org.w3c.dom.Document
import org.w3c.dom.Element

private const val ANDROID_MANIFEST = "AndroidManifest.xml"

private val TELEMETRY_META_DATA = mapOf(
    "firebase_data_collection_default_enabled" to "false",
    "app_data_collection_default_enabled" to "false",
    "firebase_analytics_collection_enabled" to "false",
    "firebase_analytics_collection_deactivated" to "true",
    "firebase_crashlytics_collection_enabled" to "false",
    // React Native Firebase's init provider overrides the Firebase flag with
    // its own rnfirebase_* preference unless this is false.
    "rnfirebase_crashlytics_auto_collection_enabled" to "false",
    "rnfirebase_crashlytics_javascript_exception_handler_chaining_enabled" to "false",
    "rnfirebase_crashlytics_is_error_generation_on_js_crash_enabled" to "false",
    "firebase_performance_collection_enabled" to "false",
    "firebase_sessions_enabled" to "false",
    "firebase_sessions_sampling_rate" to "0.0",
    "google_analytics_adid_collection_enabled" to "false",
    "google_analytics_ssaid_collection_enabled" to "false",
    "google_analytics_automatic_screen_reporting_enabled" to "false",
    "google_analytics_default_allow_analytics_storage" to "false",
    "google_analytics_default_allow_ad_storage" to "false",
    "google_analytics_default_allow_ad_user_data" to "false",
    "google_analytics_default_allow_ad_personalization_signals" to "false",
    "com.facebook.sdk.AutoLogAppEventsEnabled" to "false",
    "com.facebook.sdk.AdvertiserIDCollectionEnabled" to "false"
)

private val AD_ID_PERMISSIONS = setOf(
    "com.google.android.gms.permission.AD_ID",
    "android.permission.ACCESS_ADSERVICES_AD_ID",
    "android.permission.ACCESS_ADSERVICES_ATTRIBUTION",
    "android.permission.ACCESS_ADSERVICES_CUSTOM_AUDIENCE",
    "android.permission.ACCESS_ADSERVICES_TOPICS",
    "android.permission.AD_SERVICES_CONFIG",
    "com.google.android.finsky.permission.BIND_GET_INSTALL_REFERRER_SERVICE"
)

/** Sentry never gets a DSN in the patched bundle; these providers only add startup work. */
private val SENTRY_PROVIDERS = setOf(
    "io.sentry.android.core.SentryInitProvider",
    "io.sentry.android.core.SentryPerformanceProvider",
    "io.sentry.ndk.SentryNdkPreloadProvider"
)

private fun Document.addMetaData(name: String, value: String) {
    val application = getElementsByTagName("application").item(0) as? Element
        ?: throw PatchException("$ANDROID_MANIFEST has no application element")

    val existing = getElementsByTagName("meta-data")
    for (index in 0 until existing.length) {
        val node = existing.item(index) as? Element ?: continue
        if (node.attributes?.getNamedItem("android:name")?.nodeValue == name) {
            node.setAttribute("android:value", value)
            return
        }
    }

    val metaData = createElement("meta-data")
    metaData.setAttribute("android:name", name)
    metaData.setAttribute("android:value", value)
    application.appendChild(metaData)
}

private fun Document.removePermissions(names: Set<String>) {
    val permissions = getElementsByTagName("uses-permission")
    for (index in permissions.length - 1 downTo 0) {
        val permission = permissions.item(index)
        if (permission.attributes?.getNamedItem("android:name")?.nodeValue in names) {
            permission.parentNode.removeChild(permission)
        }
    }
}

private fun Document.removeProviders(names: Set<String>) {
    val providers = getElementsByTagName("provider")
    for (index in providers.length - 1 downTo 0) {
        val provider = providers.item(index)
        if (provider.attributes?.getNamedItem("android:name")?.nodeValue in names) {
            provider.parentNode.removeChild(provider)
        }
    }
}

/**
 * Firebase reads these flags before the React Native bridge starts, so they
 * stay effective even when a JavaScript call tries to enable collection later.
 */
internal val locketTelemetryManifestPatch = resourcePatch {
    execute {
        document(ANDROID_MANIFEST).use { manifest ->
            TELEMETRY_META_DATA.forEach { (name, value) -> manifest.addMetaData(name, value) }
            manifest.removeProviders(SENTRY_PROVIDERS)
            manifest.removePermissions(AD_ID_PERMISSIONS)
        }
    }
}

/** `LoadConstUndefined r0; Ret r0`, the return value of a disabled initializer. */
private val HERMES_RETURN_UNDEFINED = "76005c00".hexToByteArray()

/**
 * Hermes bytecode of `initAppsFlyer()` in Locket 1.247.3. It reads the
 * AppsFlyer dev key from the Expo config and calls the native `initSdk`.
 */
private val APPSFLYER_INIT_PATTERN = (
    "32012903002e000301360000015c37040002819777050e0604057600760290270637040403be640e06040576029018063704" +
        "0404518b0e050405760290090537020405a171901c022e040303360604015c36050606757304711b53040506045c002e0403" +
        "00360604015c370506078ec72e0403023704040871675104040053040506042e030300360503015c37040509317c03034003" +
        "02a1716402012b5c6401012c5c550104050302015c00"
    ).hexToByteArray()

/**
 * Hermes bytecode of `getSentryInitConfig()` in Locket 1.247.3. It builds the
 * native Sentry options from the bundle config and the live remote config.
 */
private val SENTRY_CONFIG_PATTERN = (
    "6c000191a20100000003002902002e01020337030101e266370103020abb510101037703ba4301032e040200360404035c37" +
        "05040481970e060503760490270637050505be640e060503760490180637050501e2660e060503760490090637040506d889" +
        "080104400001d8892e010200360101035c3704010481970e050403760190270537040405be640e0504037601901805370404" +
        "01e2660e050403760190090537010407fa63400001fa632e01020337040101e266370104082ce551010104ba0e01032e0402" +
        "0237010409ac7b4000010c642e01020337040101e2663701040ad98751010104ba0e01032e0402023701040b2f63400001cb" +
        "9a2e01020337040101e2663701040c45b851010104ba0e01032e0402023701040d398140000101a32e01020337040101e266" +
        "3701040e6ff051010104ba0e01032e0402023701040f96724000010f9a2e01020337040101e2663701041086af51010104ba" +
        "0e01032e04020237010411a57b400001049a2e01020337040101e266370104125ab851010104ba0e01032e02020237010213" +
        "b26840000167e53201640101978c400001c7945c0003002901002e010106400001c7945c00"
    ).hexToByteArray()

/** Removes every JavaScript telemetry initializer the app can reach on its own. */
internal val locketTelemetryHermesPatch = resourcePatch {
    finalize {
        val bundle = get(HERMES_BUNDLE_PATH)
        val bytecode = bundle.readBytes()
        bytecode.requireHermes96(HERMES_BUNDLE_PATH)

        bytecode.replaceHermesFunctionBody(
            APPSFLYER_INIT_PATTERN,
            HERMES_RETURN_UNDEFINED,
            "initAppsFlyer()"
        )
        bytecode.replaceHermesFunctionBody(
            SENTRY_CONFIG_PATTERN,
            HERMES_RETURN_UNDEFINED,
            "getSentryInitConfig()"
        )

        bundle.writeBytes(bytecode)
    }
}

private fun BytecodePatchContext.replaceBody(
    classDef: MutableClass,
    method: MutableMethod,
    registers: Int,
    smali: String
) {
    val replacement = ImmutableMethod(
        method.definingClass,
        method.name,
        method.parameters,
        method.returnType,
        method.accessFlags,
        method.annotations,
        method.hiddenApiRestrictions,
        MutableMethodImplementation(registers)
    ).toMutable().apply { addInstructions(0, smali) }

    classDef.methods.remove(method)
    classDef.methods.add(replacement)
}

@Suppress("unused")
val locketDisableTelemetryPatch = bytecodePatch(
    name = "Disable all telemetry",
    description = "Disables Firebase Analytics, Crashlytics, Performance, Sentry, AppsFlyer, " +
        "Amplitude and advertising-ID collection.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    dependsOn(locketTelemetryManifestPatch)
    dependsOn(locketTelemetryHermesPatch)

    execute {
        // The native facade emits widget and notification events to Firebase
        // and Amplitude outside the JavaScript bridge. Neutralize every event
        // method; the constructor and the static key formatter stay intact.
        val analyticsMethod = LocketNativeAnalyticsFingerprint.matchSingle().method
        val analyticsClass = mutableClassDefBy(analyticsMethod.definingClass)
        analyticsClass.methods.toList()
            .filter { it.name != "<init>" && it.name != "<clinit>" && it.returnType == "V" }
            .forEach { method ->
                replaceBody(
                    analyticsClass,
                    method,
                    method.implementation?.registerCount ?: 1,
                    "return-void"
                )
            }

        // The React Native Amplitude module initializes through this entry
        // point. Returning the uninitialized client makes every later log call
        // a no-op while keeping the bridge calls type-correct.
        val amplitudeMethod = LocketAmplitudeInitializeFingerprint.matchSingle().method
        val amplitudeClass = mutableClassDefBy(amplitudeMethod.definingClass)
        replaceBody(
            amplitudeClass,
            amplitudeMethod,
            amplitudeMethod.implementation?.registerCount ?: 1,
            "return-object p0"
        )
    }
}
