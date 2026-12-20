package me.toidicakhia.patches.htnct

import app.morphe.patcher.Fingerprint
import com.android.tools.smali.dexlib2.AccessFlags

/**
 * Cold-launch ad factory invoked by zr9. It builds the cold-start ad wrapper
 * from WelcomeData; returning before setup leaves the wrapper null and every
 * caller takes its existing no-ad branch.
 */
val HtNctColdAdFactoryFingerprint = Fingerprint(
    definingClass = "Lae3;",
    name = "l",
    parameters = listOf("Lht/nct/data/models/ads/WelcomeData;"),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC)
)

/**
 * Hot-launch ad factory invoked by zr9 and SplashActivity. Same contract as
 * the cold factory: callers null-check the wrapper it builds.
 */
val HtNctHotAdFactoryFingerprint = Fingerprint(
    definingClass = "Llt6;",
    name = "h",
    parameters = listOf("Lht/nct/data/models/ads/WelcomeData;"),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC)
)

/**
 * Banner container attach paths. hf.b attaches an already-built banner,
 * hf.e creates and loads a banner through the mediation SDK and hf.f swaps
 * the banner wrapper. Early return keeps getBannerAd() null so callers do
 * not reserve space for an ad view.
 */
val HtNctBannerAttachFingerprint = Fingerprint(
    definingClass = "Lhf;",
    name = "b",
    parameters = listOf("Lzw0;", "Landroid/app/Activity;"),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

val HtNctBannerLoadFingerprint = Fingerprint(
    definingClass = "Lhf;",
    name = "e",
    parameters = listOf("Lbx0;", "Lrl8;"),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

val HtNctBannerSwapFingerprint = Fingerprint(
    definingClass = "Lhf;",
    name = "f",
    parameters = listOf("Lzw0;", "Landroid/app/Activity;"),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

/**
 * App log uploader. kh8.v receives batched LogRequest records from the UI
 * and worker classes, formats them and hands them to kh8.q or the coroutine
 * worker. kh8.q is also called directly by q3 with queued records. Returning
 * early stops both queueing paths before any network upload is prepared.
 */
val HtNctLogBatchFingerprint = Fingerprint(
    definingClass = "Lkh8;",
    name = "v",
    parameters = listOf("[Lht/nct/data/models/log/LogRequest;", "Z"),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC)
)

val HtNctLogQueueFingerprint = Fingerprint(
    definingClass = "Lkh8;",
    name = "q",
    parameters = listOf("Ljava/util/List;"),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC)
)

/**
 * VIP state getters in f90 back all premium checks in the app. Forcing them
 * on makes h0() (paid VIP) and f0() (base VIP) true, i0() (overall VIP) true,
 * and p0() return a far-future expiry without touching stored preferences.
 */
val HtNctVipBaseFlagFingerprint = Fingerprint(
    definingClass = "Lf90;",
    name = "f0",
    parameters = emptyList(),
    returnType = "Z",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC)
)

val HtNctVipPayFlagFingerprint = Fingerprint(
    definingClass = "Lf90;",
    name = "h0",
    parameters = emptyList(),
    returnType = "Z",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC)
)

val HtNctVipOverallFlagFingerprint = Fingerprint(
    definingClass = "Lf90;",
    name = "i0",
    parameters = emptyList(),
    returnType = "Z",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC)
)

val HtNctVipExpiryFingerprint = Fingerprint(
    definingClass = "Lf90;",
    name = "p0",
    parameters = emptyList(),
    returnType = "Ljava/lang/String;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC)
)

/**
 * UserObject VIP getters feed n06's preference sync and UI account state.
 * The primary getters are patched alongside the legacy aliases so synced
 * preference values and in-memory user checks agree with f90's forced state.
 */
