# Plan thay thế hệ thống value/option cho gọn hơn

> Mẫu tham chiếu: `Value.kt`/`Values.kt` của LiquidBounceLegacy — mỗi giá trị khai báo
> một chỗ (`boolean/int(range)/float/choices/color/text`), có validate (clamp vào
> range, thuộc danh sách choices) và UI tự render từ danh sách value.
> Plan này áp dụng pattern đó cho **hai tầng value hiện tại của repo này**,
> giữ nguyên tương thích ở cả hai tầng.

## 1. Hệ thống hiện tại

### 1.1 Tầng patch-time — Morphe patch options (`patches/`, Kotlin)

- Chỉ dùng `stringOption` (27 chỗ) và `booleanOption` (13 chỗ) của Morphe.
  Upstream thực ra có sẵn `intOption/floatOption/longOption/stringsOption/intsOption`
  và các slider/range option (`IntSliderOption`, `FloatRangeOption`, ...) nhưng repo chưa dùng.
- Bằng chứng của tình trạng "stringly-typed, tự validate lặp lại":
  - Idiom **choice-validate lặp ~10 lần**:
    `x?.trim()?.takeIf { it in VALID_* } ?: default`, kèm bộ `VALID_*` đặt riêng trong từng file
    (w3schools: startTab, textScale, maxZoomScale, uiFont, codeFont, rotationMode,
    refreshMode, defaultPalette, defaultFontSize; locket: orientationMode).
  - Cert SHA-1 `x?.trim()?.uppercase()` chép ở **4 file** `*SpoofFirebaseCertPatch.kt`;
    gms vendor fallback `trim().takeIf{isNotEmpty()} ?: GMS_CORE_VENDOR_GROUP_ID` chép ở **4 file**
    (`MicroGSupportPatch`, `WiFiKeyMicroGPatch`, `VtvgoMicroGPatch`, `MicroGRESupportPatch`),
    kèm `spoofedSignatureSha1` trim+lowercase cũng 4 lần.
  - Số liệu bị mã hoá thành string rồi parse tay ở use-site (`"5"`, `"1.15"`, `"13"`...).
- Điểm tốt sẵn có: `LocketPatchFactories.locketConfigTogglePatch(markMethod = ...)`
  đã gom pattern "toggle + đánh dấu applied" cho phần lớn patch Locket.

### 1.2 Tầng runtime — extension settings (`extensions/`, Java)

- `LocketSettings.java` — **1.442 dòng**, gồm 3 lớp boilerplate lặp theo từng feature:
  - 91 hằng `KEY_*` (SharedPreferences file `"morphe_extra"`, key dạng `locket_extra_*`),
  - 85 feature × bộ ba `volatile boolean xPatchApplied` + `markXPatchApplied()` + `isXPatchApplied()`,
  - facade `isXActive()` = `isActive(applied, KEY_X, default)` (helper `isActive/getBool/setBool/getIntClamped/setInt/setString` đã có sẵn ở cuối file).
  - 5 nhóm số có bộ ba hằng `MIN_/MAX_/DEFAULT_` rời (photo quality, video bitrate,
    widget refresh, widget blur, max video length); vài setting string có parse riêng
    (gold color, film style, captions spec, zoom tap stops, config overrides...).
- `LocketExtraDialog.java` — **2.010 dòng**, 75 lần gọi `switchRow(...)` viết tay,
  371 tham chiếu `LocketSettings.`; mỗi row phải tự nối: icon + title + trạng thái
  ban đầu từ prefs + listener ghi prefs + gating theo `isXPatchApplied()`.
- `LocketSettings.` được dùng tổng 636 lần trong 40 file (feature classes đọc
  `isXActive()`, dialog đọc/ghi cả 3 lớp trên). Các helper của app khác
  (`VideoQualityControl`, `Calc991Helper`, `NetMonsterHelper`) không dùng prefs —
  nhận giá trị qua bytecode lúc patch — nên tầng runtime cần thay chủ yếu ở Locket.
- **Ràng buộc ABI quan trọng:** 85 chỗ trong `patches/` chèn smali
  `invoke-static {}, Lme/toidicakhia/extension/locket/LocketSettings;->markXPatchApplied()V`
  (qua `LocketPatchFactories` hoặc `addInstruction` trực tiếp). Tên method `mark*`
  là hợp đồng giữa patches và extension, không được đổi/xoá nếu chưa sửa mọi injection site.

