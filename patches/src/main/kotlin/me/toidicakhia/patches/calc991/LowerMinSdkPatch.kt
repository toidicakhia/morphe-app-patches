package me.toidicakhia.patches.calc991

import app.morphe.patcher.patch.*
import me.toidicakhia.patches.shared.Constants.CALC991_APKS_COMPATIBILITY
import me.toidicakhia.patches.shared.Constants.CALC991_COMPATIBILITY
import org.w3c.dom.Element

private const val PATCH_NAME = "Calc991 Lower minimum Android version"
private const val ANDROID_MANIFEST = "AndroidManifest.xml"
private const val TARGET_MIN_SDK = "29"

/**
 * The Google Play XAPK declares minSdkVersion 32 (Android 12L), while the
 * vendor's own APKCube 7.8.4.99 split bundle supports Android 10 (API 29). Lower
 * the Play base APK manifest to 29 so it installs on Android 10/11 devices,
 * matching the vendor's supported floor. Experimental: only the base manifest
 * can be edited by a Morphe patch when the original config splits are reused
 * (the splits also declare minSdk 32), so apply it to the merged XAPK output
 * or the APKCube APKS build. Verified installing and running on Android 11
 * (API 30); API 29 and 31 are untested.
 */
@Suppress("unused")
val calc991LowerMinSdkPatch = patch(
    name = "Lower minimum Android version",
    description = "Lowers the Play XAPK manifest minSdkVersion from 32 (Android 12L) to 29 " +
        "(Android 10), the floor of the vendor's APKCube 7.8.4.99 build. Experimental: " +
        "apply to the merged XAPK output or the APKCube APKS build; stock Play config splits " +
        "still declare minSdk 32. Verified installing and running on Android 11 (API 30); " +
        "API 29 and 31 are untested.",
    default = false,
) {
    compatibleWith(CALC991_COMPATIBILITY, CALC991_APKS_COMPATIBILITY)
    dependsOn(pairIpBypassPatch)

    execute {
        document(ANDROID_MANIFEST).use { manifest ->
            val usesSdk = manifest.getElementsByTagName("uses-sdk").item(0) as? Element
                ?: throw PatchException("$PATCH_NAME: AndroidManifest.xml has no uses-sdk element")
            usesSdk.setAttribute("android:minSdkVersion", TARGET_MIN_SDK)
        }
    }
}
