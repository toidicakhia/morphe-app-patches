# 1.1.1.1 6.38.12 — Tinydroid patch QA

> Emulator follow-up (warp_1111_api36, API 36, real GMS + ARM64 bridge, WARP connects): [WARP_EMULATOR_QA_RESULTS.md](WARP_EMULATOR_QA_RESULTS.md) — WARP-001/002/003 reproduced; all other patches PASS.

- Commit: `24086c9` (`main`), test branch `test/warp-1111-tinydroid-qa`.
- Bundle: `patches-1.16.4.mpp` (built with `./gradlew :patches:buildAndroid`), SHA-256 `f68c3eed05266ba46ab2308ee464f8ff60b0ad20b0dc54fe079e66bf38e64a23`.
- Patcher: Morphe Desktop 2.9.0 (`morphe-desktop-all.jar`).
- Stock input: `com.cloudflare.onedotonedotonedotone` 6.38.12 (5722), base APK SHA-256 `605a432c2bfb0d351920bd007ee4d97b4f72c386ddc0a4890dc6834ab87c3f92`, plus `config.arm64_v8a` / `config.xxhdpi` / `config.en` from the official XAPK, merged with APKEditor into `stock-merged.apk` SHA-256 `947cedfa54ad0ebb9c13ae68485fc1817bcb2d5ceb100f37ff1f5d62606a1142`.
- Device: Tinydroid (compatibility layer, Android 11 / API 30), 720x1280 @ 320dpi, arm64-v8a translation, locale en-US, no Google Play services, no MicroG. Tinydroid screen driven via `--serve` websocket + `adb`; screenshots checked with Tesseract OCR and manual review.
- Result: **14 PASS / 2 FAIL** (16 cases). Bugs: **WARP-001**, **WARP-002**, **WARP-003**.

## Test matrix

Each non-default patch was tested standalone (`--exclusive -e "<patch>"`) with its own build/install; default build was tested as a bundle. All patched builds were cold-installed fresh (`adb uninstall` then `install`), passed onboarding and reached MainActivity. Stock 6.38.12 was run through the same flows as baseline.

