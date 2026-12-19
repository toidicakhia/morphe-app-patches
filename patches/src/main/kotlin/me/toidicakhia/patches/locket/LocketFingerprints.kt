/*
 * Copyright (C) 2026 toidicakhia
 *
 * This file is part of morphe-app-patches.
 *
 * morphe-app-patches is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * morphe-app-patches is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with morphe-app-patches.  If not, see <https://www.gnu.org/licenses/>.
 */
// G.

package me.toidicakhia.patches.locket

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.literal
import app.morphe.patcher.string

import com.android.tools.smali.dexlib2.AccessFlags

internal object LocketUnsendWindowFingerprint : Fingerprint(
    definingClass = "Lzh8;",
    name = "w",
    parameters = listOf(
        "Lxg4;",
        "Ljava/lang/String;"
    ),
    returnType = "Z",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC)
)

internal object LocketGoldBadgeStateFingerprint : Fingerprint(
    definingClass = "Lws6;",
    name = "<init>",
    parameters = listOf(
        "Ljava/lang/Boolean;",
        "Ljava/lang/Boolean;"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR)
)

internal object LocketHistoryReactionSenderFingerprint : Fingerprint(
    definingClass = "Lnd;",
    name = "invokeSuspend",
    parameters = listOf("Ljava/lang/Object;"),
    returnType = "Ljava/lang/Object;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    filters = listOf(string("expanded_picker"))
)

internal object LocketReactToMomentRequestFingerprint : Fingerprint(
    definingClass = "Lkgc;",
    name = "<init>",
    parameters = listOf(
        "I",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Lhzg;",
        "Lhzg;"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR)
)

internal object LocketThemeInitFingerprint : Fingerprint(
    definingClass = "Lej9;",
    name = "<clinit>",
    parameters = emptyList(),
    returnType = "V"
)

