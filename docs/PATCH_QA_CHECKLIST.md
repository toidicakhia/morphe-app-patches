# Patch QA checklist

Patch sources at `bfea02d` — **402 patches, 401 app/patch cases across 25 apps**: 196 pending here and 205 checked in [PATCH_QA_CHECKED.md](PATCH_QA_CHECKED.md). Unchecked or absent cases are not failed QA results.

### 1.1.1.1

`com.cloudflare.onedotonedotonedotone` · 6.38.12 · 1 case

- [ ] **Turn-off action** — Adds a Turn-off action row in 1.1.1.1 Settings > Advanced to choose what happens when the VPN is switched off. Choosing Pause for 15 minutes, Pause for 1 hour, Switch to DNS only mode or Until I turn it back on skips the pause dialog and applies that action directly; Ask every time keeps the stock dialog.

### Azota Student

`azt.azt` · 9.7.3, 9.7.2 · 1 case

- [ ] **Remove app-leave watcher** — Prevents Azota Student from detecting when you leave the app, switch apps, lose window focus, or reopen after background termination.

### Claude

`com.anthropic.claude` · 1.261229.19 · 12 cases

- [ ] **Allow screenshots** — Allows screenshots/screen recording and shows Claude in the recents preview instead of blanking it with a secure window. Also stops the app from registering screen-capture detection callbacks.
- [ ] **Bypass forced updates** — Prevents the server-mandated update screen from blocking this build.
- [ ] **Bypass TLS exposure check** — Stops withholding sandbox WebViews and diverting traffic to OkHttp when the leaked-CA probe considers this device exposed.
- [ ] **Disable Play prompts** — Stops the flexible in-app update prompt and the Play in-app review prompt from appearing.
- [ ] **Disable Play Store auto-updates** — Sets manifest android:versionCode to Int.MAX_VALUE so Google Play never overwrites patched Claude, while returning the genuine versionCode inside the app. Applied at APK build time (not runtime-toggleable).
- [ ] **Disable telemetry** — Disables Sentry crash reporting, Datadog RUM and Anthropic's internal event queue (analytics and feature-flag exposure logging).
- [ ] **Enable internal settings** — Shows the internal settings bubble, unlocking the built-in GrowthBook override editor, endpoint selection and debug toggles. Server-backed tools may still require an employee account.
- [ ] **Fake clean Sift device signals** — Reports clean values for Sift's device-properties model (no root evidence, release build tags) while keeping the real device identity in Sift events.
- [ ] **Force OkHttp engine** — Skips the Cronet engine and uses OkHttp for all traffic, so user certificates from the network security config are honoured. Trade-off: no QUIC/Cronet benefits on connections that used it.
- [ ] **MicroG-RE support** — Redirects Google Play Services and Credential Manager to MicroG (Morphe MicroG 8 / MicroG-RE, or a custom GmsCore vendor group ID) with package and signature spoofing so Google Sign-In works on re-signed builds without Google Play services. Requires a MicroG provider app to be installed. Applied at APK build time (not runtime-toggleable).
- [ ] **Spoof Firebase signing certificate** — Uses the original signing-certificate SHA-1 for Firebase requests after repackaging, so push registration and Google Sign-In keep working.
- [ ] **Trust user certificates** — Trusts user-added certificates for TLS inspection. If app traffic still bypasses the proxy, enable the Force OkHttp engine patch as well.

### EZVIZ

`com.ezviz` · 7.6.13.1224, 7.6.12.1208, 7.6.11.1125 · 11 cases

- [ ] **Block firmware upgrade prompts** — Blocks device firmware upgrade dialogs and the automatic firmware download service.
- [ ] **Bypass signature check** — Skips the signature check that closes the repacked app on startup.
- [ ] **Bypass SSL pinning** — Bypasses certificate pinning and trusts user-installed certificates for TLS inspection.
- [ ] **Disable app update prompt** — Disables in-app update checks, upgrade tips and the update dialog.
- [ ] **Disable telemetry & analytics** — Disables EZVIZ DCLOG, SensorsData analytics and mobile stat uploads.
- [ ] **Hide Mall tab** — Hides the Mall tab from the bottom navigation bar.
- [ ] **Hide promos & upsells** — Blocks value-add popups, cloud trial prompts and the app rating dialog.
- [ ] **Hide ShortPlay tab** — Hides the ShortPlay tab from the bottom navigation bar.
- [ ] **Remove ads** — Removes banner, splash, app-open, reward video ads and the offer wall.
- [ ] **Remove video watermark (experimental)** — No-ops the player watermark setters and reports the watermark flag as off. Native-rendered watermarks may remain.
- [ ] **Suppress battery optimization prompt** — Reports battery optimization as already disabled and skips the system exemption prompt.

### G Navigation

`com.gnavigation.mobile` · 3.3 · 11 cases