### 1.3 Vì sao thay

| | Hiện tại | Thêm một setting/value mới phải sửa |
|---|---|---|
| Patch option dạng choice | `stringOption` + `values` map + `validator` + `VALID_*` set + dòng trim/takeIf ở use-site | 4 chỗ trong 1 file (đôi khi 2 file nếu kèm hàm phụ trợ) |
| Cert/MicroG option | chép nguyên idiom ở 4 app | chép lại cả khối |
| Runtime setting (Locket) | `KEY_*` + field + `mark*` + `is*PatchApplied` + `is*Active()` + `MIN/MAX/DEFAULT` (nếu là số) + 1 `switchRow` viết tay trong dialog | ~6 chỗ trong 2 file lớn |

Mẫu LiquidBounce giải quyết đúng điểm này: khai báo value **một chỗ**
(tên/key, default, range/choices), validate tự chạy khi đọc/ghi, UI render từ danh sách.

## 2. Hệ thống thay thế đề xuất

Giữ nguyên ở cả hai tầng: **key, default, label của option; tên file prefs `"morphe_extra"`
và mọi key string; tên method `mark*PatchApplied`** (giai đoạn đầu). Chỉ thay cách
khai báo, cách validate và cách render.

### 2.1 Tầng patch-time: DSL option mỏng trên Morphe `Option<T>`

File mới `patches/src/main/kotlin/me/toidicakhia/patches/shared/option/ValueOptions.kt`.
Logic (theo đúng semantics hiện tại của từng idiom, chỉ là gom về một chỗ):

```kotlin
// Choice: thay stringOption + VALID_* set + trim/takeIf ở use-site
val orientationMode by choiceOption(
    key = "orientationMode",
    choices = mapOf("Follow system Auto-Rotate (Recommended)" to "unspecified",
                    "Keep portrait" to "sensorPortrait"),
    default = "unspecified",
    title = "...", description = "...",
)
// đọc: orientationMode đã trim + thuộc choices, hoặc default — use-site không còn mệnh đề nào.

// Text có fallback: thay trim().takeIf{isNotEmpty()} ?: FALLBACK (MicroG vendor, menuTitle...)
val vendorGroupId by textOption(key = "gmsCoreVendorGroupId", default = GMS_CORE_VENDOR_GROUP_ID, ...)

// Cert SHA-1: thay trim().uppercase() ở 4 file
val originalCert by certSha1Option(key = "originalCert", uppercase = true, ...)

// Cặp option MicroG dùng chung cho 4 app thay cho 2 khối chép trùng
// (trả về holder, patch vẫn khai báo bằng by như cũ)
```

- Nền vẫn là `Option<String>`/`Option<Boolean>` của Morphe nên **metadata xuất ra
  (`patches-list.json`, label, default, key) không đổi** — manager tương thích 100%.
- Về số liệu dạng string (`maxZoomScale`, `textScale`, `defaultFontSize`...):
  phase đầu giữ string-backed `choiceOption` (trả string đã validate như hiện tại).
  Chuyển sang typed `intOption/floatOption` của Morphe là thay đổi metadata
  (manager lưu option theo kiểu khác, có thể reset lựa chọn đã lưu của user)
  nên làm riêng từng option, khi thấy UI số/slider của manager thực sự tốt hơn.
- `booleanOption` giữ nguyên (đã gọn), chỉ thống nhất đặt tên qua alias nếu muốn đồng bộ DSL.

### 2.2 Tầng runtime: registry `SettingValue` + feature-id

File mới trong extension, vd `extension/shared/settings/`:

```java
// Tương đương BoolValue / IntValue(range) / TextValue / ListValue của LiquidBounce
BoolSetting    { String key; boolean def;                                  get(prefs), set(ctx,v) }
IntSetting     { String key; int def, min, max;                         // clamp như validate của LB
StringSetting  { String key; String def; }
ChoiceSetting  { String key; List<String> choices; String def; }        // thuộc choices hoặc def
```

