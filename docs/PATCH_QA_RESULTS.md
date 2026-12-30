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

# HTTP Sniffer 3.1.2-ad_mob checklist run

Environment: commit `4a252dc`, bundle `patches-1.16.4.mpp` (SHA-256 `bfac644cbc0af80a814847f4b4b844742e656d7484ba237e80cfef123c972170`, built with `./gradlew clean :patches:buildAndroid --no-daemon`), Morphe Desktop v2.9.0, dedicated AVD `http-sniffer-using` (Android 16 / API 36, `sdk_gphone64_x86_64`, x86_64 + arm64-v8a native bridge, 4GB RAM, 16GB data, 1080x2400 @ 420 dpi, en-US). Device serial `emulator-5556`; the existing `emulator-5554` was not touched. `/proc/meminfo` MemTotal is 4,013,808 kB and `/data` is 16G (14G free after install). The AVD is driven by `http-sniffer-emulator.service` (enabled, active).

Input: APKPure XAPK `http-sniffer-3.1.2.xapk` (SHA-256 `ffb710c9625e1f3be8d5bf453b5d9b1654b8e97e659c98b32a61bb4573a1d98d`); base `com.anetcapture.mock.apk` 3.1.2-ad_mob (187) SHA-256 `2ae4ec5612cd1463607007968bd154efe930b3ad760d3fc0e8269982bf679669` matches the build constant; splits arm64_v8a `e39a048cca6a0edf358f2247f40d74798561d885984e6c0180b8661e09e32bbc` and xxhdpi `c4b89d2ae9c45639b1211eabcdfbf6bd0a31e6179039af5ac824f4dee79c2e2c`, re-signed with a fresh debug keystore. All 7 patches applied by default: `Bypass PairIP`, `Disable ads`, `Extra panel`, `Remove feature restrictions`, `Unlock AI Professional`, `Unlock VIP`, `Unlock themes`.

Build: patched default base SHA-256 `4a61805b6d2fe8eb9117201a15138f6bdde9f065c834b6805779ef04c7149094`; signed splits arm64_v8a `7785bf126e8023e75abbd1cbc6857e0f49e9c0f50f7ad5036925dd2307dced3f`, xxhdpi `8b529dc25a0e22b026387e061a9949f8546de5355e498348407a403130cc62b7`.

## Results

- **Bypass PairIP — PASS.** Patched build cold-launches to the privacy agreement, accepts both disclosures, and reaches MainActivity; themes, AI assistant, Extra panel, force-stop/relaunch and deep-link launches work, and logcat has no FATAL/ANR for the app. Stock baseline on the same image gets the PairIP `Security warning ... INT_001` dialog ("The app will exit for security reasons") after returning from Theme skins.
- **Disable ads — PARTIAL.** Stock More page shows a `MadOut2` banner with the Ad badge; the patched default build's More page has no banner ad. Interstitial and rewarded ads were not triggered in this session.
- **Extra panel — PASS.** The `HTTP Sniffer Extra` row is the last item on the More page and opens the bottom sheet; `httpsniffer://extra/open` resolves to `me.toidicakhia.extension.httpmock.HttpMockExtraActivity` and shows the same sheet. All four switches (Block ads, Unlock pro features, AI Professional, Unlock themes) default on. Turning AI Professional off wrote `<boolean name="httpmock_extra_ai_professional" value="false" />` to `shared_prefs/morphe_httpmock_extra.xml`; turning all four off persisted all four; force-stop/relaunch kept the states; Reset to defaults restored all four to true. Done and Back both close the sheet.
- **Remove feature restrictions — PARTIAL.** With defaults, VIP-labelled Text Decrypt opens its editor directly and Export / Import -> Export (HAR / Postman) opens the record-selection screen (`HarExportSelectAct`) instead of a VIP prompt. Forwarding, cURL copy, bulk domain rules and decrypt limits were not exercised (no captured request data / CA flow).
- **Unlock AI Professional — PARTIAL.** AI assistant opens; Add AI engine, Context management and Capabilities screens open; the decrypted payload's `Lo/ax2;->q()Lo/sn2;` now starts with `sget-boolean FLAG_AI_PROFESSIONAL` and returns a `PROFESSIONAL` entitlement when enabled. A Professional-gated AI action could not be executed because no provider/API key is configured.
- **Unlock themes — PASS.** Stock Theme skins shows non-Classic themes as `Professional member colors` with the VIP tag and Classic Purple `In use`. Patched build selects and applies Ocean Blue (`Current theme: Ocean Blue`, button becomes `Applied`); the blue theme persisted through force-stop/relaunch, and Forest Green was also applied later. No purchase prompt appeared.
- **Unlock VIP — PARTIAL (regression use PASS).** The More-page VIP badge is grey on stock and orange/gold on the patched build; VIP-labelled Text Decrypt and Export/Import open directly and the stock MadOut2 banner ad is gone. Tapping the orange VIP badge opens a `Tips` purchase dialog ending in `Billing service unavailable on device. (3)` because this image has no Play Store account; a real purchase/restore/cancel flow was not testable.

