package me.toidicakhia.patches.vtvgo

import app.morphe.patches.all.misc.hex.hexPatch

/**
 * Native Dart AOT snapshots do not contain a checksum over string literals.
 * Both replacements keep the original byte length, so object-pool offsets and
 * the snapshot layout remain unchanged.
 */
private val ABI_PATHS = listOf(
    "lib/arm64-v8a/libapp.so",
    "lib/armeabi-v7a/libapp.so",
    "lib/x86/libapp.so",
    "lib/x86_64/libapp.so"
)

// VTVGo 12.12.01 ships only the two ARM ABI splits. Both contain two copies
// of each JSON key (the bare key and the toString label), so the premium
// replacement can target them without depending on x86 snapshots that are not
// distributed.
private val PREMIUM_ABI_PATHS = listOf(
    "lib/arm64-v8a/libapp.so",
    "lib/armeabi-v7a/libapp.so"
)

// Plain text: "/advertiser/v21.0/ads" and "/advertiser/v21.0/zzz".
private const val PRODUCT_AD_ENDPOINT = "2f616476657274697365722f7632312e302f616473"
private const val BLOCKED_PRODUCT_AD_ENDPOINT = "2f616476657274697365722f7632312e302f7a7a7a"

// Plain text: "sentry.vtvdigital.org" and "invalid.invalid.local".
private const val SENTRY_HOST = "73656e7472792e7674766469676974616c2e6f7267"
private const val INVALID_SENTRY_HOST = "696e76616c69642e696e76616c69642e6c6f63616c"

// Plain text: "isPremium" / "isVip" / "contentIds" and two same-length neutral
// keys for each. The snapshot stores each JSON key once as a bare string and
// once inside the class's toString label. Two different replacements are used
// so the second search reaches the bare key even when the toString label comes
// first in the file. The exact neutral spelling does not matter because the API
// response never contains it; the toString spelling is only used in debug
// output.
private const val PREMIUM_JSON_KEY = "69735072656d69756d"
private const val PREMIUM_JSON_KEY_1 = "78785072656d69756d"
private const val PREMIUM_JSON_KEY_2 = "79795072656d69756d"
private const val VIP_JSON_KEY = "6973566970"
private const val VIP_JSON_KEY_1 = "7878566970"
private const val VIP_JSON_KEY_2 = "7979566970"
private const val CONTENT_IDS_JSON_KEY = "636f6e74656e74496473"
private const val CONTENT_IDS_JSON_KEY_1 = "78786e74656e74496473"
private const val CONTENT_IDS_JSON_KEY_2 = "79796e74656e74496473"

/**
 * The product-ad repository requests /advertiser/v21.0/ads. Pointing it at a
 * non-existent path makes the request fail and the UI skips the ad slots.
 * This is best effort: promotional content embedded in other API responses
 * cannot be removed without patching the Dart snapshot.
 */
internal val vtvgoBlockProductAdsHexPatch = hexPatch(
    ignoreMissingTargetFiles = true,
    block = {
        ABI_PATHS.forEach { path ->
            PRODUCT_AD_ENDPOINT.asPatternTo(BLOCKED_PRODUCT_AD_ENDPOINT).inFile(path)
        }
    }
)

/**
 * Sentry's DSN is a single string literal in the Dart snapshot. Replacing the
 * host with an unresolvable one stops both Dart and native Sentry transports
 * from uploading events while keeping the DSN syntactically valid.
 */
internal val vtvgoSentryDsnHexPatch = hexPatch(
    ignoreMissingTargetFiles = true,
    block = {
        ABI_PATHS.forEach { path ->
            SENTRY_HOST.asPatternTo(INVALID_SENTRY_HOST).inFile(path)
        }
    }
)

/**
 * The live playback API returns a free "default" source mode and a paid
 * "1080p" mode. Every paid profile carries "isPremium": true and a non-empty
 * "contentIds" list, and the mode itself carries "isVip": 1. Dart reads those
 * keys when the player builds its quality menu and opens the upgrade sheet for
 * the FullHD row.
 *
 * Renaming the keys in the Dart snapshot makes the API model ignore the paid
 * values: "isPremium" and "isVip" decode as null, while "contentIds" falls back
 * to the empty list. That is the same shape as the free profiles in the
 * default mode, so the quality menu treats the paid rows as free. The
 * replacements keep the original byte length, so object-pool offsets and the
 * snapshot layout are unchanged.
 */
internal val vtvgoNeutralizePremiumFlagsHexPatch = hexPatch(
    ignoreMissingTargetFiles = true,
    block = {
        PREMIUM_ABI_PATHS.forEach { path ->
            PREMIUM_JSON_KEY.asPatternTo(PREMIUM_JSON_KEY_1).inFile(path)
            PREMIUM_JSON_KEY.asPatternTo(PREMIUM_JSON_KEY_2).inFile(path)
            VIP_JSON_KEY.asPatternTo(VIP_JSON_KEY_1).inFile(path)
            VIP_JSON_KEY.asPatternTo(VIP_JSON_KEY_2).inFile(path)
            CONTENT_IDS_JSON_KEY.asPatternTo(CONTENT_IDS_JSON_KEY_1).inFile(path)
            CONTENT_IDS_JSON_KEY.asPatternTo(CONTENT_IDS_JSON_KEY_2).inFile(path)
        }
    }
)