- `LocketSettings` trở thành facade trên registry:
  - Mỗi feature = một bản ghi `LocketFeature { String id; BoolSetting setting; String markMethod; }`
    trong `Map<String, LocketFeature>` tĩnh — thay 85 bộ ba field/mark/is bằng một `EnumSet<String> applied`.
  - `isXActive()` cũ giữ nguyên chữ ký, thân hàm thành một dòng gọi registry
    (`return feature("gold").setting.isActive(prefs)`) trong giai đoạn chuyển đổi.
  - `markXPatchApplied()` / `isXPatchApplied()` giữ tên (ABI smali), thân hàm delegate
    sang `markApplied("gold")` / `isApplied("gold")`. Chỉ xoá shim khi mọi injection site đã chuyển.
  - Bộ ba `MIN_/MAX_/DEFAULT_` gộp vào `IntSetting` (photo quality, bitrate, widget refresh/blur, max video length, streak days...).
  - Setting string có parse riêng (goldColor, filmStyle, captionsSpec, zoomTapStops,
    configOverrides, customCaptions...) giữ nguyên hàm parse — chỉ đổi nguồn đọc/ghi
    xuống `StringSetting`, không đổi format dữ liệu đã lưu.
- `LocketExtraDialog` render theo registry: khai báo section → feature/row type,
  builder dùng chung dựng `switchRow`/slider/text row qua `SettingsRows` sẵn có
  (gồm cả gating `isApplied(id)` và `isPaused()` như hiện tại).
  Row đặc thù (chọn màu, captions studio, film style, biometric timeout...) giữ dạng
  custom qua một escape hatch `customRow(...)` trong cùng section — không ép mọi thứ vào khuôn.
- Tương ứng phía Kotlin: `LocketPatchFactories` thêm overload nhận `featureId`
  để sinh `invoke-static ->markApplied(\"gold\")` (hoặc giữ `markMethod` cũ);
  chuyển dần theo từng patch, không đổi đồng loạt 85 injection.

## 3. Lộ trình theo phase (mỗi phase xong đều build + test xanh)

### Phase 0 — Inventory & lưới an toàn
- Xuất bảng đối chiếu: mọi option patch-time (key/default/label/values/validator),
  mọi `KEY_*` + default + range, danh sách 85 `mark*`, và 75 row của ExtraDialog.
  Bảng này là hợp đồng tương thích cho các phase sau.
- Test đối chiếu tự động: `patches-list.json` sinh ra không đổi (diff sạch);
  extension có test dump key→default không đổi. Chạy lại
  `./gradlew :patches:test` và test của module extension.

### Phase 1 — Patch-time option DSL (rủi ro thấp, làm trước)
- Thêm `shared/option/ValueOptions.kt` (`choiceOption`, `textOption`, `certSha1Option`, cặp MicroG).
- Migrate theo cụm: (a) w3schools choice options + xoá `VALID_*` set và mệnh đề
  trim/takeIf ở use-site; (b) 4 file cert; (c) 4 file MicroG; (d) locket
  orientation/rotation/clone package... tương tự.
- Giữ nguyên key/default/label → `PatchListGeneratorTest` và test từng patch phải xanh như cũ.
- Thêm test cho bản thân helper (trim, fallback, ngoài choices, hoa/thường).

### Phase 2 — Runtime core + registry nội bộ (chưa đổi bề mặt công khai)
- Thêm `SettingValue` types trong extension trên nền helper `getBool/setBool/getIntClamped/...` sẵn có.
- `LocketSettings` chuyển lưu trữ nội bộ sang registry + `EnumSet` applied;
  toàn bộ method công khai cũ (`mark*`, `is*PatchApplied`, `is*Active`, getter số/chuỗi)
  giữ chữ ký, trở thành delegate một dòng.
- `KEY_*` và cặp `MIN/MAX/DEFAULT` giữ làm alias trỏ vào registry trong phase này.
- Test extension hiện có (`LocketConfigOverridesTest`, `CertSpoofTest`, ...) + test mới
  cho registry (default, clamp, key không đổi) phải xanh.

### Phase 3 — Chuyển injection site của patches sang feature-id
- `LocketPatchFactories`: overload `featureId` phát sinh lời gọi mark-theo-id.
- Migrate theo nhóm patch (gold/camera/social/history/captions/...);
  các `addInstruction("...markXPatchApplied...")` viết tay chuyển sau cùng.