- [ ] **Bypass PairIP** — Disables PairIP license verification and the "Get this app from Play" dialog so re-signed builds start without Google Play checks.
- [ ] **De-Googled Maps support** — Points G Navigation at the de-Googled Google Maps clone instead of stock Google Maps: install detection, the navigation deep link and launch intent, notification reading and Maps icon lookups all target the selected clone package, and the clone is added to the manifest queries so package visibility checks can see it. Requires that clone to be installed (stock Google Maps may be disabled or absent). Leave off to keep using stock Google Maps.
- [ ] **Disable app & watch update prompts** — Suppresses in-app update dialogs, outdated watch update popups, and automatic background watch update checks while keeping manual watch update checks working.
- [ ] **Disable signature & license verification** — Disables APK signing certificate verification, spoofs the release certificate for Xiaomi watch RPK/BLE and Huawei Wear Engine checks, routes Xiaomi watch communication via Direct BLE/SPP when a direct pairing profile exists, and pairs GT/FIT Huawei watches through the HarmonyOS Next watch app.
- [ ] **Disable telemetry & traffic traces** — Disables passive traffic sample collection and trace uploads without affecting Firebase Messaging or local crash logs.
- [ ] **Ignore single-device forced sign-out** — Prevents forced sign-out banners and local session wipes when using the same account across multiple devices.
- [ ] **MicroG-RE support** — Redirects Google Play Services, Firebase Cloud Messaging, and AndroidX Credential Manager to MicroG (Morphe MicroG 8 / MicroG-RE, or a custom GmsCore vendor group ID) with package and signature spoofing so Google Sign-In works on re-signed builds without Google Play services. Requires a MicroG provider app to be installed. Applied at APK build time (not runtime-toggleable).
- [ ] **Navigation & UX tweaks** — Optional navigation and UX tweaks: preserve unpaved road routing preference, auto-accept privacy consent checks, and force both road sign display sources.
- [ ] **Unlock G Navigation Premium** — Unlocks all client-side premium features (phone & watch navigation, route preview, voice reply, voice notes, account sync, and Zepp tickets) and preserves entitlement across restarts and sign-outs.
- [ ] **Unlock Huawei Health host** — Allows modded or alternate-signed Huawei Health hosts for voice reply, watch language compatibility, and notification integration while preserving package-name and installation checks.
- [ ] **Unlock Mi Fitness host & watch models** — Allows modded or alternate-signed Mi Fitness hosts, removes the Xiaomi/Redmi watch model blocklist, and optionally defaults hidden Mi Fitness tools to enabled.

### Locket Widget

`com.locket.Locket` · 2.6.2 · 31 cases

