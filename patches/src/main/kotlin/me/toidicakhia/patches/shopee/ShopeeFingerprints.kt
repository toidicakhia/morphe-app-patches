package me.toidicakhia.patches.shopee

import app.morphe.patcher.Fingerprint
import com.android.tools.smali.dexlib2.AccessFlags

val ShopeeInAppUpdateResolveFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/inappupdate/a;",
    name = "a",
    parameters = listOf(
        "Lcom/shopee/inappupdate/store/a;",
        "Lcom/shopee/inappupdate/store/model/Version;",
    ),
    returnType = "Lcom/shopee/inappupdate/store/model/UpdateType;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL),
)

val ShopeeLegacyInAppUpdateFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/app/commonbiz/baseutils/inappupdate/internal/a;", name = "c", parameters = emptyList(),
    returnType = "Z", accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL))

val ShopeeRootCheckFingerprint = Fingerprint(definingClass = "Lcom/shopee/addon/application/impl/c;",
    name = "getJai1br3akOrR00ted", parameters = listOf("Landroid/content/Context;"),
    returnType = "Z", accessFlags = listOf(AccessFlags.PUBLIC))

// Legacy system-path / test-keys check (c() calls a()/b()). Matched by
// signature plus the unique "test-keys" literal in c(), because the holder
// class is R8-renamed per release (...infra/utils/t1 in 3.88.15).
val ShopeeLegacyRootCheckFingerprint = Fingerprint(name = "c",
    parameters = emptyList(), returnType = "Z",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    strings = listOf("test-keys"))

val ShopeeOkHttpPinnerCheckFingerprint = Fingerprint(definingClass = "Lokhttp3/CertificatePinner;", name = "check",
    parameters = listOf("Ljava/lang/String;", "Ljava/util/List;"),
    returnType = "V", accessFlags = listOf(AccessFlags.PUBLIC))

/**
 * SHPSSDK risk aggregation seam in 3.88.15. vvvvwvvvu.vwvvvwuwv(int) builds
 * the List<SPSAssessRisk> used by assessRisk, getRiskSync (31),
 * getExtRiskSync (1952), periodic callbacks and every app/RN/web bridge.
 */
val ShopeeShpssdkRiskFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/shpssdk/utils/uuwuuwuuu/vvvvwvvvu;",
    name = "vwvvvwuwv",
    parameters = listOf("I"),
    returnType = "Ljava/util/List;",
    accessFlags = listOf(AccessFlags.PUBLIC),
)

/**
 * ShpssInstall mini-report sender (String, int) in 3.88.15. Posts the
 * mini-token body to /mini/rp with retry types 1-6 (report() is type 3).
 */
val ShopeeShpssInstallReportFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/shpssdk/ShpssInstall;",
    name = "wwvvuvvuv",
    parameters = listOf("Ljava/lang/String;", "I"),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PRIVATE),
)

/**
 * ShpssInstall.getCustomData() in 3.88.15. Supplies miniUuid/miniToken to
 * ShopeeTrackerConfigInterface.getSecurityData() for UBT tracking events.
 */
val ShopeeShpssInstallCustomDataFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/shpssdk/ShpssInstall;",
    name = "getCustomData",
    parameters = emptyList(),
    returnType = "Ljava/util/Map;",
    accessFlags = listOf(AccessFlags.PUBLIC),
)

/**
 * wwwvwvwwu sync risk-token builder in 3.88.15. Backs
 * SHPSSDK.getRiskToken(Context) and the NativeUtil.getRiskToken JS bridge.
 */
val ShopeeRiskTokenFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/shpssdk/utils/wwwvwvwwu;",
    name = "vuvvwvwwu",
    parameters = emptyList(),
    returnType = "Ljava/lang/String;",
    accessFlags = listOf(AccessFlags.PUBLIC),
)

/** Async fallback risk-token builder in wwwvwvwwu (same class/manager). */
val ShopeeRiskTokenFallbackFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/shpssdk/utils/wwwvwvwwu;",
    name = "vvwvwvwwu",
    parameters = emptyList(),
    returnType = "Ljava/lang/String;",
    accessFlags = listOf(AccessFlags.PUBLIC),
)

/** Long-token builder in wwwvwvwwu; backs SHPSSDK.getLongToken() (op 65535). */
val ShopeeLongTokenFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/shpssdk/utils/wwwvwvwwu;",
    name = "wwvwwuwvv",
    parameters = emptyList(),
    returnType = "Ljava/lang/String;",
    accessFlags = listOf(AccessFlags.PUBLIC),
)

/**
 * Async risk-token delivery in wwwvwvwwu: (requestId, token) forwarded to
 * SPSRiskTokenCallback once the native op 59 request completes.
 */
val ShopeeRiskTokenCallbackFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/shpssdk/utils/wwwvwvwwu;",
    name = "vvwuvuwuu",
    parameters = listOf("Ljava/lang/String;", "Ljava/lang/String;"),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PRIVATE),
)

val ShopeeShpSslTrustFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/shpssdk/uuuvwwuuw/wwwuvvwvu/wwvwuwvuw/wwuuwwuvu\$uuuwwvwuu;",
    name = "checkServerTrusted", parameters = listOf("[Ljava/security/cert/X509Certificate;", "Ljava/lang/String;"),
    returnType = "V", accessFlags = listOf(AccessFlags.PUBLIC))

val ShopeeTrackerIsEnabledFingerprint = Fingerprint(definingClass = "Lcom/shopee/shopeetracker/ShopeeTracker;",
    name = "isEnabled", parameters = emptyList(), returnType = "Z", accessFlags = listOf(AccessFlags.PUBLIC))

val ShopeeEventLoggerLogActionFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/shopeetracker/eventhandler/EventLogger;", name = "logAction",
    parameters = listOf("Lcom/shopee/shopeetracker/model/UserAction;"),
    returnType = "V", accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL))

val ShopeeEventLoggerLogRealtimeFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/shopeetracker/eventhandler/EventLogger;", name = "logRealtimeUserBehaviorBuilder",
    parameters = listOf("Lcom/shopee/realtime/a;"),
    returnType = "V", accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL))

val ShopeeEventLoggerLogUserBehaviorFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/shopeetracker/eventhandler/EventLogger;", name = "logUserBehaviorBuilder",
    parameters = listOf("Lcom/shopee/ubt/model/b;"),
    returnType = "V", accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL))

val ShopeeEventLoggerSyncActionFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/shopeetracker/eventhandler/EventLogger;", name = "syncLogAction",
    parameters = listOf("Lcom/shopee/shopeetracker/model/UserAction;"),
    returnType = "V", accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL))

val ShopeeEventLoggerSyncDataListFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/shopeetracker/eventhandler/EventLogger;", name = "syncLogDataByType",
    parameters = listOf("I", "Ljava/util/List;"),
    returnType = "V", accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL))

val ShopeeEventLoggerSyncDataStringFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/shopeetracker/eventhandler/EventLogger;", name = "syncLogDataByType",
    parameters = listOf("I", "Ljava/lang/String;"),
    returnType = "Z", accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL))

val ShopeeEventLoggerSyncUserBehaviorFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/shopeetracker/eventhandler/EventLogger;", name = "syncLogUserBehaviorBuilder",
    parameters = listOf("Lcom/shopee/ubt/model/b;"),
    returnType = "V", accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL))

val ShopeeEventLoggerValidateStrategyFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/shopeetracker/eventhandler/EventLogger;", name = "validateStrategy",
    parameters = listOf("I"), returnType = "Z", accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL))

val ShopeeAppsflyerStartFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/app/biz/shopeecommonbiz/commonbiz/appsflyer/AppsflyerUtils;", name = "startAppsflyer",
    parameters = emptyList(), returnType = "V", accessFlags = listOf(AccessFlags.PUBLIC))

val ShopeeAppsflyerEnabledFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/app/biz/shopeecommonbiz/commonbiz/appsflyer/AppsflyerUtils;", name = "isEnabled",
    parameters = emptyList(), returnType = "Z", accessFlags = listOf(AccessFlags.PUBLIC))

val ShopeeAppsflyerSkippingFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/app/biz/shopeecommonbiz/commonbiz/appsflyer/AppsflyerUtils;",
    name = "isSkippingAppsFlyerInit", parameters = emptyList(),
    returnType = "Z", accessFlags = listOf(AccessFlags.PUBLIC))

val ShopeeFirebaseLogEventFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/app/biz/shopeecommonbiz/manager/FirebaseAnalyticManager;",
    name = "logEventSafely",
    parameters = listOf(
        "Landroid/content/Context;",
        "Ljava/lang/String;",
        "Landroid/os/Bundle;",
        "Ljava/util/Map;",
        "Z",
        "Ljava/lang/String;",
        "Ljava/lang/Long;",
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PRIVATE, AccessFlags.FINAL),
)

val ShopeeFirebaseLogLoginFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/app/biz/shopeecommonbiz/manager/FirebaseAnalyticManager;",
    name = "logLoginEvent",
    parameters = listOf(
        "Landroid/content/Context;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "J",
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC),
)

val ShopeeFirebaseLogSignUpFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/app/biz/shopeecommonbiz/manager/FirebaseAnalyticManager;",
    name = "logSignUpEvent",
    parameters = listOf(
        "Landroid/content/Context;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "J",
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC),
)

val ShopeeFirebaseSendDeepLinkFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/app/biz/shopeecommonbiz/manager/FirebaseAnalyticManager;",
    name = "sendDeepLinkData",
    parameters = listOf(
        "Landroid/content/Intent;",
        "Landroid/app/Activity;",
        "Lkotlin/jvm/functions/Function2;",
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC),
)

val ShopeeFirebaseTransferReferrerFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/app/biz/shopeecommonbiz/manager/FirebaseAnalyticManager;", name = "transferReferrer",
    parameters = listOf("Landroid/content/Intent;", "Landroid/app/Activity;"),
    returnType = "V", accessFlags = listOf(AccessFlags.PUBLIC))

val ShopeeFirebaseCollectionToggleFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/app/biz/shopeecommonbiz/manager/FirebaseAnalyticManager;",
    name = "setAnalyticsCollectionEnabled", parameters = listOf("Ljava/lang/Boolean;"),
    returnType = "V", accessFlags = listOf(AccessFlags.PUBLIC))

val ShopeeFirebaseAdPersonalizationFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/app/biz/shopeecommonbiz/manager/FirebaseAnalyticManager;",
    name = "allowAdPersonalizationSignals", parameters = listOf("Ljava/lang/Boolean;"),
    returnType = "V", accessFlags = listOf(AccessFlags.PUBLIC))

val ShopeeHomeFeedTransformFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/app/biz/home/js/handler/d;",
    name = "a",
    parameters = listOf(
        "Lorg/json/JSONArray;",
        "Lorg/json/JSONObject;",
        "Lorg/json/JSONObject;",
        "Z",
    ),
    returnType = "Lorg/json/JSONArray;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
)

val ShopeeLiveItemsFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/app/biz/home/ui/home/native_home/ShopeeLiveMappingRules;", name = "getItems",
    parameters = listOf("Lorg/json/JSONObject;", "Lorg/json/JSONObject;"),
    returnType = "Lorg/json/JSONArray;", accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL))

val ShopeeLiveAdsRefreshFingerprint = Fingerprint(
    definingClass = "Lcom/shopee/app/biz/home/ui/home/native_home/experiment/HomepageFeatureToggleManager;",
    name = "isHomepageRefreshLiveAdsEnable", parameters = emptyList(),
    returnType = "Z", accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL))

/**
 * Facebook LoginClient.Request primary constructor
 * (com.facebook.login.LoginClient$Request in 3.88.15). Stores the supplied
 * LoginBehavior into the request; the Facebook login patch forces the
 * stored value to WEB_ONLY before the original iput runs.
 */
val ShopeeFacebookLoginRequestFingerprint = Fingerprint(
    definingClass = "Lcom/facebook/login/LoginClient\$Request;",
    name = "<init>",
    parameters = listOf(
        "Lcom/facebook/login/LoginBehavior;",
        "Ljava/util/Set;",
        "Lcom/facebook/login/DefaultAudience;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Lcom/facebook/login/LoginTargetApp;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Lcom/facebook/login/CodeChallengeMethod;",
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR),
)

/**
 * GooglePlayServicesUtilLight.isGooglePlayServicesAvailable(Context, int)
 * in 3.88.15. GoogleApiAvailability, GoogleSignInClient and the bundled
 * AndroidX Credential Manager provider all delegate here, so returning
 * SUCCESS (0) makes every caller talk to the MicroG vendor package after
 * the GMS string rewrite instead of requiring stock Google Play services.
 * Pinned by the "GooglePlayServicesUtil" log tag plus the
 * "com.google.android.gms" literal.
 */
val ShopeeGooglePlayServicesCheckFingerprint = Fingerprint(
    definingClass = "Lcom/google/android/gms/common/GooglePlayServicesUtilLight;",
    name = "isGooglePlayServicesAvailable",
    parameters = listOf("Landroid/content/Context;", "I"),
    returnType = "I",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    strings = listOf(
        "GooglePlayServicesUtil",
        "com.google.android.gms",
    ),
)

/**
 * GoogleSignatureVerifier.zzb(PackageInfo, boolean) in 3.88.15. Validates
 * the GMS package certificate against Google's known signing certs; the
 * MicroG patch accepts the configured vendor GmsCore package before the
 * original check runs.
 */
val ShopeeGoogleSignatureVerifierFingerprint = Fingerprint(
    definingClass = "Lcom/google/android/gms/common/GoogleSignatureVerifier;",
    name = "zzb",
    parameters = listOf("Landroid/content/pm/PackageInfo;", "Z"),
    returnType = "Z",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL),
    strings = listOf(
        "com.android.vending",
        "com.google.android.gms",
    ),
)