- Sau khi mọi site chuyển: xoá dần shim `mark*` đặt tên theo feature
  (mỗi lần xoá một nhóm, kèm build/test xanh).

### Phase 4 — ExtraDialog khai báo theo section
- Định nghĩa section (Gold, Camera, Privacy, Social, Debug...) gồm các feature + row type.
- Rederer dùng chung thay 75 `switchRow` viết tay, lần lượt từng section;
  row đặc thù nằm ở escape hatch. Giữ nguyên hành vi: gating theo applied,
  `isPaused()`, thứ tự section, icon/title/subtitle.
- Đây là phase va chạm UI mạnh nhất — làm sau khi registry đã ổn định ở Phase 2–3.

### Phase 5 — Dọn call site & facade
- Feature classes đọc registry trực tiếp (`LocketSettings.feature("gold")...`)
  theo từng nhóm thư mục (camera 28 file là nhóm lớn nhất); xoá facade `is*Active()` tương ứng.
- Các app khác chưa dùng prefs thì không ép chuyển; chỉ đảm bảo `SettingValue` dùng chung được nếu sau này cần.

### Phase 6 — Cleanup
- Xoá `VALID_*` set sót, bộ ba `MIN_/MAX_/DEFAULT_`, shim `mark*/is*` không còn dùng,
  alias `KEY_*` thừa; cập nhật `docs/CONTRIBUTING.md` nếu có mô tả cách khai báo option/setting.

## 4. Rủi ro & giảm thiểu

| Rủi ro | Giảm thiểu |
|---|---|
| Đổi tên `mark*PatchApplied` làm vỡ patch đã áp (85 injection site) | Giữ shim đặt tên tới Phase 3; chỉ xoá theo nhóm sau khi site tương ứng đã chuyển |
| Key/default prefs bị đổi → mất setting của user | Phase 0 inventory + test dump key→default; file prefs `"morphe_extra"` giữ nguyên |
| Metadata option đổi (label/default/type) → manager hiển thị khác / reset lựa chọn đã lưu | Phase 1 giữ string-backed, diff `patches-list.json` phải sạch; typed numeric làm riêng từng option |
| Row dialog đổi hành vi (gating, paused, listener) | Phase 4 làm từng section, giữ escape hatch cho row đặc thù, đối chiếu inventory 75 row |
| Setting string có format lưu riêng (captions spec, zoom stops, config overrides) | Không đổi parser/format; registry chỉ thay tầng đọc/ghi |
| Thay đổi lớn khó review | Mỗi phase là PR riêng; Phase 1 và Phase 2 độc lập nhau, làm được song song |

## 5. Tiêu chí nghiệm thu

- `patches-list.json` sinh ra không đổi sau Phase 1 (diff sạch).
- Dump `key → default (và range)` của extension không đổi sau Phase 2.
- Toàn bộ test hiện có của `:patches` và extension xanh; có thêm test cho helper/registry mới.
- Thêm một setting Locket mới chỉ cần: 1 bản ghi feature + 1 dòng khai báo trong section của dialog (thay vì ~6 chỗ như hiện tại).
- Thêm một patch option dạng choice chỉ cần 1 lần gọi `choiceOption(...)` (thay vì `stringOption` + set `VALID_*` + mệnh đề validate ở use-site).

## 6. Quyết định đã chốt & trạng thái triển khai

Quyết định của người dùng: **chỉ làm phía extension**; số liệu dùng dạng typed;
`mark*PatchApplied` giữ làm shim theo feature-id.

Đã triển khai trong extension (Phase 2 + khởi đầu Phase 4):

- Core mới `me.toidicakhia.extension.shared.settings`: `SettingValue<T>`
  cùng `BoolSetting`, `IntSetting` (clamp theo min/max, hoặc unbounded),
  `LongSetting`, `StringSetting`, `ChoiceSetting<T>` (validate: ngoài choices → default).
