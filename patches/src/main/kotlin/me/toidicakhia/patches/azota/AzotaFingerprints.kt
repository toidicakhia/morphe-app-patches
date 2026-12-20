package me.toidicakhia.patches.azota

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.fieldAccess
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.util.proxy.mutableTypes.MutableClass
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference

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
 * Matches `OnWindowFocusEventJS.<clinit>()` where the `AT_DOCUMENT_START`
 * `PluginScript` for `onWindowFocus` is constructed.
 */
internal object OnWindowFocusEventJsClinitFingerprint : Fingerprint(
    definingClass = "Lcom/pichillilorenzo/flutter_inappwebview_android/plugin_scripts_js/OnWindowFocusEventJS;",
    name = "<clinit>",
    returnType = "V",
    parameters = emptyList(),
    strings = listOf("IN_APP_WEBVIEW_ON_WINDOW_FOCUS_EVENT_JS_PLUGIN_SCRIPT")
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

/**
 * Matches the R8-obfuscated `NoScreenshotPlugin.onAttachedToEngine(FlutterPluginBinding)`
 * (`Lp02;->onAttachedToEngine(Lnz0;)V` in Azota Student 9.7.2).
 */
internal object NoScreenshotOnAttachedToEngineFingerprint : Fingerprint(
    name = "onAttachedToEngine",
    returnType = "V",
    strings = listOf("com.flutterplaza.no_screenshot_methods", "com.flutterplaza.no_screenshot_streams")
)

/**
 * Matches Google Play services availability check (`public int (Context, int)`).
 * Matched as a public instance method without requiring `STATIC`.
 */
internal object AzotaGooglePlayServicesAvailableFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC),
    parameters = listOf("Landroid/content/Context;", "I"),
    returnType = "I",
    strings = listOf(
        "GooglePlayServicesUtil",
        "com.google.android.gms",
        "com.google.android.gms.version",
    ),
)

/**
 * Matches GoogleSignatureVerifier package certificate verification helper
 * (`static boolean (PackageInfo, boolean)`).
 */
internal object AzotaGoogleSignatureVerifierFingerprint : Fingerprint(
    parameters = listOf("Landroid/content/pm/PackageInfo;", "Z"),
    returnType = "Z",
    strings = listOf(
        "com.android.vending",
        "com.google.android.gms",
        "Unable to obtain package certificate history.",
    ),
    custom = { method, _ -> AccessFlags.STATIC.isSet(method.accessFlags) },
)

/**
 * Matches AndroidX `CredentialProviderFrameworkImpl.isAvailableOnDevice()`.
 */
internal object AzotaFrameworkCredentialProviderAvailableFingerprint : Fingerprint(
    name = "isAvailableOnDevice",
    parameters = emptyList(),
    returnType = "Z",
    filters = listOf(
        fieldAccess(definingClass = "Landroid/os/Build\$VERSION;", name = "SDK_INT"),
        fieldAccess(type = "Landroid/credentials/CredentialManager;"),
    ),
)

/**
 * Matches AndroidX Credential Manager response intent conversion helper.
 */
internal object AzotaGetCredentialResponseFromIntentFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    parameters = listOf("Landroid/content/Intent;"),
    strings = listOf("android.service.credentials.extra.GET_CREDENTIAL_RESPONSE"),
)

/**
 * Matches AndroidX Credential Manager exception intent conversion helper.
 */
internal object AzotaGetCredentialExceptionFromIntentFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    parameters = listOf("Landroid/content/Intent;"),
    strings = listOf("android.service.credentials.extra.GET_CREDENTIAL_EXCEPTION"),
)

/**
 * Matches Firebase/GMS package SHA-1 certificate digest helper (`public static byte[] (Context, String)`).
 */
internal object AzotaFirebaseCertDigestFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    parameters = listOf("Landroid/content/Context;", "Ljava/lang/String;"),
    returnType = "[B",
    custom = { method, _ ->
        val instructions = method.implementation?.instructions
        if (instructions == null) {
            false
        } else {
            var hasSha1String = false
            var hasPackageInfoSignatures = false
            for (instruction in instructions) {
                val reference = (instruction as? ReferenceInstruction)?.reference ?: continue
                if (reference is StringReference && reference.string == "SHA1") {
                    hasSha1String = true
                } else if (
                    reference is FieldReference &&
                    reference.definingClass == "Landroid/content/pm/PackageInfo;" &&
                    reference.name == "signatures"
                ) {
                    hasPackageInfoSignatures = true
                }
                if (hasSha1String && hasPackageInfoSignatures) break
            }
            hasSha1String && hasPackageInfoSignatures
        }
    },
)