## Notes

- The runtime Extra switches for pro features, themes and AI do not re-lock those features while the static Unlock VIP patch is selected (all patches default): with all four switches persisted as false, Forest Green could still be applied. The VIP patch reports the PROFESSIONAL tier, so the flag-gated methods fall through to an allowed result. Worth deciding whether to gate the VIP helpers behind the flags too or document that Unlock VIP keeps these features on.

# HTTP Sniffer Remove feature restrictions — Chrome traffic rerun

Goal: rerun **Remove feature restrictions** with real captured traffic from Chrome (previously blocked because the history was empty).

Setup: same patched default build (base SHA-256 `4a61805b6d2fe8eb9117201a15138f6bdde9f065c834b6805779ef04c7149094`), AVD `http-sniffer-using` (serial `emulator-5556`), stock `com.android.chrome` on the same image. Started HTTP Sniffer VPN capture (accepted the VPN dialog; `tun0` 10.1.10.1, VPN network `VPN:com.anetcapture.mock`), chose the Chrome app as capture target, opened `http://example.com/` and `https://www.wikipedia.org/` in Chrome, then drove the tools with the captured records.

Captured data: 14 `com.android.chrome` records in `httpdatamodelv2` (including `http://example.com/` GET 200 577b, `http://example.com/s.js` GET 200 1.92kb, `https://example.com`, `https://www.wikipedia.org`, `https://update.googleapis.com`, `https://accounts.google.com`, Chrome component downloads). HTTPS requests show `SSL handshake failed` because the user CA cert was not installed (started capture via `Start Capture Directly`). The same records were visible in the Traffic Monitor list, filtered by `example.com`.

## Results

- **Copy cURL — PASS.** Detail More -> Copy cURL on the Chrome `http://example.com/` record showed the `Copied successfully!` toast with a curl clipboard preview (`curl 'http://example.com/' -H 'Upgrade-Insecure-Requests: 1' ...`); no VIP prompt.
- **Edit Mock — PASS.** Detail More -> Edit Mock -> named the rule and Confirmed: `Mock created` dialog, saved to Default Group; `HttpMockModelV2` now has 1 row.
- **Export / Import — PASS.** Export (HAR / Postman) -> Select All -> Export Selected -> HAR 1.2 -> saved `http_sniffer_20261230_013713.har.json` (5.1 MB) to Downloads; screen reported `Exported 14 entries` and the file contains the Chrome `example.com` requests. No VIP prompt.
- **Resend request — PASS.** Detail More -> Resend request returned the `Resend Request / 200 / http://example.com/` dialog with View details.
- **Edit and send request / HTTP Composer — PASS.** Detail More -> Edit and send request opened ComposerAct prefilled with the Chrome request (GET, URL, Chrome UA and headers); Send returned the `Edit and Send Request / 200 / http://example.com/` dialog.
- **Traffic Redirect (VIP) — PASS (UI unlocked).** More -> Traffic Redirect opened the full Redirect target dialog (server address, port, Python receiver script) with the VIP badge shown but no purchase prompt; Enable toggled to `Enabled`. Confirm without a target stayed on the form (no VIP block).
- **HTTP Webhook (VIP) — PASS (UI unlocked).** More -> HTTP Webhook opened the full config (endpoint, custom headers, URL match rule, payload options) and Enable toggled to `Enabled`; no purchase prompt.
- **Text Decrypt (VIP) — PASS.** Opened directly, entered `hello%20chromehello%20chrome` with URL Decode / RAW / UTF-8, result showed `hello chrome`, configuration count went 0 -> 1. No VIP prompt.

## Notes

- Bulk domain rules (`Add to domain blacklist` / bulk rule limit) and forwarding limits were not exercised in this rerun.
- Crash buffer during the run only contains `uiautomator` UI automation crashes (`UiAutomationService ... already registered!`), not HTTP Sniffer crashes.

# HTTP Sniffer Unlock AI Professional — AI chat and Professional action run

Environment: same patched default build (base SHA-256 `4a61805b6d2fe8eb9117201a15138f6bdde9f065c834b6805779ef04c7149094`), AVD `http-sniffer-using` (`emulator-5556`), Extra switches all `true` in `morphe_httpmock_extra.xml`.

Provider: no real API key was available, so a local Python stub served as an OpenAI-compatible Chat Completions endpoint on host port 18080, reached from the emulator as `http://10.0.2.2:18080/v1` (supports `/v1/models`, non-streaming and SSE `/v1/chat/completions`, and tool_calls). The stub only plays the model side; engine checking, entitlement, tool loading/execution, scope grants, confirmation cards and the native HAR export all ran in the patched HTTP Sniffer app.

## Setup