internal object LocketPlayerVolumeFingerprint : Fingerprint(
    definingClass = "Lvt9;",
    name = "a",
    parameters = listOf(
        "I",
        "Ljava/lang/Object;"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

internal object LocketCallableInvokeFingerprint : Fingerprint(
    definingClass = "Lwr5;",
    name = "f",
    parameters = listOf(
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Lem3;"
    ),
    returnType = "Ljava/lang/Object;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

internal object LocketAppCheckTokenFingerprint : Fingerprint(
    definingClass = "Lap5;",
    name = "c0",
    parameters = emptyList(),
    returnType = "Lcom/google/android/gms/tasks/Task;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL, AccessFlags.DECLARED_SYNCHRONIZED)
)

internal object LocketShareComposerFingerprint : Fingerprint(
    definingClass = "Lel;",
    filters = listOf(string("Locket-share-"))
)

internal object LocketGroupMarkAsReadFingerprint : Fingerprint(
    definingClass = "Lgd;",
    name = "d",
    parameters = listOf(
        "Ljava/lang/String;",
        "J",
        "Lem3;"
    ),
    returnType = "Ljava/lang/Object;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

internal object LocketMarkMomentViewedFingerprint : Fingerprint(
    definingClass = "Lrt5;",
    name = "invokeSuspend",
    parameters = listOf("Ljava/lang/Object;"),
    returnType = "Ljava/lang/Object;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    filters = listOf(string("markMomentAsViewed"))
)

val LocketCertificatePinnerCheckFingerprint = Fingerprint(
    definingClass = "Lokhttp3/CertificatePinner;",
    name = "b",
    parameters = listOf(
        "Ljava/lang/String;",
        "Lkotlin/jvm/functions/Function0;"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

val LocketOkHostnameVerifierFingerprint = Fingerprint(
    definingClass = "Lokhttp3/internal/tls/OkHostnameVerifier;",
    name = "verify",
    parameters = listOf(
        "Ljava/lang/String;",
        "Ljavax/net/ssl/SSLSession;"
    ),
    returnType = "Z",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

val LocketCertDigestFingerprint = Fingerprint(
    definingClass = "Lo0h;",
    name = "y",
    parameters = listOf(
        "Landroid/content/Context;",
        "Ljava/lang/String;"
    ),
    returnType = "[B",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC)
)

internal object LocketProfileSupportSectionFingerprint : Fingerprint(
    definingClass = "Lyj6;",
    name = "invoke",
    parameters = listOf(
        "Ljava/lang/Object;",
        "Ljava/lang/Object;"
    ),
    returnType = "Ljava/lang/Object;"
)

internal object LocketMainActivityOnResumeFingerprint : Fingerprint(
    definingClass = "Lcom/locket/app/MainActivity;",
    name = "onResume",
    parameters = emptyList(),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

// 🐉 fingerprints-c123b3
internal object LocketMainActivityOnCreateFingerprint : Fingerprint(
    definingClass = "Lcom/locket/app/MainActivity;",
    name = "onCreate",
    parameters = listOf("Landroid/os/Bundle;"),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

internal object LocketMainActivityOnNewIntentFingerprint : Fingerprint(
    definingClass = "Lcom/locket/app/MainActivity;",
    name = "onNewIntent",
    parameters = listOf("Landroid/content/Intent;"),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

internal object LocketSentryAttachScreenshotFingerprint : Fingerprint(
    definingClass = "Lio/sentry/android/core/SentryAndroidOptions;",
    name = "setAttachScreenshot",
    parameters = listOf("Z"),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC)
)

internal object LocketMainApplicationOnCreateFingerprint : Fingerprint(
    definingClass = "Lcom/locket/app/LocketApplication;",
    name = "onCreate",
    parameters = emptyList(),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

internal object LocketConfigSnapshotFingerprint : Fingerprint(
    definingClass = "Ldq0;",
    name = "z0",
    parameters = listOf("Lmv5;"),
    returnType = "Lla5;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC)
)

internal object LocketWidgetAlarmScheduleFingerprint : Fingerprint(
    definingClass = "Lwd0;",
    name = "invokeSuspend",
    parameters = listOf("Ljava/lang/Object;"),
    returnType = "Ljava/lang/Object;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    filters = listOf(string("widget_refresh_periodic"))
)

/**
 * Home-screen widget renderer entry in 2.5.1 (`erg.j`, `qjg.j` in 2.4.1).
 * Takes `(Bundle, WidgetPresentation, WidgetImages, PendingIntent)` and returns
 * the built `RemoteViews`; `erg.a` holds the `Context`.
 */
internal object LocketWidgetRenderFingerprint : Fingerprint(
    definingClass = "Lkug;",
    name = "j",
    parameters = listOf(
        "Landroid/os/Bundle;",
        "Lptg;",
        "Lctg;",
        "Landroid/app/PendingIntent;"
    ),
    returnType = "Landroid/widget/RemoteViews;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

internal object LocketResourceFontFingerprint : Fingerprint(
    definingClass = "Ln00;",
    name = "f",
    parameters = listOf("Lo1d;"),
    returnType = "Landroid/graphics/Typeface;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

internal object LocketCameraStateInitFingerprint : Fingerprint(
    definingClass = "Lt72;",
    name = "<init>",
    parameters = listOf(
        "Lw42;",
        "Lc42;",
        "I",
        "Z",
        "Z",
        "Z",
        "Z",
        "Ljava/lang/Boolean;",
        "Lcb2;",
        "Ljava/lang/Boolean;",
        "Z",
        "Lti2;",
        "Ljava/lang/Boolean;",
        "I",
        "I",
        "Z"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR)
)

internal object LocketCameraControllerInitFingerprint : Fingerprint(
    definingClass = "Lza2;",
    name = "<init>",
    parameters = listOf(
        "Landroid/content/Context;",
        "Z",
        "Lw32;",
        "Lpp0;",
        "Lc42;",
        "Z",
        "Laj2;",
        "Lti2;",
        "Ldc4;",
        "Lk72;",
        "Lqi;",
        "Lkotlin/jvm/functions/Function0;"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR)
)

internal object LocketFeatureGatesFingerprint : Fingerprint(
    definingClass = "Lko9;",
    name = "x",
    parameters = listOf("Lla5;"),
    returnType = "Ljava/util/LinkedHashMap;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL)
)

internal object LocketGoldAccessInitFingerprint : Fingerprint(
    definingClass = "Lds6;",
    name = "<init>",
    parameters = listOf(
        "Z",
        "Ljava/util/Map;",
        "Z",
        "Z",
        "J",
        "J",
        "Ljava/util/Set;",
        "Ldu6;",
        "Ljava/lang/Long;",
        "Z"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR)
)

internal object LocketRecordingDurationCheckFingerprint : Fingerprint(
    definingClass = "Lza2;",
    filters = listOf(literal(10001))
)

internal object LocketCaptureTriggerDurationCheckFingerprint : Fingerprint(
    definingClass = "Lnj2;",
    name = "invoke",
    parameters = listOf("Ljava/lang/Object;"),
    returnType = "Ljava/lang/Object;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    filters = listOf(literal(10001))
)

internal object LocketCaptureStateInitFingerprint : Fingerprint(
    definingClass = "Lum2;",
    name = "<init>",
    parameters = listOf(
        "Z",
        "Z",
        "Lrrb;",
        "Lsb9;",
        "Z",
        "Z",
        "Ljava/lang/Integer;",
        "Z",
        "Z",
        "Ljava/lang/Long;",
        "Ljava/util/UUID;",
        "Landroid/graphics/Bitmap;",
        "Lw4c;",
        "Z",
        "Z",
        "Lgkg;",
        "J",
        "Z"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR)
)

internal object LocketGoldAccessFingerprint : Fingerprint(
    definingClass = "Lko9;",
    name = "v",
    parameters = listOf("Lla5;", "Lzs6;"),
    returnType = "Lds6;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL)
)

internal object LocketCameraJpegQualityFingerprint : Fingerprint(
    definingClass = "Lza2;",
    filters = listOf(string("jpegQuality"))
)

internal object LocketCameraConfigBuilderFingerprint : Fingerprint(
    definingClass = "Lb08;",
    name = "<init>",
    parameters = listOf("Lcea;", "B"),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR)
)

internal object LocketUseCaseCameraBindFingerprint : Fingerprint(
    definingClass = "Lx6g;",
    name = "b",
    parameters = listOf("Lq32;", "Lq32;", "Lz7g;", "Lz7g;"),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

internal object LocketCaptureFinalizeFingerprint : Fingerprint(
    definingClass = "Lpo4;",
    name = "c",
    parameters = listOf("Lmdb;", "Lkotlin/jvm/functions/Function1;"),
    returnType = "Lsb9;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    filters = listOf(string("image.jpg"))
)

internal object LocketCameraSettingsResolveFingerprint : Fingerprint(
    definingClass = "Lb12;",
    name = "a",
    parameters = listOf("I"),
    returnType = "Ldc4;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

internal object LocketCameraSetZoomRatioFingerprint : Fingerprint(
    definingClass = "Lj12;",
    name = "e",
    parameters = listOf("F"),
    returnType = "Lg99;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

internal object LocketMessageActionInitFingerprint : Fingerprint(
    definingClass = "Lqz9;",
    name = "<init>",
    parameters = listOf(
        "Ljava/lang/String;",
        "I",
        "Ljava/lang/String;",
        "Z",
        "Z",
        "Lkotlin/jvm/functions/Function0;"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR)
)

internal object LocketAmplitudeTrackFingerprint : Fingerprint(
    definingClass = "Llv;",
    name = "j",
    parameters = listOf(
        "Llv;",
        "Ljava/lang/String;",
        "Ljava/util/Map;",
        "I"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC)
)

internal object LocketAppsFlyerInitFingerprint : Fingerprint(
    definingClass = "Lcom/appsflyer/internal/AFa1ySDK;",
    name = "init",
    parameters = listOf(
        "Ljava/lang/String;",
        "Lcom/appsflyer/AppsFlyerConversionListener;",
        "Landroid/content/Context;"
    ),
    returnType = "Lcom/appsflyer/AppsFlyerLib;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

internal object LocketSentryAndroidInitFingerprint : Fingerprint(
    definingClass = "Lw13;",
    name = "a",
    parameters = listOf(
        "Landroid/content/Context;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Z",
        "Lhqa;",
        "Ljava/lang/String;",
        "D"
    ),
    returnType = "Lt7e;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC)
)

internal object LocketStoragePutFileFingerprint : Fingerprint(
    definingClass = "Luye;",
    name = "h",
    parameters = listOf(
        "Landroid/net/Uri;",
        "Ljye;"
    ),
    returnType = "Ld6g;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

internal object LocketFriendRowSubtitleFingerprint : Fingerprint(
    definingClass = "Lfx3;",
    name = "g",
    parameters = listOf(
        "Ljk7;",
        "Lfk7;",
        "Z",
        "Lso6;",
        "I"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL)
)

internal object LocketGroupUpdateApplierFingerprint : Fingerprint(
    definingClass = "Lbb7;",
    name = "invokeSuspend",
    parameters = listOf("Ljava/lang/Object;"),
    returnType = "Ljava/lang/Object;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

internal object LocketDirectMessageMapperFingerprint : Fingerprint(
    definingClass = "Ltq5;",
    name = "d",
    parameters = listOf(
        "Ljava/lang/String;",
        "Ljava/util/Map;"
    ),
    returnType = "Lxg4;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC)
)

internal object LocketCaptionLimitValidatorFingerprint : Fingerprint(
    definingClass = "Lpt9;",
    name = "f",
    parameters = listOf(
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "I",
        "Z",
        "Lkotlin/jvm/functions/Function0;"
    ),
    returnType = "Z",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC)
)

internal object LocketCaptionInputFilterFingerprint : Fingerprint(
    definingClass = "Lvhb;",
    name = "invoke",
    parameters = listOf("Ljava/lang/Object;"),
    returnType = "Ljava/lang/Object;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    filters = listOf(literal(200))
)

internal object LocketDeletedMomentsQueryFingerprint : Fingerprint(
    definingClass = "Lsf4;",
    name = "invokeSuspend",
    parameters = listOf("Ljava/lang/Object;"),
    returnType = "Ljava/lang/Object;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    filters = listOf(string("deleted_moments"))
)

internal object LocketCameraControlVisibilityFingerprint : Fingerprint(
    definingClass = "Lo12;",
    name = "a",
    parameters = listOf(
        "Z",
        "La5a;",
        "Z",
        "Ldc3;",
        "Lso6;",
        "I",
        "I"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL)
)

internal object LocketZoomControllerInitFingerprint : Fingerprint(
    definingClass = "Lj12;",
    name = "<init>",
    parameters = listOf(
        "Lk80;",
        "Le25;",
        "Ls06;",
        "Lr46;",
        "Laye;",
        "Lwuf;",
        "Lmn9;",
        "Lz4h;",
        "Le5h;",
        "Lqx1;",
        "Lf8g;",
        "Lk8g;",
        "Lklg;"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR)
)

internal object LocketLibraryImportLaunchFingerprint : Fingerprint(
    definingClass = "Lw7;",
    name = "invokeSuspend",
    parameters = listOf("Ljava/lang/Object;"),
    returnType = "Ljava/lang/Object;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

internal object LocketLibraryPickResultFingerprint : Fingerprint(
    definingClass = "Lhn;",
    name = "b",
    parameters = listOf("Ljava/lang/Object;"),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

internal object LocketVideoMediaPrepCheckFingerprint : Fingerprint(
    definingClass = "Lv3e;",
    name = "d",
    parameters = listOf("Lsb9;", "Ljava/lang/String;"),
    returnType = "Lhig;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

internal object LocketVideoUploadCheckFingerprint : Fingerprint(
    definingClass = "Lfe;",
    name = "invokeSuspend",
    parameters = listOf("Ljava/lang/Object;"),
    returnType = "Ljava/lang/Object;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

internal object LocketVideoTransformFingerprint : Fingerprint(
    definingClass = "Lt9d;",
    name = "g",
    parameters = listOf(
        "Ljava/io/File;",
        "Ljava/io/File;",
        "Ljava/io/File;",
        "I",
        "Z",
        "Lfm3;"
    ),
    returnType = "Ljava/lang/Object;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

internal object LocketVideoCropOutputCheckFingerprint : Fingerprint(
    definingClass = "Lmg5;",
    name = "invokeSuspend",
    parameters = listOf("Ljava/lang/Object;"),
    returnType = "Ljava/lang/Object;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

internal object LocketAudioEncoderFactoryFingerprint : Fingerprint(
    definingClass = "Lh24;",
    name = "f",
    parameters = listOf(
        "Ll86;",
        "Landroid/media/metrics/LogSessionId;"
    ),
    returnType = "Lq14;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

internal object LocketSendDurationCheckFingerprint : Fingerprint(
    definingClass = "Lbm;",
    filters = listOf(string("Gold access changed"))
)

internal object LocketZoomButtonFingerprint : Fingerprint(
    definingClass = "Lhb2;",
    name = "a",
    parameters = listOf(
        "Lcb2;",
        "Z",
        "Z",
        "La5a;",
        "Lkotlin/jvm/functions/Function0;",
        "Lkotlin/jvm/functions/Function0;",
        "Lso6;",
        "I"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL)
)

internal object LocketUploadBitmapWriteFingerprint : Fingerprint(
    definingClass = "Lef7;",
    name = "V",
    parameters = listOf(
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Landroid/graphics/Bitmap;",
        "Lakd;"
    ),
    returnType = "Logd;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    filters = listOf(string(".pending"))
)

internal object LocketDraftMediaWriteFingerprint : Fingerprint(
    definingClass = "Lv3e;",
    name = "c",
    parameters = listOf("Lsb9;", "Lzib;"),
    returnType = "Lu3e;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    filters = listOf(string(".pending"))
)

// 2.5.1 CameraX preview surface-provider delegation: Lp92.b(Lvcf;)V fetches
// Lutb.getSurfaceProvider() (field e holds the PreviewView).
internal object LocketPreviewProviderFetchFingerprint : Fingerprint(
    definingClass = "Lga2;",
    name = "b",
    parameters = listOf("Lvcf;"),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

internal object LocketPendingRecordingStartFingerprint : Fingerprint(
    definingClass = "Lds;",
    name = "G",
    parameters = listOf(
        "Ljava/util/concurrent/Executor;",
        "Lca2;"
    ),
    returnType = "Lhlc;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

internal object LocketWidgetPushHandlerFingerprint : Fingerprint(
    definingClass = "Lcom/locket/data/firebase/WidgetPushService;",
    name = "d",
    parameters = listOf("Ljava/util/Map;"),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

/**
 * Camera screen layout calculation in 2.5.1 (`gk2.a`, the BoxWithConstraints
 * content lambda): derives the preview side and the leftover spacing from
 * the maximum width/height budget. The Compact camera layout patch shrinks
 * the preview side when the budget goes negative on short cover displays.
 */
internal object LocketCameraLayoutFingerprint : Fingerprint(
    definingClass = "Lxk2;",
    name = "a",
    parameters = listOf(
        "Ljava/lang/Object;",
        "Ljava/lang/Object;",
        "Ljava/lang/Object;"
    ),
    returnType = "Ljava/lang/Object;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

/**
 * Stock right-controls content in 2.5.1 (`qk2.a`): the flip /
 * captions / close column rendered inside the capture footer. The
 * Compact camera layout patch skips its compose body on cover screens
 * so the stock flip camera button (the duplicated rotate control at
 * the bottom-right) is not emitted at all; the constructor still runs
 * the callback captures the rail needs.
 */
internal object LocketRightControlsContentFingerprint : Fingerprint(
    definingClass = "Lhl2;",
    name = "a",
    parameters = listOf(
        "Ljava/lang/Object;",
        "Ljava/lang/Object;",
        "Ljava/lang/Object;"
    ),
    returnType = "Ljava/lang/Object;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

/**
 * Floating top bar composable in 2.5.1 (`fe7.k`): the home header
 * (Rollcall / Friends pill / Profile avatar) drawn above the camera.
 * The Compact camera layout patch returns early on cover screens so
 * the header leaves the root column entirely instead of only being
 * covered by an opaque strip (upstream `headerHeight = 0`).
 */
internal object LocketFloatingHeaderFingerprint : Fingerprint(
    definingClass = "Lye7;",
    name = "k",
    parameters = listOf(
        "Z",
        "Ljava/lang/String;",
        "Z",
        "Lkotlin/jvm/functions/Function0;",
        "Lkotlin/jvm/functions/Function0;",
        "Lkotlin/jvm/functions/Function0;",
        "La5a;",
        "Z",
        "Z",
        "Ldc3;",
        "Ldc3;",
        "Lkotlin/jvm/functions/Function0;",
        "Lkotlin/jvm/functions/Function0;",
        "Lkotlin/jvm/functions/Function0;",
        "Lkotlin/jvm/functions/Function0;",
        "Ljava/lang/Integer;",
        "I",
        "Lkotlin/jvm/functions/Function0;",
        "Lso6;",
        "I",
        "I",
        "I"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL)
)

/**
 * Camera viewfinder composable in 2.5.1 (`xg7.a`, the synthetic
 * lambda invoked by the preview Box): its `AndroidView` modifier
 * clips the preview with a 60% `RoundedCornerShape`, which renders
 * as a circle on the square cover viewfinder. The Compact camera
 * layout patch lowers that corner percentage on cover screens so
 * the viewfinder is a rounded rectangle like the Split Studio
 * design (upstream `borderRadius = cameraWidth / 6.9`).
 */
internal object LocketPreviewShapeFingerprint : Fingerprint(
    definingClass = "Lph7;",
    name = "a",
    parameters = listOf(
        "Ljava/lang/Object;",
        "Ljava/lang/Object;",
        "Ljava/lang/Object;"
    ),
    returnType = "Ljava/lang/Object;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    filters = listOf(literal(0x42700000))
)

/**
 * Capture controls row in 2.5.1 (`cm2.a`): the gallery, shutter and flip
 * buttons laid out in a Box. The Compact camera layout patch substitutes
 * a Column policy on cover screens so the buttons stack vertically in
 * the side rail instead.
 */
/**
 * Capture footer content in 2.5.1 (`mk2.f`, the capture footer
 * AnimatedVisibility content): its root Column policy is created here.
 * The Compact camera layout patch flips the footer alignment to the
 * end edge on cover screens.
 */
internal object LocketCaptureFooterFingerprint : Fingerprint(
    definingClass = "Ldl2;",
    name = "f",
    parameters = listOf(
        "Ljava/lang/Object;",
        "Ljava/lang/Object;",
        "Ljava/lang/Object;",
        "Ljava/lang/Object;"
    ),
    returnType = "Ljava/lang/Object;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

/**
 * Right-controls button construction in 2.5.1 (`qk2.<init>` with the
 * flip/captions callbacks). The Compact camera layout patch captures
 * the flip callback from here for its cover rail overlay.
 */
internal object LocketFlipButtonInitFingerprint : Fingerprint(
    definingClass = "Lhl2;",
    name = "<init>",
    parameters = listOf(
        "Z",
        "Lkotlin/jvm/functions/Function0;",
        "Lkotlin/jvm/functions/Function0;",
        "Lwm2;",
        "Z",
        "Le3d;",
        "La60;",
        "La60;"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR, AccessFlags.SYNTHETIC)
)

/**
 * Host activity result callback in 2.5.1 (`z83.onActivityResult`, the
 * obfuscated ComponentActivity base of MainActivity). The Compact
 * camera layout patch intercepts the cover rail picker's request code
 * here and forwards the picked Uri to the captured stock callbacks.
 */
internal object LocketActivityResultFingerprint : Fingerprint(
    definingClass = "Lp93;",
    name = "onActivityResult",
    parameters = listOf(
        "I",
        "I",
        "Landroid/content/Intent;"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC)
)

/**
 * Preview-side controls construction in 2.5.1 (`fpg.<init>` carrying
 * the flash/retake/gallery callbacks). The Compact camera layout
 * patch captures those callbacks for its cover rail overlay.
 */
internal object LocketPreviewControlsInitFingerprint : Fingerprint(
    definingClass = "Ljsg;",
    name = "<init>",
    parameters = listOf(
        "Z",
        "Lwm2;",
        "Le3d;",
        "Lkotlin/jvm/functions/Function0;",
        "Lkotlin/jvm/functions/Function0;",
        "Z",
        "Ljava/util/List;",
        "Lkotlin/jvm/functions/Function0;",
        "Li49;"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR, AccessFlags.SYNTHETIC)
)

/**
 * Picker result dispatcher constructions in 2.5.1 (`sm.<init>` merged
 * synthetic callbacks). The Compact camera layout patch captures the
 * mode 6 (camera library import) instance from these constructors so
 * its cover rail picker can deliver picks to the stock handler.
 */
internal object LocketGmObjectInitFingerprint : Fingerprint(
    definingClass = "Lhn;",
    name = "<init>",
    parameters = listOf(
        "Ljava/lang/Object;",
        "B"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR, AccessFlags.SYNTHETIC)
)

internal object LocketGmZuInitFingerprint : Fingerprint(
    definingClass = "Lhn;",
    name = "<init>",
    parameters = listOf(
        "Lfw;",
        "Ljava/lang/Object;",
        "B"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR, AccessFlags.SYNTHETIC)
)

/**
 * Root screen composables carrying an inlined copy of the bottom
 * navigation dock in 2.5.1 (`ct7.c` and `s94.t`, each sizing the dock
 * pill with a 203dp width constant). The Compact camera layout patch
 * zeroes that width on cover screens, hiding the dock.
 */
internal object LocketDockOq7Fingerprint : Fingerprint(
    definingClass = "Ldu7;",
    name = "c",
    parameters = listOf(
        "Let7;",
        "Lkotlin/jvm/functions/Function2;",
        "Lkotlin/jvm/functions/Function0;",
        "La5a;",
        "F",
        "Ljava/lang/Float;",
        "Lkotlin/jvm/functions/Function0;",
        "Z",
        "Z",
        "Z",
        "Lso6;",
        "I",
        "I"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL)
)

internal object LocketDockLg2Fingerprint : Fingerprint(
    definingClass = "Lla4;",
    name = "t",
    parameters = listOf(
        "La5a;",
        "Lkotlin/jvm/functions/Function0;",
        "Lkotlin/jvm/functions/Function0;",
        "Lkotlin/jvm/functions/Function0;",
        "Lkotlin/jvm/functions/Function0;",
        "Z",
        "Ldc3;",
        "Z",
        "Z",
        "Lop7;",
        "Lso6;",
        "I",
        "I"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL)
)

/**
 * Capture footer construction in 2.5.1 (`rk2.<init>` carrying the
 * compose slot). The Compact camera layout patch captures that slot
 * for its compose rail overlay.
 */
internal object LocketSendFooterInitFingerprint : Fingerprint(
    definingClass = "Lil2;",
    name = "<init>",
    parameters = listOf(
        "Z",
        "Z",
        "Lwm2;",
        "Ldc3;",
        "La5a;",
        "Z",
        "Lzve;",
        "Lkotlin/jvm/functions/Function0;",
        "Lkotlin/jvm/functions/Function0;",
        "Lkotlin/jvm/functions/Function0;"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR, AccessFlags.SYNTHETIC)
)

/**
 * Send-action lambda construction in 2.5.1 (`b17.<init>` synthetic
 * five-arg constructor). Byte kind 22 is the stock send action whose
 * handler marks the send state and launches the upload pipeline.
 * The Compact camera layout patch captures that instance for its
 * compose rail overlay.
 */
internal object LocketSendActionInitFingerprint : Fingerprint(
    definingClass = "Lv17;",
    name = "<init>",
    parameters = listOf(
        "Ljava/lang/Object;",
        "Ljava/lang/Object;",
        "Ljava/lang/Object;",
        "Ljava/lang/Object;",
        "B"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR, AccessFlags.SYNTHETIC)
)

/**
 * Prepared-media state read in 2.5.1 (`xs7.h` casts the holder value
 * to `s79`). The Compact camera layout patch captures that holder so
 * its compose rail overlay can read the live prepared media.
 */
internal object LocketPreparedMediaReadFingerprint : Fingerprint(
    definingClass = "Lyt7;",
    name = "h",
    parameters = listOf("Lzqa;"),
    returnType = "Lsb9;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL)
)

/**
 * Send reactor lambda construction in 2.5.1 (`qf.<init>` synthetic
 * six-arg constructor). Byte kind 3 is the stock send reactor: it
 * marks the pending media, then invokes the send action with its
 * completion callback. The Compact camera layout patch captures
 * that instance for its compose rail overlay.
 */
internal object LocketSendReactorInitFingerprint : Fingerprint(
    definingClass = "Lig;",
    name = "<init>",
    parameters = listOf(
        "Ljava/lang/Object;",
        "Ljava/lang/Object;",
        "Ljava/lang/Object;",
        "Ljava/lang/Object;",
        "Ljava/lang/Object;",
        "B"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR, AccessFlags.SYNTHETIC)
)

/**
 * Video-mode sync effect construction in 2.5.1 (`yi2.<init>`
 * carrying the capture-mode state holders). Its mode holder is
 * synced into the capture controller by a stock effect; the
 * Compact camera layout patch captures the instance so the cover
 * rail long-press can set the holder to VIDEO before switching.
 */
internal object LocketVideoModeEffectInitFingerprint : Fingerprint(
    definingClass = "Loj2;",
    name = "<init>",
    parameters = listOf(
        "Z",
        "Z",
        "Lwm2;",
        "Lfn2;",
        "Z",
        "Lza2;",
        "Lzqa;",
        "Lzqa;",
        "Lzqa;",
        "Lep3;",
        "La60;"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR, AccessFlags.SYNTHETIC)
)

/**
 * Flash/retake button emit in 2.5.1 (`fpg.a`). On cover screens
 * the Compact camera layout patch skips it: the stock footer
 * column alignment leaves it peeking at the bottom-right corner
 * while the rail overlay already provides the flash toggle.
 */
internal object LocketFlashButtonFingerprint : Fingerprint(
    definingClass = "Ljsg;",
    name = "a",
    parameters = listOf(
        "Ljava/lang/Object;",
        "Ljava/lang/Object;",
        "Ljava/lang/Object;"
    ),
    returnType = "Ljava/lang/Object;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)

internal object LocketShutterRowFingerprint : Fingerprint(
    definingClass = "Lsm2;",
    name = "a",
    parameters = listOf(
        "F",
        "Lwm2;",
        "Lkotlin/jvm/functions/Function1;",
        "Lkotlin/jvm/functions/Function0;",
        "Llh2;",
        "Lkotlin/jvm/functions/Function1;",
        "Lkotlin/jvm/functions/Function2;",
        "Lkotlin/jvm/functions/Function0;",
        "Lso6;",
        "I"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL)
)

/**
 * Stock Photo/Video mode pill (`ug8.b`, tagged `"camera-mode-selector"` /
 * `"camera-mode-knob"`). Skipped on cover screens because the cover rail
 * overlay draws its own Photo/Video pill synced with tap-to-record.
 */
internal object LocketCameraModeSelectorFingerprint : Fingerprint(
    definingClass = "Lsfa;",
    name = "b",
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL),
    filters = listOf(
        string("camera-mode-selector"),
        string("camera-mode-knob")
    )
)

/**
 * History viewer BoxWithConstraints body (`sn7.a`). Computes the card side
 * length (`cardSize`) from width only and places the reply/activity bar at
 * `navBar + 102dp`. On cover screens the Compact camera layout patch clamps
 * `cardSize` to the available height and tightens the reply bar offset.
 */
internal object LocketHistoryViewerLayoutFingerprint : Fingerprint(
    definingClass = "Lno7;",
    name = "a",
    parameters = listOf(
        "Ljava/lang/Object;",
        "Ljava/lang/Object;",
        "Ljava/lang/Object;"
    ),
    returnType = "Ljava/lang/Object;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    filters = listOf(
        string("history-viewer-pager"),
        string("history-reply-closed-bar")
    )
)

/**
 * History card composable (`ok7.c`, tagged `"history-card-photo"` and
 * `"history-card-byline"`). Reserves `navBar + 158dp` at the bottom of its
 * Column; on cover screens the Compact camera layout patch tightens this to
 * match the lowered reply bar.
 */
internal object LocketHistoryCardLayoutFingerprint : Fingerprint(
    definingClass = "Lgl7;",
    name = "c",
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL),
    filters = listOf(
        string("history-card-photo"),
        string("history-card-byline")
    )
)

/**
 * History bottom accessories row (`rs7.a`, tagged `"home-history-accessories"`).
 * Renders the Gallery (view all lockets) and Share buttons at the bottom of the
 * History viewer. On Z Flip cover screens, the Compact camera layout patch moves
 * Share next to Gallery and adds a Move-to-top button on the right.
 */
internal object LocketHistoryAccessoriesFingerprint : Fingerprint(
    definingClass = "Lst7;",
    name = "a",
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL),
    filters = listOf(
        string("home-history-accessories")
    )
)

/**
 * Primary shared Compose Avatar composable in 2.5.1 (`ud7.k`, `ux7.c` in 2.4.1, with callers
 * across history, activity, chats, friends, and profile). `p0` is the avatar URL `String`,
 * `p4` is the Compose `Modifier` (`La5a;`, defaulted when `p14 & 8 != 0`).
 */
internal object LocketAvatarComposableFingerprint : Fingerprint(
    definingClass = "Lne7;",
    name = "k",
    parameters = listOf(
        "Ljava/lang/String;",
        "F",
        "J",
        "La5a;",
        "F",
        "Ljava/util/List;",
        "F",
        "Lo76;",
        "J",
        "Lbn6;",
        "Lso6;",
        "I",
        "I"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL)
)

/**
 * Secondary remote image composable in 2.5.1 (`xu9.e`, `gr9.e` in 2.4.1), used by group avatar
 * call sites (`group-byline-avatar`, `group-avatar-upload`). `p0` is the URL `String`, `p1` is
 * the key/tag `String`, and `p2` is the required Compose `Modifier` (`La5a;`).
 */
internal object LocketRemoteImageComposableFingerprint : Fingerprint(
    definingClass = "Ldw9;",
    name = "e",
    parameters = listOf(
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "La5a;",
        "Lkotlin/jvm/functions/Function0;",
        "Z",
        "Lhl3;",
        "I",
        "Z",
        "Ljava/lang/Integer;",
        "Lkotlin/jvm/functions/Function0;",
        "Z",
        "Lv18;",
        "Lso6;",
        "I",
        "I",
        "I"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL)
)

/**
 * CaptureViewModel constructor in 2.5.1 (`pm2.<init>`, `ql2.<init>` in 2.4.1).
 * Holds draft store (`b:Lpo4;`), session (`l:UUID;`), and `MutableStateFlow<Lem2>` (`m:Lrve;`).
 * Verified register layout in 2.5.1 `base.apk`: regs=17, locals=11, paramRegs=6, p0=v11.
 */
internal object LocketCaptureViewModelInitFingerprint : Fingerprint(
    definingClass = "Lfn2;",
    name = "<init>",
    parameters = listOf(
        "Lpo4;",
        "Lpp0;",
        "Lw32;",
        "Ldd4;",
        "Lk72;"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR)
)