/**
 * Verifies that [method] has at least [minRegisters] registers and that every smali parameter
 * index in [smaliParamIndices] maps to a 4-bit register (`v0..v15`).
 */
internal fun requireMethodRegistersAndParamBelow16(
    method: MutableMethod,
    minRegisters: Int,
    vararg smaliParamIndices: Int,
) {
    val descriptor = "${method.definingClass}->${method.name}(${method.parameterTypes.joinToString("")})${method.returnType}"
    val impl = method.implementation
        ?: throw PatchException("Method $descriptor has no implementation")
    if (impl.registerCount < minRegisters) {
        throw PatchException(
            "Method $descriptor has ${impl.registerCount} registers, expected at least $minRegisters",
        )
    }
    val totalParamWords = (if (AccessFlags.STATIC.isSet(method.accessFlags)) 0 else 1) +
        method.parameterTypes.sumOf { if (it.toString() == "J" || it.toString() == "D") 2 else 1 }
    for (index in smaliParamIndices) {
        if (index !in 0 until totalParamWords) {
            throw PatchException(
                "Method $descriptor param p$index is out of bounds " +
                    "(registerCount=${impl.registerCount}, totalParamWords=$totalParamWords)",
            )
        }
        val reg = impl.registerCount - totalParamWords + index
        if (reg !in 0..15) {
            throw PatchException(
                "Method $descriptor param p$index resolves to v$reg " +
                    "(registerCount=${impl.registerCount}, totalParamWords=$totalParamWords), " +
                    "which is outside 0..15",
            )
        }
    }
}

/**
 * Resolves `LegacySharedPreferencesPlugin.clear(String, List)` structurally by signature
 * without relying on obfuscated R8 method names.
 */
internal fun MutableClass.findSharedPreferencesClearMethod(): MutableMethod =
    findSingleMethod("SharedPreferences clear(String, List)") { method ->
        method.returnType == "Z" &&
            method.parameterTypes.map { it.toString() } ==
            listOf("Ljava/lang/String;", "Ljava/util/List;")
    }

/**
 * Resolves the `NoScreenshotPlugin` method that disables screenshots (`Window.addFlags`).
 */
internal fun MutableClass.findNoScreenshotOffMethod(): MutableMethod =
    findNoScreenshotWindowFlagMethod("addFlags", "NoScreenshot screenshotOff()")

/**
 * Resolves the `NoScreenshotPlugin` method that re-enables screenshots (`Window.clearFlags`).
 */
internal fun MutableClass.findNoScreenshotOnMethod(): MutableMethod =
    findNoScreenshotWindowFlagMethod("clearFlags", "NoScreenshot screenshotOn()")

/**
 * Resolves the `NoScreenshotPlugin` method that registers Android 14+/15+ screenshot and
 * screen-recording callbacks.
 */
internal fun MutableClass.findNoScreenshotRegisterCallbacksMethod(): MutableMethod =
    findSingleMethod("NoScreenshot registerScreenCapture/Recording callbacks") { method ->
        method.returnType == "V" &&
            method.parameterTypes.isEmpty() &&
            method.invokesMethod(
                names = setOf("registerScreenCaptureCallback", "addScreenRecordingCallback")
            )
    }

private fun MutableClass.findNoScreenshotWindowFlagMethod(
    flagMethodName: String,
    description: String
): MutableMethod = findSingleMethod(description) { method ->
    method.returnType == "Z" &&
        method.parameterTypes.isEmpty() &&
        method.invokesMethod(
            definingClass = "Landroid/view/Window;",
            names = setOf(flagMethodName),
            parameterTypes = listOf("I"),
            returnType = "V"
        )
}

private inline fun MutableClass.findSingleMethod(
    description: String,
    predicate: (MutableMethod) -> Boolean
): MutableMethod =
    methods.singleOrNull(predicate)
        ?: throw PatchException("Could not resolve $description on $type")

private fun MutableMethod.invokesMethod(
    definingClass: String? = null,
    names: Set<String>? = null,
    parameterTypes: List<String>? = null,
    returnType: String? = null
): Boolean = implementation?.instructions?.any { instruction ->
    val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference
        ?: return@any false
    (definingClass == null || reference.definingClass == definingClass) &&
        (names == null || reference.name in names) &&
        (parameterTypes == null || reference.parameterTypes.map { it.toString() } == parameterTypes) &&
        (returnType == null || reference.returnType == returnType)
} == true