- `LocketSettings`: 85 field `xPatchApplied` + `mark*`/`is*` được thay bằng
  `Set<String> APPLIED_FEATURES` với `markApplied(id)` / `isApplied(id)` /
  `unmarkApplied(id)`; mọi method `markXPatchApplied()` / `isXPatchApplied()`
  giữ nguyên tên và trở thành shim một dòng (ABI smali từ phía patches không đổi —
  phía `patches/` không bị đụng tới trong đợt này).
- Toàn bộ facade bool/int/string/long của `LocketSettings` đọc/ghi qua các hằng
  setting trong registry (`UNLOCK_GOLD`, `PHOTO_QUALITY`, `VIDEO_SIZE`, `TIMER_SECONDS`, ...),
  gồm cả các nhóm số cũ. Toàn bộ 97 hằng `KEY_*`, 15 hằng `MIN_/MAX_/DEFAULT_` và
  `VIDEO_SIZE_AUTO` đã được inline trực tiếp vào định nghĩa registry rồi xoá
  (test dùng `Setting.key()` thay cho `KEY_*`, dialog dùng `setting.min()/max()`).
  Key/default/range giữ nguyên từng giá trị — inventory ở Phase 0 được đối chiếu bằng test.
- `LocketExtraDialog`: thêm helper `switchSetting(card, featureId, icon, title, desc, setting[, afterChange])`
  (gating theo `isApplied`, đọc/ghi qua `getSetting`/`setSetting`) và đã migrate
  **toàn bộ 75 switch row** của mọi section; các gate `isXPatchApplied()` trong dialog
  cũng chuyển sang `isApplied("<id>")`. Row đặc thù (slider số, action row, dialog chọn
  màu/font...) giữ nguyên dạng riêng. `switchSetting` trả về row để giữ trường hợp
  gán vào field (`customCaptionsSwitchRow`).
- Dọn facade: sau khi dialog chuyển sang registry, **167 method** `isXEnabled` /
  `isXPatchApplied` / `setXEnabled` trong `LocketSettings` không còn call site nào
  (kiểm tra cả tên trong `patches/` và chuỗi reflection trong test) đã bị xoá.
  Các method không có caller trong Java nhưng được patches chèn smali gọi theo tên
  (`applyShareWatermarkSetting`, `effectiveJpegQuality`, `noteCameraState`,
  `goldBadgeServerValue`, ...) và toàn bộ shim `mark*PatchApplied` được giữ nguyên.
  `LocketSettings` còn ~1.255 dòng (gốc 1.442) với phần lớn là registry + logic đặc thù.
- Setting trong registry được bind `PrefsProvider` (`LocketPreferences.PROVIDER`) ngay khi
  khai báo nên dùng được `setting.get()` / `setting.set(context, value)`; bản explicit
  `get(prefs)`/`set(prefs, value)` vẫn giữ cho code thuần và test. Các bridge
  `getSetting/setSetting` trong `LocketSettings` đã bị xoá.
- 141 facade getter/setter/`isXActive`/`isXPatchApplied` thuần trong `LocketSettings`
  đã bị xoá sau khi toàn bộ call site (253 chỗ, kể cả internal) chuyển sang
  `SETTING.get()` / `SETTING.set(context, ...)` / `LocketSettings.isActive(id, SETTING)`
  / `LocketSettings.isApplied(id)`. Giữ lại các method có logic riêng
  (validate màu/film style, parse chuỗi, các biến thể active có điều kiện thêm như
  `isCustomQuickReactionsActive`) và mọi entry point patches gọi qua smali.
  `isActive(String, BoolSetting)` được mở public để thay các facade `isXActive()`.
- Setting gắn với feature dùng các subclass `FeatureBoolSetting` / `FeatureIntSetting` /
  `FeatureStringSetting` / `FeatureLongSetting` / `FeatureChoiceSetting` (mang feature-id)
  nên call site hỏi chính value: `SETTING.isApplied()` / `SETTING.isActive()` (bool) thay cho
  `LocketSettings.isApplied("id")` / `isActive("id", SETTING)` (helper
  `isActive(String, BoolSetting)` đã bị xoá). Mọi setting thuộc một feature đều đã gắn
  feature-id (kể cả setting phụ như `SPOOF_LATITUDE`, `VIDEO_SIZE`, các widget-hide-*).
  Feature không có setting tương ứng (vd `goldBadge`, `compactPreview`, `historyReaction`,
  ...) vẫn dùng `isApplied("id")`; với `customWidget` — feature không có một master toggle
  mà gồm 5 sub-setting — cũng giữ dạng chuỗi ở các gate kiểm tra ở tầng feature.
