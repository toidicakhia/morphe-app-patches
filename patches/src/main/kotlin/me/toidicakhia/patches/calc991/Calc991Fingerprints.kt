package me.toidicakhia.patches.calc991

import app.morphe.patcher.Fingerprint

/**
 * Central entitlement check used by every feature gate and ad loader. It
 * returns true for the paid flavor, when a purchase was verified in this
 * session, or when a valid license file exists on disk. The class and
 * method names are obfuscated in 7.7.8.345, so match them by signature.
 */
internal object PremiumCheckFingerprint : Fingerprint(
    definingClass = "Lygffpsehbd/h80/b;",
    name = "d",
    parameters = listOf("Landroid/content/Context;"),
    returnType = "Z"
)

/**
 * License-file check behind the premium flag. The file content is compared
 * against the per-install UUID written at first purchase. The settings
 * screen also uses it directly to show "Purchased" instead of "Free".
 */
internal object LicenseFileCheckFingerprint : Fingerprint(
    definingClass = "Lygffpsehbd/h80/e;",
    name = "c",
    parameters = listOf("Landroid/content/Context;"),
    returnType = "Z"
)

/**
 * PairIP signature check called from the PairIP Application wrapper in
 * attachBaseContext(). A repacked APK is signed with a different key, so the
 * check would throw before the app can start.
 */
internal object PairIpSignatureCheckFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/SignatureCheck;",
    name = "verifyIntegrity",
    parameters = listOf("Landroid/content/Context;"),
    returnType = "V"
)

/**
 * PairIP VM startup entry point, called from the static initializers of the
 * generated AppComponentFactory/CoreComponentFactory and the real
 * Application base class. It runs the encrypted startup program, which
 * populates the app's encrypted string constants and performs the license
 * check for this VM-based PairIP variant. The program must keep running, so
 * the patch prepends a helper that installs the PackageManager spoof, runs
 * the program with license failures swallowed, and marks launchCalled so
 * the original body skips its own invoke.
 */
internal object PairIpStartupLaunchFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/StartupLauncher;",
    name = "launch",
    parameters = emptyList(),
    returnType = "V"
)
