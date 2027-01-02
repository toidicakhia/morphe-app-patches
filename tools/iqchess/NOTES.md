# IQChess 2.5.5 — patch reference notes

Verified against the Google Play split bundles for `org.iqchess.iqchess`
2.5.5 (versionCode 283):

- base APK, arm64-v8a: SHA-256 `4478fd85822e3574c4af8476440d52da3b3e8ef128dc37b63d0c597457183e55`
- base APK, x86_64: SHA-256 `2073e9007f6db95cfed036d852caa788dd674f17e558e9555496381d3be98c5f`
- base APK, armeabi-v7a: SHA-256 `88fafe56100f4e6c902af097c7fff5b1e0c2a3edc23700e490050793a529280a`
- signing certificate SHA-256: `4e4d7480b31283774977c8acb033c4f07918fe81707fdbc1c0150ecd5dbf5a70`
- signing certificate SHA-1: `d309e880ed90a1a07b76a80b7e9d7dec8f5f42f7`

The base APKs share byte-identical `classes*.dex` and Flutter assets; only
`AndroidManifest.xml` (minSdk 24/29/32, Play derived split id) and
`resources.arsc` differ. Fingerprints were verified against all three base
APKs; `APKS` compatibility pins minSdk 24 (the armeabi-v7a floor).

## PairIP

IQChess ships PairIP 1.x license-only (`com.pairip.application.Application`,
`com.pairip.licensecheck.*`, 48 classes). There is no `SignatureCheck`,
`VMRunner` or `StartupLauncher`. `Bypass PairIP` calls the shared
`bypassPairIpLicenseClient(includeLocalChecks = true, minRequired = 4)` helper
and changes 2 of 14,701 classes in the base DEX.

## Telemetry and privacy

- `Disable analytics / telemetry`: manifest metadata disables Firebase
  Analytics, Crashlytics and Sessions plus Facebook automatic app events and
  advertiser-ID collection. It removes the three AppMeasurement components and
  the Analytics Connector registrar, while keeping Firebase Messaging (FCM),
  Firebase Installations/Transport and the ad-mediation components.
- `Remove ad ID permissions`: removes `AD_ID`, the four
  `ACCESS_ADSERVICES_*` permissions and `BIND_GET_INSTALL_REFERRER_SERVICE`.
- `Trust user certificates` (opt-in): creates `res/xml/network_security_config.xml`
  trusting user CAs. Dart/Flutter HTTP still uses the system CA store, so this
  only covers native Java/WebView traffic.
- `MicroG-RE support` (opt-in, build-time): standard GMS hooks with
  `includeCredentialManager = false` (the app bundles no
  `androidx.credentials` / native Google Sign-In), plus FCM package/authority
  rewrites and spoofed package/signature metadata. Requires an installed
  MicroG provider; Play Billing, Google Mobile Ads and server-verified
  rewarded ad grants are not expected to work on re-signed or de-Googled
  builds.

## Emulator validation

Morphe CLI (bundle `patches-1.16.6.mpp`) applied the default patches to the
x86_64 Play base APK without `--force` (`Changed 2 of 14701 classes`) and to
the armeabi-v7a base APK. Signed with a test key and installed as four split
APKs (`install-multiple`).

Android 16 x86_64 emulator (`sdk_gphone64_x86_64`, `-gpu host`, llvmpipe
renderer):

- cold start `TotalTime=281 ms`; `firstFlutterFrame=197`, `topResumedActivity`
  is `org.iqchess.iqchess/.MainActivity`, process stays alive;
- onboarding → **Skip** → home → **Play vs Bot** → **White** → **Start**;
  played `e2-e4` and the on-device engine answered `e6` (UI shows `1. e4 e6`);
- logs show `FA: App measurement disabled via the manifest`,
  `FirebaseSessions: Sessions SDK disabled through data collection`, and
  `Facebook: AdvertiserIDCollectionEnabled is currently FALSE`; no FATAL or
  PairIP/license messages;
- `Trust user certificates` and `MicroG-RE support` builds also applied,
  installed and reached `MainActivity` (no MicroG provider was installed for
  the latter; push and ads were not exercised).

The armeabi-v7a base APK was also patched and signed offline with the same
3-patch selection; its install on the shared Android 14 SM-A135F device did
not complete during this run because another install was occupying the
device. An earlier armv7 PairIP-only build did install and launch on that
device through onboarding and the home screen. Signed-in, billing, push and
rewarded-ad flows remain untested; they require accounts, Play billing and a
real device.

## Not included

`Remove ads`, `Unlock premium` and AI token patches are intentionally omitted:
the app only shows rewarded video ads whose rewards are granted after AdMob
server-side verification (`/api/ads/click`, AdMob `/verify`), and
subscriptions/tokens are validated server-side through AppSync/DynamoDB and
Stripe/Play/Apple purchase tokens.