- AI assistant -> More -> Configure AI engine -> Add AI engine -> Custom server: Service address `http://10.0.2.2:18080/v1`, Local service checked, Engine name `Custom server`, Model ID `stub-model`, API protocol `OpenAI-compatible Chat Completions`. First save with `http://127.0.0.1:18080/v1` failed (`The provider is unavailable. Retry generation later.`); after changing the address to `10.0.2.2` and restarting the stub the engine check passed.
- Check connection: `Connected; tool execution supported`; steps `Text reply: Met`, `Streaming: Met`, `Tool call: Met`, `Tool result round trip: Met`. Saved engine row shows `Custom server — stub-model · Default ● Ready · 0 tokens used`.

## Results

- **AI chat + app tool execution — PASS.** New conversation, prompt `Search current capture for example.com`: `load_app_tools` with group `find_traffic` loaded 12 tools (`b01_search` ... `b06_locate`); `b01_search` first returned `SCOPE_REQUIRED`; tapped `Confirm access` -> `Confirm and send` (HTTP, All time) to grant one-time scope. Task resumed, `b01_search` returned `coverage: {isComplete:true, matchedCount:27, scannedCount:27, truncated:false}` with real captured Chrome records (for example the `http://example.com/` record `db0b0a10-83ef-41bb-9cdb-1903749bad6a`), and the task card showed `Completed · Search current HTTP traffic · Search`. A second prompt after requesting scope with the composer status chip (`HTTP, HTTP History, HTTP Read, DNS, WebSocket, SSE, gRPC, MQTT · Up to now`) also completed.
- **Professional-gated AI action `n02_export` — PASS.** `assets/ai/action-catalog.json` declares `n02_export` (HAR/Postman export) with `permission: professional` and `capabilityAccessPolicy: professional`; bytecode `Lo/ax2;->q()` returns `PROFESSIONAL` while `FLAG_AI_PROFESSIONAL` is true. Prompt `Export the example.com request as curl`: loaded group `organize_traffic` (includes `n02_export`), called `n02_export` with `refs=[{source:current,id:db0b0a10-83ef-41bb-9cdb-1903749bad6a}]`, `format=har`. After setting task scope (`Select App data` -> `By range` -> `All time`, `Select all` data types, `Save`), tapping `Continue execution` -> `Confirm and send` showed the confirmation card `Confirm this action · HAR / Postman · Export` with the `GET http://example.com/` record; tapping `Confirm` opened the Android DocumentsUI save dialog with `http_sniffer_20261230_021553.har.json` in Downloads. Saved the 2.1 KB file; it contains one HAR entry for `http://example.com/` with Chrome 133 User-Agent. Tool result: `{"status":"waiting_user","data":{"destination":"system_document","handoffId":"570f399e-a5b1-47c8-8b01-c206a045e310","handoffStatus":"returned","requiresRecheck":false}}`; UI card changed to `Completed · HAR / Postman · Export`. No Upgrade VIP prompt or `ENTITLEMENT_REQUIRED` block appeared.

## Notes

- `action-catalog.json` lists `n02_export` as the only action with `capabilityAccessPolicy: professional` and also marks `l03_enable`, `l03_send`, `m02_apply` as `permission: professional`; only `n02_export` was exercised.
- Because `Unlock VIP` is enabled by default and forces the `VipConfigModel` to `PERMANENT`/valid, the fallback path of `Lo/ax2;->q()` is also PROFESSIONAL when `FLAG_AI_PROFESSIONAL` is false, so the Extra `AI Professional` toggle is likely redundant while `Unlock VIP` is on (same overlap as the themes note; not re-verified in this run).

# HTTP Sniffer Remove feature restrictions — bulk domain, forwarding and decrypt rerun

Environment: same patched default build (base SHA-256 `4a61805b6d2fe8eb9117201a15138f6bdde9f065c834b6805779ef04c7149094`), AVD `http-sniffer-using` (`emulator-5556`). A host-side Python receiver on ports 18081 (raw TCP), 18082 (HTTP webhook) and 18083 (plain HTTP target) was reached from the emulator as `10.0.2.2`.

## Results