- [ ] **App biometric lock** — Locks Locket behind fingerprint, face, or device PIN after a timeout in the background. Off by default; enable it in Locket Extra. **BLOCKED (emulator has no enrolled fingerprint/PIN or biometric hardware to complete the lock prompt):** patch applied in the 148-patch build and the LocketBiometricLock hook is present; gated by locket_extra_biometric_lock (default off)
- [ ] **Camera EXIF watermark badge** — Burns a compact camera model, exposure and date badge from source JPEG EXIF into new photo drafts. Controlled in Locket Extra; off by default. **BLOCKED (no source JPEG with EXIF camera metadata was captured/reviewed in this pass):** LocketCameraExifWatermark hook present in the build; gated by locket_extra_camera_exif_watermark (default off)
- [ ] **Cap camera photo resolution** — Caps Locket's default camera photo output at 1440x1920 instead of the sensor's full resolution. An explicit camera-config resolution still wins. **BLOCKED (runtime output dimensions were not measured; log only shows "LocketCameraSettings: Adjusted resolved camera settings" without sizes):** cap logic clamps the resolved photo size to a 1440 max edge in the applied build
- [ ] **Countdown / Milestone Sticker** — Adds a draggable date sticker to photos on the review screen. **BLOCKED (review-screen sticker drag/date flow not exercised in this pass):** Countdown sticker patch applied in the 148-patch build
- [ ] **Custom home screen widget** — Hides captions, sender avatar, badges/streak, or decorative frames on the home-screen widget, and optionally adds a frosted privacy blur. Configure in Locket Extra. **BLOCKED (requires placing the Locket widget on the launcher home screen, not exercised on the emulator):** widget customization hook present in the applied build
- [ ] **Custom send-confirmation whoosh SFX** — Plays a short custom whoosh when a Locket finishes sending. Toggleable in Locket Extra. **BLOCKED (audio playback cannot be verified on the headless emulator):** whoosh SFX hook present in the applied build
- [ ] **Double-tap a Locket to like** — Double-tap a friend's Locket in History to send a yellow heart. **BLOCKED (no friend Locket in History was double-tapped in this pass):** double-tap-to-like patch applied in the 148-patch build
- [ ] **Double-tap widget to like** — Double-tap the photo on the home-screen widget to send a yellow heart without opening Locket. A single tap opens Locket about 0.3 seconds later. A Locket Extra switch controls it. **BLOCKED (requires the home-screen widget on a launcher, not exercised):** widget double-tap hook present in the applied build
- [ ] **Faster photo fallback** — Uses speed-first capture and a Locket Extra JPEG-quality setting when Locket's camera config omits the photo tuning, so its validation fallback does not run the slower balanced pipeline. **BLOCKED (capture-latency comparison between pipelines was not measured; log only shows LocketCameraSettings adjusting settings):** fast-camera/photo-quality fallback patch applied; locket_extra_fast_camera=true in prefs
- [ ] **Fix history swipe stall** — Fixes rapid upward swipes in History stalling or stopping by disabling overscroll stretch on the outer Camera/History pager, tightening settle springs (815.67f on the outer pager, 1500f critically damped on the History pager), raising the nested-scroll pre-fling deadzone, and letting mid-settle catches pass through without freezing momentum. **BLOCKED (rapid History swipe timing was not measured on the emulator):** overscroll/spring constants patch applied in the 148-patch build
- [ ] **Fix reactions in History** — Adds the from_memory flag to reactions sent from History so they register for the recipient. **BLOCKED (a reaction from History was not sent in this pass):** from_memory reaction patch applied in the 148-patch build
- [ ] **Force-silent shutter** — Silences the camera shutter sound, including regions where Android forces the click (for example Japan and Korea). **BLOCKED (shutter audio cannot be verified on the headless emulator without audio capture):** silent-shutter mute hook present in the applied build
- [ ] **Front flash color** — Lets you choose the color of the screen light used as flash by the front camera. Off by default, which keeps Locket's white. **BLOCKED (front flash color picker and colored screen flash were not exercised in this pass):** LocketFrontFlashColor.overlay hook present; gated by locket_extra_front_flash_color (default off)
- [ ] **Keep holiday captions** — Keeps holiday and other dated Remote Config captions available outside their date window. Applies after restart. **BLOCKED (requires a dated Remote Config caption outside its date window; not exercised):** holiday caption patch applied in the 148-patch build
- [ ] **Keep unsent messages** — Keeps the cached text of a chat message after the sender unsends it. The sender still sees the message removed. **BLOCKED (requires a peer to unsend a chat message; not exercised with a second account):** keep-unsent-messages hook present in the applied build
- [ ] **Local unread count spoofer** — Locally replaces only the bottom-pill count int. It never changes unread, readAt, messages, or server state. **BLOCKED (pref locket_unread_count_spoof=true and locket_unread_count=7/42 set, but the home bottom pill still showed "1" and the patched du7.b never logged spoofCount in locket-extra.log, so the target pill/composable could not be confirmed on device):** hook present in classes4.dex on du7;b:(IILso6;La5a;)V and patch "Local unread count spoofer" reported Applied in the 148-patch build
- [ ] **Mirror front camera** — Mirrors the front camera preview and photo. Turn off to keep the unmirrored camera. Applies after restart. **BLOCKED (front-camera capture comparison was not exercised in this pass):** mirror front camera patch applied in the 148-patch build
- [ ] **Notification privacy shield** — Silences push notifications (no sender or message previews) while on; widget updates pause too. Controlled by a Locket Extra switch (off by default). **BLOCKED (requires an incoming push notification while the shield is on; none was received during this pass):** notification shield hook present and gated by the Locket Extra switch (default off)
- [ ] **Photo Upload Size Viewer** — Shows the latest photo moment upload's file size and pixel dimensions in Locket Extra. **BLOCKED (no photo moment upload was made after enabling the viewer this pass):** LocketPhotoUploadSizeViewer record replaced by a plain class (L121 fix) so the row class loads on this dex
- [ ] **Quick snap** — The shutter sends the photo at once to all your friends. There is no review screen or animation, only a short uploading or sent message. Toggleable in Locket Extra. **BLOCKED (sending directly to all friends without review was not exercised):** quick snap patch applied in the 148-patch build
- [ ] **Save captions on cancel** — Restores your typed caption on the next Moment when you cancel a capture. **BLOCKED (capture-cancel-caption flow was not exercised in this pass):** save-captions-on-cancel patch applied in the 148-patch build
- [ ] **Shake to flip camera** — Flick your wrist to switch between the front and back cameras. Enable it in Locket Extra. **BLOCKED (accelerometer shake injection was not exercised in this pass):** shake-to-flip sensor hook present in the applied build
- [ ] **Speedometer / Altitude Overlay** — Shows live GPS speed and altitude on the camera viewfinder. A Locket Extra switch controls it. **BLOCKED (needs a live GPS fix with the overlay enabled; not exercised):** speedometer/altitude overlay patch applied in the 148-patch build
- [ ] **Spoof location (weather)** — Reports custom coordinates to the weather/location overlays, so weather and place names show for the spoofed location. Set coordinates in Locket Extra. **BLOCKED (weather/location overlay flow not exercised in this pass):** spoof location patch applied in the 148-patch build
- [ ] **Ultrawide camera** — Enables the standalone ultrawide lens mode where the device offers one. Applies after restart. **BLOCKED (emulator camera reports no ultrawide lens: log "LocketCameraControls: Lens zoom range 1.0-1.0 at ratio 1.0"):** ultrawide lens mode patch applied; requires a device with an ultrawide camera
- [ ] **Unlock Groups, Rollcall & Birthday** — Enables Groups chat and creation, Rollcall and Birthday frames that are otherwise gated off. **BLOCKED (Groups/Rollcall/Birthday flows were not exercised in this pass):** unlock patch applied in the 148-patch build
- [ ] **Upload motion photos as still photos** — Optional toggle that always sends the still picture of a gallery motion (live) photo, never its video. It turns off "Upload motion photos as videos". **BLOCKED (no gallery motion-photo (live photo) fixture exists on the emulator):** motion-photo parser hook present; gated by the Locket Extra toggle
- [ ] **Upload motion photos as videos** — Optional toggle that extracts the embedded video from a user-uploaded gallery motion (live) photo and sends it through the video pipeline instead of a still photo. Requires the gallery videos patch. Known issue: still uploads still photo on some devices/versions; conversion is being investigated. **BLOCKED (no gallery motion-photo (live photo) fixture exists on the emulator; known issue still uploads a still photo on some devices):** motion-photo video extraction hook present; gated by the Locket Extra toggle
- [ ] **VIP auto-save** — Automatically archives incoming photos and videos from starred VIP friends into configurable custom per-person folders (e.g. Pictures/image/<FriendName>) with persistent deduplication. **BLOCKED (requires an incoming photo/video from a starred VIP friend; not exercised):** VIP auto-save hook and per-friend folder logic in the applied build
- [ ] **Widget friends** — Lets you choose which friends can appear on the home-screen widget. A Locket from anyone else leaves the current photo in place. Choose friends in Locket Extra. **BLOCKED (requires the home-screen widget on a launcher, not exercised):** widget friends filter hook present in the applied build
- [ ] **Widget refresh interval** — Changes how often the home-screen widget polls for new Lockets. Choose the interval in Locket Extra. Applies after restart. **BLOCKED (requires the home-screen widget on a launcher, not exercised):** widget refresh interval patch applied in the 148-patch build

