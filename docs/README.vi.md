<div align="center">

# toidicakhia's Morphe Patches

**Bộ sưu tập 206 bản vá ứng dụng Android dành cho 15 ứng dụng, được xây dựng cho [Morphe](https://morphe.software).**

[English](../README.md) · [Tiếng Việt](README.vi.md)

<p> <a href="https://morphe.software/add-source?github=toidicakhia/morphe-app-patches"> <img src="../.github/assets/add-to-morphe.svg" alt="Thêm vào Morphe" width="185" height="48"> </a> </p>

<p> <img src="https://img.shields.io/badge/Patches-206-6366f1?style=for-the-badge" alt="Tổng số bản vá"> <img src="https://img.shields.io/badge/Apps-15-0ea5e9?style=for-the-badge" alt="Ứng dụng được hỗ trợ"> <a href="../LICENSE"><img src="https://img.shields.io/badge/License-GPL--3.0-22c55e?style=for-the-badge" alt="Giấy phép GPL-3.0"></a> <a href="https://github.com/toidicakhia/morphe-app-patches/issues"><img src="https://img.shields.io/github/issues/toidicakhia/morphe-app-patches?style=for-the-badge&color=f59e0b" alt="GitHub Issues"></a> </p>

<p> <a href="https://ko-fi.com/toidicakhia"> <img src="https://ko-fi.com/img/githubbutton_sm.svg" alt="ko-fi"> </a> </p>

<p> <a href="#nội-dung">Ứng dụng được hỗ trợ</a> • <a href="#cách-sử-dụng">Cách sử dụng</a> • <a href="#tự-build-từ-mã-nguồn">Build</a> • <a href="#đóng-góp">Đóng góp</a> • <a href="#ủng-hộ--quyên-góp">Quyên góp</a> • <a href="PATCHES.md">Danh sách bản vá</a> • <a href="../CHANGELOG.md">Lịch sử thay đổi</a> </p>

</div>

---

> [!TIP]
> Gặp lỗi, muốn có tính năng mới hoặc cần hỗ trợ phiên bản ứng dụng mới hơn? **[Mở issue](https://github.com/toidicakhia/morphe-app-patches/issues)** và chọn mẫu phù hợp:
>
> * **Bug report** — báo lỗi trên các phiên bản hiện được hỗ trợ
> * **Feature request** — ý tưởng cho bản vá hoặc cải tiến mới
> * **Suggest new app** — ứng dụng chưa có trong bộ patch này
> * **Suggest app update** — phiên bản mới hơn của ứng dụng đã được hỗ trợ

---

## Nội dung

Bộ patch này hiện có **206 bản vá** cho **15 ứng dụng**. Chỉ các **phiên bản chính xác** được liệt kê bên dưới mới được hỗ trợ — bản phát hành mới hơn thường cần cập nhật fingerprint.

| \# | Ứng dụng | Số bản vá | Phiên bản hỗ trợ | Package ID |
| ---: | --- | :---: | :---: | --- |
| 1 | **[1.1.1.1](PATCHES.md#1111-comcloudflareonedotonedotonedotone)** | `3` | `6.38.12` | [`com.cloudflare.onedotonedotonedotone`](https://play.google.com/store/apps/details?id=com.cloudflare.onedotonedotonedotone) |
| 2 | **[Claude](PATCHES.md#claude-comanthropicclaude)** | `12` | `1.261211.51` | [`com.anthropic.claude`](https://play.google.com/store/apps/details?id=com.anthropic.claude) |
| 3 | **[EZVIZ](PATCHES.md#ezviz-comezviz)** | `3` | `7.6.11.1125` | [`com.ezviz`](https://play.google.com/store/apps/details?id=com.ezviz) |
| 4 | **[G Navigation](PATCHES.md#g-navigation-comgnavigationmobile)** | `9` | `2.8`, `2.7` | [`com.gnavigation.mobile`](https://play.google.com/store/apps/details?id=com.gnavigation.mobile) |
| 5 | **[HTTP Sniffer](PATCHES.md#http-sniffer-comanetcapturemock)** | `2` | `3.1.1-ad_mob` | [`com.anetcapture.mock`](https://play.google.com/store/apps/details?id=com.anetcapture.mock) |
| 6 | **[Locket Widget](PATCHES.md#locket-widget-comlocketlocket)** | `112` | `2.5.2` | [`com.locket.Locket`](https://play.google.com/store/apps/details?id=com.locket.Locket) |
| 7 | **[NetMonster](PATCHES.md#netmonster-czmroczisnetmonster)** | `3` | `5.5.0` | [`cz.mroczis.netmonster`](https://play.google.com/store/apps/details?id=cz.mroczis.netmonster) |
| 8 | **[Proxyman](PATCHES.md#proxyman-comproxymanproxymanandroid)** | `1` | `1.33.0` | [`com.proxyman.proxymanandroid`](https://play.google.com/store/apps/details?id=com.proxyman.proxymanandroid) |
| 9 | **[Scientific Calculator 991+](PATCHES.md#scientific-calculator-991-advancedscientificcalculatorcalc991plus)** | `3` | `7.7.8.345` | [`advanced.scientific.calculator.calc991.plus`](https://play.google.com/store/apps/details?id=advanced.scientific.calculator.calc991.plus) |
| 10 | **[TeraBox](PATCHES.md#terabox-comduboxdrive)** | `1` | `4.30.0` | [`com.dubox.drive`](https://play.google.com/store/apps/details?id=com.dubox.drive) |
| 11 | **[Universal Copy](PATCHES.md#universal-copy-comcamelcorpuniversalcopy)** | `3` | `7.2.3` | [`com.camel.corp.universalcopy`](https://play.google.com/store/apps/details?id=com.camel.corp.universalcopy) |
| 12 | **[VTVGo](PATCHES.md#vtvgo-vnvtvvtvgo)** | `14` | `12.12.10` | [`vn.vtv.vtvgo`](https://play.google.com/store/apps/details?id=vn.vtv.vtvgo) |
| 13 | **[W3Schools](PATCHES.md#w3schools-comw3schoolsappprod)** | `31` | `1.0.12` | [`com.w3schools.app.prod`](https://play.google.com/store/apps/details?id=com.w3schools.app.prod) |
| 14 | **[WeDJ](PATCHES.md#wedj-compioneerdjwedj)** | `2` | `1.1.4.5` | [`com.pioneerdj.WeDJ`](https://play.google.com/store/apps/details?id=com.pioneerdj.WeDJ) |
| 15 | **[WiFi Master](PATCHES.md#wifi-master-comhalowifikeywifilocating)** | `7` | `5.6.7` | [`com.halo.wifikey.wifilocating`](https://play.google.com/store/apps/details?id=com.halo.wifikey.wifilocating) |

> Mô tả đầy đủ, tuỳ chọn và ghi chú tương thích cho từng bản vá có trong **[PATCHES.md](PATCHES.md)**. Lịch sử phát hành được ghi trong **[CHANGELOG.md](../CHANGELOG.md)**.

---

## Cách sử dụng

1. **Cài Morphe** — Tải [Morphe Manager](https://github.com/MorpheApp/morphe-manager) (Android) hoặc [Morphe Desktop](https://github.com/MorpheApp/morphe-desktop).
2. **Thêm nguồn này** — Nhấn nút **Thêm vào Morphe** ở đầu trang, hoặc thêm URL của file `patches-bundle.json` được tạo tự động.
3. **Chọn & patch** — Chọn ứng dụng mục tiêu và các bản vá bạn muốn áp dụng.
4. **Cài APK** — Gỡ ứng dụng gốc trước nếu gặp xung đột chữ ký.

> [!NOTE]
> APK đã patch được ký bằng khoá khác. **Hãy sao lưu dữ liệu ứng dụng** trước khi thay thế bản gốc. Một số bản vá cố ý bỏ quyền hoặc tính năng (ví dụ quyền Internet trong Universal Copy).

---

## Tự build từ mã nguồn

Yêu cầu: **JDK 21**, **Android SDK 36** (`ANDROID_HOME` hoặc `sdk.dir` trong `local.properties`), cùng thông tin đăng nhập GitHub có quyền `read:packages` cho Morphe GitHub Packages registry.

```bash
export GITHUB_ACTOR=<your GitHub user>
export GITHUB_TOKEN=<token with read:packages>

./gradlew :patches:buildAndroid
```

Bundle được tạo tại `patches/build/libs/patches-*.mpp` và có thể áp dụng bằng Morphe Desktop hoặc Morphe CLI.
Xem [CONTRIBUTING.md](CONTRIBUTING.md) để biết hướng dẫn đầy đủ về cài đặt, build và phát triển.

---

## Đóng góp

Mọi đóng góp đều được hoan nghênh — bản vá mới, cập nhật fingerprint, sửa lỗi và cải thiện tài liệu.

* **Báo lỗi & đề xuất tính năng:** Mở báo cáo qua [GitHub Issues](https://github.com/toidicakhia/morphe-app-patches/issues).
* **Pull requests:** Xem **[CONTRIBUTING.md](CONTRIBUTING.md)** để biết yêu cầu, hướng dẫn code và mẹo làm việc với patch.

---

## Ủng hộ & Quyên góp

Các bản vá này được duy trì miễn phí trong thời gian rảnh. Việc ủng hộ giúp trang trải thời gian cập nhật fingerprint cho các phiên bản ứng dụng mới. Quyên góp hoàn toàn tự nguyện — dùng patch, gắn sao repo và báo lỗi cũng đã là cách giúp đỡ rất lớn!

| Kênh | Liên kết / Chi tiết |
| --- | --- |
| **Ko-fi** | [ko-fi.com/toidicakhia](https://ko-fi.com/toidicakhia) |
| **Zypage** | [zypage.com/toidicakhia](https://zypage.com/toidicakhia) |
| **Crypto (ETH - ERC20)** | `0x13bE2bDc9Fd8b548E504A61bcA34e3eE5549f786` |
| **Crypto (USDT - TRC20)** | `TBmbf3G7nhSiwkyrAqcRV9QFxsFTHStGcC` |

<details> <summary><b>Mã QR MoMo / VietQR (Việt Nam)</b></summary>

<p align="center"> <img src="https://vietqr.app/img?bank=MBBank&acc=VQRQAOMYP2762&template=compact" alt="Mã QR MoMo" width="200" height="219"> </p>

</details>

> [!CAUTION]
> Luôn kiểm tra kỹ **mạng** (`ERC20` cho ETH, `TRC20` cho USDT) trước khi gửi bất kỳ loại tiền mã hoá nào.

---

## Ghi công

* **[KazeXor Patches — k4z3x0r](https://github.com/k4z3x0r/kazexor-patches)** — Custom Captions Studio, Custom Home Screen Widget, Monthly Rewind 24/7, No-Crop photo fit và nghiên cứu patch Locket (GPL-3.0).
* **[RyuuseiAkira/locket-patches](https://github.com/RyuuseiAkira/locket-patches)** — Nhờ những bản sửa lỗi rất thú vị!
* **[RyuuseiAkira/w3s-patches](https://github.com/RyuuseiAkira/w3s-patches)** — Các bản vá W3Schools.

---

## Giấy phép

Dự án này được phát hành theo **[GNU General Public License v3.0](../LICENSE)**.