- **Bulk domain rules — PASS.** Data Manager -> Domain -> long-press `Domain Blacklist` -> `Add domain` dialog shows `Add multiple domains` and `Import from file`. Tapped `Add multiple domains`: label switches to `Domain list`, hint explains newline/space/comma/semicolon separators, counter updates live while typing. Entered `d1..d12.example`, a duplicate `d1.example`, `bad domain` and `d13.example`: counter reported `15 domains detected`; after `Add domain`, `Domain Blacklist` count went from 3 to 18 and `DomainModelV2` holds all 15 rows (`bad`, `domain`, `d1..d13.example`; duplicate `d1.example` collapsed, empty token skipped). The trash icon cleared all 18 rules after a `Tips: Are you sure you want to clear all?` confirm, leaving `DomainModelV2` with 0 rows.
- **Traffic Redirect (VIP) — PASS (real redirection).** More -> Traffic Redirect -> Enable, target `10.0.2.2:18081`: Confirm shows `Traffic redirect configuration saved` and prefs store `trafficForwardConfig` (`enabled:true`, `targetHost:10.0.2.2`, `targetPort:18081`) plus a history entry. With the tunnel up, Chrome opening `http://10.0.2.2:18083/emutest` was routed to port 18081: the receiver logged a plaintext `GET /emutest HTTP/1.1` with Chrome UA and 19 TLS ClientHello connections from Chrome, instead of reaching 18083 directly. Re-opening the dialog, turning Enable off and Confirm persisted `enabled:false` in `trafficForwardConfig`.
- **HTTP Webhook (VIP) — PASS (real delivery).** More -> HTTP Webhook -> Enable, endpoint `http://10.0.2.2:18082/hook`, URL match rule `example.com`, payload options on: Confirm shows `Webhook configuration saved`, prefs store `httpForwardConfig` and after force-stop/relaunch the dialog reopens with the same endpoint, rule and `Enabled` switch. With capture active and `example.com` removed from the Domain Blacklist, Chrome opening `http://example.com/whtest2` caused a `POST /hook` multipart upload (1583 bytes) containing the full request/response dump (`GET http://example.com/whtest2`, Chrome UA, headers, `HTTP/1.1 404 Not Found`), and `webhookSendHistory` recorded `statusCode:200, success:true` for that URL. Turning Enable off and confirming persisted `enabled:false` in `httpForwardConfig` (the dialog collapses to `Not enabled`). No VIP purchase prompt appeared.
- **Text Decrypt — PASS (second configuration).** Switched Algorithm from URL Decode to `Base64 Encode`, entered `hello-chrome`, ran `Text Decrypt`: Result `aGVsbG8tY2hyb21l`, and Configurations count went 1 -> 2 (`Base64 Encode · RAW · UTF-8`). No VIP prompt or config-count cap observed (no limit found in strings or code; not exhausted).
- **Forwarding / decrypt limits — NOT ENFORCED / not hit.** No quota, upgrade prompt or limit message appeared for domain rules (18 rules), webhook sends, redirect targets or decrypt configurations; no limit constant was found in the patch's pro-check surface (`hasProfessionalPermission` is the only gate).

## Notes

- Earlier failed webhook attempt was caused by the test setup: `example.com` was still in the Domain Blacklist and Request Blocking from the preceding bulk-domain test, so its traffic was not captured. After deleting those entries the webhook delivered normally.
- Cleanup: all test domain rules were cleared via Data Manager trash -> Confirm; the host receiver processes were stopped after the run.

---

# Azota Student 9.7.2 / 9.7.3 emulator run, partial results

Run date: 2026-12-29 UTC. Bundle 1.16.4 through Morphe Desktop 2.9.0, default selection plus the optional build-time groups below. No crashes or FATAL logcat entries were observed in any patched launch. All five cases are PARTIAL because the signed-in Azota pages (practice/test screens, azota.vn WebView settings, Firebase account flows, Google account sign-in) need a test account and a signed-in MicroG-RE account that were not available.

## Run metadata