### NCT

`ht.nct` · 8.5.06 · 7 cases

- [ ] **Disable analytics / telemetry** — Disables the app's log uploader plus Firebase Analytics, Crashlytics, Sessions and Facebook event collection.
- [ ] **Download without login** — Opens the download quality chooser for login-gated songs while signed out instead of showing the login sheet. Save downloaded files as song title - author - quality instead of a random URL/ID filename.
- [ ] **Fix Facebook login** — Forces Facebook Login to use the web-view flow so login works after repackaging with a different signing key.
- [ ] **MicroG-RE support** — Redirects Google Play Services and Credential Manager to MicroG (Morphe MicroG 8 / MicroG-RE, or a custom GmsCore vendor group ID) with package and signature spoofing so Google Sign-In works on re-signed builds without Google Play services. Requires a MicroG provider app to be installed. Applied at APK build time (not runtime-toggleable).
- [ ] **Remove ads** — Removes cold and hot splash ads and in-app banner ads, including Facebook and mediation banners.
- [ ] **Save downloads to internal storage** — Saves downloaded songs, videos and lyrics to shared internal storage (/storage/emulated/0/NhacCuaTui) instead of app-private storage and requests the storage permission needed to write there.
- [ ] **Unlock VIP** — Unlocks paid VIP and base VIP features and reports a far-future VIP expiry.

### NetMonster

`cz.mroczis.netmonster` · 5.5.0 · 1 case

- [ ] **Fix Google Maps** — Restores Google Maps after repackaging by spoofing the signing certificate seen by the Maps SDK, with an optional custom Maps API key.

### Shopee PH

`com.shopee.ph` · 3.88.18 · 14 cases

