# Locket emulator run, partial results

Build under test: patched Locket 2.6.2 (vc 688) from /tmp/opencode/locket-262/locket-262-patched.apk, bundle 1.16.2, 89 patches applied. Emulator-5554, API 35, x86_64, logged in to a real account. No crashes in logcat during the run.

## PASS (observed)
- L012 grid: shows, not in saved photo
- L015 timer: 3s countdown, Cancel button, single capture
- L013/L113 viewfinder drawer: Grid, Timer, Mic, Drafts all open and work
- L072 mic toggle: toast "Mic OFF", icon changes (recording not tested)
- L074 drafts: photo draft saved, survives force-stop, opens, deletes with confirm (video draft not tested)
- L023 captions studio: card saved, count 1/16 persisted after force-stop (17th card, gradient types not tested)
- L093 location spoofer: preset applies; lat 999 clamps to 90; reset restores real
- L095 time spoofer: -6h applies; garbage text rejected; reset OK
- L094 streak spoofer: preset works; 99999 clamps to 36500; reset OK
- L030 default to back camera: rear (id 10) opened on 3/3 cold starts
- L016/L019/L038 zoom: front cycles stops; rear camera on this AVD is fixed 1x so no change is correct
- L065 history search: zero-match state and Show all work; bookmark toggles with toast
- L085 remote config explorer: snapshot searchable, shows gold/subscribe overrides
- L058/L105 gold keys: android_subscribe_gold_button_enabled=false, gold_subscription_override=true

## Possible bug
- L114 VIP auto-save prompt shows raw UID (XHa9pQI8KT6bPhA77aFM) instead of friend name "Lin" and would create Pictures/Locket/<UID>. Needs a retest and a stock comparison.

## Not tested
Everything else. Needs a second account, sending to real friends, a PIN/fingerprint, microphone/torch/ultrawide hardware, widgets, notifications, or rebuilding with default-off patches enabled (about 28 patches).

# 1.1.1.1 6.38.12 WARP patches run

All 16 patches tested with Tinydroid and `warp_1111_api36` (Android 16, GMS, ARM64 translation bridge, WARP connects for real), bundle 1.16.4. All 16 PASS after fixing the 3 bugs below (re-verified on the emulator).

## Bugs found (confirmed on device, fixed)

- **WARP-001 — Disable analytics / telemetry crashed the app.** `zzdq.<init>` returned right after the `Object` super call, leaving `AppMeasurementSdk` null, so `AnalyticsConnectorImpl.<init>` threw an NPE: the standalone build died right after onboarding and the default bundle logged `Failed to initialize Firebase` on every cold start. Fixed by stub-assigning `zzdq`'s final fields (`a`, `b`, `e`, `d`) before returning and no-oping `zzdq.i(zzdq$zza)`.
- **WARP-002 — Hide upsell and referral UI left most upsell visible.** Settings still showed the `Upgrade to to WARP+` banner and `Give your friends a faster Internet too` card, Account still showed the upgrade subtitle, `Upgrade to UNLIMITED` and share row, and the drawer still showed upsell copy. Fixed by hiding those views in `WarpSettingsActivity`, `AccountPersonalFragment` (+ observer) and the drawer fragments.
- **WARP-003 — Tunnel protocol picker checkmark stayed on Auto.** Forced `tunnelProtocol` was written to `AppConfiguration`, but the picker reads `WarpDataStore.e()` (`user_forced_tunnel_protocol`), which the patch never set. Fixed by falling back to the forced protocol in `WarpDataStore.e()`.

# NetMonster 5.5.0 checklist run

Environment: commit `5b25da8`, bundle `patches-1.16.4.mpp` (SHA-256 `03ffb91a8673dd6e03979e69dfcc4c9334f996a92e308b1e872d09dfb80c845d`), Morphe Desktop v2.9.0, dedicated AVD `netmonster_api36` (Android 16 / API 36, `sdk_gphone64_x86_64`, x86_64 + arm64-v8a translation, 1080x2400 @ 420 dpi, en-US). Device serial `emulator-5556`; the existing `emulator-5554` and `emulator-5560` were not touched.