- Commit `5b25da881bfa23d92278981c256d4b0e69cc1958`; bundle `patches-1.16.4.mpp` SHA-256 `03ffb91a8673dd6e03979e69dfcc4c9334f996a92e308b1e872d09dfb80c845d`; patcher `morphe-desktop-2.9.0-all.jar` SHA-256 `3da858a137836cf0c98499183320d8689a4df90c7fc62e560156ff6c9d4b54bd`.
- Device: Android 16 (API 36), Google APIs image `sdk_gphone64_x86_64` (x86_64 with ARM translation), AVD `azota-using` (4 GB RAM, 16 GB data, Pixel 8 profile 1080x2400 @ 420 dpi), headless KVM, locale `en-US` (Azota 9.7.2 app UI defaulted to Vietnamese). Launcher: NexusLauncher.
- Test signing key: `CN=Azota QA` (SHA-256 `8c106274ac2716216a99e70a98611e02ef8869468e8562d5461478fa9d60abe7`); APK splits from each XAPK were re-signed with it.
- 9.7.3 input XAPK (APKPure): base `azt.azt.apk` SHA-256 `3e6f84fdb9b7297e13012b1cb6996f7a345d5b62a216fe3af0ef21671feb136d`, splits `config.arm64_v8a`, `config.xxhdpi`, `config.en`, `config.vi`; versionCode 125. Outputs: default `0f91b2bb5759879228c8b6860c166f9c8410a3e622906ab4ef74fec984fe25a2` (Remove app-leave watcher, Spoof Firebase signing certificate, Patches settings); Allow screenshots `2d91b65650a95ad0397f38ed2f6f26898d1ba6adc5b0a3f78f56e3237650806c`; MicroG-RE `app.revanced` `505825838be160e40e5b3d375590168dbaa27ad5d5cbf1804ee043a0feca844f`, `com.mgoogle` `54539a0f073eb6c51dc03079e2151a35db150cf673cec4ccf7685f56c9d385b6`, `org.microg` `366b9a4af076523f48e0904a5709a297f79c79eaf537b38c6c9899eedf6b8e56`.
- 9.7.2 input XAPK (APKPure): base `azt.azt.apk` SHA-256 `d31b28bfa4f3142a7d3777d6d882a1826dcd43bf737a2ad74ec0b2d87bf92d52`, same split names; versionCode 124. Outputs: default `2e90ff07c50553219c2af78746ce1c717db89799e2dd026631dc3f27ce3037fc`; Allow screenshots `4c78e8ca773ba31a5335c43712485bb380e709f4eb31272493895a20a4168a82`; MicroG-RE `app.revanced` `b91d398bb2fc358ee55b3c7379b97ee7478bffdb241c4bf53e5b63451441bd19`.
- MicroG providers installed during the run:
  - ReVanced GmsCore `0.3.13.2.250932` (`app.revanced.android.gms`, APK SHA-256 `62119f040d629a9cd3225f280649a464936730c6466cafb5b9dd5ded14269a65`).
  - MicroG-RE `7.6.2` (`app.revanced.android.gms`, APK SHA-256 `8ef4773ac8238fc2ef4126b0765561e1969eee6d7e1777f1ebc67e59b1bc7046`).
  - MicroG-RE `8.0.1` / "Morphe MicroG" (`app.morphe.android.gms`, APK SHA-256 `6135a5cafbe2d28c75cb5de07e42a507d71b944635d8929ab5d540ed5ad73e82`). MicroG-RE 8.x changed the package name from `app.revanced.android.gms` to `app.morphe.android.gms`.
  - No `com.mgoogle.android.gms` or `org.microg.android.gms` provider was installed.

## Observed

- Stock 9.7.3 baseline: cold launch opened `com.pairip.licensecheck.LicenseActivity` with "Something went wrong / Check that Google Play is enabled..." and Close exited the app. Stock 9.7.2 was not run.
- Default patched 9.7.3 cold-launched to the onboarding page without the PairIP dialog. Default patched 9.7.2 showed the upstream "Cập nhật ứng dụng / Phiên bản mới đã có sẵn, vui lòng cập nhật để tiếp tục sử dụng." dialog on every cold launch; Back dismissed it to the login page.
- **Patches settings (9.7.3 and 9.7.2)**: `azotastudent://open?patches_settings=1` opened the bottom sheet from the documented deep link. Fresh installs showed badge `0/1`, all runtime switches off and sub-switches disabled; build-time rows showed PairIP Active, Firebase Active, MicroG Not applied (or `Active · <vendor>.android.gms` on MicroG builds); Credits showed author, repo, bundle 1.16.4, host app version and GPL-3.0. Language Auto/Tiếng Việt/English switched and persisted (`azota_display_language`). "Remove app-leave watcher" master prompt Cancel left prefs untouched; Turn on wrote `azota_app_leave_master=true` and enabled the sub-switches. Enabling all three watcher sub-switches wrote their prefs and badge `1/1`. "Clear exam logs now" cleared four seeded `FlutterSharedPreferences` keys (`flutter.exam_*`, `flutter.pending_test_logs`, `flutter.dead_test_logs`) and showed "Cleared 4 exam log entries."; "Clear exam logs on startup" cleared the same keys on the next cold launch when ON and left them when OFF.
- **Remove app-leave watcher (9.7.3 and 9.7.2)**: with the master and all sub-switches ON, HOME then relaunch returned to the app/settings screen without crash (9.7.2 checked after MicroG build, 9.7.3 on default build). No practice/exam activity was available to verify saved progress.
- **Allow screenshots (9.7.3 and 9.7.2)**: the build-time patch adds the "Allow screenshots" card with master off by default (badge `0/2`); Turn on prompt accepted, "Bypass FLAG_SECURE" and "Suppress capture callbacks" toggles enabled and wrote `azota_allow_screenshots_master`, `azota_bypass_flag_secure`, `azota_suppress_capture_callbacks`. Onboarding/login windows had no `FLAG_SECURE` flag even with bypass off, so the bypass effect could not be distinguished without a protected exam screen.
- **Spoof Firebase signing certificate (9.7.3 and 9.7.2)**: listed Active in build-time rows; every cold launch reached onboarding/login. Invalid `originalCertSha1=nothex` was rejected with warning "The option value \"nothex\" failed validation for originalCertSha1" and fell back to the default.
- **MicroG-RE support (9.7.3 and 9.7.2)**: `gmsCoreVendorGroupId` builds for `app.revanced`, `com.mgoogle`, `org.microg` and `app.morphe` all patched and rewrote the manifest package/permission/meta-data (`<vendor>.android.gms`); invalid and empty `spoofedSignatureSha1` fell back to the default `4dd44e...`. Note the preset dropdown lists only `app.revanced`, `com.mgoogle` and `org.microg`; MicroG-RE 8.x's new package `app.morphe.android.gms` had to be entered as the free-text vendor value `app.morphe` and patched/manifest-verified correctly (SHA-256 `0ad46efb1d50f5ab23768231de18ed36f159e74df8485f0a71de51120d7bb3ec`).
  - ReVanced GmsCore `0.3.13.2.250932`: build-time row `Active · app.revanced.android.gms` on 9.7.3 and 9.7.2. Tapping Google reached `app.revanced.android.gms` `ChimeraServiceProvider`/`GmsDummySvc` identitycredentials/signin with no crash, then logged `PlayServicesImpl: GMS Clear credential flow failed, calling fallback` and `Auth.Api.Identity.SignIn.API is not available on this device ... statusCode=API_DISABLED`; the login page stayed unchanged with no account picker because no Google account was signed in to MicroG.
  - **MicroG-RE `7.6.2` (`app.revanced.android.gms`) with `app.revanced` build, 9.7.3 and 9.7.2**: build-time row `Active · app.revanced.android.gms`; tapping Google opened MicroG's `AssistedSignInActivity` → `AuthSignInActivity` → `LoginActivity` "Add Account" screen (no crash). Tapping "Sign in" loaded the Google account page (`accounts.google.com/v3/signin/identifier?...flowName=EmbeddedSetupAndroid`) in the embedded browser via `GmsAuthLoginBrowser`. Stopped at the Google email prompt (no account entered).
  - **MicroG-RE `8.0.1` (`app.morphe.android.gms`) with `app.morphe` build, 9.7.3**: build-time row `Active · app.morphe.android.gms`; same `LoginActivity` → "Sign in" → `accounts.google.com` page as 7.6.2, no crash.
  - `com.mgoogle` and `org.microg` builds showed the matching `Active · <vendor>.android.gms` row; with no matching provider installed, Google tap logged `Unable to start service ... not found` / `API_UNAVAILABLE` and stayed on the login page without crash.

