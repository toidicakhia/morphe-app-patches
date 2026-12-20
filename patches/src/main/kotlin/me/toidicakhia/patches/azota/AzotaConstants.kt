package me.toidicakhia.patches.azota

import me.toidicakhia.patches.shared.Constants

/**
 * Shared metadata constants for Azota Student (`azt.azt`) patches.
 *
 * Target build: Azota Student 9.7.2 (versionCode 124, minSdk 27), distributed as an XAPK bundle
 * containing `azt.azt.apk`, `config.arm64_v8a.apk`, `config.xxhdpi.apk`, `config.en.apk`, and
 * `config.vi.apk`.
 */
object AzotaConstants {
    const val PACKAGE_NAME = "azt.azt"
    const val VERSION_NAME = "9.7.2"
    const val VERSION_CODE = 124
    const val MIN_SDK = 27
    const val APP_ICON_COLOR = 0x2361AE
    const val SIGNING_CERT_SHA256 =
        "5b2c91bbb6d1fa90f754c834cfa35a3baa03ac720100bdcfa18bb44c999034da"
    const val ORIGINAL_CERT_SHA1 = "4dd44e7559fee08dbee6be77f2c1348bd0c33c26"
    const val BASE_APK_SHA256 =
        "d31b28bfa4f3142a7d3777d6d882a1826dcd43bf737a2ad74ec0b2d87bf92d52"

    val COMPATIBILITY = Constants.AZOTA_COMPATIBILITY
}