Input: Uptodown XAPK `stock.bin` (SHA-256 `35e8e8b3ad48ebaf8216838bd415eabeb08c623445c4cdf4ea89ab0fbe66545f`); base `cz.mroczis.netmonster.apk` 5.5.0 (289) SHA-256 `ef3280991d5a71a19c1f70f8c86b568f364e062b24ad49165bdbf8e21457d64a`; splits arm64_v8a `1fc00ed5…` and xxhdpi `7a977ca9…`, re-signed with the debug key. All 3 patches applied by default.

Builds:
- default: `netmonster-5.5.0-default.apk`, SHA-256 `5588e83f4bd6f560cc2746d37bbe6602cc82f1578932e161f595b10dee2a7f67`
- alt option `mapsApiKey=AIzaSyTestKeyNetMonster000000000000000000`: `netmonster-5.5.0-altkey.apk`, SHA-256 `b47b7b070d9ad2de7f2318b29c47c243217ebabbd1ffc3bb3151dd705fbe0ef7`

## Results

- **Bypass PairIP — PARTIAL (regression use PASS).** Stock baseline cannot start on the non-Play image: PairIP `LicenseActivity` shows "Something went wrong" (missing Google Play), so stock workflow is BLOCKED. Patched build cold-launches to the permissions screen, then Live shows serving cell (T-MOBILE 310-260, 5G SA, CI/TAC/PCI/ARFCN/RSRP). Graphs, Log, Settings, Map, Menu all open; permissions granted; force-stop/relaunch works; no crash. NetMonster has no signed-in account or purchase-cancel flow, so those sub-observations are N/A.
- **Fix Google Maps — FAIL (NM-001).** Map tab renders controls, coordinates and overlays but a blank map. Logcat shows the patch's spoofed cert is active (`E9:4E:3A:FA:40:A5:4E:CE:E4:EE:F8:3F:58:03:93:50:7F:CD:20:5A`), yet Google rejects the app's embedded key `AIzaSyAaQ8_OCEcRi1BCa6cYiAnC6eVxjHGjFkU` with `Error requesting API token. StatusCode=INVALID_ARGUMENT` + `Authorization failure`. Spoofing the debug cert does not satisfy this key; app is signed with `EE:3B:5C…` (not the stock release cert `04:62:77…`). Alternate `mapsApiKey` build is applied correctly (logcat `API Key: AIzaSyTestKeyNetMonster000000000000000000`, same E9:4E cert), so option injection works, but a valid custom key test is BLOCKED (no Google Cloud Maps key available).
- **Unlock Premium — PARTIAL (regression use PASS).** Menu shows `NETMONSTER PREMIUM — Active till 12/29/2076, 12:52` (timestamp refreshes to current +50 years on each launch). Premium entry points work: Search opens search screen with technology filters; Car mode opens driving display; Database opens Download/Import/Export/Erase; Settings opens. Airplane-mode offline tap on MANAGE and normal navigation do not crash; force-stop/relaunch keeps premium. MANAGE is a no-op without Play Store/billing UI; eligible test account and purchase cancel/error flow not testable on this image.

## Bug

- **NM-001 — Fix Google Maps still fails authorization with default key.** The helper spoofs signing certificate to E9:4E (the debug cert baked into `NetMonsterHelper`), while Google rejects the embedded key for the resulting `(cert;package)` pair. Map stays blank. Needs either spoofing the stock release cert (`04:62:77:4E:7E:65:28:E8:E9:B5:4D:CE:58:24:F8:11:54:34:EB:7C`) or documenting/requiring a valid `mapsApiKey` from Google Cloud with Maps SDK for Android enabled and the chosen signing cert allowed.