## PARTIAL / BLOCKED by case

- **Allow screenshots — PASS.** A/B on the signed-in Lịch sử exam from https://azota.vn/de-thi/n5anym: toggles ON removed `FLAG_SECURE` from the exam window and `screencap` captured the exam; toggles OFF restored `FLAG_SECURE` and the capture was all black (see "Link run" below).
- **MicroG-RE support — PASS on 9.7.2 `app.revanced` + MicroG-RE 7.6.2 (signed in end to end); PARTIAL on other variants.** Google Sign-In completed end to end back into a signed-in Azota session (see "Signed-in run" below). MicroG-RE `8.0.1` (`app.morphe`) reached the same Account picker and Google sign-in page but its signed-in completion was not finished, `com.mgoogle` and `org.microg` variants were only build/manifest-checked plus missing-provider behavior (no matching provider APK installed), and 9.7.3 is blocked by the upstream placeholder Firebase API key.
- **Patches settings — PASS (9.7.2 signed in; 9.7.3 pre-login).** Injected "Cài đặt bản vá 0/1" row confirmed on the signed-in account WebView page and opens the sheet; runtime toggles, confirm prompt, language switch/persistence, clear exam logs now/startup, build-time rows and Credits rows exercised. Credits link chips were displayed; external links not opened in the browser.
- **Remove app-leave watcher — PARTIAL (leave-detection bypass confirmed).** With the watcher ON and the exam page loaded after enabling it, HOME (15 s), another app (12 s), recents (12 s), notification shade (13 s) and screen lock (12 s) were not detected (no warning, `exam_log_seq` unchanged), while watcher OFF recorded a violation (+4 log entries) and showed the warning dialog; see "Leave-screen detection A/B" below. Outstanding: select answers, then verify saved answers/progress after resume and after background termination.
- **Spoof Firebase signing certificate — PARTIAL.** Signed-in Firebase Auth via Google on the re-signed 9.7.2 build worked (user id set, cold relaunch stayed signed in). Outstanding: FCM token/Remote Config and sign-out/sign-in cancellation flows not separately observed.

## Signed-in run (9.7.2, MicroG-RE 7.6.2, Google account keviiz9122@gmail.com)

After the account was added in MicroG-RE `7.6.2` (`app.revanced.android.gms`), Google Sign-In for the `app.revanced` MicroG build of 9.7.2
completed end to end:

- `azt.azt` login → Google → MicroG account picker ("Choose an account to continue to Azota Student", account Ruiz Kevin / keviiz9122@gmail.com) →
  `AuthSignInActivity` returned a Google `idToken` → `FirebaseAuth: Notifying id token listeners about user (...)`.
  Azota then asked "Email chưa được đăng ký. Bạn có muốn đăng ký để tiếp tục sử dụng tài khoản không?" → **Đăng ký** → notification permission Allow →
  Azota home screen signed in as **Ruiz Kevin** ("Hôm nay cần làm", Luyện tập / Bảng điểm / Đề đã mua, bottom nav Trang chủ / Được giao / Khóa học / Bảng tin).
  No crash/FATAL logcat entries during the signed-in session.
