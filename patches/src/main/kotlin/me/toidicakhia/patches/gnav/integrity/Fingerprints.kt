package me.toidicakhia.patches.gnav.integrity

import app.morphe.patcher.Fingerprint
import com.android.tools.smali.dexlib2.AccessFlags
import me.toidicakhia.patches.gnav.GNAV_DEBUG_SIGNATURE_SHA256
import me.toidicakhia.patches.gnav.GNAV_SIGNATURE_SHA256
import me.toidicakhia.patches.gnav.referencesDescriptorSubstring

internal object SignatureCertCheckFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "Z",
    parameters = listOf("Landroid/content/ContextWrapper;"),
    strings = listOf(
        GNAV_SIGNATURE_SHA256,
        GNAV_DEBUG_SIGNATURE_SHA256,
    ),
)

internal object InvalidInstallGateFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "Z",
    custom = { method, _ ->
        method.parameterTypes.size == 1 &&
            method.referencesDescriptorSubstring("InvalidInstallActivity;")
    },
)

internal object PairipCheckLicenseFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "checkLicense",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
)

internal object PairipInitializeLicenseCheckFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "initializeLicenseCheck",
    returnType = "V",
    parameters = emptyList(),
)

internal object PairipIsLocalCheckPassedFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "isLocalCheckPassed",
    returnType = "Z",
    parameters = emptyList(),
)

internal object PairipPerformLocalInstallerCheckFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "performLocalInstallerCheck",
    returnType = "Z",
    parameters = emptyList(),
)
