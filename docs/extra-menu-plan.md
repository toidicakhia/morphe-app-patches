# Locket Extra menu — kế hoạch và trạng thái

> **Trạng thái:** Phase 1 đã triển khai, gồm UI và entry point trong settings.
> Các runtime switch cho Gold/network là phase tiếp theo.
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
- Các patch tĩnh chỉ hiển thị là "có trong bundle"; không giả làm toggle live
  khi chưa có runtime hook.

---

## 2. Entry point trong settings

### 2.1. Vì sao không chèn row native

Settings của Locket là React Native + Hermes. Không có layout XML hay row
native để clone/chèn như TeraBox. Vì vậy cách thực tế là **tái sử dụng một row
có sẵn** trong profile menu.

### 2.2. Row được tái sử dụng

Locket 1.247.3 có row ẩn:

```text
Try new features early
  -> Linking.openURL("https://locket.camera/secret")
  -> chỉ render khi betaFeaturesEnabled() == true
```

Row này phù hợp vì:

- Nằm trong profile menu, cùng vị trí trực quan với các settings khác.
- Chỉ dùng để mở trang đăng ký beta, không phải chức năng cốt lõi.
- Chỉ có một caller của `betaFeaturesEnabled`, nên ép flag true không mở
  thêm tính năng beta nào khác.

### 2.3. Cách patch

`LocketExtraEntryPatch.kt` sửa Hermes bundle `assets/index.android.bundle`:

1. Stub `betaFeaturesEnabled()` thành `true`.
2. Đổi URL `https://locket.camera/secret` (28 ký tự) thành
   `com.locket.locket://x/extras` (28 ký tự), ghi đè tại chỗ trong string table.
3. Đổi label ở các locale có trong bundle thành `Locket Extra`, pad bằng space
   để giữ nguyên độ dài string.
4. Tính lại SHA-1 footer của bundle.

URL mới dùng scheme `com.locket.locket` đã có intent filter sẵn trên
`com.locket.Locket.AppEntry` (activity-alias trỏ tới `MainActivity`). Vì vậy
không cần sửa `AndroidManifest.xml`, không thêm component exported mới.

### 2.4. Bắt intent

`LocketExtraMenuPatch.kt` hook `MainActivity`:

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

`MainActivity` là `singleTask`, nên khi Locket đang chạy intent sẽ vào
`onNewIntent`. Nếu hệ thống tạo instance mới, `onResume` vẫn bắt được qua
`getIntent()`.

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
│  │ ★ Unlock Locket Gold          │  │  read-only, no live switch
│  │   Included in this bundle...  │  │
│  │ ⚙ Force feature gates         │  │
│  └───────────────────────────────┘  │
│                                     │
│  NETWORK                            │
│  ┌───────────────────────────────┐  │
│  │ 🧭 Spoof Firebase certificate │  │
│  │ 🔒 Bypass SSL pinning         │  │
│  └───────────────────────────────┘  │
│                                     │
│  ABOUT                              │
│  ┌───────────────────────────────┐  │
│  │ Reset settings              > │  │
│  │ Menu entry        Profile menu│  │
│  │ App version            1.247.3│  │
│  │ Patch bundle             1.9.0│  │
│  └───────────────────────────────┘  │
│                                     │
│  PATCHES IN THIS BUNDLE             │
│  ┌───────────────────────────────┐  │
│  │ Unlock Locket Gold         ⌄  │  │  expandable
│  │ Spoof Firebase cert        ⌄  │  │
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
- `Reset settings` xác nhận rồi xoá `SharedPreferences`, mở lại dialog.
- `Applied patches` là row mở rộng, chỉ đọc.
- Không có search, pause, export/import trong bản này.
- Không dùng switch cho patch tĩnh; switch chỉ xuất hiện khi runtime hook tương
  ứng được triển khai.

---

## 4. Thành phần và file

### 4.1. Extension

| File | Trách nhiệm |
|---|---|
| `locket/LocketExtraEntry.java` | Nhận intent, show dialog, dọn shortcut cũ |
| `locket/LocketExtraDialog.java` | Dialog full-screen, app bar, sections, rows |
| `locket/LocketSettings.java` | SharedPreferences, reset; key runtime để dành |
| `locket/LocketPatchCatalog.java` | Danh sách patch + mô tả read-only |
| `patchesmenu/SettingsStyle.java` | Palette, dp, text, rounded, ripple, icon |
| `patchesmenu/SettingsRows.java` | section/card/info/action/value/expandable/switch |