- **Patches settings**: the account page (tap avatar) rendered the injected **"Cài đặt bản vá 0/1"** row below "Đăng xuất"; tapping it opened the
  in-app Patches Settings bottom sheet (Vietnamese UI, `Cài đặt bản vá`, badge `0/1`, runtime + build-time sections). Toggling the "Remove app-leave
  watcher" master switch (Bật), its 3 sub-switches and "Web anti-watcher JS shim", then "Tải lại trang" (reload page) worked; the sheet closed and the
  account WebView reloaded signed in. Deep link `azotastudent://open?patches_settings=1` also opened the sheet while signed in.
- **Remove app-leave watcher**: created a Tự luyện practice set (Toán Khối 12, Bài 1 → "Tạo 2 đề", "Thi cuối kì 1 Toán Khối 12" → "Đề ôn luyện · 10 câu ·
  10 phút"). The exam screen opened (timer, Thí sinh: Ruiz Kevin, Câu 1..10, exit/submit buttons). With all watcher toggles ON, HOME then app relaunch
  returned to the same exam screen at the same question with the timer still running and no crash; exit sheet said "Bài làm đã lưu vẫn được giữ lại,
  nhưng đồng hồ làm bài vẫn tiếp tục chạy." Toggling the watcher master switch OFF and repeating HOME → relaunch showed the same visible behavior (exam
  stayed, timer continued). No answer was selected, so "saved progress" was only partially observed (the exam session itself survived background/resume).