val HtNctUserVipGetIsVipFingerprint = Fingerprint(
    definingClass = "Lht/nct/data/models/UserObject;",
    name = "D1",
    parameters = emptyList(),
    returnType = "Z",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

val HtNctUserVipGetIsVipAliasFingerprint = Fingerprint(
    definingClass = "Lht/nct/data/models/UserObject;",
    name = "V",
    parameters = emptyList(),
    returnType = "Z",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

val HtNctUserVipGetIsBaseVipFingerprint = Fingerprint(
    definingClass = "Lht/nct/data/models/UserObject;",
    name = "v1",
    parameters = emptyList(),
    returnType = "Z",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

val HtNctUserVipGetIsBaseVipAliasFingerprint = Fingerprint(
    definingClass = "Lht/nct/data/models/UserObject;",
    name = "g0",
    parameters = emptyList(),
    returnType = "Z",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

val HtNctUserVipGetIsPayVipFingerprint = Fingerprint(
    definingClass = "Lht/nct/data/models/UserObject;",
    name = "A1",
    parameters = emptyList(),
    returnType = "Z",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

val HtNctUserVipGetIsPayVipAliasFingerprint = Fingerprint(
    definingClass = "Lht/nct/data/models/UserObject;",
    name = "m0",
    parameters = emptyList(),
    returnType = "Z",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

val HtNctUserVipExpireFingerprint = Fingerprint(
    definingClass = "Lht/nct/data/models/UserObject;",
    name = "q1",
    parameters = emptyList(),
    returnType = "Ljava/lang/String;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

val HtNctUserVipExpireAliasFingerprint = Fingerprint(
    definingClass = "Lht/nct/data/models/UserObject;",
    name = "n0",
    parameters = emptyList(),
    returnType = "Ljava/lang/String;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

val HtNctUserBaseVipTimeFingerprint = Fingerprint(
    definingClass = "Lht/nct/data/models/UserObject;",
    name = "w0",
    parameters = emptyList(),
    returnType = "Ljava/lang/String;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

val HtNctUserBaseVipTimeAliasFingerprint = Fingerprint(
    definingClass = "Lht/nct/data/models/UserObject;",
    name = "o0",
    parameters = emptyList(),
    returnType = "Ljava/lang/String;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

val HtNctUserPayVipTimeFingerprint = Fingerprint(
    definingClass = "Lht/nct/data/models/UserObject;",
    name = "a1",
    parameters = emptyList(),
    returnType = "Ljava/lang/String;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

val HtNctUserPayVipTimeAliasFingerprint = Fingerprint(
    definingClass = "Lht/nct/data/models/UserObject;",
    name = "p0",
    parameters = emptyList(),
    returnType = "Ljava/lang/String;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

val HtNctUserVipExpireEffectiveFingerprint = Fingerprint(
    definingClass = "Lht/nct/data/models/UserObject;",
    name = "E1",
    parameters = emptyList(),
    returnType = "Ljava/lang/String;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

/**
 * Google Play Services availability check (y06.b in 8.5.04). Returns
 * SUCCESS (0) so callers talk to the MicroG vendor package after GMS
 * string rewriting instead of failing without stock Google Play services.
 * Pinned by the log tag and both GMS package/version literals.
 */
val HtNctGooglePlayServicesCheckFingerprint = Fingerprint(
    returnType = "I",
    parameters = listOf("I", "Landroid/content/Context;"),
    strings = listOf(
        "GooglePlayServicesUtil",
        "com.google.android.gms",
        "com.google.android.gms.version"
    )
)

/**
 * GooglePlayServicesUtil service check (y06.c in 8.5.04): runs the
 * availability check above and throws when it reports an error. No-oping
 * it keeps a path that bypasses the availability check from crashing.
 */
val HtNctServiceCheckFingerprint = Fingerprint(
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
    strings = listOf(
        "GooglePlayServices not available due to error ",
        "GooglePlayServicesUtil",
        "Google Play Services not available"
    )
)

/**
 * Facebook LoginRequest constructor (com.facebook.login.q in 8.5.04).
 * Sets the login behavior field "a" to NATIVE_WITH_FALLBACK (1) and the
 * request state field "n" to 1; patched so field "a" becomes WEB_ONLY (4).
 */
val HtNctFacebookLoginBehaviorFingerprint = Fingerprint(
    definingClass = "Lcom/facebook/login/q;",
    name = "<init>",
    parameters = listOf(
        "Ljava/util/Set;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "I",
        "Ljava/lang/String;",
        "Ljava/lang/String;"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR)
)