| Build | Enabled patches / options | Observed |
|---|---|---|
| `default` | default selection (5): Bypass SNI, Disable analytics, Disable crash reporting, Disable update nag, Spoof WARP+ unlimited | UI WARP+ UNLIMITED; connect OK; Advanced has Custom SNI + About; Settings/Account OK; **logs `Failed to initialize Firebase` + AnalyticsConnectorImpl NPE** (see WARP-001). |
| `analytics-only` | Disable analytics / telemetry | **FAIL WARP-001** — crash after onboarding, before MainActivity: `1.1.1.1 has stopped: java.lang.NullPointerException`. |
| `crash-only` | Disable crash reporting | FirebaseCrashlytics 0 log lines; no crashlytics/zendesk prefs; Send feedback -> interstitial -> tap Feedback returns to Settings instead of Zendesk `RequestActivity` (stock opens Zendesk). |
| `updatenag-only` | Disable update nag | AppUpdateManager e/g/h patched to `return-void`; no PlayCore `AppUpdateListenerRegistry` / `AppUpdateService onError(-9)` lines (stock/crash-only log has them). |
| `ssl` | Disable SSL pinning | network_security_config trust user+system with overridePins=true; CertificatePinner.check/check$okhttp return-void; connect OK, toggle off shows pause dialog. |
| `sni-only` / `sni-alt` / default | Bypass SNI censorship; `sniHostname=www.cloudflare.com` and `cdnjs.cloudflare.com` | Custom SNI row in Advanced; cancel keeps value; invalid `bad_host` rejected with `Enter 1-30 ASCII hostname characters`; valid `cdnjs.cloudflare.com` persisted in `warp_patches.xml`; Reset clears; Save & restart relaunches to MainActivity and creates `files/warp_sni/libwarp_mobile.so.arm64-v8a.so` containing `cdnjs.cloudflare.com` ×12 (build default www.cloudflare.com ×12); reopen shows cdnjs; About dialog works. `sni-alt` build default in Advanced/dialog hint is `cdnjs.cloudflare.com`, connect OK. |
| `dns-default` / `dns-custom` | Custom DNS resolver host; defaults vs `dohResolverHost=dns.google`, `dotResolverHost=dns.google` | static: DoH URL becomes `https://dns.google/dns-query` (appends nop'ed), DoT `d()` resolves `dns.google` through `WarpDnsResolver.resolveOne`, hostname verification literal `dns.google`, OkHttp `Dns.lookup` uses `WarpDnsResolver.resolve`. Runtime: Protocol options -> DNS over HTTPS selectable (`typeVer2=OVER_HTTPS`), WARP connect succeeds. |
| `endpoints-default` / `endpoints-blankapi` / `endpoints-custom` | Endpoint overrides; blank/default vs custom `warpEndpoint`/`dohEndpoint`/`apiEndpoint` | static: custom build rewrites AppConfiguration ctor p18/p19 + WarpModule API literal + BaseURLInterceptor to `*.example.com`; default/blank keep stock literals (`https://api.cloudflareclient.com`, `https://zero-trust-client.cloudflareclient.com`). Runtime: default/blank connect OK; custom fake endpoints show `Your device could not establish a connection. Contact your administrator for assistance.` (override clearly took effect). |
| `families-none` / `families-malware` / `families-both` | Force Families block type values none / block_malware / block_malware_adult | Static store default: NONE / BLOCK_MALWARE / BLOCK_MALWARE_ADULT. Runtime fresh install shows DNS settings initial value: None / Block Malware / Block Malware and Adult Content; Families radio matches; switching works (Block Malware -> pref `BLOCK_MALWARE`, then None -> pref `NONE`) and DNS settings label updates. |
| `hideupsell` / `hideupsell-ul` | Hide upsell and referral UI alone and with Spoof WARP+ unlimited | Drawer UNLIMITED subscribe button hidden vs stock; Account share row `Give your friends a faster Internet too` hidden vs stock. **FAIL WARP-002**: Settings still shows `Upgrade to to WARP+` banner and `Give your friends a faster Internet too` share card; drawer descriptive upsell text remains. DNS mode radio switches WARP -> DNS_1111 -> WARP (`app_mode` pref changes) = switch intact. |
| `managedevices` | Bypass manage-devices gate (regression) | RolePermissions ctor p1..p5 forced true; Account > Manage devices opens, lists device and shows 5-device quota (same visible flow as stock); no crash. |
| `posture` | Managed device posture bypass (regression) | TunnelEnablePolicyManager.b returns AppConfigurationStore flow; DeviceStateRequest ctor p3/p4=0. Runtime WARP connects, relaunch shows Connecting/Updating connection info, toggle off shows pause dialog. |
| `pq-disabled` / `pq-enabled` / `pq-downgrades` | Post-quantum toggle values disabled / enabled / enabled_with_downgrades | Static ctor p24 set to DISABLED / ENABLED / ENABLED_WITH_DOWNGRADES. Runtime `account_policy` + `remote_config` post_quantum = `disabled` / `enabled` / `enabled_with_downgrades`; connect succeeds. |
| `quiet` | Quiet VPN notification | Stock channel file: importance=2, sound `content://settings/system/notification_sound`, vibrationEnabled=false, showBadge=true. Quiet build after connect: importance=1, hasSound=false, vibrationEnabled=false, showBadge=false, no AudioAttributes. App connected OK. |
| `unlimited-only` / default | Spoof WARP+ unlimited UI | AccountData ctor p2=UNLIMITED; Main + Settings show WARP+ UNLIMITED; prefs `warp_account.account_type="unlimited"`; connect succeeds. |
| `tunnel-auto` / `tunnel-wg` / `tunnel-masque` | Tunnel protocol picker auto / wireguard / masque | ConnectionOptionsViewModel.c() return false => Tunnel protocol row visible in all builds and on stock; dialog lists Auto/MASQUE/WireGuard; prefs account_policy/remote_config `tunnel_protocol` = masque (auto/server default) / wireguard / masque; connect succeeds. **Bug WARP-003**: checkmark on Tunnel protocol screen always shows Auto even when Connection options row shows WireGuard/MASQUE. |
| `unlockmodes` | Unlock managed connection modes (regression) | System/static ctor p11=false,p13=false,p14=true,p17=true; runtime `account_policy` and `remote_config` contain `switch_locked:false, managed_mode:false, allow_mode_switch:true, allowed_to_leave:true`; connect succeeds and toggle off opens pause dialog. |
| `stock` | unpatched 6.38.12 baseline | Settings: 1.1.1.1 + WARP rows, Upgrade to to WARP+ banner, Give your friends share row, Account (WARP+, Key, Manage devices, Give your friends, Upgrade to UNLIMITED), Advanced (Help center, Send feedback, dark theme, Connection options, Diagnostics), DNS settings, Families None, Manage devices, Connect/Disconnect, Send feedback -> Zendesk RequestActivity. |

## Bugs to fix

### WARP-001 — Disable analytics / telemetry crashes app and breaks Firebase initialization

- Package/patch: `com.cloudflare.onedotonedotonedotone` / **Disable analytics / telemetry** (default on).
- Build under test: `patches-1.16.4.mpp` (SHA-256 `f68c3eed…`), standalone `analytics-only` build; also reproducible as a Firebase init error in `default` build.
- Device: Tinydroid Android 11 (no Google Play services), arm64-v8a.
- Initial state / steps:
  1. Install standalone build with only `Disable analytics / telemetry`.
  2. Launch, pass "What is WARP?" -> Accept terms.
  3. When MainActivity starts (update check raises `InstallException: ERROR_PLAY_STORE_NOT_FOUND`, handled via Rx/Timber), app crashes to home with `1.1.1.1 has stopped: java.lang.NullPointerException` (frequency: 2/2 fresh installs).
- Expected: analytics/Firebase event logging disabled, app starts normally.
- Actual: `zzdq.<init>(Context,Bundle)` returns immediately after `Object.<init>()` (patch injects `return-void` after super call), so field `zzdq.d` (`AppMeasurementSdk`) is never assigned (null). `AnalyticsConnectorRegistrar.lambda$getComponents$0` calls `zzdq.c(...)`, then `AnalyticsConnectorImpl.<init>(AppMeasurementSdk)` calls `Preconditions.h(p1)` on the null SDK and throws NPE. In `default` build the same failure logs `E App: Failed to initialize Firebase` + `NullPointerException at AnalyticsConnectorImpl.<init>` on every cold start. In standalone analytics-only (without Disable crash reporting) the update-nag error handler routes through `CloudflareTimberTree.h` -> `FirebaseCrashlytics.getInstance()` -> `FirebaseApp` init -> same NPE -> uncaught exception -> crash.
- Stock comparison: stock log shows `FA: App measurement initialized, version: 97001`, `FirebaseCrashlytics: Initializing ...`, `Saved version control info`; no NPE. Stock completes onboarding to MainActivity.
- Evidence:
  - `results/analytics-only_crash.txt`: `at com.google.firebase.analytics.connector.AnalyticsConnectorImpl.<init>:4`, `at com.cloudflare.app.helpers.CloudflareTimberTree.h:86`, `at com.cloudflare.app.domain.bugreporting.UncaughtExceptionHandlerWrapper.uncaughtException:13`; `crash: java.lang.NullPointerException: null reference`.
  - `results/default_fresh_logcat.txt`: `E App: Failed to initialize Firebase`, same `AnalyticsConnectorImpl.<init>` stack, `E App: at com.cloudflare.app.App.onCreate`.
  - Static decode of `analytics-only`: `zzdq.<init>` body is `invoke-direct {p0}, Ljava/lang/Object;-><init>()V` then `return-void`; `zzdq.c` still constructs `zzdq` singleton; `AnalyticsConnectorRegistrar` untouched.
- Suggested fix: do not early-return `zzdq.<init>` before `d` is set — either let it construct a stub `AppMeasurementSdk(this)` (as stock does even without GMS) and only no-op `zzdq.n/m/f` + dispatch lambdas, or also patch `AnalyticsConnectorRegistrar.lambda$getComponents$0`/`AnalyticsConnectorImpl` so the analytics connector component is absent/returns a no-op connector instead of passing null `AppMeasurementSdk`. Retest standalone `Disable analytics / telemetry` cold start to MainActivity and default bundle log for absence of `Failed to initialize Firebase`.

### WARP-002 — Hide upsell and referral UI leaves Settings upsell banner and referral card visible

- Package/patch: `com.cloudflare.onedotonedotonedotone` / **Hide upsell and referral UI** (default off).
- Build under test: standalone `hideupsell` (`--exclusive -e "Hide upsell and referral UI"`).
- Device: Tinydroid Android 11, arm64-v8a.
- Initial state / steps: fresh install > onboarding > MainActivity > hamburger > Settings (stock-equivalent free account).
- Expected (patch name/intent): upsell and referral UI hidden.
- Actual: Settings still shows blue `Upgrade to to WARP+` banner (`upgrade_to_warp` text) and `Give your friends a faster Internet too` share card; expanded bottom drawer still shows WARP+ upsell copy (`WARP+ sends your requests over carefully chosen routes... Upgrading is easy: you can subscribe to the UNLIMITED plan...`). Only the drawer `UNLIMITED` subscribe button and Account `shareWarpBtn` row are hidden (verified against stock screenshots: stock Settings/Account/drawer identical for those remaining elements; hideupsell Account row is gone).
- Root cause (static): `HideUpsellPatch.kt` only patches `WarpDrawerFragment`, `WarpPlusDrawerFragment`, `WarpPlusUnlimitedDrawerFragment` `onViewCreated`, plus `AccountPersonalFragment`/`observer`; the Settings banner and referral card live in `activity_warp_settings.xml` (`settingsBtn`/upgrade container, `get_premium_transfer_for_free` row) which is never touched, and the drawer explanatory text in `layout_drawer_warp_*` is not hidden either.
- Evidence: `hideupsell_settings.png` vs `stock_settings.png` (identical upsell banners), `hideupsell_account.png` vs `stock_account.png` (share row removed in hideupsell), `huret_ul_settings.png` (banners only disappear because Spoof WARP+ unlimited makes account unlimited, not because of hideupsell).
- Suggested fix: also patch `WarpSettingsActivity`/`activity_warp_settings` binding to hide the upgrade banner container and `get_premium_transfer_for_free` referral row/card (or set their visibility GONE in `onCreate`/`observe`), and hide the upsell description block in drawer fragments if the intent is all upsell UI. Verify on a free account (without Spoof WARP+ unlimited) that Settings, Account and expanded drawer contain no WARP+/UNLIMITED/upgrade/referral prompts while the 1.1.1.1/WARP mode radio still switches modes.

### WARP-003 — Tunnel protocol picker checkmark stays on Auto when a forced protocol option is set

- Package/patch: `com.cloudflare.onedotonedotonedotone` / **Tunnel protocol picker** option `tunnelProtocol=wireguard|masque`.
- Build under test: `tunnel-wg` and `tunnel-masque` (`--exclusive -e "Tunnel protocol picker" -O tunnelProtocol=...`).
- Device: Tinydroid Android 11, arm64-v8a.
- Initial state / steps: fresh install > onboarding > MainActivity > Settings > Advanced > Connection options > Tunnel protocol > open picker screen.
- Expected: picker reflects forced protocol; with `tunnelProtocol=wireguard` WireGuard is checked, with `masque` MASQUE is checked.
- Actual: Connection options row shows `Tunnel protocol WireGuard` / `MASQUE` correctly and account_policy/remote_config `tunnel_protocol` is forced to `wireguard` / `masque`, but the Tunnel protocol screen still shows the orange checkmark beside `Auto` in both builds (same screenshot for auto/wg/masque). Selecting another option would write `user_forced_tunnel_protocol` but the forced constructor value still returns. 

- Static detail: `TunnelProtocolPatch.kt` only rewrites `AppConfiguration.<init>` `p22` (`WarpTunnelProtocol`) and `ConnectionOptionsViewModel.c()` to `return false`. `TunnelProtocolActivity.j()` reads `WarpDataStore.e()` (pref `user_forced_tunnel_protocol`) for the checkmark, which the patch never sets/overrides; Connection options summary falls back through `k()`/`e()` and thus shows the forced value while the picker does not.
- Suggested fix: make `WarpDataStore.e()`/`TunnelProtocolActivity.j()` return/display the forced `WarpTunnelProtocol` (e.g., patch the preference getter used for the checkmark or seed `user_forced_tunnel_protocol`), so picker checkmark matches the effective protocol; verify all three options and re-select flow.

## Notes and limitations

- Tinydroid has no Google Play services and no real tun routing: WARP "Connected"/"Disconnected" is the app's UI state; actual traffic through Cloudflare could not be measured. Static verification of every patched method (APK decoded with apktool, diffed against stock smali and manifest) is included for all 16 patches.
- Tinydroid cannot automate released (non-debuggable) apps via uiautomator; UI flows were driven by the `--serve` websocket pointer/text protocol and verified by screenshots + OCR.
- No eligible managed/enterprise account exists in Tinydroid; managed-device/terms-consent flows are regression-only observations (connect, toggle off -> pause dialog, navigation) plus static confirmation of the patch bytecode.
- Offline/reconnect recovery (for SSL pinning regression) could not be toggled in this Tinydroid run; connect/disconnect and pause-dialog cancel were verified.