- **Allow screenshots (signed-in exam)**: this 9.7.2 build has no Allow screenshots patch applied; during the practice exam `screenshot_pref.xml`
  `is_screenshot_on=false`, the MainActivity window had **no `FLAG_SECURE`** and `adb exec-out screencap` captured the exam content successfully.
  So Azota did not request screenshot protection on this practice exam, and the bypass effect of the Allow screenshots patch could not be distinguished
  there (the patch's toggles and build-time card were verified on the separate 9.7.3 / 9.7.2 Allow screenshots variants earlier).
- **Spoof Firebase signing certificate**: signed-in session ran through Firebase Auth on the re-signed APK (Firebase `SignInWithCredential` succeeded,
  FirebaseAuth user id set); cold launch and relaunch stay signed in. FCM/Remote Config behaviour not separately inspected.

## Link run (exam https://azota.vn/de-thi/n5anym, 9.7.2 Allow screenshots build)

The shared exam link resolves to **"1. Đề thi thử TN THPT môn Lịch sử - Liên trường THPT Nghệ An - Lần 1 - Năm 2026"** (mã `n5anym`, Lê Thị Trân Châu, Mở tự do, 50 phút, Trắc nghiệm, 28 câu) and was used for a second signed-in exam session.

- **External link**: `am start -a android.intent.action.VIEW -d https://azota.vn/de-thi/n5anym` opened Chrome (first-run skipped with "Use without an account"); the
  page loaded the exam and its "Mở app để thi" button handed off through an `azotastudent://open/...` deep link (`START u0 ... pkg=azt.azt
  cmp=azt.azt/.MainActivity`), landing on the in-app exam detail page for n5anym.
- **In-app entry**: "Nhập mã đề" → typing the full link `https://azota.vn/de-thi/n5anym` or just the code `n5anym` opened the same exam detail page (code search listed
  "1 kết quả"). "Dán link" opened the in-app search page (clipboard was empty on the emulator, so no auto-paste was observed).
- **Exam start**: the first "Bắt đầu làm bài" attempts hit Azota's "GIỜ CAO ĐIỂM / Hệ thống đang quá tải" page (Thử lại / Nâng cấp VIP / Quay lại); a later "Thử lại"
  started the exam (timer, "Thí sinh: Ruiz Kevin", 28 questions). Exit sheet reads "Thoát khỏi bài thi? — Bài làm đã lưu vẫn được giữ lại, nhưng đồng hồ làm bài vẫn tiếp tục
  chạy." with Ở lại / Thoát; "Ở lại" returns to the exam.
- **Allow screenshots — PASS (A/B on the same exam).** On this 9.7.2 build with the Allow screenshots patch, with *Bypass FLAG_SECURE* and *Chặn callback phát hiện chụp* ON, the
  exam window has **no `FLAG_SECURE`** (`fl=KEEP_SCREEN_ON LAYOUT_IN_SCREEN LAYOUT_INSET_DECOR SPLIT_TOUCH HARDWARE_ACCELERATED DRAWS_SYSTEM_BAR_BACKGROUNDS`) and
  `adb exec-out screencap` saved the full exam content (question text and answer options, 292 KB PNG). Turning both sub-switches OFF on the same APK and running exam restored
  `fl=... SECURE ...` and `screencap` returned an all-black ~16 KB PNG; the MicroG build without the patch showed the same `SECURE` flag and black capture on the earlier attempt.
  The capture-callback suppression itself was only verified at preference level (`azota_suppress_capture_callbacks=true`, toggles enabled/disabled correctly).
- **Watcher side observations (watcher master OFF during this run)**: opening the Patches Settings sheet over the active exam triggered Azota's own warning dialog "Cảnh báo — Bạn
  đã bị ghi nhận một lỗi do đã thoát màn hình thi quá 10 giây ..." (Đóng), and HOME → relaunch showed "Đã ghi nhận 1 lỗi khi thoát màn hình thi". Both happened with the
  "Remove app-leave watcher" master switch OFF.

## Leave-screen detection A/B (Remove app-leave watcher, exam n5anym)

Tested whether Azota notices leaving the exam screen while `FlutterSharedPreferences.xml` records exam violation entries
(`flutter.exam_log_seq_<examResultId>`) and shows its warning dialog: "Cảnh báo — Đã ghi nhận 1 lỗi khi thoát màn hình thi" / "Bạn đã bị ghi nhận một lỗi do đã thoát
màn hình thi quá 10 giây vì một trong các lý do sau: vuốt trên xuống hoặc thu nhỏ màn hình thi".

- **Watcher OFF (control):** HOME 15 s then relaunch on the first attempt (examResultId `576545968`) showed the warning dialog and raised
  `flutter.exam_log_seq_576545968` 9 → 13 (+4); switching to Settings for 12 s later showed the warning again and raised it 16 → 20 (+4).
- **Watcher ON but page already loaded while OFF:** toggling the watcher master on mid-exam (all 3 sub-switches already true) did not protect the already loaded page; pressing
  Back from the Patches Settings sheet over the exam still produced the "thoát màn hình thi quá 10 giây" warning and raised the sequence 13 → 16.
- **Watcher ON, fresh page (app restarted and a new attempt started via "Làm lại đề thi", examResultId `576583403`):** the new attempt's log key
  `flutter.exam_log_seq_576583403` had no entries (the old attempt's key stayed at 24). With the watcher master and all sub-switches ON, none of the following produced a warning
  dialog or a new log entry:
  - HOME for 15 s then relaunch → exam returned at the same question with the timer still counting.
  - Switch to the Settings app for 12 s then return to Azota.
  - Recents/overview screen for 12 s then return.
  - Notification shade expanded for 13 s then collapsed.
  - Screen locked with KEYCODE_SLEEP for 12 s, unlocked and returned.
  - Opening the Patches Settings bottom sheet over the exam and toggling Bypass FLAG_SECURE, then closing it.
- **Same fresh attempt, watcher master OFF (control):** switching to Settings for 12 s and returning showed "Đã ghi nhận 1 lỗi khi thoát màn hình thi" and created
  `flutter.exam_log_seq_576583403 = 4`.
- Conclusion: with the watcher enabled on a freshly loaded exam page, leaving the exam via HOME, another app, recents, notification shade or screen lock for >10 s is **not
detected** (no warning, no log entries); with the watcher OFF the same leave actions are detected and recorded. Note the JS shim applies at the next page load (labelled "Lần tải trang
kế" in Patches Settings), so toggling the watcher on during an active exam does not protect the already loaded page.

## Bugs

None confirmed.

## Notes

- **9.7.3 Firebase API key placeholder**: the 9.7.3 XAPK base APK (SHA-256 `3e6f84fdb9b7297e13012b1cb6996f7a345d5b62a216fe3af0ef21671feb136d`,
  the exact build the 9.7.3 fingerprints were verified against) has `google_api_key` = literal `***REMOVED***` in `resources.arsc` (and one
  `***REMOVED***` string in `libapp.so`). On this build Google login never completes: a MITM capture of the app's own Firebase request shows
  `POST https://www.googleapis.com/identitytoolkit/v3/relyingparty/verifyAssertion?key=***REMOVED***` answered with HTTP 400
  `API_KEY_INVALID` (`API key not valid`). 9.7.2 (base SHA-256 `d31b28bf...`) has a real API key and Google sign-in succeeds. This is an upstream
  APK/obfuscation artifact in the 9.7.3 sample, not patch-side, but it blocks end-to-end Google sign-in QA on 9.7.3.
- 9.7.2 prompts to update because it is older than the current store version; Back bypasses the dialog and the patched app continues to the login page.
- ReVanced GmsCore 0.3.13.2.250932 lacks the Identity SignIn API used by Azota (`API_DISABLED`); MicroG-RE 7.6.2 and 8.0.1 implement `IdentitySignInService` / `AssistedSignInActivity` and reach the Google sign-in page. Retest end-to-end with a real Google account in MicroG-RE.
- Evidence screenshots/UI dumps were captured locally under `/tmp/azota-973/` and are not committed.