- Phần SharedPreferences được tách thành `LocketPreferences` riêng (context đã bind,
  cache, `get`/`getForWrite`/`flush`/`resetToDefaults`); `LocketSettings.init()` giữ lại
  làm delegate vì patched bytecode gọi theo tên, các caller trong extension chuyển sang
  `LocketPreferences` trực tiếp. Test reset state qua reflection cũng trỏ sang class mới.
  Cả `LocketPreferences` lẫn các subclass `Feature*Setting` nằm trong subpackage
  `me.toidicakhia.extension.locket.settings`; core dùng chung nằm ở
  `me.toidicakhia.extension.shared.settings`. `LocketSettings` giữ ở package
  `me.toidicakhia.extension.locket` vì phía patches tham chiếu smali theo FQCN
  (`Lme/toidicakhia/extension/locket/LocketSettings;`) — không di chuyển được.
- Test: thêm `SettingValueTest` (clamp/choice/null-prefs/shim equivalence);
  6 test cũ dùng reflection vào field `xPatchApplied` đã chuyển sang `markApplied`/`unmarkApplied`.
  `:extensions:extension:testDebugUnitTest` và `assembleRelease` đều xanh.

Đã làm tiếp ở phía patches (Phase 1 phần an toàn, sau khi quét lại toàn bộ
`patches/` và xác nhận không tham chiếu nào tới `LocketSettings` bị vỡ):
`shared/option/ValueOptions.kt` cung cấp `choiceOption` / `textOption` /
`certSha1Option` trên nền `stringOption` của Morphe — đọc giá trị đã trim +
validate (thuộc choices / không rỗng / đúng case) ngay tại delegate, thay cho
idiom `?.trim()?.takeIf { it in VALID_* } ?: default` lặp ở use-site.
Đã migrate 11 choice site, 1 text site (`menuTitle`), 4 cert site và gom cặp
option MicroG của 4 app về `shared/gms/MicroGOptions.kt`
(`microGOptions(...)` / `microGVendorOption()`). Metadata không đổi: sinh lại
`patches-list.json` và diff với baseline cho kết quả giống hệt;
`:patches:test` xanh. Các bộ `VALID_*` vẫn giữ vì JS generation và validator
hiện tại còn dùng tới.

Description cũng chuyển vào value: `SettingValue` có `desc(String)` cho mô tả tĩnh
và `describe(Function)` cho mô tả theo giá trị hiện tại (`description()` /
`descriptionFor(v)`), khai báo ngay tại định nghĩa registry. Dialog chỉ đọc
`setting.description()` — tham số description biến mất khỏi `switchSetting`,
các hàm mô tả động (photo/video quality, widget refresh/blur, biometric timeout,
streak, font, gold color, video size, film style, spoofed time) chuyển thành
`describe(...)` trên setting tương ứng; bảng `GOLD_COLOR_OPTIONS` chuyển vào
`LocketSettings`. Ngoại lệ giữ tại dialog: `zoomTapStopsDescription` (dựa trên
text đã format của danh sách stops), `savedDraftsDescription` (đếm drafts) và
mô tả tọa độ spoof (phụ thuộc hai setting lat/long).

Render setting trong `LocketExtraDialog` cũng được gom về ba helper:
`showChoiceDialog` (5 dialog chọn từ danh sách), `showTextDialog` (5 dialog nhập
text) và overload `showSliderDialog(title, IntSetting, step, suffix, hint, row, description)`
cho 4 slider gắn với row; bảng màu vàng (`GOLD_COLOR_OPTIONS`) dùng chung cho cả
mô tả và dialog chọn màu. Các hàm render còn lại giữ riêng vì khác biệt thật
(slider blur dạng lựa chọn kèm refresh widget, dialog gallery, ...).

Chưa làm: chuyển các option dạng số sang typed `intOption/floatOption`
(thay đổi metadata, lựa chọn đã lưu của user có thể bị reset — cần chốt riêng)
và Phase 3 (đổi injection site ở `patches/` sang feature-id).