`BUNDLE_VERSION` được sinh trong `BuildConfig` từ version của root project.

### 4.2. Patches

| File | Trách nhiệm |
|---|---|
| `locket/LocketExtraEntryPatch.kt` | Sửa Hermes: beta flag, URL, label |
| `locket/LocketExtraMenuPatch.kt` | Hook `MainActivity.onResume/onNewIntent` |
| `locket/LocketFingerprints.kt` | Fingerprint cho hai method của MainActivity |
| `locket/LocketHermes.kt` | `requireHermes96`, `stubHermesBoolGetter`, `rehashHermes` |
| `locket/LocketHermesFunction.kt` | Đọc string table, `replaceHermesString` |

### 4.3. Thứ tự patch và `finalize`

`LocketGoldBadgePatch` kiểm tra SHA-1 của bundle gốc trước khi sửa. Nếu patch
entry chạy trước nó, check sẽ fail. Vì vậy:

- `LocketExtraEntryPatch` là dependency **không có tên**, không xuất hiện trong
  danh sách patch.
- Phần sửa Hermes nằm trong `finalize`, chạy sau tất cả patch execute.
- `LocketExtraMenuPatch` là patch công khai duy nhất, tên `Locket Extra menu`.

Kết quả: các patch Gold vẫn thấy bundle gốc, còn entry patch sửa bundle sau
cùng. Đã kiểm tra bằng cách apply đồng thời các patch Locket mặc định.

---

## 5. Runtime hooks dự kiến

Chưa triển khai trong phase này.

### 5.1. Gold + feature gates

Hook `FirebaseRemoteConfig.getBoolean(String)` (hoặc wrapper tương ứng):

```text
android_gold_subscription_override -> LocketSettings.unlockGold()
androidFeatureGatesOverride        -> LocketSettings.forceFeatureGates()
khác                               -> chạy code gốc
```

Lưu ý: `LocketUnlockGoldPatch` hiện đã stub Hermes getter thành `true`; khi
chuyển sang runtime hook phải bỏ stub để switch tắt được.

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
  --exclusive -e "Locket Extra menu" \
  --unsigned -o /tmp/locket-extra.apk /tmp/locket-base/base.apk
```

Kiểm tra tĩnh:

- Bundle có `com.locket.locket://x/extras`, không còn
  `https://locket.camera/secret`.
- Label `Try new features early` và các translation đã đổi thành
  `Locket Extra`.
- `betaFeaturesEnabled` bắt đầu bằng `78 00 5c 00` (LoadConstTrue; Ret).
- `MainActivity.onNewIntent` gọi `LocketExtraEntry.handleIntent` trước
  `invoke-super`.
- `MainActivity.onResume` gọi `LocketExtraEntry.install` sau `invoke-super`.

### 6.3. Test trên máy

| Nhóm | Case |
|---|---|
| Entry | Mở profile menu, thấy row `Locket Extra`, bấm mở dialog |
| Back | Back đóng dialog, không đóng Locket |
| UI | Insets, dark theme, font scale 1.0/1.5/2.0, màn hình nhỏ |
| Cold start | Kill app, mở lại, dialog không tự bật nếu không có intent |
| Deep link | Bấm row khi app đang foreground; không có crash/ANR |
| Regression | Widget, camera, đăng nhập, Firebase, notification |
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
| Label tiếng Hàn chưa có trong string table | Thấp | Các locale khác đã đổi; nếu app lấy tiếng Hàn từ nguồn khác, row có thể vẫn hiện label cũ |
| String mới dài hơn string cũ | Thấp | Helper ném lỗi rõ; hiện tại pad space, giữ nguyên length |
| `finalize` chạy sau resource compile | Thấp | Đã test apply thực tế; bundle trong APK có thay đổi |
| Runtime switch chưa có | Trung bình | UI ghi rõ "included in this bundle" |
| Copy UI hxreborn vi phạm attribution | Thấp | Viết lại tối giản; giữ GPL-3.0 + credit nếu copy thêm |

---

## 8. Việc tiếp theo

1. Runtime Gold/feature gates: hook Remote Config, thêm switch, bỏ stub Hermes.
2. Cert/SSL: branch theo setting + restart prompt.
3. Restart reminder + `MenuRestart`.
4. Việt hoá/English cho UI.
5. Test trên thiết bị thật; cập nhật `PATCHES.md`, `patches-list.json`,
   `README.md` và `NOTICE` nếu cần.