- [ ] **Bypass SSL pinning** — Disables OkHttp and Shopee shpssdk certificate pinning, strips network security config pin-sets and trusts user-installed certificates for TLS inspection.
- [ ] **Daily check-in** — Press an available daily check-in control on the live Shopee VN/PH Coins page once per run (VI+EN). Skips already-claimed days and paid/redeem controls. Based on Nity Mods (AGPL-3.0-or-later).
- [ ] **Daily Farm schedule** — Enable opt-in once-daily foreground Shopee Farm execution and reminders in region time (Vietnam or Philippines, default 09:00). Based on Nity Mods (AGPL-3.0-or-later).
- [ ] **Dark mode / AMOLED theme** — Adds an opt-in runtime dark / AMOLED (#000000) theme for Shopee native surfaces (navigation bars, lists, cards, settings, search, chat and native dialogs) while preserving product images, banners and text contrast. Switch between Off, Dark and AMOLED from the Shopee Theme launcher shortcut. WebView pages are left unchanged.
- [ ] **Disable analytics / telemetry** — Disables ShopeeTracker, EventLogger, AppsFlyer and Firebase Analytics logging, plus Firebase/Facebook collection flags in the manifest.
- [ ] **Disable app update prompt** — Stops the in-app update resolver and the legacy update gate from reporting a newer version, so forced and flexible update prompts never appear.
- [ ] **Disable root detection** — Disables the RootBeer-style root check and the legacy system-path check used for root flags and JS bridges.
- [ ] **Farm rainwater** — Collect free HeavyRain rainwater inside the Shopee VN/PH Farm WebView (no notification opt-in, no ads or purchases). Based on Nity Mods (AGPL-3.0-or-later).
- [ ] **Farm visible friends** — Give free water to eligible visible game friends inside Shopee VN/PH Farm (up to 5 per session). Never syncs contacts or sends invitations. Based on Nity Mods (AGPL-3.0-or-later).
- [ ] **Fix Facebook login** — Forces Facebook Login to use the web-view flow so login works after repackaging with a different signing key.
- [ ] **MicroG-RE support** — Redirects Google Play Services and Credential Manager to MicroG (Morphe MicroG 8 / MicroG-RE, or a custom GmsCore vendor group ID) with package and signature spoofing so Google Sign-In works on re-signed builds without Google Play services. Requires a MicroG provider app to be installed. Applied at APK build time (not runtime-toggleable).
- [ ] **Remove ads** — Hides sponsored item cards and livestream ad slots in the home feed and disables the live ad refresh handler.
- [ ] **Shopee Farm assistant** — In-app Shopee VN/PH Farm assistant (harvest, highest free Xu seed planting, up to three watering actions) with dashboard and floating FARM/STOP control. No Accessibility or screenshots. Based on Nity Mods (AGPL-3.0-or-later).
- [ ] **Spoof signature** — Reports Shopee's original signing certificate to the app and its libraries, so their integrity checks see a stock install.

### Shopee VN

`com.shopee.vn` · 3.88.18 · 14 cases

- [ ] **Bypass SSL pinning** — Disables OkHttp and Shopee shpssdk certificate pinning, strips network security config pin-sets and trusts user-installed certificates for TLS inspection.
- [ ] **Daily check-in** — Press an available daily check-in control on the live Shopee VN/PH Coins page once per run (VI+EN). Skips already-claimed days and paid/redeem controls. Based on Nity Mods (AGPL-3.0-or-later).
- [ ] **Daily Farm schedule** — Enable opt-in once-daily foreground Shopee Farm execution and reminders in region time (Vietnam or Philippines, default 09:00). Based on Nity Mods (AGPL-3.0-or-later).
- [ ] **Dark mode / AMOLED theme** — Adds an opt-in runtime dark / AMOLED (#000000) theme for Shopee native surfaces (navigation bars, lists, cards, settings, search, chat and native dialogs) while preserving product images, banners and text contrast. Switch between Off, Dark and AMOLED from the Shopee Theme launcher shortcut. WebView pages are left unchanged.
- [ ] **Disable analytics / telemetry** — Disables ShopeeTracker, EventLogger, AppsFlyer and Firebase Analytics logging, plus Firebase/Facebook collection flags in the manifest.
- [ ] **Disable app update prompt** — Stops the in-app update resolver and the legacy update gate from reporting a newer version, so forced and flexible update prompts never appear.
- [ ] **Disable root detection** — Disables the RootBeer-style root check and the legacy system-path check used for root flags and JS bridges.
- [ ] **Farm rainwater** — Collect free HeavyRain rainwater inside the Shopee VN/PH Farm WebView (no notification opt-in, no ads or purchases). Based on Nity Mods (AGPL-3.0-or-later).
- [ ] **Farm visible friends** — Give free water to eligible visible game friends inside Shopee VN/PH Farm (up to 5 per session). Never syncs contacts or sends invitations. Based on Nity Mods (AGPL-3.0-or-later).
- [ ] **Fix Facebook login** — Forces Facebook Login to use the web-view flow so login works after repackaging with a different signing key.
- [ ] **MicroG-RE support** — Redirects Google Play Services and Credential Manager to MicroG (Morphe MicroG 8 / MicroG-RE, or a custom GmsCore vendor group ID) with package and signature spoofing so Google Sign-In works on re-signed builds without Google Play services. Requires a MicroG provider app to be installed. Applied at APK build time (not runtime-toggleable).
- [ ] **Remove ads** — Hides sponsored item cards and livestream ad slots in the home feed and disables the live ad refresh handler.
- [ ] **Shopee Farm assistant** — In-app Shopee VN/PH Farm assistant (harvest, highest free Xu seed planting, up to three watering actions) with dashboard and floating FARM/STOP control. No Accessibility or screenshots. Based on Nity Mods (AGPL-3.0-or-later).
- [ ] **Spoof signature** — Reports Shopee's original signing certificate to the app and its libraries, so their integrity checks see a stock install.

### T2S: Text to Voice/Read Aloud

`hesoft.T2S` · 13.2.5 · 13 cases

- [ ] **Clone app** — Install T2S alongside the original with separate app data. Use a unique package name for each clone. Play Store purchases, deep links and TTS engine selection may not work as expected.
- [ ] **Disable analytics / telemetry** — Disables Firebase Analytics event logging and Crashlytics crash reporting.
- [ ] **Disable in-app update check** — Skips the GitHub-hosted latest-version check and hides the update-available prompt.
- [ ] **Disable Play Store auto-updates** — Sets manifest android:versionCode to Int.MAX_VALUE so Google Play never overwrites patched T2S, while returning the genuine versionCode inside the app. Applied at APK build time (not runtime-toggleable).
- [ ] **Fix speech engine initialization loop** — Prevents T2S from staying stuck on "Speech engine initializing…" forever. If the speech engine does not finish initializing within T2S's 5-second watchdog plus a 10-second grace period, the stuck engine is torn down and T2S is moved to its normal initialization-failed state instead of hanging.
- [ ] **Fix text rule conflicts** — Applies overlapping custom text rules in a single independent pass: the most specific match wins (longer match first, literal rules before regex rules on equal spans, earlier rule breaks remaining ties), replacements are not re-scanned, duplicate rules run once. Previews conflicts and the result in the rule edit test area, without popup warnings when rules are added.
- [ ] **Remove ad ID permissions** — Removes advertising ID, ad-services and install-referrer permissions.
- [ ] **Remove ads** — Removes the AdMob banner ads from the file, text, type-and-speak and dialog screens.
- [ ] **Remove legacy storage permissions** — Removes READ_EXTERNAL_STORAGE and WRITE_EXTERNAL_STORAGE, which are not needed on Android 10+.
- [ ] **Search rules** — Adds a search box to the Speaking text process screen to filter pre-made and custom rules by title, match text or replacement. The search box spans the Custom rules header row, between the section title and the 3-dot menu, as a slim single-line bar without a floating label.
- [ ] **Spoof Firebase signing certificate** — Uses the original signing-certificate SHA-1 for Firebase requests after repackaging.
- [ ] **Trust user certificates** — Trusts user-installed certificates for native and WebView traffic so HTTPS traffic can be inspected.
- [ ] **Unlock Pro** — Treats T2S Pro as purchased and disables the Google Play billing checks, unlocking the Pro features and hiding upgrade prompts.

### TDTU Student

`tdtu.edu.vn.apptdtsinhvien` · 2.0.21 · 11 cases

- [ ] **Disable activity telemetry** — Blocks client usage telemetry uploads (ActivityLog/WriteLog) inside libapp.so. Requires a merged APK or arm64-v8a split containing libapp.so.
- [ ] **Disable Impeller renderer** — Forces Flutter to use the Skia rendering backend instead of Impeller Vulkan/GLES to avoid GPU glitches or jank on affected devices.
- [ ] **Disable in-app update prompts** — Suppresses UpgradeAlert Play Store update dialogs inside TDTU Student without spoofing the displayed app version.
- [ ] **Disable Play Store auto-updates** — Prevents Google Play Store from overwriting the patched TDTU Student build while preserving the real version code inside the app.
- [ ] **Fix notification channels** — Replaces placeholder notification channel names/descriptions, routes FCM notifications to the sanitized channel, and registers missing flutter_local_notifications receivers.
- [ ] **Home screen schedule widgets** — Adds resizable Material 3 Expressive home screen widgets for TDTU classes and exams (Agenda, Month, Today, Week strip, Countdown), each with its own settings and live preview. Includes the Material 3 Expressive UI patch.
- [ ] **Keep screen awake** — Keeps the device screen awake while viewing TDTU Student (useful for schedules, exam rooms, and PDFs) via FLAG_KEEP_SCREEN_ON.
- [ ] **Material 3 Expressive UI** — Replaces the TDTU Student interface with a full native Android Material 3 Expressive redesign (floating pill nav, morphing FAB menu, expressive shapes, spring motion, dynamic/custom palettes, live schedule hero, barcode/QR Student ID wallet pass) with one-tap switch to Classic Flutter UI.
- [ ] **Patches settings menu** — Adds an in-app Material 3 Expressive TDTU Patches settings sheet (in-app entry, launcher shortcut, Quick Settings tile, or Classic long-press fallback) to configure M3E themes, motion, refresh intervals, keep screen awake, update suppression, and notification channels live.
- [ ] **Remove dead permissions and harden privacy** — Strips unused location/phone permissions and FlutterLocationService, disables dead LocationPlugin registration, caps READ_EXTERNAL_STORAGE at SDK 32, disables cloud backup, enforces HTTPS network security config, and cleans up verified unused assets.
- [ ] **Unlock screen rotation and multi-window** — Unlocks landscape/auto-rotation and split-screen/freeform multi-window mode for TDTU Student by updating AndroidManifest.xml and making MainActivity.setRequestedOrientation a no-op.

### TeraBox

`com.dubox.drive` · 4.32.5 · 1 case

- [ ] **Bypass SSL pinning** — Bypasses certificate pinning and trusts user certificates for TLS inspection.

### TV360

`com.viettel.tv360` · 6.7.4 · 10 cases

- [ ] **Bypass forced updates** — Reports the server's forced-update and update-prompt flags as off so TV360 never blocks on or asks about a newer release.
- [ ] **Bypass PairIP** — Removes the PairIP VM and Play licensing checks so the re-signed app starts without its signature, installer and "Get this app from Play" checks. Restores the VM-extracted lifecycle methods from the startup asset and bakes the captured VM strings into the dex.
- [ ] **Disable analytics / telemetry** — Disables Firebase Analytics, CleverTap and Facebook event logging.
- [ ] **Disable Play Store auto-updates** — Sets manifest android:versionCode to Int.MAX_VALUE so Google Play never overwrites patched TV360, while returning the genuine versionCode inside the app. Applied at APK build time (not runtime-toggleable).
- [ ] **Keep screen awake** — Keeps the screen on while TV360 is open so playback is not interrupted by the display timeout.
- [ ] **Remove ad ID permissions** — Removes advertising ID, ad-services and install-referrer permissions.
- [ ] **Remove ads** — Removes Wiinvent in-stream video ads, display and overlay banner ads, and welcome video ads.
- [ ] **Remove phone-state and legacy storage permissions** — Removes READ_PHONE_STATE and the legacy external-storage permissions. Some carrier or storage features may be affected on older Android versions.
- [ ] **Spoof Firebase signing certificate** — Uses the original signing-certificate SHA-1 for Firebase and Facebook certificate checks after repackaging.
- [ ] **Trust user certificates** — Trusts user-installed certificates for app traffic (OkHttp and WebView) for TLS inspection.

### TV360 SmartTV

`com.viettel.tv360.tv` · 6.5 · 8 cases

- [ ] **Bypass forced updates** — Reports the server's forced-update and update-prompt flags as off so TV360 SmartTV never blocks on or asks about a newer release.
- [ ] **Disable analytics / telemetry** — Disables Firebase Analytics, Crashlytics and Performance collection, TV360 KPI/API-error log uploads and Bitmovin player analytics while keeping Firebase Cloud Messaging notifications.
- [ ] **Disable Play Store auto-updates** — Sets manifest android:versionCode to Int.MAX_VALUE so Google Play never overwrites patched TV360 SmartTV, while returning the genuine versionCode inside the app. Applied at APK build time (not runtime-toggleable).
- [ ] **Remove ad ID permissions** — Removes advertising ID, ad-services and install-referrer permissions.
- [ ] **Remove ads** — Removes Wiinvent in-stream pre-roll/mid-roll video ads, the startup welcome video ad and Wiinvent banner ad slots.
- [ ] **Remove legacy storage permissions** — Removes the legacy READ/WRITE_EXTERNAL_STORAGE permissions. Some storage features may be affected on older Android versions.
- [ ] **Spoof Firebase signing certificate** — Uses the original signing-certificate SHA-1 for Firebase requests after repackaging.
- [ ] **Trust user certificates** — Trusts user-installed certificates for app traffic (OkHttp and WebView) for TLS inspection.

### Universal Copy

`com.camel.corp.universalcopy` · 8.0.2 · 3 cases

- [ ] **Bypass PairIP** — Bypasses the PairIP license check so the repacked app starts without its signature and installer checks.
- [ ] **Remove Internet permission** — Removes the INTERNET permission. Network features and ads will no longer work.
- [ ] **Unlock Plus** — Unlocks Plus.

### VTV Go for Smart TV

`vn.vtv.vtvgotv` · 13.01.01 · 10 cases

- [ ] **Block product ad banners** — Blocks in-player shopping/product ad overlays and banners. Promotional rows returned by content APIs are not affected.
- [ ] **Bypass client-side plan checks** — Treats the account as subscribed for client-side preview quotas, source gating and premium prompts. Entitlements enforced by the VTV server are unchanged.
- [ ] **Bypass forced updates** — Prevents the remote force-update check from showing soft or blocking update screens.
- [ ] **Disable analytics / telemetry** — Disables the app event tracker, Sentry crash/trace reporting and Firebase Analytics collection while keeping Firebase Cloud Messaging push notifications.
- [ ] **Disable Play Store auto-updates** — Sets manifest android:versionCode to Int.MAX_VALUE so Google Play never overwrites patched VTV Go for Smart TV, while returning the genuine versionCode inside the app. Applied at APK build time (not runtime-toggleable).
- [ ] **Remove ad ID permissions** — Removes advertising ID, ad-services and install-referrer permissions.
- [ ] **Remove video ads** — Removes the startup video ad and in-player pre-roll/mid-roll ads.
- [ ] **Spoof Firebase signing certificate** — Uses the original signing-certificate SHA-1 for Firebase requests after repackaging.
- [ ] **Trust user certificates** — Trusts user-installed certificates for native and WebView traffic so HTTPS traffic can be inspected.
- [ ] **Unlock 1080p quality** — Unlocks the player's FullHD/2K/4K quality options without a premium plan and removes the low-RAM 720p cap.

### VTVGo

`vn.vtv.vtvgo` · 13.01.01 · 14 cases

- [ ] **Block product ad banners** — Points the product-ad API at a missing endpoint. Ads in content responses are not affected.
- [ ] **Bypass forced updates** — Spoofs the app version reported to VTVGo's force-update check (shows as 99.99.99) so the mandatory-update screen never blocks this build.
- [ ] **Disable analytics / telemetry** — Disables Firebase, Sentry and Facebook analytics and telemetry.
- [ ] **Disable Play Store auto-updates** — Sets manifest android:versionCode to Int.MAX_VALUE so Google Play never overwrites patched VTVGo, while returning the genuine versionCode inside the app. Applied at APK build time (not runtime-toggleable).
- [ ] **Hide upgrade prompts** — Automatically dismisses premium upgrade sheets, popup dialogs such as event popups, and error popovers. Server-side entitlements are unchanged.
- [ ] **Keep screen awake** — Keeps the screen on while VTVGo is open so playback is not interrupted by the display timeout.
- [ ] **MicroG-RE support** — Redirects Google Play Services and Credential Manager to MicroG (Morphe MicroG 8 / MicroG-RE, or a custom GmsCore vendor group ID) with package and signature spoofing so Google Sign-In works on re-signed builds without Google Play services. Requires a MicroG provider app to be installed. Applied at APK build time (not runtime-toggleable).
- [ ] **Remove ad ID permissions** — Removes advertising ID, ad-services and install-referrer permissions.
- [ ] **Remove calendar permissions** — Removes calendar permissions. Programme reminders will no longer work.
- [ ] **Remove phone-state and legacy storage permissions** — Removes READ_PHONE_STATE and the legacy external-storage permissions, which are not needed on Android 12L+.
- [ ] **Remove video ads** — Removes pre-roll, mid-roll and welcome video ads.
- [ ] **Spoof Firebase signing certificate** — Uses the original signing-certificate SHA-1 for Firebase requests after repackaging.
- [ ] **Trust user certificates** — Trusts user-installed certificates for native traffic; Flutter keeps its own trust store.
- [ ] **Unlock 1080p quality** — Unlocks the app's FullHD (1080p) quality option without the premium package.

### W3Schools

`com.w3schools.app.prod` · 1.0.12 · 7 cases

- [ ] **Bypass forced updates** — Prevents remote minimumClientBuild version lockouts and disables Play in-app review prompts on sideloaded builds. Can be toggled on/off in Settings -> W3Schools patches.
- [ ] **Fast startup** — Boots immediately from cached app config and refreshes in the background instead of blocking cold startup on network. Trade-off: remote config changes apply on the next launch. Can be toggled on/off in Settings -> W3Schools patches.
- [ ] **High refresh rate** — Requests the highest supported Display.Mode matching the current resolution in BridgeActivity.onResume so W3Schools runs at 90Hz/120Hz+ instead of OEM 60Hz throttling. Applied at APK build time (not runtime-toggleable).
- [ ] **Instant dialogue** — Renders Lynx speech bubbles and lesson intros immediately instead of revealing text character-by-character. Off by default; enable in Settings -> W3Schools patches.
- [ ] **Mute Code Duel music** — Defaults Code Duel background music to muted when no explicit preference has been saved, while still respecting the in-game audio toggle and preserving your choice across sign-out. Off by default; enable in Settings -> W3Schools patches.
- [ ] **Remember lesson position** — Unlocks W3Schools' built-in last-visited lesson memory for free accounts so Lynx snaps back to where you left off on the map instead of resetting to Lesson 1. Can be toggled on/off in Settings -> W3Schools patches.
- [ ] **Skip completion screens** — Automatically invokes Collect XP on the lesson completion screen and skips both haptic count-up animations so XP, lesson unlocks, and map auto-walk apply immediately. Off by default; enable in Settings -> W3Schools patches.

### WeDJ

`com.pioneerdj.WeDJ` · 1.1.4.5 · 2 cases

- [ ] **Disable analytics / telemetry** — Stops WeDJ's Mobylog tracker from uploading usage events.
- [ ] **Unlock unlimited playback** — Unlocks Unlimited Playback and removes the free-version track limit.

### WiFi Master

`com.halo.wifikey.wifilocating` · 5.6.9 · 4 cases

- [ ] **Block Wi-Fi password upload** — Stops ShareApTask from sending the connected access point and its password to the app's cloud share endpoint.
- [ ] **Bypass SSL pinning** — Bypasses OkHttp certificate pinning, trusts user-installed certificates and auto-proceeds on WebView SSL errors for TLS inspection.
- [ ] **Save Wi-Fi passwords to system settings** — After a successful connection, offers Android's add-network prompt (at most once per credential every 30 days) so the Wi-Fi password is stored in the system saved-network list and can be viewed or shared from Android Settings. Requires Android 11+ for the system prompt; WPA2/WPA3 networks only.
- [ ] **Spoof purchase success** — Reports a successful purchase to the WebView pay page without going through Google Play billing. The entitlement is verified by the app's server, so VIP access may not persist between launches.
