package me.toidicakhia.patches.azota

import app.morphe.patcher.Fingerprint
import com.android.tools.smali.dexlib2.AccessFlags

/**
 * Matches Flutter's `LifecycleChannel.sendState(AppLifecycleState, boolean)`
 * (`Lai0;->c(Lmo1;Z)V` in Azota Student 9.7.2).
 *
 * Obfuscated class/enum descriptors are matched dynamically via the unique
 * `"AppLifecycleState."` prefix string.
 */
internal object LifecycleChannelSendStateFingerprint : Fingerprint(
    returnType = "V",
    strings = listOf("AppLifecycleState."),
    custom = { method, _ ->
        method.parameterTypes.size == 2 && method.parameterTypes[1] == "Z"
    }
)

/**
 * Matches `InAppWebView.onWindowVisibilityChanged(int)` so Chromium WebView
 * stays in `VISIBLE` state when the host Activity is backgrounded.
 */
internal object InAppWebViewOnWindowVisibilityChangedFingerprint : Fingerprint(
    definingClass = "Lcom/pichillilorenzo/flutter_inappwebview_android/webview/in_app_webview/InAppWebView;",
    name = "onWindowVisibilityChanged",
    returnType = "V",
    parameters = listOf("I")
)

/**
 * Matches `OnWindowBlurEventJS.<clinit>()` where the `AT_DOCUMENT_START`
 * `PluginScript` for `onWindowBlur` is constructed.
 */
internal object OnWindowBlurEventJsClinitFingerprint : Fingerprint(
    definingClass = "Lcom/pichillilorenzo/flutter_inappwebview_android/plugin_scripts_js/OnWindowBlurEventJS;",
    name = "<clinit>",
    returnType = "V",
    parameters = emptyList(),
    strings = listOf("IN_APP_WEBVIEW_ON_WINDOW_BLUR_EVENT_JS_PLUGIN_SCRIPT")
)

/**
 * Matches `LegacySharedPreferencesPlugin.onAttachedToEngine(FlutterPluginBinding)`
 * (`Lpn1;->onAttachedToEngine(Lnz0;)V` in Azota Student 9.7.2).
 */
internal object SharedPreferencesPluginOnAttachedFingerprint : Fingerprint(
    name = "onAttachedToEngine",
    returnType = "V",
    strings = listOf("FlutterSharedPreferences", "SharedPreferencesPlugin")
)

private const val PAIRIP_LICENSE_CLIENT = "Lcom/pairip/licensecheck/LicenseClient;"

internal object AzotaPairIpCheckLicenseFingerprint : Fingerprint(
    definingClass = PAIRIP_LICENSE_CLIENT,
    name = "checkLicense",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;")
)

internal object AzotaPairIpInitializeLicenseCheckFingerprint : Fingerprint(
    definingClass = PAIRIP_LICENSE_CLIENT,
    name = "initializeLicenseCheck",
    returnType = "V",
    parameters = emptyList()
)

internal object AzotaPairIpIsLocalCheckPassedFingerprint : Fingerprint(
    definingClass = PAIRIP_LICENSE_CLIENT,
    name = "isLocalCheckPassed",
    returnType = "Z",
    parameters = emptyList()
)

internal object AzotaPairIpPerformLocalInstallerCheckFingerprint : Fingerprint(
    definingClass = PAIRIP_LICENSE_CLIENT,
    name = "performLocalInstallerCheck",
    returnType = "Z",
    parameters = emptyList()
)
