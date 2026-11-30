# Locket Extra menu — kế hoạch và trạng thái

> **Trạng thái:** Phase 1 đã triển khai và test trên emulator: UI, row
> `Locket Extra` chèn sau row beta, deep link và runtime switch cho
> Gold/feature gates. Cert/SSL là phase tiếp theo.
>
> **Phạm vi:** chỉ Locket Widget `1.247.3` (`com.locket.Locket`, versionCode 636).
>
> **UI tham chiếu:** [hxreborn/morphe-patches](https://github.com/hxreborn/morphe-patches),
> đặc biệt các file `patchesmenu/SettingsRows`, `SettingsStyle` và
> `PatchesSettingsDialog`. Đây là bản viết lại tối giản, không copy nguyên code.

---

## 1. Mục tiêu

- Thêm một menu native nhỏ gọn để quản lý các patch Locket.
- Entry point nằm trong settings/profile của Locket, **không** dùng shortcut
  trên app icon và **không** thêm Activity mới.
- UI theo kiểu compact patches menu của hxreborn: section + card + row,
  inset 16dp, card bo 16dp, row 64dp, icon 24dp, title 17sp, body 14sp.
- Không thêm permission, network hay exported component mới.
- Chỉ hiển thị switch cho runtime hook đã triển khai; patch tĩnh không giả làm
  toggle live.

---

## 2. Entry point trong settings

### 2.1. Vì sao phải sửa Hermes

Settings của Locket là React Native + Hermes, không có layout XML hay row native
để clone như các app khác. Row được render từ function `AccountManagementSheet`
trong `assets/index.android.bundle`, nên entry point phải được chèn ở mức
bytecode Hermes.

### 2.2. Row beta gốc được giữ nguyên

Locket 1.247.3 có row:

```text
Try new features early
  -> Linking.openURL("https://locket.camera/secret")
  -> chỉ render khi betaFeaturesEnabled() == true
```

Patch **không đổi label, icon hay URL** của row này. Nó chỉ stub
`betaFeaturesEnabled()` thành `true` để row luôn render, rồi đặt row mới ngay
sau row đó. Nhờ vậy row beta vẫn hoạt động như bản gốc.

### 2.3. Cách chèn row

`LocketExtraEntryPatch.kt` sửa Hermes bundle, sau đó `LocketExtraRow.kt` chèn
row:

1. Stub `betaFeaturesEnabled()` thành `true`.
2. Đổi string nội bộ `android/fix-prefab.gradle` (25 ký tự, không được bytecode
   nào tham chiếu) thành `Locket Extra`, pad space để giữ nguyên length.
3. Đổi string nội bộ `app_store_subscription_renew` (28 ký tự, không được
   bytecode nào tham chiếu) thành `com.locket.locket://x/extras`.
4. Trong `AccountManagementSheet`, copy block dựng `Cell` của row beta, đổi
   title sang string id mới, thay `onPress` bằng
   `Linking.openURL.bind(Linking, url)` dựng inline, rồi đặt block ngay sau row
   beta. Children của Support section thành `[betaCell, extraCell]`; memo cache
   slot tương ứng cũng được cập nhật để lần render sau dùng lại đúng mảng.
5. Copy toàn bộ function ra footer mới của bundle, cập nhật function header
   offset/size và `fileLength`, rồi tính lại SHA-1 footer. Debug info giữ
   nguyên.

Row mới dùng icon bánh răng `ic_settings` có sẵn trong app; row beta vẫn giữ
icon gift gốc.

Việc append function ở footer (sau debug section) thay vì chèn giữa function
table đã được chứng minh bởi patch Gold badge trước đó; cách này không phải
dịch chuyển các function khác.

### 2.4. Hành vi mở dialog

Row mới gọi `Linking.openURL("com.locket.locket://x/extras")`. Scheme
`com.locket.locket` đã có VIEW intent-filter trên
`com.locket.Locket.AppEntry` (activity-alias trỏ tới `MainActivity`), nên:

```text
MainActivity.onNewIntent(Intent)
  -> LocketExtraEntry.handleIntent(activity, intent)   (trước super)
       -> nhận diện scheme/host/path
       -> clear data + action để React Native không xử lý lại
       -> show dialog

MainActivity.onResume()
  -> super.onResume()
  -> LocketExtraEntry.install(activity)
       -> xoá shortcut cũ nếu có
       -> handleIntent(activity, activity.getIntent())  (cold-start fallback)
```

`MainActivity` là `singleTask`, nên khi Locket đang chạy intent vào
`onNewIntent`. Không cần sửa `AndroidManifest.xml`, không thêm permission hay
component exported mới.

### 2.5. Không còn shortcut

- Không còn `ShortcutManager.addDynamicShortcuts`.
- `install()` gọi `removeDynamicShortcuts("locket_extra_menu")` để dọn shortcut
  do bản build cũ tạo.
- Không có `res/xml/shortcuts.xml`, không thêm activity-alias.

---

## 3. UI

### 3.1. Cấu trúc

```text
┌─────────────────────────────────────┐
│ ←   Locket Extra                    │  app bar 64dp, title 24sp
│                                     │
│  GOLD                               │
│  ┌───────────────────────────────┐  │
│  │ ★ Unlock Locket Gold      [ ] │  │
│  │   Treats this account as Gold │  │
│  │ ⚙ Force feature gates     [ ] │  │
│  │   Force gates on              │  │
│  └───────────────────────────────┘  │
│                                     │
│  LOCKET EXTRA                       │
│  ┌───────────────────────────────┐  │
│  │ ⏸ Pause Locket Extra      [ ] │  │
│  │   Skips Extra runtime hooks   │  │
│  └───────────────────────────────┘  │
│                                     │
│  ABOUT                              │
│  ┌───────────────────────────────┐  │
│  │ Reset settings              > │  │
│  │ App version                   │  │
│  │   1.247.3                     │  │
│  │ Patch bundle                  │  │
│  │   toidicakhia's patches 1.9.0 │  │
│  └───────────────────────────────┘  │
└─────────────────────────────────────┘
```

### 3.2. Thông số

| Thành phần | Giá trị |
|---|---|
| Screen inset | 16dp |
| App bar | 64dp; back 48dp; title 24sp medium |
| Section header | 14sp, secondary; top 24dp, bottom 8dp |
| Card | bo góc 16dp, nền `#1C1C1E` |
| Row | min 64dp; padding dọc 14dp; icon 24dp; icon cách text 16dp |
| Row title | 17sp medium |
| Row description | 14sp regular, secondary |
| Divider | 1px, inset bằng icon + padding |
| Accent | Gold `#E8B84B` |
| Background | `#000000` |
| Primary text | `#FFFFFF` |
| Secondary text | `#B3FFFFFF` |

Dùng `Typeface` từ `assets/fonts/ProximaSoft*.otf` nếu có, fallback
`sans-serif` / `sans-serif-medium`.

### 3.3. Hành vi

- Back hoặc back gesture đóng dialog.
- `Unlock Locket Gold` và `Force feature gates` lưu vào `SharedPreferences`;
  giá trị được publish qua RNFB native module constants và Hermes getter đọc
  constants ngay khi bridge khởi động. Đổi switch cần restart Locket, không cần
  chờ Remote Config fetch.
- `Pause Locket Extra` bỏ qua toàn bộ runtime hook (Gold/feature gates) cho tới
  khi tắt pause. Menu vẫn mở được để bật lại.
- Switch Gold chỉ hiện khi patch `Unlock Locket Gold` có trong APK; nếu chỉ áp
  dụng patch Locket khác, dialog chỉ còn Pause/About, không có control chết.
- `Reset settings` xác nhận rồi xoá `SharedPreferences`, mở lại dialog.
- Không có search, export/import trong bản này.

---

## 4. Thành phần và file

### 4.1. Extension

| File | Trách nhiệm |
|---|---|
| `locket/LocketExtraEntry.java` | Nhận intent, show dialog, dọn shortcut cũ |
| `locket/LocketExtraDialog.java` | Dialog full-screen, app bar, sections, rows |
| `locket/LocketSettings.java` | SharedPreferences, reset, switch Gold/feature gates/pause |
| `locket/LocketRuntime.java` | Publish switch Gold/feature-gate qua RNFB config module constants |
| `patchesmenu/SettingsStyle.java` | Palette, dp, text, rounded, ripple, icon |
| `patchesmenu/SettingsRows.java` | section/card/info/action/value/expandable/switch |

`BUNDLE_VERSION` được sinh trong `BuildConfig` từ version của root project.

### 4.2. Patches

| File | Trách nhiệm |
|---|---|
| `locket/LocketExtraEntryPatch.kt` | Stub beta flag; đổi title/URL string; gọi `withLocketExtraRow` |
| `locket/LocketExtraRow.kt` | Chèn row sau beta row, append function ở Hermes footer |
| `locket/LocketExtraMenuPatch.kt` | Hook `MainActivity.onResume/onNewIntent`; patch ẩn, được Unlock Gold kéo vào |
| `locket/LocketUnlockGoldPatch.kt` | Hook `getConstants` + MainApplication; đánh dấu Gold patch đã áp dụng |
| `locket/LocketGoldRuntimePatch.kt` | Thay hai Hermes getter bằng đọc RNFB constants |
| `locket/LocketFingerprints.kt` | Fingerprint cho MainActivity, MainApplication, RNFirebase config |
| `locket/LocketHermes.kt` | `requireHermes96`, `stubHermesBoolGetter`, `replaceHermesFunctionBody`, `rehashHermes` |
| `locket/LocketHermesFunction.kt` | Đọc string table, `replaceHermesString` |

### 4.3. Thứ tự patch và `finalize`

`LocketGoldBadgePatch` kiểm tra SHA-1 của bundle gốc trước khi sửa. Nếu patch
entry chạy trước nó, check sẽ fail. Vì vậy:

- `LocketExtraEntryPatch` là dependency **không có tên**, không xuất hiện trong
  danh sách patch.
- Phần sửa Hermes nằm trong `finalize`, chạy sau tất cả patch execute.
- `LocketExtraMenuPatch` là `internal`, không có `name`, nên không xuất hiện
  trong danh sách patch. Cách làm giống hxreborn: mọi patch public của Locket
  (`Unlock Gold`, `Bypass SSL pinning`, `Spoof Firebase signing certificate`,
  `Keep Gold badge toggle state local`) đều `dependsOn(locketExtraMenuPatch)`,
  vì vậy menu luôn được áp dụng bất kể chọn patch nào.
- `LocketUnlockGoldPatch` init `LocketSettings` và gọi
  `markGoldPatchApplied()` trong `MainApplication.onCreate`, trước khi React
  Native đọc module constants.
- `LocketGoldRuntimePatch` là dependency của `LocketUnlockGoldPatch`; phần sửa
  Hermes getter cũng nằm trong `finalize` để không đụng SHA-1 gốc của
  `LocketGoldBadgePatch`.

Kết quả: các patch Gold vẫn thấy bundle gốc, còn entry/getter patch sửa bundle
sau cùng. Đã kiểm tra bằng cách apply đồng thời các patch Locket mặc định.

---

## 5. Runtime hooks

Gold/feature gates đã triển khai; cert/SSL chưa.

### 5.1. Gold + feature gates

Locket 1.247.3 giữ Remote Config của JS trên các bundled defaults; map native
`getAll()` không được chuyển vào cache JS trong lần chạy này. Vì vậy không thể
sửa `Lwj/m->o(String)Map` (native values builder) để thay đổi kết quả
`remoteConfig().getBoolean(key)`.

Cách đang dùng:

1. `LocketRuntime.addConfigConstants(Map)` thêm hai key vào map constants của
   `ReactNativeFirebaseConfigModule.getConstants()`:

   ```text
   android_gold_subscription_override -> LocketSettings.isUnlockGold()
   android_feature_gates_override     -> LocketSettings.isForceFeatureGates()
   ```

   Khi `Pause Locket Extra` bật, cả hai là `false`.

2. `LocketGoldRuntimePatch` thay body của hai Hermes getter
   `androidGoldSubscriptionOverride()` và `androidFeatureGatesOverride()` bằng
   đoạn bytecode đọc
   `global.nativeModuleProxy.RNFBConfigModule.<key>`.

3. Getter chạy khi React khởi động, nên switch có hiệu lực sau khi restart
   Locket. `MainApplication.onCreate` init `LocketSettings` trước khi bridge đọc
   constants.

Đã kiểm tra trên emulator: Gold ON ẩn banner "Get Locket Gold" và hiện section
`Locket Gold`; Gold OFF hiện lại banner; Pause ON ép cả hai về false.

### 5.2. Certificate / SSL

- Cert producer: branch theo `spoofCert`; tắt thì chạy code gốc.
- `CertificatePinner` / `HostnameVerifier`: branch theo `bypassPinning`.
- `RestartPolicy.REQUIRED` + prompt restart khi đóng menu.

### 5.3. Gold badge

Giữ patch Hermes + MMKV hiện tại. Menu chỉ hiển thị read-only; không ghi MMKV
trong phase này.

---

## 6. Kiểm thử

### 6.1. Build

```bash
ANDROID_HOME=/home/tdck/android-sdk \
GITHUB_ACTOR=local GITHUB_TOKEN=local \
./gradlew :extensions:extension:compileReleaseJavaWithJavac :patches:compileKotlin --offline

ANDROID_HOME=/home/tdck/android-sdk \
GITHUB_ACTOR=local GITHUB_TOKEN=local \
./gradlew :patches:build --offline
```

### 6.2. Apply thử bằng Morphe CLI

```bash
java -jar /tmp/opencode/morphe-desktop-2.4.0-all.jar patch \
  -p patches/build/libs/patches-1.9.0.mpp \
  --exclusive -e "Unlock Locket Gold" \
  --unsigned -o /tmp/locket-extra.apk /tmp/locket-base/base.apk
```

Kiểm tra tĩnh:

- Bundle có `com.locket.locket://x/extras`; `android/fix-prefab.gradle` và
  `app_store_subscription_renew` không còn.
- `Try new features early` và `https://locket.camera/secret` vẫn còn nguyên.
- `betaFeaturesEnabled` bắt đầu bằng `78 00 5c 00` (LoadConstTrue; Ret).
- Function `AccountManagementSheet` trỏ tới footer mới, size tăng thêm đúng
  140 byte của block được chèn.
- `MainActivity.onNewIntent` gọi `LocketExtraEntry.handleIntent` trước
  `invoke-super`.
- `MainActivity.onResume` gọi `LocketExtraEntry.install` sau `invoke-super`.

### 6.3. Test trên máy

| Nhóm | Case |
|---|---|
| Entry | Mở profile menu, thấy cả `Try new features early` và `Locket Extra`; bấm row mới mở dialog |
| Back | Back đóng dialog, không đóng Locket |
| UI | Insets, dark theme, font scale 1.0/1.5/2.0, màn hình nhỏ |
| Cold start | Kill app, mở lại, dialog không tự bật nếu không có intent |
| Deep link | Bấm row khi app đang foreground; không có crash/ANR |
| Regression | Row beta mở `locket.camera/secret`; Parent Center mở đúng trang; widget, camera, đăng nhập, Firebase, notification |
| Shortcut cũ | Shortcut `Locket Extra` cũ biến mất sau lần mở đầu |

### 6.4. Acceptance

- Menu mở < 300ms, không crash.
- Không thêm permission/mạng/Activity exported.
- APK tăng < ~150KB.
- Không regression patch Gold badge.
- UI khớp hxreborn: 16dp inset, card 16dp, row 64dp.

---

## 7. Rủi ro

| Rủi ro | Mức | Giảm |
|---|---|---|
| Locket đổi Hermes/row ở bản sau | Cao | Pin 1.247.3; fingerprint/pattern fail rõ |
| `com.locket.locket` alias đổi filter | Trung bình | Kiểm tra manifest khi update; fallback thêm filter `locket-extra` nếu cần |
| String title/URL đổi length | Thấp | Helper ném lỗi rõ; title pad space, URL dùng string cùng 28 ký tự |
| Test APK ghép thiếu split resource | Trung bình | Chỉ ảnh hưởng APK test thủ công; dùng APK full hoặc merge đủ density split khi test trên emulator |
| `finalize` chạy sau resource compile | Thấp | Đã test apply thực tế; bundle trong APK có thay đổi |
| Runtime switch Gold/feature gates có thể cần refresh/restart | Trung bình | UI ghi rõ; sau này thêm prompt restart |
| Runtime cert/SSL switch chưa có | Trung bình | UI hiện không hiển thị switch cert/SSL |
| Copy UI hxreborn vi phạm attribution | Thấp | Viết lại tối giản; giữ GPL-3.0 + credit nếu copy thêm |

---

## 8. Việc tiếp theo

1. Cert/SSL: branch theo setting + restart prompt.
2. Restart reminder + `MenuRestart`.
3. Việt hoá/English cho UI.
4. Test trên thiết bị thật; `PATCHES.md`, `patches-list.json` và `README.md`
   đã được cập nhật cho patch này.
