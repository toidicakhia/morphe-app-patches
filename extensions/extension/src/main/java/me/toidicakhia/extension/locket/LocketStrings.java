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
package me.toidicakhia.extension.locket;


import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/* JADX INFO: loaded from: LocketStrings.class */
public final class LocketStrings {
    public static final String LANG_VI = "vi";
    private static final Pattern NUM_RANGE;
    private static final Pattern ENTER_NUM_RANGE;
    private static final Pattern PHOTO_QUALITY;
    private static final Pattern VIDEO_BITRATE;
    private static final Pattern REFRESH_MINUTES;
    private static final Pattern MAX_VIDEO;
    private static final Pattern VIDEO_SIZE;
    private static final Pattern SECONDS;
    private static final Pattern MINUTES;
    private static final Pattern DAYS;
    private static final Pattern HOURS;
    private static final Pattern NIGHT_START;
    private static final Pattern NIGHT_END;
    private static final Pattern BATTERY_DESC;
    private static final Pattern HOLD_MS;
    private static final Pattern REACTION_LEN;
    private static final Pattern ZOOM_MIN;
    private static final Pattern ZOOM_INVALID;
    private static final Pattern ZOOM_RANGE;
    private static final Pattern ZOOM_DISTINCT;
    private static final Pattern ZOOM_MAX;
    private static final Pattern EMOJI_EXACT;
    private static final Pattern EMOJI_BETWEEN;
    private static final Pattern EMOJI_MAX;
    private static final Pattern FOLDER_NAME_MAX;
    private static final Pattern FOLDER_SEGMENTS;
    private static final Pattern GOLD_APPLY;
    private static final Map<String, String> VIETNAMESE = new HashMap();
    public static final String LANG_EN = "en";
    private static volatile String activeLanguage = LANG_EN;

    static {
        loadVietnamese();
        NUM_RANGE = Pattern.compile("Must be between (\\d+) and (\\d+)\\.");
        ENTER_NUM_RANGE = Pattern.compile("Enter a number between (\\d+) and (\\d+)\\.");
        PHOTO_QUALITY = Pattern.compile("([0-9.]+)%\\. Full-photo quality; lower is smaller and faster\\. Applies to the next photo\\.");
        VIDEO_BITRATE = Pattern.compile("(\\d+) kbps\\. Higher keeps more detail but uploads a larger file\\. Applies to the next video\\.");
        REFRESH_MINUTES = Pattern.compile("(\\d+) minutes?\\. Applies after restart\\.");
        MAX_VIDEO = Pattern.compile("(\\d+) seconds\\. Recordings stop at this length\\. Applies to the next video you record\\.");
        VIDEO_SIZE = Pattern.compile("(\\d+)x(\\d+)\\. Applies to the next video\\.");
        SECONDS = Pattern.compile("(\\d+) seconds");
        MINUTES = Pattern.compile("(\\d+) minutes");
        DAYS = Pattern.compile("(\\d+) days");
        HOURS = Pattern.compile("(\\d+) hours");
        NIGHT_START = Pattern.compile("(\\d+):00\\. Start of the nightly pause window\\.");
        NIGHT_END = Pattern.compile("(\\d+):00\\. End of the nightly pause window\\.");
        BATTERY_DESC = Pattern.compile("(\\d+)%\\. Pause widget refreshes at or below this battery level\\.");
        HOLD_MS = Pattern.compile("(\\d+) ms\\. Hold duration on the flash icon to toggle always-on torch\\.");
        REACTION_LEN = Pattern.compile("Each reaction must be (\\d+) characters or fewer\\.");
        ZOOM_MIN = Pattern.compile("Enter at least (\\d+) zoom stops \\(e\\.g\\. 0\\.5, 1, 3\\)\\.");
        ZOOM_INVALID = Pattern.compile("Invalid zoom value '(.+)'\\. Use numbers like 0\\.5, 1, 3\\.");
        ZOOM_RANGE = Pattern.compile("Zoom values must be between (.+) and (.+)\\.");
        ZOOM_DISTINCT = Pattern.compile("Enter at least (\\d+) distinct zoom stops \\(e\\.g\\. 0\\.5, 1, 3\\)\\.");
        ZOOM_MAX = Pattern.compile("At most (\\d+) zoom stops are allowed\\.");
        EMOJI_EXACT = Pattern.compile("Enter exactly 1 emoji \\(got (\\d+)\\)\\.");
        EMOJI_BETWEEN = Pattern.compile("Enter between (\\d+) and (\\d+) emojis \\(got (\\d+)\\)\\.");
        EMOJI_MAX = Pattern.compile("Emoji must be at most (\\d+) characters\\.");
        FOLDER_NAME_MAX = Pattern.compile("Folder names must be at most (\\d+) characters\\.");
        FOLDER_SEGMENTS = Pattern.compile("Folder path can have at most (\\d+) segments\\.");
        GOLD_APPLY = Pattern.compile("(.+)\\. Applies after restart\\.");
    }

    private LocketStrings() {
    }

    private static void vi(String english, String vietnamese) {
        VIETNAMESE.put(english, vietnamese);
    }

    public static void setLanguage(String language) {
        activeLanguage = LANG_VI.equals(language) ? LANG_VI : LANG_EN;
    }

    public static String language() {
        return activeLanguage;
    }

    public static boolean isVietnamese() {
        return LANG_VI.equals(activeLanguage);
    }

    static void resetForTest() {
        activeLanguage = LANG_EN;
    }

    static int dictionarySizeForTest() {
        return VIETNAMESE.size();
    }

    static boolean hasTranslationForTest(String english) {
        return english != null && VIETNAMESE.containsKey(english);
    }

    public static String t(String english) {
        if (english == null || english.isEmpty() || !isVietnamese()) {
            return english;
        }
        String translated = VIETNAMESE.get(english);
        if (translated != null) {
            return translated;
        }
        String translated2 = translateDynamic(english);
        return translated2 != null ? translated2 : english;
    }

    public static String t(String english, Object... args) {
        String translated;
        if (english == null) {
            return null;
        }
        String pattern = english;
        if (isVietnamese() && (translated = VIETNAMESE.get(english)) != null) {
            pattern = translated;
        }
        if (args == null || args.length == 0) {
            return pattern;
        }
        try {
            return String.format(Locale.US, pattern, args);
        } catch (RuntimeException e) {
            return pattern;
        }
    }

    public static String languageLabel(String value) {
        if (LANG_VI.equals(value)) {
            return "Tiếng Việt";
        }
        if (LANG_EN.equals(value)) {
            return "English";
        }
        return t("Auto");
    }

    private static String translateDynamic(String english) {
        String token = translateDynamicToken(english);
        if (token != null) {
            return token;
        }
        if (english.contains(" \u00B7 ")) {
            String[] parts = english.split(" \u00B7 ", -1);
            boolean changed = false;
            StringBuilder rebuilt = new StringBuilder();
            for (String part : parts) {
                String vi = VIETNAMESE.get(part);
                if (vi == null) {
                    vi = translateDynamicToken(part);
                }
                if (vi != null) {
                    changed = true;
                } else {
                    vi = part;
                }
                if (rebuilt.length() > 0) {
                    rebuilt.append(" \u00B7 ");
                }
                rebuilt.append(vi);
            }
            if (changed) {
                return rebuilt.toString();
            }
        }
        return null;
    }

    private static String translateDynamicToken(String english) {
        String label;
        if (english.startsWith("Active \u00B7 %.4f, %.4f") || english.matches("Active \u00B7 [0-9.,-]+")) {
            return english.replace("Active \u00B7 ", "Đang bật \u00B7 ");
        }
        if (english.startsWith("Active \u00B7 Showing ")) {
            String rest = english.substring("Active \u00B7 Showing ".length());
            String restVi = translateDynamic(rest);
            return "Đang bật \u00B7 Đang hiện " + (restVi != null ? restVi : rest);
        }
        if (english.equals("Active \u00B7 ")) {
            return "Đang bật \u00B7 ";
        }
        if (english.startsWith("On \u00B7 Pick a city")) {
            return "Bật \u00B7 Chọn thành phố hoặc nhập toạ độ";
        }
        if (english.startsWith("Off \u00B7 Real device clock")) {
            return "Tắt \u00B7 Đồng hồ thiết bị thật";
        }
        if (english.startsWith("Spoofed time saved (")) {
            return "Đã lưu thời gian giả lập (" + english.substring("Spoofed time saved (".length());
        }
        if (english.startsWith("Load more (")) {
            return "Tải thêm (" + english.substring("Load more (".length());
        }
        if (english.equals("VIDEO")) {
            return "VIDEO";
        }
        if (english.startsWith("Looking up ")) {
            return "Đang tìm " + english.substring("Looking up ".length());
        }
        if (english.startsWith("No public Locket page for @")) {
            return "Không có trang Locket công khai cho @" + english.substring("No public Locket page for @".length());
        }
        if (english.startsWith("No public page for @")) {
            return "Không có trang công khai cho @" + english.substring("No public page for @".length());
        }
        if (english.startsWith("Couldn't load @")) {
            return "Không thể tải @" + english.substring("Couldn't load @".length());
        }
        if (english.startsWith("No Locket user found for @")) {
            return "Không tìm thấy người dùng Locket cho @" + english.substring("No Locket user found for @".length());
        }
        if (english.startsWith("No user profile found for ")) {
            return "Không tìm thấy hồ sơ người dùng cho " + english.substring("No user profile found for ".length());
        }
        if (english.startsWith("Value for ")) {
            return "Giá trị cho " + english.substring("Value for ".length());
        }
        if (english.startsWith("UID: ")) {
            return "UID: " + english.substring("UID: ".length());
        }
        if (english.startsWith("Use emoji ")) {
            return "Dùng emoji " + english.substring("Use emoji ".length());
        }
        if (english.startsWith("Gradient preset ")) {
            return "Mẫu gradient " + english.substring("Gradient preset ".length());
        }
        if (english.startsWith("Editing #")) {
            return "Đang sửa #" + english.substring("Editing #".length());
        }
        if (english.startsWith("Edit caption card ")) {
            return "Sửa thẻ chú thích " + english.substring("Edit caption card ".length());
        }
        if (english.endsWith(" VIP friend") || english.endsWith(" VIP friends")) {
            int idx = english.indexOf(" VIP friend");
            return english.substring(0, idx) + " bạn bè VIP";
        }
        if (english.endsWith(" stop, ")) {
            return english.replace(" stop, ", " điểm dừng, ");
        }
        if (english.endsWith(" KB")) {
            return english;
        }
        if (english.endsWith("m ago")) {
            return english.substring(0, english.length() - 5) + " phút trước";
        }
        if (english.endsWith("h ago")) {
            return english.substring(0, english.length() - 5) + " giờ trước";
        }
        if (english.endsWith("d ago")) {
            return english.substring(0, english.length() - 5) + " ngày trước";
        }
        if (english.endsWith("  \u2022 overridden")) {
            return english.replace("  \u2022 overridden", "  \u2022 đã ghi đè");
        }
        Matcher m = PHOTO_QUALITY.matcher(english);
        if (m.matches()) {
            return m.group(1) + "%. Chất lượng ảnh đầy đủ; thấp hơn thì nhỏ và nhanh hơn. Áp dụng cho ảnh tiếp theo.";
        }
        Matcher m2 = VIDEO_BITRATE.matcher(english);
        if (m2.matches()) {
            return m2.group(1) + " kbps. Cao hơn giữ nhiều chi tiết hơn nhưng tải lên tệp lớn hơn. Áp dụng cho video tiếp theo.";
        }
        Matcher m3 = REFRESH_MINUTES.matcher(english);
        if (m3.matches()) {
            return m3.group(1) + " phút. Áp dụng sau khi khởi động lại.";
        }
        Matcher m4 = MAX_VIDEO.matcher(english);
        if (m4.matches()) {
            return m4.group(1) + " giây. Bản ghi dừng ở độ dài này. Áp dụng cho video tiếp theo bạn ghi.";
        }
        Matcher m5 = VIDEO_SIZE.matcher(english);
        if (m5.matches()) {
            return m5.group(1) + "x" + m5.group(2) + ". Áp dụng cho video tiếp theo.";
        }
        Matcher m6 = NIGHT_START.matcher(english);
        if (m6.matches()) {
            return m6.group(1) + ":00. Bắt đầu khung tạm dừng ban đêm.";
        }
        Matcher m7 = NIGHT_END.matcher(english);
        if (m7.matches()) {
            return m7.group(1) + ":00. Kết thúc khung tạm dừng ban đêm.";
        }
        Matcher m8 = BATTERY_DESC.matcher(english);
        if (m8.matches()) {
            return m8.group(1) + "%. Tạm dừng làm mới widget khi pin ở mức này hoặc thấp hơn.";
        }
        Matcher m9 = HOLD_MS.matcher(english);
        if (m9.matches()) {
            return m9.group(1) + " ms. Thời gian giữ biểu tượng đèn pin để bật đèn luôn sáng.";
        }
        if (english.startsWith("Light (") && english.endsWith("%)")) {
            return "Nhẹ (" + english.substring(7);
        }
        if (english.startsWith("Medium (") && english.endsWith("%)")) {
            return "Trung bình (" + english.substring(8);
        }
        if (english.startsWith("Heavy (") && english.endsWith("%)")) {
            return "Mạnh (" + english.substring(7);
        }
        Matcher m10 = DAYS.matcher(english);
        if (m10.matches()) {
            return m10.group(1) + " ngày";
        }
        Matcher m11 = HOURS.matcher(english);
        if (m11.matches()) {
            return m11.group(1) + " giờ";
        }
        Matcher m12 = SECONDS.matcher(english);
        if (m12.matches()) {
            return m12.group(1) + " giây";
        }
        Matcher m13 = MINUTES.matcher(english);
        if (m13.matches()) {
            return m13.group(1) + " phút";
        }
        Matcher m14 = GOLD_APPLY.matcher(english);
        if (m14.matches() && (label = VIETNAMESE.get(m14.group(1))) != null) {
            return label + ". Áp dụng sau khi khởi động lại.";
        }
        Matcher m15 = REACTION_LEN.matcher(english);
        if (m15.matches()) {
            return "Mỗi phản ứng tối đa " + m15.group(1) + " ký tự.";
        }
        Matcher m16 = ENTER_NUM_RANGE.matcher(english);
        if (m16.matches()) {
            return "Nhập số từ " + m16.group(1) + " đến " + m16.group(2) + ".";
        }
        Matcher m17 = NUM_RANGE.matcher(english);
        if (m17.matches()) {
            return "Phải từ " + m17.group(1) + " đến " + m17.group(2) + ".";
        }
        Matcher m18 = ZOOM_INVALID.matcher(english);
        if (m18.matches()) {
            return "Giá trị thu phóng '" + m18.group(1) + "' không hợp lệ. Dùng số như 0.5, 1, 3.";
        }
        Matcher m19 = ZOOM_RANGE.matcher(english);
        if (m19.matches()) {
            return "Giá trị thu phóng phải từ " + m19.group(1) + " đến " + m19.group(2) + ".";
        }
        Matcher m20 = ZOOM_DISTINCT.matcher(english);
        if (m20.matches()) {
            return "Nhập ít nhất " + m20.group(1) + " mốc thu phóng khác nhau (vd. 0.5, 1, 3).";
        }
        Matcher m21 = ZOOM_MIN.matcher(english);
        if (m21.matches()) {
            return "Nhập ít nhất " + m21.group(1) + " mốc thu phóng (vd. 0.5, 1, 3).";
        }
        Matcher m22 = ZOOM_MAX.matcher(english);
        if (m22.matches()) {
            return "Tối đa " + m22.group(1) + " mốc thu phóng.";
        }
        Matcher m23 = EMOJI_EXACT.matcher(english);
        if (m23.matches()) {
            return "Nhập đúng 1 emoji (nhận " + m23.group(1) + ").";
        }
        Matcher m24 = EMOJI_BETWEEN.matcher(english);
        if (m24.matches()) {
            return "Nhập từ " + m24.group(1) + " đến " + m24.group(2) + " emoji (nhận " + m24.group(3) + ").";
        }
        Matcher m25 = EMOJI_MAX.matcher(english);
        if (m25.matches()) {
            return "Emoji tối đa " + m25.group(1) + " ký tự.";
        }
        Matcher m26 = FOLDER_NAME_MAX.matcher(english);
        if (m26.matches()) {
            return "Tên thư mục tối đa " + m26.group(1) + " ký tự.";
        }
        Matcher m27 = FOLDER_SEGMENTS.matcher(english);
        if (m27.matches()) {
            return "Đường dẫn thư mục tối đa " + m27.group(1) + " đoạn.";
        }
        return null;
    }

    private static void loadVietnamese() {
        vi("Locket Extra", "Locket Extra");
        vi("All", "Tất cả");
        vi("Master", "Chính");
        vi("Tools", "Công cụ");
        vi("Appearance", "Giao diện");
        vi("Captions", "Chú thích");
        vi("Camera", "Máy ảnh");
        vi("Privacy", "Quyền riêng tư");
        vi("System", "Hệ thống");
        vi("Modified", "Đã chỉnh");
        vi("LIVE", "TRỰC TIẾP");
        vi("RESTART", "KHỞI ĐỘNG LẠI");
        vi("PATCH-TIME", "THỜI ĐIỂM VÁ");
        vi("PAUSED", "TẠM DỪNG");
        vi("ACTIVE", "ĐANG BẬT");
        vi("ON", "BẬT");
        vi("OFF", "TẮT");
        vi("Close", "Đóng");
        vi("Close Locket Extra", "Đóng Locket Extra");
        vi("Cancel", "Huỷ");
        vi("Save", "Lưu");
        vi("Edit", "Sửa");
        vi("Open", "Mở");
        vi("View", "Xem");
        vi("Manage", "Quản lý");
        vi("Reset", "Đặt lại");
        vi("Apply", "Áp dụng");
        vi("Confirm", "Xác nhận");
        vi("Restart", "Khởi động lại");
        vi("Clean now", "Dọn ngay");
        vi("Search", "Tìm kiếm");
        vi("Bookmark", "Đánh dấu");
        vi("VIP", "VIP");
        vi("Search patches & options...", "Tìm bản vá và tuỳ chọn...");
        vi("Search patches and options", "Tìm bản vá và tuỳ chọn");
        vi("Clear search", "Xoá tìm kiếm");
        vi("Show all", "Hiện tất cả");
        vi("Filter by ", "Lọc theo ");
        vi("Restart Locket to apply changes", "Khởi động lại Locket để áp dụng thay đổi");
        vi("Locket Extra is paused — runtime hooks are skipped until unpaused.", "Locket Extra đang tạm dừng — các móc runtime bị bỏ qua cho đến khi bật lại.");
        vi("No matching settings", "Không có cài đặt phù hợp");
        vi("Try searching for another feature, option, or category", "Thử tìm tính năng, tuỳ chọn hoặc danh mục khác");
        vi("1 match", "1 kết quả");
        vi("matches", "kết quả");
        vi("Reset option to default", "Đặt lại về mặc định");
        vi("PRESETS", "MẪU CÓ SẴN");
        vi("CUSTOM STOPS (2–8)", "MỐC THU PHÓNG TUỲ CHỈNH (2–8)");
        vi("CUSTOM EMOJI", "EMOJI TUỲ CHỈNH");
        vi("CUSTOM FOLDER", "THƯ MỤC TUỲ CHỈNH");
        vi("Options: ", "Tuỳ chọn: ");
        vi("MASTER", "CHÍNH");
        vi("TOOLS", "CÔNG CỤ");
        vi("GOLD & APPEARANCE", "VÀNG & GIAO DIỆN");
        vi("CAMERA & MEDIA", "MÁY ẢNH & MEDIA");
        vi("CAPTIONS & CHAT", "CHÚ THÍCH & TRÒ CHUYỆN");
        vi("HISTORY & VIP", "LỊCH SỬ & VIP");
        vi("FRIENDS & NETWORK", "BẠN BÈ & MẠNG");
        vi("PRIVACY & SPOOFERS", "RIÊNG TƯ & GIẢ LẬP");
        vi("WIDGET & SYSTEM", "WIDGET & HỆ THỐNG");
        vi("ABOUT & CREDITS", "GIỚI THIỆU & TÁC GIẢ");
        vi("CAPTIONS & SPOOFERS", "CHÚ THÍCH & GIẢ LẬP");
        vi("HISTORY, BOOKMARKS & VIP", "LỊCH SỬ, ĐÁNH DẤU & VIP");
        vi("FRIENDS & DIAGNOSTICS", "BẠN BÈ & CHẨN ĐOÁN");
        vi("Pause Locket Extra", "Tạm dừng Locket Extra");
        vi("Viewfinder icons", "Biểu tượng khung ngắm");
        vi("Grid", "Lưới");
        vi("Timer", "Hẹn giờ");
        vi("Mic", "Micro");
        vi("Drafts", "Bản nháp");
        vi("Quick-action pill", "Thanh thao tác nhanh");
        vi("Bookmark button", "Nút đánh dấu");
        vi("Search button", "Nút tìm kiếm");
        vi("Add to VIP button", "Nút thêm vào VIP");
        vi("Custom Captions Studio", "Xưởng chú thích tuỳ chỉnh");
        vi("Location Spoofer", "Giả lập vị trí");
        vi("Streak Spoofer", "Giả lập chuỗi ngày");
        vi("Time Spoofer", "Giả lập thời gian");
        vi("Import custom font (.ttf / .otf)", "Nhập phông chữ tuỳ chỉnh (.ttf / .otf)");
        vi("Bookmarks Vault", "Kho đánh dấu");
        vi("Browse offline cached bookmarked moments", "Xem khoảnh khắc đã đánh dấu lưu ngoại tuyến");
        vi("History Search & Filters", "Tìm kiếm & lọc lịch sử");
        vi("VIP Auto-Save Manager", "Trình quản lý tự động lưu VIP");
        vi("Saved drafts", "Bản nháp đã lưu");
        vi("Manage saved local photo & video drafts", "Quản lý bản nháp ảnh & video cục bộ");
        vi("Celeb finder", "Tìm người nổi tiếng");
        vi("Find a public celebrity by @username and open their invite", "Tìm người nổi tiếng công khai theo @username và mở lời mời");
        vi("Friend info", "Thông tin bạn bè");
        vi("Look up a user by @username or uid: name, Gold status and more", "Tra cứu người dùng theo @username hoặc uid: tên, trạng thái Gold và hơn thế");
        vi("Remote Config Explorer", "Trình duyệt cấu hình từ xa");
        vi("Edit hidden config", "Sửa cấu hình ẩn");
        vi("Clean thumbnail & cache", "Dọn ảnh thu nhỏ & bộ nhớ đệm");
        vi("Clear cached thumbnails and temporary media files", "Xoá ảnh thu nhỏ và tệp media tạm");
        vi("Log level", "Mức nhật ký");
        vi("View logs", "Xem nhật ký");
        vi("Saved extension messages plus recent native logcat", "Tin nhắn tiện ích đã lưu cùng logcat gốc gần đây");
        vi("Export logs", "Xuất nhật ký");
        vi("Saves a report with native logcat and opens the share sheet", "Lưu báo cáo kèm logcat gốc và mở khay chia sẻ");
        vi("Log auto-delete", "Tự xoá nhật ký");
        vi("Cache auto-delete", "Tự xoá bộ nhớ đệm");
        vi("Drafts auto-delete", "Tự xoá bản nháp");
        vi("Include Locket app cache", "Gồm cả bộ nhớ đệm ứng dụng Locket");
        vi("Also age-prunes Locket's own cache folders while preserving files modified within the last hour.", "Đồng thời dọn thư mục bộ nhớ đệm của Locket, giữ lại tệp sửa trong 1 giờ qua.");
        vi("Clean logs & cache now", "Dọn nhật ký & bộ nhớ đệm ngay");
        vi("Unlock all gated features", "Mở khoá mọi tính năng bị giới hạn");
        vi("Unlock Locket Gold", "Mở khoá Locket Gold");
        vi("Show Gold badge", "Hiện huy hiệu Gold");
        vi("Force feature gates", "Bật cứng mọi cổng tính năng");
        vi("Year of the Horse icon", "Biểu tượng Năm Ngựa");
        vi("Pure black for OLED", "Đen tuyền cho OLED");
        vi("Disable haptic feedback", "Tắt phản hồi rung");
        vi("High refresh rate (120Hz)", "Tần số quét cao (120Hz)");
        vi("Hide UI clutter", "Ẩn chi tiết thừa trên giao diện");
        vi("Hide tips & discovery popups", "Ẩn mẹo & thông báo khám phá");
        vi("Full-res avatar viewer & save", "Xem & lưu ảnh đại diện độ phân giải đầy đủ");
        vi("Quick snap (Instant send)", "Chụp nhanh (Gửi ngay)");
        vi("Always-on flash (hold icon)", "Đèn pin luôn sáng (giữ biểu tượng)");
        vi("Hold delay", "Thời gian giữ");
        vi("Auto-off after capture", "Tự tắt sau khi chụp");
        vi("Front camera brightness boost", "Tăng sáng camera trước");
        vi("Extended zoom tap stops", "Thêm mốc thu phóng khi chạm");
        vi("Camera film style", "Kiểu phim máy ảnh");
        vi("Show film button", "Hiện nút phim");
        vi("Volume key zoom", "Thu phóng bằng phím âm lượng");
        vi("Ultrawide camera", "Camera siêu rộng");
        vi("Default to back camera", "Mặc định camera sau");
        vi("Mirror front camera", "Lật gương camera trước");
        vi("Fast camera shutter", "Màn trập nhanh");
        vi("Camera orientation rotation", "Xoay hướng camera");
        vi("Record video", "Quay video");
        vi("Video quality (bitrate)", "Chất lượng video (bitrate)");
        vi("Max recording time", "Thời lượng quay tối đa");
        vi("JPEG quality", "Chất lượng JPEG");
        vi("High-quality JPEG thumbnails", "Ảnh thu nhỏ JPEG chất lượng cao");
        vi("Fit videos uncropped", "Hiện video không bị cắt");
        vi("Fit photos uncropped", "Hiện ảnh không bị cắt");
        vi("Video size", "Kích thước video");
        vi("Upload motion photos as videos", "Tải ảnh động như video");
        vi("Camera timer", "Hẹn giờ chụp");
        vi("Keep screen awake", "Giữ màn hình sáng");
        vi("Camera brightness boost", "Tăng sáng màn hình camera");
        vi("Camera grid overlay", "Lớp lưới máy ảnh");
        vi("Flashlight", "Đèn pin");
        vi("Remove share watermarks", "Bỏ hình mờ khi chia sẻ");
        vi("Auto-save sent moments", "Tự lưu khoảnh khắc đã gửi");
        vi("Moment drafts", "Bản nháp khoảnh khắc");
        vi("Show floating draft pill", "Hiện nút bản nháp nổi");
        vi("Unlock all caption overlays", "Mở khoá mọi lớp chú thích");
        vi("Custom captions studio", "Xưởng chú thích tuỳ chỉnh");
        vi("Open Custom Captions Studio", "Mở Xưởng chú thích tuỳ chỉnh");
        vi("Unsend message", "Thu hồi tin nhắn");
        vi("Default reaction", "Cảm xúc mặc định");
        vi("Custom quick reactions", "Cảm xúc nhanh tuỳ chỉnh");
        vi("Reaction emojis", "Emoji cảm xúc");
        vi("History search & Bookmarks Vault", "Tìm kiếm lịch sử & Kho đánh dấu");
        vi("Search & Filter · Bookmarks Vault", "Tìm kiếm & Lọc · Kho đánh dấu");
        vi("Search & Filter History", "Tìm kiếm & Lọc lịch sử");
        vi("VIP Auto-Save", "Tự động lưu VIP");
        vi("Save base folder", "Thư mục lưu gốc");
        vi("Per-person subfolder", "Thư mục con theo từng người");
        vi("Manage VIP friends", "Quản lý bạn bè VIP");
        vi("Monthly Rewind 24/7", "Tua lại tháng 24/7");
        vi("Unlock Catch Up deck", "Mở khoá bộ Cập nhật bỏ lỡ");
        vi("Larger History cache & pages", "Bộ nhớ đệm & trang lịch sử lớn hơn");
        vi("All History share destinations", "Mọi đích chia sẻ lịch sử");
        vi("Unlock Groups, Rollcall & Birthday", "Mở khoá Nhóm, Điểm danh & Sinh nhật");
        vi("QR code scanner", "Trình quét mã QR");
        vi("Raise friend limit", "Tăng giới hạn bạn bè");
        vi("Username suggestions", "Gợi ý tên người dùng");
        vi("Friends-of-friends suggestions", "Gợi ý bạn của bạn");
        vi("Fresher friend & profile cache", "Bộ nhớ đệm bạn bè & hồ sơ tươi mới");
        vi("Groups heartbeat (data saver)", "Nhịp tim Nhóm (tiết kiệm dữ liệu)");
        vi("Data saver (lower image quality)", "Tiết kiệm dữ liệu (giảm chất lượng ảnh)");
        vi("Custom friend nicknames", "Biệt danh bạn bè tuỳ chỉnh");
        vi("Manage custom friend nicknames", "Quản lý biệt danh bạn bè tuỳ chỉnh");
        vi("Manage friend nicknames", "Quản lý biệt danh bạn bè");
        vi("Friend last locket timestamp", "Thời điểm Locket cuối của bạn bè");
        vi("View recent friend send timestamps", "Xem thời điểm gửi gần đây của bạn bè");
        vi("Friend last locket sent", "Locket cuối đã gửi của bạn bè");
        vi("Ghost mode for Lockets", "Chế độ ma cho Locket");
        vi("Ghost mode for chat", "Chế độ ma cho trò chuyện");
        vi("Show Mark as Viewed / Read icon", "Hiện biểu tượng Đã xem / Đã đọc");
        vi("Strip upload metadata", "Xoá siêu dữ liệu khi tải lên");
        vi("Spoof location", "Giả lập vị trí");
        vi("Spoof coordinates", "Toạ độ giả lập");
        vi("Spoof streak", "Giả lập chuỗi ngày");
        vi("Streak days", "Số ngày chuỗi");
        vi("Spoof time", "Giả lập thời gian");
        vi("Spoofed time", "Thời gian giả lập");
        vi("Hide name, email & phone in settings", "Ẩn tên, email & số điện thoại trong cài đặt");
        vi("Screenshot privacy", "Riêng tư ảnh chụp màn hình");
        vi("Hide Locket in recents", "Ẩn Locket trong ứng dụng gần đây");
        vi("App biometric lock", "Khoá sinh trắc học ứng dụng");
        vi("Lock timeout", "Thời gian chờ khoá");
        vi("Notification privacy shield", "Khiên riêng tư thông báo");
        vi("Disable History ads", "Tắt quảng cáo trong Lịch sử");
        vi("Disable telemetry", "Tắt thu thập dữ liệu");
        vi("Streak & nudge silencer", "Tắt nhắc chuỗi ngày & thúc giục");
        vi("Disable daily reminders", "Tắt nhắc nhở hằng ngày");
        vi("Disable store review prompts", "Tắt nhắc đánh giá trên cửa hàng");
        vi("Hide rewarded referral popups", "Ẩn thông báo giới thiệu có thưởng");
        vi("Hide birthday prompt", "Ẩn lời nhắc sinh nhật");
        vi("Privacy Choices setting", "Mục Tuỳ chọn riêng tư");
        vi("Account data export", "Xuất dữ liệu tài khoản");
        vi("Bypass reCAPTCHA gates", "Vượt cổng reCAPTCHA");
        vi("Upload failure notifications", "Thông báo khi tải lên thất bại");
        vi("Widget refresh interval", "Chu kỳ làm mới widget");
        vi("Pause widget refreshes at night", "Tạm dừng làm mới widget ban đêm");
        vi("Sleep hours window", "Khung giờ ngủ");
        vi("Pause widget on low battery", "Tạm dừng widget khi pin yếu");
        vi("Low battery threshold", "Ngưỡng pin yếu");
        vi("Widget: Hide captions", "Widget: Ẩn chú thích");
        vi("Widget: Hide sender avatar", "Widget: Ẩn ảnh người gửi");
        vi("Widget: Hide badges & streak", "Widget: Ẩn huy hiệu & chuỗi ngày");
        vi("Widget: Hide widget frame", "Widget: Ẩn khung widget");
        vi("Widget privacy blur", "Làm mờ vì riêng tư trên widget");
        vi("Blur strength", "Độ mờ");
        vi("Config overrides", "Ghi đè cấu hình");
        vi("Upload size debug", "Gỡ lỗi kích thước tải lên");
        vi("Last upload", "Lần tải lên cuối");
        vi("Last exit", "Lần thoát cuối");
        vi("Restart Locket", "Khởi động lại Locket");
        vi("Reset settings", "Đặt lại cài đặt");
        vi("Official source disclaimer", "Lưu ý về nguồn chính thức");
        vi("Front boost ON", "Tăng sáng trước BẬT");
        vi("Front boost OFF", "Tăng sáng trước TẮT");
        vi("Auto-off", "Tự tắt");
        vi("All tools hidden", "Đã ẩn mọi công cụ");
        vi("All buttons hidden", "Đã ẩn mọi nút");
        vi("Real location", "Vị trí thật");
        vi("Real streak", "Chuỗi ngày thật");
        vi("Not set", "Chưa đặt");
        vi("Locket yellow", "Vàng Locket");
        vi("Imported custom font", "Phông chữ tuỳ chỉnh đã nhập");
        vi("Proxima Soft (Default)", "Proxima Soft (Mặc định)");
        vi("Sans serif", "Không chân");
        vi("Serif", "Có chân");
        vi("Monospace", "Đơn cách");
        vi("Condensed", "Thu hẹp");
        vi("Light", "Mảnh");
        vi("Medium", "Trung bình");
        vi("Cursive", "Viết tay");
        vi("Proxima Soft by default, system family, or custom .ttf / .otf file", "Mặc định Proxima Soft, phông hệ thống hoặc tệp .ttf / .otf tuỳ chỉnh");
        vi("Accent colour used for Gold badges and highlights", "Màu nhấn dùng cho huy hiệu Gold và điểm nổi bật");
        vi("Apply film colour grading to new captures", "Áp dụng bộ lọc màu phim cho ảnh mới");
        vi("Proxima Soft (default)", "Proxima Soft (mặc định)");
        vi("OWNER", "CHỦ SỞ HỮU");
        vi("GitHub", "GitHub");
        vi("GitHub URL", "URL GitHub");
        vi("Copied repository URL", "Đã sao chép URL kho");
        vi("Donate (Ko-fi)", "Ủng hộ (Ko-fi)");
        vi("Ko-fi URL", "URL Ko-fi");
        vi("Copied Ko-fi URL", "Đã sao chép URL Ko-fi");
        vi("Copied maintainer URL", "Đã sao chép URL người bảo trì");
        vi("Collaborator / Maintainer · github.com/n0td1n0kh0a", "Cộng tác viên / Người bảo trì · github.com/n0td1n0kh0a");
        vi("Settings UI & restored features adapted from RyuuseiAkira/locket-patches (GPL-3.0)", "Giao diện cài đặt & tính năng khôi phục phỏng theo RyuuseiAkira/locket-patches (GPL-3.0)");
        vi("Copied locket-patches URL", "Đã sao chép URL locket-patches");
        vi("Upstream credits · k4z3x0r/kazexor-patches (GPL-3.0)", "Ghi công nguồn gốc · k4z3x0r/kazexor-patches (GPL-3.0)");
        vi("Copied kazexor-patches URL", "Đã sao chép URL kazexor-patches");
        vi("If you paid for this build, or got it from anywhere other than the owner's official repository above, you are using a fake or replica version.", "Nếu bạn đã trả tiền cho bản này hoặc lấy nó từ nơi khác ngoài kho chính thức của chủ sở hữu ở trên, bạn đang dùng bản giả hoặc bản sao chép.");
        vi("Applies after restarting Locket", "Áp dụng sau khi khởi động lại Locket");
        vi("Applies immediately", "Áp dụng ngay");
        vi("Applies to new captures immediately", "Áp dụng ngay cho ảnh mới");
        vi("App font", "Phông chữ ứng dụng");
        vi("Choose Proxima Soft (default), a system family, or import a .ttf / .otf file", "Chọn Proxima Soft (mặc định), phông hệ thống hoặc nhập tệp .ttf / .otf");
        vi("Locket's bundled Proxima Soft typeface", "Phông Proxima Soft đi kèm Locket");
        vi("Import .ttf / .otf file...", "Nhập tệp .ttf / .otf...");
        vi("Pick a font file from device storage", "Chọn tệp phông chữ từ bộ nhớ thiết bị");
        vi("Use your saved .ttf / .otf file", "Dùng tệp .ttf / .otf đã lưu của bạn");
        vi("Sans serif medium", "Không chân trung bình");
        vi("Sans serif light", "Không chân mảnh");
        vi("Sans serif condensed", "Không chân thu hẹp");
        vi("250 ms", "250 ms");
        vi("350 ms (Default)", "350 ms (Mặc định)");
        vi("500 ms", "500 ms");
        vi("750 ms", "750 ms");
        vi("Zoom stops updated live", "Đã cập nhật mốc thu phóng trực tiếp");
        vi("70% (Smaller files)", "70% (Tệp nhỏ hơn)");
        vi("80% (Default)", "80% (Mặc định)");
        vi("90% (High quality)", "90% (Chất lượng cao)");
        vi("95% (Very high)", "95% (Rất cao)");
        vi("100% (Max)", "100% (Tối đa)");
        vi("600 kbps (Data saver)", "600 kbps (Tiết kiệm dữ liệu)");
        vi("800 kbps (Balanced)", "800 kbps (Cân bằng)");
        vi("1000 kbps (Default)", "1000 kbps (Mặc định)");
        vi("1200 kbps (Max detail)", "1200 kbps (Chi tiết tối đa)");
        vi("10 seconds (Stock)", "10 giây (Gốc)");
        vi("15 seconds", "15 giây");
        vi("30 seconds", "30 giây");
        vi("60 seconds (Default)", "60 giây (Mặc định)");
        vi("Square upload target resolution. Applies to the next video.", "Độ phân giải đích vuông khi tải lên. Áp dụng cho video kế tiếp.");
        vi("Auto (fit 6 MiB)", "Tự động (vừa 6 MiB)");
        vi("Enter 1 emoji or choose a preset. Applies after restart.", "Nhập 1 emoji hoặc chọn mẫu. Áp dụng sau khi khởi động lại.");
        vi("Locket's order (Default)", "Thứ tự của Locket (Mặc định)");
        vi("VIP save base folder", "Thư mục lưu gốc VIP");
        vi("Pictures/Locket (Default)", "Pictures/Locket (Mặc định)");
        vi("DCIM/Locket", "DCIM/Locket");
        vi("Pictures/image", "Pictures/image");
        vi("Immediately (0 s)", "Ngay lập tức (0 giây)");
        vi("1 minute (Default)", "1 phút (Mặc định)");
        vi("5 minutes", "5 phút");
        vi("15 minutes", "15 phút");
        vi("8 minutes (Default)", "8 phút (Mặc định)");
        vi("30 minutes", "30 phút");
        vi("60 minutes", "60 phút");
        vi("15% (Default)", "15% (Mặc định)");
        vi("Widget blur strength", "Độ mờ widget");
        vi("Light (40%)", "Nhẹ (40%)");
        vi("Medium (70%, Default)", "Trung bình (70%, Mặc định)");
        vi("Heavy (95%)", "Đậm (95%)");
        vi("Friend Nicknames", "Biệt danh bạn bè");
        vi("Set or remove custom display nicknames", "Đặt hoặc xoá biệt danh hiển thị tuỳ chỉnh");
        vi("Friend name or username", "Tên hoặc tên người dùng bạn bè");
        vi("Custom nickname (leave empty to remove)", "Biệt danh tuỳ chỉnh (để trống để xoá)");
        vi("Saved: ", "Đã lưu: ");
        vi("Enter a friend name or username.", "Nhập tên hoặc tên người dùng bạn bè.");
        vi("No friend Locket timestamps recorded yet.", "Chưa ghi nhận thời điểm Locket nào của bạn bè.");
        vi("Friend Last Locket Sent", "Locket cuối bạn bè đã gửi");
        vi("Most recent recorded moment per friend", "Khoảnh khắc ghi nhận gần nhất theo từng bạn bè");
        vi("Sleep Hours Window", "Khung giờ ngủ");
        vi("Start hour (0-23, default 23)", "Giờ bắt đầu (0-23, mặc định 23)");
        vi("End hour (0-23, default 6)", "Giờ kết thúc (0-23, mặc định 6)");
        vi("Enter hours between 0 and 23.", "Nhập giờ từ 0 đến 23.");
        vi("Controls verbosity and local log retention cap. Takes effect immediately.", "Điều khiển độ chi tiết và giới hạn lưu nhật ký cục bộ. Có hiệu lực ngay.");
        vi("Minimal (errors & crashes)", "Tối thiểu (lỗi & sự cố)");
        vi("Normal (Default)", "Bình thường (Mặc định)");
        vi("Detailed (debug & startup logcat)", "Chi tiết (gỡ lỗi & logcat khởi động)");
        vi("Off", "Tắt");
        vi("24 hours", "24 giờ");
        vi("Removes saved extension and exported logs older than this interval.", "Xoá nhật ký tiện ích và nhật ký đã xuất cũ hơn khoảng này.");
        vi("3 days", "3 ngày");
        vi("7 days (Default)", "7 ngày (Mặc định)");
        vi("30 days", "30 ngày");
        vi("Prunes temporary extension media files older than this interval.", "Dọn tệp media tạm của tiện ích cũ hơn khoảng này.");
        vi("Deletes saved drafts older than this interval. Off by default.", "Xoá bản nháp đã lưu cũ hơn khoảng này. Mặc định tắt.");
        vi("Off (Default)", "Tắt (Mặc định)");
        vi("7 days", "7 ngày");
        vi("14 days", "14 ngày");
        vi("Logs: ", "Nhật ký: ");
        vi("Nothing to clean", "Không có gì để dọn");
        vi("Reset settings?", "Đặt lại cài đặt?");
        vi("This clears all saved Locket Extra settings back to defaults.", "Thao tác này xoá mọi cài đặt Locket Extra đã lưu về mặc định.");
        vi("Settings reset to defaults", "Đã đặt lại cài đặt về mặc định");
        vi("Locket will close and reopen so your pending changes take effect.", "Locket sẽ đóng và mở lại để các thay đổi đang chờ có hiệu lực.");
        vi("Couldn't save settings. Try again.", "Không thể lưu cài đặt. Hãy thử lại.");
        vi("Couldn't restart Locket.", "Không thể khởi động lại Locket.");
        vi("Couldn't save settings", "Không thể lưu cài đặt");
        vi("No browser found — copied ", "Không tìm thấy trình duyệt — đã sao chép ");
        vi("Minimal — Errors and crashes only.", "Tối thiểu — Chỉ lỗi và sự cố.");
        vi("Detailed — Includes debug traces and startup logcat.", "Chi tiết — Gồm dấu vết gỡ lỗi và logcat khởi động.");
        vi("Normal — Errors, warnings, and key events.", "Bình thường — Lỗi, cảnh báo và sự kiện chính.");
        vi("Off — Saved logs are kept until cleared manually.", "Tắt — Nhật ký đã lưu được giữ cho đến khi xoá thủ công.");
        vi("Off — Temporary extension files are kept until cleared manually.", "Tắt — Tệp tạm của tiện ích được giữ cho đến khi xoá thủ công.");
        vi("Off — Saved drafts are never auto-deleted.", "Tắt — Bản nháp đã lưu không bao giờ tự xoá.");
        vi("Floating pill: Shown", "Nút nổi: Hiện");
        vi("Floating pill: Hidden", "Nút nổi: Ẩn");
        vi("Viewfinder film button: Shown", "Nút phim khung ngắm: Hiện");
        vi("Viewfinder film button: Hidden", "Nút phim khung ngắm: Ẩn");
        vi("Custom font file imported — tap to replace", "Đã nhập tệp phông chữ tuỳ chỉnh — chạm để thay");
        vi("Select a .ttf or .otf file from device storage", "Chọn tệp .ttf hoặc .otf từ bộ nhớ thiết bị");
        vi("No snapshot captured yet", "Chưa chụp ảnh chụp cấu hình nào");
        vi("Auto (6 MiB)", "Tự động (6 MiB)");
        vi("0.5x wide lens standalone", "Ống kính rộng 0.5x độc lập");
        vi("1440px jpeg webp upload", "Tải lên jpeg 1440px webp");
        vi("Each reaction must be %d characters or fewer.", "Mỗi cảm xúc phải có tối đa %d ký tự.");
        vi("Enter a number between %d and %d.", "Nhập số từ %d đến %d.");
        vi("Must be between %d and %d.", "Phải từ %d đến %d.");
        vi("Enter a valid whole number.", "Nhập một số nguyên hợp lệ.");
        vi("Enter at least %d zoom stops (e.g. 0.5, 1, 3).", "Nhập ít nhất %d mốc thu phóng (vd: 0.5, 1, 3).");
        vi("Invalid zoom value '%s'. Use numbers like 0.5, 1, 3.", "Giá trị thu phóng '%s' không hợp lệ. Dùng số như 0.5, 1, 3.");
        vi("Zoom values must be between %s× and %s×.", "Giá trị thu phóng phải từ %s× đến %s×.");
        vi("Enter at least %d distinct zoom stops (e.g. 0.5, 1, 3).", "Nhập ít nhất %d mốc thu phóng khác nhau (vd: 0.5, 1, 3).");
        vi("At most %d zoom stops are allowed.", "Chỉ cho phép tối đa %d mốc thu phóng.");
        vi("Reaction emoji must not be empty.", "Emoji cảm xúc không được để trống.");
        vi("Quick-reaction emojis must not be empty.", "Emoji cảm xúc nhanh không được để trống.");
        vi("Enter exactly 1 emoji (got %d).", "Nhập đúng 1 emoji (đã nhập %d).");
        vi("Enter between %d and %d emojis (got %d).", "Nhập từ %d đến %d emoji (đã nhập %d).");
        vi("Emoji must be at most %d characters.", "Emoji tối đa %d ký tự.");
        vi("Enter a folder path (e.g. Pictures/Locket, DCIM/Locket, or Movies/Locket).", "Nhập đường dẫn thư mục (vd: Pictures/Locket, DCIM/Locket hoặc Movies/Locket).");
        vi("Path traversal segments ('.' or '..') are not allowed.", "Không cho phép đoạn đường dẫn '.', '..'.");
        vi("Folder names must be at most %d characters.", "Tên thư mục tối đa %d ký tự.");
        vi("Folder names cannot contain : * ? \" < > | or control characters.", "Tên thư mục không được chứa : * ? \" < > | hoặc ký tự điều khiển.");
        vi("Folder path can have at most %d segments.", "Đường dẫn thư mục tối đa %d đoạn.");
        vi("e.g. ❤️", "vd: ❤️");
        vi("e.g. ❤️ 🔥 😂 😭 💀", "vd: ❤️ 🔥 😂 😭 💀");
        vi("e.g. 0.5, 1, 3 or 0.5, 1, 2, 3", "vd: 0.5, 1, 3 hoặc 0.5, 1, 2, 3");
        vi("e.g. Pictures/image, DCIM/Locket, or Movies/Locket", "vd: Pictures/image, DCIM/Locket hoặc Movies/Locket");
        vi("CUSTOM (%d–%d)", "TUỲ CHỈNH (%d–%d)");
        vi("CUSTOM EMOJIS (%d–%d)", "EMOJI TUỲ CHỈNH (%d–%d)");
        vi("Options: %s", "Tuỳ chọn: %s");
        vi("Display language", "Ngôn ngữ hiển thị");
        vi("Auto", "Tự động");
        vi("Tiếng Việt", "Tiếng Việt");
        vi("English", "English");
        vi("Applies to every Locket Extra screen right away", "Áp dụng ngay cho mọi màn hình Locket Extra");
        vi("Choose display language", "Chọn ngôn ngữ hiển thị");
        vi("Removes JPEG metadata and MP4/MOV GPS tags from local upload files. Preserves photo orientation. Applies to subsequent uploads.", "Loại bỏ siêu dữ liệu JPEG và thẻ GPS MP4/MOV khỏi tệp tải lên cục bộ. Giữ nguyên hướng ảnh. Áp dụng cho các lần tải lên sau.");
        vi("Shows Account Data Export in Privacy & Data. Applies after restart; server approval may still be required.", "Hiện Xuất dữ liệu tài khoản trong Quyền riêng tư & Dữ liệu. Áp dụng sau khi khởi động lại; có thể vẫn cần máy chủ duyệt.");
        vi("Offers every share destination (WhatsApp, Telegram, Messenger, Line, KakaoTalk, Zalo, Instagram and more) when sharing from History. Applies after restart.", "Đưa ra mọi đích chia sẻ (WhatsApp, Telegram, Messenger, Line, KakaoTalk, Zalo, Instagram và hơn nữa) khi chia sẻ từ Lịch sử. Áp dụng sau khi khởi động lại.");
        vi("Copies every photo moment you send into DCIM/Locket. Takes effect immediately.", "Sao chép mỗi khoảnh khắc ảnh bạn gửi vào DCIM/Locket. Có hiệu lực ngay.");
        vi("Starts the camera with the rear lens. Turn off to start with the front camera. Applies after restart.", "Mở camera bằng ống kính sau. Tắt để bắt đầu bằng camera trước. Áp dụng sau khi khởi động lại.");
        vi("Asks for fingerprint, face, or device PIN (Android 11+) after the timeout in the background. Requires Android 9+. Takes effect immediately.", "Hỏi vân tay, khuôn mặt hoặc mã PIN thiết bị (Android 11+) sau thời gian chờ khi chạy nền. Cần Android 9+. Có hiệu lực ngay.");
        vi("Skips client-side reCAPTCHA on supported account and social actions. Applies after restart; server checks may still apply.", "Bỏ qua reCAPTCHA phía ứng dụng cho các thao tác tài khoản và xã hội được hỗ trợ. Áp dụng sau khi khởi động lại; kiểm tra phía máy chủ vẫn có thể áp dụng.");
        vi("Raises screen brightness to full while Locket is open. Takes effect immediately.", "Tăng độ sáng màn hình lên tối đa khi Locket đang mở. Có hiệu lực ngay.");
        vi("Draws a rule-of-thirds grid over the viewfinder. Takes effect immediately.", "Vẽ lưới một phần ba lên khung ngắm. Có hiệu lực ngay.");
        vi("Rotates camera controls and captured photo orientation when holding the phone sideways while keeping the screen in portrait. Applies after restart.", "Xoay điều khiển camera và hướng ảnh khi cầm máy ngang nhưng màn hình vẫn dọc. Áp dụng sau khi khởi động lại.");
        vi("Arms the camera self-timer (3s, 5s, or 10s). Tap the shutter to start a cancellable countdown; tap the bottom-left badge to cycle duration or long-press to turn off. Takes effect immediately.", "Bật hẹn giờ chụp tự động (3 giây, 5 giây hoặc 10 giây). Chạm màn trập để bắt đầu đếm ngược có thể huỷ; chạm huy hiệu góc dưới bên trái để đổi thời lượng hoặc giữ lâu để tắt. Có hiệu lực ngay.");
        vi("Shows the Catch Up swipe deck for moments you missed. Applies after restart.", "Hiện bộ vuốt Cập nhật bỏ lỡ cho những khoảnh khắc bạn bỏ lỡ. Áp dụng sau khi khởi động lại.");
        vi("Applies your edited feature-config values on top of everything else. With none set, stock values are used. Applies after restart.", "Áp dụng các giá trị cấu hình tính năng bạn đã sửa lên trên mọi thứ khác. Nếu chưa đặt gì, giá trị gốc được dùng. Áp dụng sau khi khởi động lại.");
        vi("Adds your custom styled captions to the caption picker. Applies after refresh/restart.", "Thêm chú thích tạo kiểu tuỳ chỉnh của bạn vào bộ chọn chú thích. Áp dụng sau khi làm mới/khởi động lại.");
        vi("Replaces the quick-reaction row with your own emojis. Applies after restart.", "Thay hàng cảm xúc nhanh bằng emoji của riêng bạn. Áp dụng sau khi khởi động lại.");
        vi("Stops Locket's scheduled daily reminder notifications. Applies after restart.", "Dừng thông báo nhắc nhở hằng ngày theo lịch của Locket. Áp dụng sau khi khởi động lại.");
        vi("Turns off vibration feedback on taps and gestures. Takes effect immediately.", "Tắt phản hồi rung khi chạm và cử chỉ. Có hiệu lực ngay.");
        vi("Hides sponsored cards in History. Turn off to allow ads. Applies after restart.", "Ẩn các thẻ tài trợ trong Lịch sử. Tắt để cho phép quảng cáo. Áp dụng sau khi khởi động lại.");
        vi("Stops Firebase, Sentry, AppsFlyer and Amplitude analytics. Firebase follows this switch immediately; the other SDKs stay off while the patch is applied.", "Dừng phân tích Firebase, Sentry, AppsFlyer và Amplitude. Firebase theo công tắc này ngay; các SDK khác vẫn tắt khi bản vá được áp dụng.");
        vi("Uses the current preview frame. Turn off for a full photo with focus, exposure and HDR. Applies after restart.", "Dùng khung xem trước hiện tại. Tắt để chụp ảnh đầy đủ với lấy nét, phơi sáng và HDR. Áp dụng sau khi khởi động lại.");
        vi("Forces feature gates on. Applies after refresh/restart.", "Bật cứng các cổng tính năng. Áp dụng sau khi làm mới/khởi động lại.");
        vi("Shows the small film button in the preview's bottom-left corner. Turning this off hides the button; styles can still be picked here or in Locket Extra. Takes effect immediately.", "Hiện nút phim nhỏ ở góc dưới bên trái khung xem trước. Tắt sẽ ẩn nút; vẫn có thể chọn kiểu phim ở đây hoặc trong Locket Extra. Có hiệu lực ngay.");
        vi("Keeps the LED torch on while the camera is open. Takes effect immediately.", "Giữ đèn LED luôn sáng khi camera đang mở. Có hiệu lực ngay.");
        vi("Shows people your friends know in the friends list so you can add new friends. Applies after restart.", "Hiện những người quen của bạn bè trong danh sách bạn bè để bạn thêm bạn mới. Áp dụng sau khi khởi động lại.");
        vi("Refreshes friends and profiles in 1 hour instead of 1-7 days. Applies after restart.", "Làm mới bạn bè và hồ sơ mỗi 1 giờ thay vì 1-7 ngày. Áp dụng sau khi khởi động lại.");
        vi("Long-press profile avatars to preview full resolution and save", "Giữ lâu ảnh đại diện hồ sơ để xem trước độ phân giải đầy đủ và lưu");
        vi("Stops the other person from seeing when you read their messages. Takes effect immediately.", "Ngăn người kia thấy khi bạn đọc tin nhắn của họ. Có hiệu lực ngay.");
        vi("Stops the sender from seeing that you viewed their Locket. Takes effect immediately.", "Ngăn người gửi thấy rằng bạn đã xem Locket của họ. Có hiệu lực ngay.");
        vi("Shows manual Mark-as-Viewed and Mark-as-Read eye icons while Ghost Mode is active. Takes effect immediately.", "Hiện biểu tượng con mắt Đã xem và Đã đọc thủ công khi Chế độ ma đang bật. Có hiệu lực ngay.");
        vi("Sets the Groups websocket heartbeat to 5 minutes instead of 30 seconds. Applies after restart.", "Đặt nhịp websocket của Nhóm thành 5 phút thay vì 30 giây. Áp dụng sau khi khởi động lại.");
        vi("Covers your display name, email address, and phone number on the settings screen. Applies immediately.", "Che tên hiển thị, địa chỉ email và số điện thoại trên màn hình cài đặt. Áp dụng ngay.");
        vi(" bottom sheet on app launch while keeping Profile birthday editing. Takes effect immediately.", "Tắt bảng hỏi \"Sinh nhật của bạn là khi nào?\" khi mở ứng dụng, vẫn giữ sửa sinh nhật trong Hồ sơ. Có hiệu lực ngay.");
        vi("Blanks Locket's card in the recents/overview screen. Applies immediately on Android 14+.", "Làm trắng thẻ Locket trong màn hình ứng dụng gần đây/tổng quan. Áp dụng ngay trên Android 14+.");
        vi("Hides the Subscribe-to-Gold button in menus. Applies after restart.", "Ẩn nút Đăng ký Gold trong các menu. Áp dụng sau khi khởi động lại.");
        vi("Stops rewarded-referral popups from appearing. Applies after restart.", "Ngăn các thông báo giới thiệu có thưởng hiện ra. Áp dụng sau khi khởi động lại.");
        vi("Hides caption tips, the username tip, QR discovery tooltips and feature-discovery popups. Applies after restart.", "Ẩn mẹo chú thích, mẹo tên người dùng, gợi ý khám phá QR và thông báo tính năng mới. Áp dụng sau khi khởi động lại.");
        vi("Hides Gold upsell prompts and History friend-suggestion cards. Applies after restart.", "Ẩn lời mời nâng cấp Gold và thẻ gợi ý bạn bè trong Lịch sử. Áp dụng sau khi khởi động lại.");
        vi("Uses the highest display refresh rate while Locket is open. Takes effect immediately.", "Dùng tần số quét hiển thị cao nhất khi Locket đang mở. Có hiệu lực ngay.");
        vi("Fetches 48 moments per History page, caches 12 months of journal and batches friend lookups. Applies after restart.", "Tải 48 khoảnh khắc mỗi trang Lịch sử, lưu 12 tháng nhật ký và gộp truy vấn bạn bè. Áp dụng sau khi khởi động lại.");
        vi("Uploads 1440px JPEG thumbnails at 92% quality instead of WebP. Applies after restart.", "Tải ảnh thu nhỏ JPEG 1440px ở chất lượng 92% thay vì WebP. Áp dụng sau khi khởi động lại.");
        vi("Keeps the screen on while Locket is open. Takes effect immediately.", "Giữ màn hình sáng khi Locket đang mở. Có hiệu lực ngay.");
        vi("Reports custom coordinates to the weather/location overlays, so weather shows for the spoofed place. Applies after restart.", "Báo toạ độ tuỳ chỉnh cho lớp thời tiết/vị trí, để thời tiết hiển thị theo nơi giả lập. Áp dụng sau khi khởi động lại.");
        vi("Mirrors the front preview and photo. Turn off to keep the camera unmirrored. Applies after restart.", "Lật gương khung xem trước và ảnh trước. Tắt để giữ camera không lật gương. Áp dụng sau khi khởi động lại.");
        vi("Saves captured moments as drafts so you can edit or send them later. Takes effect immediately.", "Lưu khoảnh khắc đã chụp thành bản nháp để sửa hoặc gửi sau. Có hiệu lực ngay.");
        vi("Shows a quick-access drafts button on the camera screen when drafts are saved. Takes effect immediately.", "Hiện nút bản nháp truy cập nhanh trên màn hình máy ảnh khi có bản nháp. Có hiệu lực ngay.");
        vi("Keeps the monthly recap window open throughout the month. Applies after restart; recap availability still depends on Locket.", "Giữ cửa sổ tóm tắt tháng mở suốt tháng. Áp dụng sau khi khởi động lại; khả dụng vẫn tuỳ Locket.");
        vi("Extracts the embedded video from a gallery motion (live) photo and sends it through the video pipeline instead of a still photo. Requires the gallery videos patch. Applies to subsequent picks.", "Tách video nhúng từ ảnh động (live photo) trong thư viện và gửi qua đường video thay vì ảnh tĩnh. Cần bản vá video thư viện. Áp dụng cho các lần chọn sau.");
        vi("Silences push notifications (no sender or message previews) while on; widget updates pause too. Takes effect immediately.", "Tắt tiếng thông báo đẩy (không xem trước người gửi hay tin nhắn) khi bật; widget cũng ngừng cập nhật. Có hiệu lực ngay.");
        vi("Skips runtime hooks. Applies after refresh/restart.", "Bỏ qua các móc runtime. Áp dụng sau khi làm mới/khởi động lại.");
        vi("Keeps the full portrait/landscape gallery photo inside a 1:1 blurred backdrop instead of the square centre-crop. Applies after confirming the crop screen.", "Giữ ảnh thư viện dọc/ngang đầy đủ trong nền mờ 1:1 thay vì cắt vuông giữa. Áp dụng sau khi xác nhận màn hình cắt.");
        vi("Shows the Privacy Choices row in Locket settings. Applies after restart.", "Hiện mục Tuỳ chọn riêng tư trong cài đặt Locket. Áp dụng sau khi khởi động lại.");
        vi("Enables the camera QR scanner and your profile QR sheet. Applies after restart.", "Bật trình quét QR máy ảnh và bảng QR hồ sơ của bạn. Áp dụng sau khi khởi động lại.");
        vi("Raises the client-side friend cap from 20 to 1000. The server limit may still apply. Applies after restart.", "Tăng giới hạn bạn bè phía ứng dụng từ 20 lên 1000. Giới hạn máy chủ vẫn có thể áp dụng. Áp dụng sau khi khởi động lại.");
        vi("Shows the video camera mode and records videos with audio, up to the max recording time below. Applies after restart.", "Hiện chế độ camera quay video và quay video có tiếng, tối đa thời lượng bên dưới. Áp dụng sau khi khởi động lại.");
        vi("Strips Locket overlays when sharing images. Takes effect immediately.", "Loại bỏ lớp phủ của Locket khi chia sẻ ảnh. Có hiệu lực ngay.");
        vi("Allows screenshots and screen recording. Applies immediately.", "Cho phép chụp màn hình và quay màn hình. Áp dụng ngay.");
        vi("Stops Locket asking you to review it on the Play Store. Applies after restart.", "Ngăn Locket nhắc bạn đánh giá trên Play Store. Áp dụng sau khi khởi động lại.");
        vi("Silences daily streak reminder nudges. Applies after restart.", "Tắt tiếng nhắc nhở chuỗi ngày hằng ngày. Áp dụng sau khi khởi động lại.");
        vi("Shows a custom streak count instead of the real one on the widget, profile/journal and streak ring, including offline. Display only; the server streak is unchanged.", "Hiện số chuỗi ngày tuỳ chỉnh thay vì số thật trên widget, hồ sơ/nhật ký và vòng chuỗi ngày, kể cả ngoại tuyến. Chỉ để hiển thị; chuỗi ngày trên máy chủ không đổi.");
        vi("Freezes the app clock at a custom date/time for time-based overlays. Applies after restart; may affect cache timing.", "Đứng yên đồng hồ ứng dụng ở ngày/giờ tuỳ chỉnh cho các lớp phủ theo thời gian. Áp dụng sau khi khởi động lại; có thể ảnh hưởng thời gian bộ nhớ đệm.");
        vi("Enables the standalone ultrawide lens mode where the device offers one. Applies after restart.", "Bật chế độ ống kính siêu rộng độc lập khi thiết bị có hỗ trợ. Áp dụng sau khi khởi động lại.");
        vi("Turns on every switched-off feature gate in the app config, including gates added by future updates. Ads/telemetry keys are skipped and specific toggles below still win. Applies after refresh/restart.", "Bật mọi cổng tính năng đang tắt trong cấu hình ứng dụng, kể cả cổng từ bản cập nhật sau. Bỏ qua khoá quảng cáo/thu thập dữ liệu; các công tắc cụ thể bên dưới vẫn có tiếng nói cuối. Áp dụng sau khi làm mới/khởi động lại.");
        vi("Enables every caption overlay kind (polls, weather, location, review, streak, star sign and more). Applies after restart.", "Bật mọi loại lớp phủ chú thích (bình chọn, thời tiết, vị trí, đánh giá, chuỗi ngày, cung hoàng đạo và hơn nữa). Áp dụng sau khi khởi động lại.");
        vi("Treats this account as Gold. Applies after refresh/restart.", "Coi tài khoản này như Gold. Áp dụng sau khi làm mới/khởi động lại.");
        vi("Enables Groups chat and creation, Rollcall and Birthday frames. Applies after restart.", "Bật trò chuyện và tạo Nhóm, khung Điểm danh và Sinh nhật. Áp dụng sau khi khởi động lại.");
        vi("Shows Undo Send for your own chat messages within 24 hours. Turn off to hide it. Applies after restart.", "Hiện Thu hồi gửi cho tin nhắn của bạn trong vòng 24 giờ. Tắt để ẩn. Áp dụng sau khi khởi động lại.");
        vi("Shows the size of the file being uploaded as a toast and in logcat. Applies immediately.", "Hiện kích thước tệp đang tải lên dưới dạng thông báo và trong logcat. Áp dụng ngay.");
        vi("Notifies you when a moment upload fails. Applies after restart.", "Thông báo khi khoảnh khắc tải lên thất bại. Áp dụng sau khi khởi động lại.");
        vi("Shows username suggestions while claiming a username. Applies after restart.", "Hiện gợi ý tên người dùng khi đặt tên. Áp dụng sau khi khởi động lại.");
        vi("Fits portrait/landscape videos inside the square upload instead of centre-cropping them. Applies to subsequent uploads.", "Hiện video dọc/ngang vừa khung tải lên vuông thay vì cắt giữa. Áp dụng cho các lần tải lên sau.");
        vi("Volume up/down step zoom stops while the camera is open. Takes effect immediately.", "Phím tăng/giảm âm lượng chuyển mốc thu phóng khi camera đang mở. Có hiệu lực ngay.");
        vi("Hides badge and streak overlays on the home screen widget.", "Ẩn huy hiệu và lớp chuỗi ngày trên widget màn hình chính.");
        vi("Hides caption text overlays on the home screen widget.", "Ẩn lớp chữ chú thích trên widget màn hình chính.");
        vi("Hides decorative frames on the home screen widget.", "Ẩn khung trang trí trên widget màn hình chính.");
        vi("Hides the sender profile avatar on the home screen widget.", "Ẩn ảnh đại diện người gửi trên widget màn hình chính.");
        vi("Blurs widget photos on the home screen until opened.", "Làm mờ ảnh widget trên màn hình chính cho đến khi mở.");
        vi("Enables the seasonal Year of the Horse app icon. Applies after restart.", "Bật biểu tượng ứng dụng theo mùa Năm Ngựa. Áp dụng sau khi khởi động lại.");
        vi("Shows the Gold badge on your own profile and account menu. Applies after restart.", "Hiện huy hiệu Gold trên hồ sơ và menu tài khoản của bạn. Áp dụng sau khi khởi động lại.");
        vi("Uses pure #000000 black backgrounds on dark surfaces and system bars for OLED displays. Applies after restart.", "Dùng nền đen #000000 thuần trên bề mặt tối và thanh hệ thống cho màn hình OLED. Áp dụng sau khi khởi động lại.");
        vi("Pressing the shutter button immediately sends the Locket without stopping on the review screen. Takes effect immediately.", "Nhấn nút màn trập là gửi Locket ngay, không dừng ở màn hình duyệt. Có hiệu lực ngay.");
        vi("Replaces friend display names with custom nicknames you set. Takes effect immediately.", "Thay tên hiển thị bạn bè bằng biệt danh bạn đặt. Có hiệu lực ngay.");
        vi("Tracks and displays the date and relative time ago of each friend's latest Locket. Takes effect immediately.", "Theo dõi và hiển thị ngày cùng thời gian tương đối của Locket mới nhất từ mỗi bạn bè. Có hiệu lực ngay.");
        vi("Lowers outgoing upload thumbnail size and quality to save mobile data. Overrides HQ Thumbnails while on. Applies after restart.", "Giảm kích thước và chất lượng ảnh thu nhỏ tải lên để tiết kiệm dữ liệu di động. Ghi đè Ảnh thu nhỏ HQ khi bật. Áp dụng sau khi khởi động lại.");
        vi("Pauses widget refreshes during your sleep hours window. Takes effect immediately.", "Tạm dừng làm mới widget trong khung giờ ngủ của bạn. Có hiệu lực ngay.");
        vi("Pauses widget refreshes at or below the chosen battery percentage or while Power Saver is on. Takes effect immediately.", "Tạm dừng làm mới widget khi pin ở mức đã chọn hoặc thấp hơn, hoặc khi Tiết kiệm pin đang bật. Có hiệu lực ngay.");
        vi("Automatically saves incoming photos and videos from starred VIP friends to your chosen folder. Takes effect immediately.", "Tự động lưu ảnh và video đến từ bạn bè VIP có gắn sao vào thư mục bạn chọn. Có hiệu lực ngay.");
        vi("Saves each VIP friend's moments into their own subfolder (e.g., Pictures/image/Lmao). Takes effect immediately.", "Lưu khoảnh khắc của từng bạn bè VIP vào thư mục con riêng (vd: Pictures/image/Lmao). Có hiệu lực ngay.");
        vi("Enables live History Search & Filters and the offline Bookmarks Vault. Takes effect immediately.", "Bật Tìm kiếm & lọc lịch sử trực tiếp và Kho đánh dấu ngoại tuyến. Có hiệu lực ngay.");
        vi("Shows the floating quick-action pill on Viewfinder (Bookmark, Search) and History (Bookmark, Search, Add to VIP). Takes effect immediately.", "Hiện thanh thao tác nhanh nổi trên Khung ngắm (Đánh dấu, Tìm kiếm) và Lịch sử (Đánh dấu, Tìm kiếm, Thêm vào VIP). Có hiệu lực ngay.");
        vi("Shows the Bookmark icon in the floating quick-action pill. Takes effect immediately.", "Hiện biểu tượng Đánh dấu trong thanh thao tác nhanh nổi. Có hiệu lực ngay.");
        vi("Shows the Search icon in the floating quick-action pill. Takes effect immediately.", "Hiện biểu tượng Tìm kiếm trong thanh thao tác nhanh nổi. Có hiệu lực ngay.");
        vi("Shows the Add to VIP icon in the History floating quick-action pill. Takes effect immediately.", "Hiện biểu tượng Thêm vào VIP trong thanh thao tác nhanh nổi ở Lịch sử. Có hiệu lực ngay.");
        vi("Shows the collapsible viewfinder tools drawer on the camera screen. Takes effect immediately.", "Hiện ngăn công cụ khung ngắm thu gọn trên màn hình máy ảnh. Có hiệu lực ngay.");
        vi("Shows the composition grid toggle inside the viewfinder drawer. Takes effect immediately.", "Hiện nút bật/tắt lưới bố cục trong ngăn khung ngắm. Có hiệu lực ngay.");
        vi("Shows the countdown timer tool inside the viewfinder drawer. Takes effect immediately.", "Hiện công cụ hẹn giờ đếm ngược trong ngăn khung ngắm. Có hiệu lực ngay.");
        vi("Shows the microphone mute toggle inside the viewfinder drawer. Takes effect immediately.", "Hiện nút tắt/bật micro trong ngăn khung ngắm. Có hiệu lực ngay.");
        vi("Shows the drafts shortcut inside the viewfinder drawer. Takes effect immediately.", "Hiện lối tắt bản nháp trong ngăn khung ngắm. Có hiệu lực ngay.");
        vi("Hold the viewfinder flash icon to latch continuous LED torch (rear) or screen brightness boost (front). Takes effect immediately.", "Giữ biểu tượng đèn pin khung ngắm để bật đèn LED liên tục (sau) hoặc tăng sáng màn hình (trước). Có hiệu lực ngay.");
        vi("Turns off always-on torch automatically after taking a photo. Takes effect immediately.", "Tự tắt đèn pin luôn sáng sau khi chụp ảnh. Có hiệu lực ngay.");
        vi("Raises screen brightness to 100% when holding flash on the front camera. Takes effect immediately.", "Tăng độ sáng màn hình lên 100% khi giữ đèn pin ở camera trước. Có hiệu lực ngay.");
        vi("expanded", "đang mở rộng");
        vi("collapsed", "đang thu gọn");
        vi("Active", "Đang bật");
        vi("Options: %s, %s", "Tuỳ chọn: %s, %s");
        vi("Filter by %s", "Lọc theo %s");
        vi("LIVE changes take effect right away · RESTART changes apply after restarting Locket", "TRỰC TIẾP có hiệu lực ngay · KHỞI ĐỘNG LẠI áp dụng sau khi khởi động lại Locket");
        vi("Calculating storage usage…", "Đang tính dung lượng…");
        vi("Gold colour", "Màu vàng");
        vi("Hide Gold subscribe button", "Ẩn nút đăng ký Gold");
        vi("Font", "Phông chữ");
        vi("Primary reaction emoji shown first", "Emoji phản ứng chính hiển thị đầu tiên");
        vi("How often the home screen widget checks for new Lockets", "Tần suất widget màn hình chính kiểm tra Locket mới");
        vi("Closes and reopens Locket so changed settings take effect", "Đóng rồi mở lại Locket để cài đặt thay đổi có hiệu lực");
        vi("Clears all saved Locket Extra settings back to defaults", "Đặt lại toàn bộ cài đặt Locket Extra về mặc định");
        vi("No browser found — copied %s", "Không tìm thấy trình duyệt — đã sao chép %s");
        vi("unknown", "không rõ");
        vi("Enter 24-hour start and end hours (0–23)", "Nhập giờ bắt đầu và kết thúc theo 24 giờ (0–23)");
        vi("Start hour must be 0–23.", "Giờ bắt đầu phải từ 0–23.");
        vi("End hour must be 0–23.", "Giờ kết thúc phải từ 0–23.");
        vi("Saved: %s", "Đã lưu: %s");
        vi("Clear saved extension logs, temporary cache files, and Locket app cache older than 1 hour? Saved drafts, bookmarks, custom fonts, and gallery photos are never touched.", "Xoá nhật ký tiện ích đã lưu, tệp bộ nhớ đệm tạm và bộ nhớ đệm ứng dụng Locket cũ hơn 1 giờ? Bản nháp, đánh dấu, phông chữ tuỳ chỉnh và ảnh thư viện sẽ không bị đụng tới.");
        vi("Clear saved extension logs and temporary extension cache files? Saved drafts, bookmarks, custom fonts, and gallery photos are never touched.", "Xoá nhật ký tiện ích đã lưu và tệp bộ nhớ đệm tiện ích tạm? Bản nháp, đánh dấu, phông chữ tuỳ chỉnh và ảnh thư viện sẽ không bị đụng tới.");
        vi("Cleaned %s", "Đã dọn %s");
        vi("Cleaned %d file (%s freed)", "Đã dọn %d tệp (giải phóng %s)");
        vi("Cleaned %d files (%s freed)", "Đã dọn %d tệp (giải phóng %s)");
        vi("Logs: %s · Temp cache: %s", "Nhật ký: %s · Bộ nhớ đệm tạm: %s");
        vi(" · App cache: %s", " · Bộ nhớ đệm ứng dụng: %s");
        vi("No overrides — stock values", "Không có ghi đè — giá trị gốc");
        vi("1 override active", "1 ghi đè đang bật");
        vi("%d overrides active", "%d ghi đè đang bật");
        vi("No saved drafts yet.", "Chưa có bản nháp nào.");
        vi("%d of %d drafts saved.", "Đã lưu %d / %d bản nháp.");
        vi("%s · Auto-deletes older extension and exported logs.", "%s · Tự xoá nhật ký tiện ích và nhật ký xuất cũ hơn.");
        vi("%s · Prunes extension temp files (preserving files < 1h old).", "%s · Dọn tệp tạm tiện ích (giữ tệp mới hơn 1 giờ).");
        vi("%s · Deletes saved drafts older than this interval.", "%s · Xoá bản nháp đã lưu cũ hơn khoảng này.");
        vi("1 day", "1 ngày");
        vi("%d days", "%d ngày");
        vi("%d hours", "%d giờ");
        vi("No bookmarked moments yet — tap bookmark in History", "Chưa có khoảnh khắc đánh dấu — chạm đánh dấu trong Lịch sử");
        vi("%d saved moment cached offline", "%d khoảnh khắc đã lưu ngoại tuyến");
        vi("%d saved moments cached offline", "%d khoảnh khắc đã lưu ngoại tuyến");
        vi("%d saved", "Đã lưu %d");
        vi("VIPs", "VIP");
        vi("%s · %d %s · %d archived · %s", "%s · %d %s · %d đã lưu trữ · %s");
        vi("Save into %s", "Lưu vào %s");
        vi("Folder: %s", "Thư mục: %s");
        vi("Video size: %s", "Kích thước video: %s");
        vi("Lock timeout: %s", "Thời gian khoá: %s");
        vi("Sleep window: %s", "Khung giờ ngủ: %s");
        vi("Threshold: %s", "Ngưỡng: %s");
        vi("Blur strength: %s", "Độ làm mờ: %s");
        vi("Hold %d ms", "Giữ %d ms");
        vi(" · Auto-off", " · Tự tắt");
        vi(" · Front boost ON", " · Tăng sáng trước BẬT");
        vi(" · Front boost OFF", " · Tăng sáng trước TẮT");
        vi("0 / %d cards · design emoji & gradient captions", "0 / %d thẻ · thiết kế chú thích emoji & gradient");
        vi("%d / %d studio card", "%d / %d thẻ xưởng");
        vi("%d / %d studio cards", "%d / %d thẻ xưởng");
        vi(" (+%d patch)", " (+%d bản vá)");
        vi("%d cards", "%d thẻ");
        vi("%s · %s", "%s · %s");
        vi("%d feature-config keys captured", "Đã chụp %d khoá cấu hình tính năng");
        vi("%d kbps · %d s max", "%d kbps · tối đa %d giây");
        vi("How long to hold the viewfinder flash icon to toggle always-on torch (200–1000 ms)", "Thời gian giữ biểu tượng đèn pin khung ngắm để bật đèn luôn sáng (200–1000 ms)");
        vi("Custom stop cycle when tapping the viewfinder zoom pill (2–8 stops, 0.5×–10×)", "Chu kỳ mốc tuỳ chỉnh khi chạm thanh thu phóng khung ngắm (2–8 mốc, 0.5×–10×)");
        vi("Full-photo compression quality (50–100%). Applies to the next photo.", "Chất lượng nén ảnh đầy đủ (50–100%). Áp dụng cho ảnh tiếp theo.");
        vi("Higher bitrate keeps more detail (600–1200 kbps). Applies to next video.", "Bitrate cao hơn giữ chi tiết hơn (600–1200 kbps). Áp dụng cho video tiếp theo.");
        vi("Camera recordings stop at this length (1–60 seconds).", "Bản ghi camera dừng ở độ dài này (1–60 giây).");
        vi("1–20 emojis shown on the quick-reaction bar. Applies after restart.", "1–20 emoji hiển thị trên thanh phản ứng nhanh. Áp dụng sau khi khởi động lại.");
        vi("Choose a base gallery folder under Pictures/, DCIM/, or Movies/ (e.g. Pictures/image → Pictures/image/<Friend>)", "Chọn thư mục thư viện gốc trong Pictures/, DCIM/ hoặc Movies/ (vd. Pictures/image → Pictures/image/<Friend>)");
        vi("Grace period in background before re-locking (0–3600 s)", "Thời gian gia hạn ở nền trước khi khoá lại (0–3600 giây)");
        vi("Background polling interval in minutes (1–60). Applies after restart.", "Khoảng thăm dò nền tính bằng phút (1–60). Áp dụng sau khi khởi động lại.");
        vi("Pause widget refreshes at or below this battery percentage (5–50%)", "Tạm dừng làm mới widget khi pin bằng hoặc dưới mức này (5–50%)");
        vi("Privacy blur intensity on the home screen widget (20–100%)", "Cường độ làm mờ riêng tư trên widget màn hình chính (20–100%)");
        vi("0.5× · 1× · 2×", "0.5× · 1× · 2×");
        vi("0.5× · 1× · 3×", "0.5× · 1× · 3×");
        vi("0.5× · 1× · 2× · 3× (Default)", "0.5× · 1× · 2× · 3× (Mặc định)");
        vi("0.5× · 1× · 2× · 3× · 5×", "0.5× · 1× · 2× · 3× · 5×");
        vi("1× · 2× · 3× (No ultrawide)", "1× · 2× · 3× (Không siêu rộng)");
        vi("720×720", "720×720");
        vi("576×576", "576×576");
        vi("480×480", "480×480");
        vi("368×368", "368×368");
        vi("256×256", "256×256");
        vi("176×176", "176×176");
        vi("💛 Yellow heart", "💛 Tim vàng");
        vi("🔥 Fire", "🔥 Lửa");
        vi("😂 Laugh", "😂 Cười");
        vi("❤️ Red heart", "❤️ Tim đỏ");
        vi("💀 Skull", "💀 Đầu lọc");
        vi("🥰 Smiling hearts", "🥰 Tim cười");
        vi("Classic (❤️ 🔥 😂 😢 💀)", "Cổ điển (❤️ 🔥 😂 😢 💀)");
        vi("Warm (💛 🥰 ✨ 🔥 😂)", "Ấm áp (💛 🥰 ✨ 🔥 😂)");
        vi("Hype (🔥 💀 😢 💯 🫶)", "Bốc lửa (🔥 💀 😢 💯 🫶)");
        vi("10%", "10%");
        vi("20%", "20%");
        vi("30%", "30%");
        vi("Custom zoom cycle when tapping the viewfinder zoom pill (0.5×–10×)", "Chu kỳ thu phóng tuỳ chỉnh khi chạm thanh thu phóng khung ngắm (0.5×–10×)");
        vi("Full-photo compression quality (50–100%)", "Chất lượng nén ảnh đầy đủ (50–100%)");
        vi("Video size: ", "Kích thước video: ");
        vi("Folder: ", "Thư mục: ");
        vi("Save into ", "Lưu vào ");
        vi("Lock timeout: ", "Thời gian khoá: ");
        vi("Sleep window: ", "Khung giờ ngủ: ");
        vi("Threshold: ", "Ngưỡng: ");
        vi("Blur strength: ", "Độ làm mờ: ");
        vi("Hold ", "Giữ ");
        vi(" ms", " ms");
        vi(" kbps", " kbps");
        vi(" s", " s");
        vi(" min", " phút");
        vi("selected", "đã chọn");
        vi("CUSTOM (%s)", "TUỲ CHỈNH (%s)");
        vi("Light yellow", "Vàng nhạt");
        vi("Hot pink", "Hồng nóng");
        vi("Cyan", "Xanh lam ngọc");
        vi("Lime", "Xanh chanh");
        vi("Lavender", "Oải hương");
        vi("Amber", "Hổ phách");
        vi("White", "Trắng");
        vi("Black", "Đen");
        vi("Immediately", "Ngay lập tức");
        vi("Locket's order", "Thứ tự của Locket");
        vi("Locket yellow. Applies after restart.", "Vàng Locket. Áp dụng sau khi khởi động lại.");
        vi("Auto (fit 6 MiB). Applies to the next video.", "Tự động (vừa 6 MiB). Áp dụng cho video tiếp theo.");
        vi("Stops the automatic \"When is your birthday?\" bottom sheet on app launch while keeping Profile birthday editing. Takes effect immediately.", "Tắt bảng hỏi \"Khi nào là sinh nhật bạn?\" tự động khi mở ứng dụng nhưng vẫn giữ chỉnh sinh nhật trong Hồ sơ. Có hiệu lực ngay.");
        vi("Original", "Gốc");
        vi("Classic (❤️ 🔥 😂 😭 💀)", "Cổ điển (❤️ 🔥 😂 😭 💀)");
        vi("Hype (🔥 💀 😭 💯 🫶)", "Bốc lửa (🔥 💀 😭 💯 🫶)");
        vi("Copy", "Sao chép");
        vi("Config editor", "Trình sửa cấu hình");
        vi("Remote Config snapshot", "Ảnh chụp Remote Config");
        vi("Search keys", "Tìm khoá");
        vi("Search snapshot keys", "Tìm khoá ảnh chụp");
        vi("Add key", "Thêm khoá");
        vi("Clear all", "Xoá tất cả");
        vi("Clear all overrides?", "Xoá toàn bộ ghi đè?");
        vi("Removes every edited config value. Stock values apply again after restart.", "Xoá mọi giá trị cấu hình đã sửa. Giá trị gốc áp dụng lại sau khi khởi động lại.");
        vi("Clear", "Xoá");
        vi("Toggle", "Đảo");
        vi("Remove override", "Xoá ghi đè");
        vi("Save override", "Lưu ghi đè");
        vi("New config key", "Khoá cấu hình mới");
        vi("Letters, digits, '.', '_', and '-' up to 128 characters.", "Chữ, số, '.', '_' và '-' tối đa 128 ký tự.");
        vi("Next", "Tiếp");
        vi("No feature-config snapshot captured yet. Restart Locket once with this patch applied, then check again.", "Chưa chụp ảnh chụp cấu hình tính năng nào. Khởi động lại Locket một lần với bản vá này, rồi kiểm tra lại.");
        vi("Every hidden feature-config key from the last snapshot. Tap a key to edit its value — overrides win over other toggles and apply after restart.", "Mọi khoá cấu hình tính năng ẩn từ ảnh chụp gần nhất. Chạm một khoá để sửa giá trị — ghi đè thắng các công tắc khác và áp dụng sau khi khởi động lại.");
        vi("No keys yet. Restart Locket once so a config snapshot is captured, or tap Add key to create an override.", "Chưa có khoá nào. Khởi động lại Locket một lần để chụp ảnh cấu hình, hoặc chạm Thêm khoá để tạo ghi đè.");
        vi("No keys match \"%s\".", "Không có khoá khớp \"%s\".");
        vi("Overrides cleared. Restart Locket to apply.", "Đã xoá ghi đè. Khởi động lại Locket để áp dụng.");
        vi("overridden", "đã ghi đè");
        vi("Not present in the last snapshot; saving creates an override.", "Không có trong ảnh chụp gần nhất; lưu sẽ tạo ghi đè.");
        vi("Stock value: %s", "Giá trị gốc: %s");
        vi("Currently overridden.", "Hiện đang ghi đè.");
        vi("Enter a config key name.", "Nhập tên khoá cấu hình.");
        vi("Use 1-128 letters, digits, '.', '_', or '-' characters only.", "Chỉ dùng 1-128 chữ, số, '.', '_' hoặc '-'.");
        vi("Clear all config overrides", "Xoá toàn bộ ghi đè cấu hình");
        vi("Debug logs", "Nhật ký gỡ lỗi");
        vi("Clear debug logs?", "Xoá nhật ký gỡ lỗi?");
        vi("This permanently removes saved extension logs from this device.", "Thao tác này xoá vĩnh viễn nhật ký tiện ích đã lưu trên thiết bị.");
        vi("Logs copied", "Đã sao chép nhật ký");
        vi("No logcat output.", "Không có đầu ra logcat.");
        vi("Enter a celebrity's Locket @username to look up and open their public invite.", "Nhập tên @ Locket của người nổi tiếng để tra cứu và mở lời mời công khai.");
        vi("@username", "@tênngườidùng");
        vi("Open invite", "Mở lời mời");
        vi("@%s is not a public celebrity account.", "@%s không phải tài khoản người nổi tiếng công khai.");
        vi("Enter a Locket @username or user ID to look up profile details.", "Nhập tên @ Locket hoặc ID người dùng để tra cứu chi tiết hồ sơ.");
        vi("@username or user ID", "@tênngườidùng hoặc ID người dùng");
        vi("View avatar", "Xem ảnh đại diện");
        vi("Copy UID", "Sao chép UID");
        vi("Copy handle", "Sao chép tên");
        vi("Locket user ID", "ID người dùng Locket");
        vi("Locket username", "Tên người dùng Locket");
        vi("User ID copied", "Đã sao chép ID người dùng");
        vi("Username copied", "Đã sao chép tên người dùng");
        vi("Locket Gold: %s", "Locket Gold: %s");
        vi("Friendship: %s", "Tình bạn: %s");
        vi("Temporary account: %s", "Tài khoản tạm thời: %s");
        vi("Profile picture: %s", "Ảnh đại diện: %s");
        vi("Yes", "Có");
        vi("No", "Không");
        vi("Available", "Có sẵn");
        vi("None", "Không");
        vi("1 saved moment", "1 khoảnh khắc đã lưu");
        vi("%d saved moments", "%d khoảnh khắc đã lưu");
        vi("No bookmarked moments yet.\nTap the Bookmark ribbon in History to save moments here.", "Chưa có khoảnh khắc đánh dấu.\nChạm dải Đánh dấu trong Lịch sử để lưu khoảnh khắc tại đây.");
        vi("No bookmarks match \"%s\".", "Không có đánh dấu khớp \"%s\".");
        vi("Load more (%d remaining)", "Tải thêm (%d còn lại)");
        vi("Saved moment", "Khoảnh khắc đã lưu");
        vi("Export to %s", "Xuất sang %s");
        vi("Share", "Chia sẻ");
        vi("Share cached media via Android Sharesheet", "Chia sẻ media đã lưu qua Android Sharesheet");
        vi("Remove bookmark", "Xoá đánh dấu");
        vi("Delete from Bookmarks Vault & offline cache", "Xoá khỏi Kho đánh dấu & bộ nhớ đệm ngoại tuyến");
        vi("Removed bookmark", "Đã xoá đánh dấu");
        vi("Use Save to Gallery to export media first", "Dùng Lưu vào Thư viện để xuất media trước");
        vi("Share bookmark", "Chia sẻ đánh dấu");
        vi("Save to Gallery", "Lưu vào Thư viện");
        vi("MEDIA TYPE", "LOẠI MEDIA");
        vi("DATE RANGE", "KHOẢNG NGÀY");
        vi("Any", "Mọi lúc");
        vi("Filters cleared", "Đã xoá bộ lọc");
        vi("Showing all History", "Đang hiện toàn bộ Lịch sử");
        vi("History filter applied", "Đã áp dụng bộ lọc Lịch sử");
        vi("Manage VIP", "Quản lý VIP");
        vi("Remove VIP", "Xoá VIP");
        vi("Add to VIP", "Thêm vào VIP");
        vi("Close VIP manager", "Đóng quản lý VIP");
        vi("Remove %s from VIP?", "Xoá %s khỏi VIP?");
        vi("Add %s to VIP Auto-Save?", "Thêm %s vào Tự động lưu VIP?");
        vi("Future Lockets from %s will stop auto-saving to %s.", "Các Locket tương lai từ %s sẽ ngừng tự động lưu vào %s.");
        vi("Save future Lockets from %s to %s", "Lưu các Locket tương lai từ %s vào %s");
        vi("Added %s -> %s", "Đã thêm %s -> %s");
        vi("Removed %s from VIP", "Đã xoá %s khỏi VIP");
        vi("VIP folder set to %s", "Đã đặt thư mục VIP thành %s");
        vi("Set custom base folder...", "Đặt thư mục gốc tuỳ chỉnh...");
        vi("Sync VIP Now", "Đồng bộ VIP ngay");
        vi("Hooks are paused — unpause first", "Hook đang tạm dừng — bỏ tạm dừng trước");
        vi("Select at least one VIP friend first", "Chọn ít nhất một bạn bè VIP trước");
        vi("Scanning History for VIP moments...", "Đang quét Lịch sử tìm khoảnh khắc VIP...");
        vi("Open History once to index moments", "Mở Lịch sử một lần để lập chỉ mục khoảnh khắc");
        vi("Clear Ledger", "Xoá sổ cái");
        vi("Cleared saved VIP ledger", "Đã xoá sổ cái VIP đã lưu");
        vi("Save Folder", "Lưu thư mục");
        vi("1 VIP friend  •  %d moment archived", "1 bạn bè VIP  •  %d khoảnh khắc đã lưu trữ");
        vi("%d VIP friends  •  %d moments archived", "%d bạn bè VIP  •  %d khoảnh khắc đã lưu trữ");
        vi("Applies to weather & location overlays", "Áp dụng cho lớp phủ thời tiết & vị trí");
        vi("Spoof Location", "Giả lập vị trí");
        vi("WORLD CITY PRESETS", "THÀNH PHỐ MẪU");
        vi("CUSTOM COORDINATES", "TOẠ ĐỘ TUỲ CHỈNH");
        vi("Latitude (-90..90)", "Vĩ độ (-90..90)");
        vi("Longitude (-180..180)", "Kinh độ (-180..180)");
        vi("Reset to Real", "Đặt lại về thật");
        vi("Save Location", "Lưu vị trí");
        vi("Spoof location saved (%.4f, %.4f)", "Đã lưu vị trí giả lập (%.4f, %.4f)");
        vi("Display only; server streak is unchanged", "Chỉ hiển thị; chuỗi ngày trên máy chủ không đổi");
        vi("Spoof Streak", "Giả lập chuỗi ngày");
        vi("QUICK PRESETS", "MẪU NHANH");
        vi("CUSTOM DAYS (0 - 36500)", "SỐ NGÀY TUỲ CHỈNH (0 - 36500)");
        vi("0 = real streak", "0 = chuỗi ngày thật");
        vi("Save Streak", "Lưu chuỗi ngày");
        vi("Active · Showing %d days", "Đang bật · Đang hiện %d ngày");
        vi("Streak spoof set to %d days", "Đã đặt giả lập chuỗi ngày %d ngày");
        vi("Streak spoof cleared", "Đã xoá giả lập chuỗi ngày");
        vi("Freezes app-level clock for time overlays", "Đóng băng đồng hồ ứng dụng cho lớp phủ thời gian");
        vi("Spoof Time", "Giả lập thời gian");
        vi("DATE & TIME", "NGÀY & GIỜ");
        vi("📅 Pick Date", "📅 Chọn ngày");
        vi("🕒 Pick Time", "🕒 Chọn giờ");
        vi("Now", "Bây giờ");
        vi("Yesterday", "Hôm qua");
        vi("Save Time", "Lưu thời gian");
        vi("Active · %s", "Đang bật · %s");
        vi("Use format yyyy-MM-dd HH:mm (e.g. 2026-12-25 09:30)", "Dùng định dạng yyyy-MM-dd HH:mm (vd. 2026-12-25 09:30)");
        vi("Spoofed time saved (%s)", "Đã lưu thời gian giả lập (%s)");
        vi("Close %s", "Đóng %s");
        vi("All moments", "Mọi khoảnh khắc");
        vi("Photos", "Ảnh");
        vi("Videos", "Video");
        vi("Today", "Hôm nay");
        vi("Bookmarked", "Đã đánh dấu");
        vi("No feature-config snapshot captured yet.", "Chưa chụp ảnh chụp cấu hình tính năng nào.");
        vi("No matching snapshot keys.", "Không có khoá ảnh chụp phù hợp.");
        vi("Nothing to copy", "Không có gì để sao chép");
        vi("Couldn't access the clipboard.", "Không thể truy cập bộ nhớ tạm.");
        vi("Snapshot copied", "Đã sao chép ảnh chụp");
        vi("Couldn't copy to clipboard.", "Không thể sao chép vào bộ nhớ tạm.");
        vi("Every hidden feature-config key from the last snapshot. Tap a key to edit its value.", "Mọi khoá cấu hình tính năng ẩn từ ảnh chụp gần nhất. Chạm một khoá để sửa giá trị.");
        vi("Config value", "Giá trị cấu hình");
        vi("Override removed. Restart Locket to apply.", "Đã xoá ghi đè. Khởi động lại Locket để áp dụng.");
        vi("Saved. Restart Locket to apply.", "Đã lưu. Khởi động lại Locket để áp dụng.");
        vi("Logs cleared", "Đã xoá nhật ký");
        vi("Recent process logcat (native included)", "Logcat tiến trình gần đây (gồm native)");
        vi("Invalid invite link.", "Liên kết lời mời không hợp lệ.");
        vi("Couldn't open Locket's invite screen.", "Không thể mở màn hình lời mời của Locket.");
        vi("Enter a Locket @username first.", "Nhập tên @ Locket trước.");
        vi("Searching…", "Đang tìm…");
        vi("Search cancelled.", "Đã huỷ tìm kiếm.");
        vi("Look up", "Tra cứu");
        vi("Enter a username or user ID first.", "Nhập tên người dùng hoặc ID người dùng trước.");
        vi("Looking up…", "Đang tra cứu…");
        vi("Lookup timed out. Check your connection and try again.", "Tra cứu quá thời gian. Kiểm tra kết nối và thử lại.");
        vi("Couldn't look up this user.", "Không thể tra cứu người dùng này.");
        vi("Profile found.", "Đã tìm thấy hồ sơ.");
        vi("(No display name)", "(Không có tên hiển thị)");
        vi("Lookup cancelled.", "Đã huỷ tra cứu.");
        vi("Search bookmarks by caption or friend...", "Tìm đánh dấu theo chú thích hoặc bạn bè...");
        vi("Loading...", "Đang tải...");
        vi("View in Feed", "Xem trong Bảng tin");
        vi("Load more (", "Tải thêm (");
        vi(" remaining)", " còn lại)");
        vi("VIDEO", "VIDEO");
        vi("PHOTO", "ẢNH");
        vi(" · Video", " · Video");
        vi(" · Photo", " · Ảnh");
        vi("Search captions, overlays, or friend name...", "Tìm chú thích, lớp phủ hoặc tên bạn bè...");
        vi("Bookmarked only", "Chỉ đã đánh dấu");
        vi("Filter History feed to saved bookmarks", "Lọc bảng tin Lịch sử chỉ hiện đánh dấu đã lưu");
        vi("Open Bookmarks Vault →", "Mở Kho đánh dấu →");
        vi("Filters vertical History & 3-column Grid live", "Lọc Lịch sử dọc & Lưới 3 cột trực tiếp");
        vi("VIP Friends Auto-Save", "Tự động lưu bạn bè VIP");
        vi("SAVE FOLDER", "THƯ MỤC LƯU");
        vi("Per-person subfolder (.../<Name>)", "Thư mục con từng người (.../<Tên>)");
        vi("Uses custom nickname if set, else sender name", "Dùng biệt danh tuỳ chỉnh nếu có, không thì tên người gửi");
        vi("SELECT VIP FRIENDS", "CHỌN BẠN BÈ VIP");
        vi("VIP Base Folder", "Thư mục gốc VIP");
        vi("Rooted under Pictures/, DCIM/, or Movies/ (e.g. Pictures/image, DCIM/Locket, or image)", "Bắt nguồn dưới Pictures/, DCIM/ hoặc Movies/ (vd. Pictures/image, DCIM/Locket hoặc image)");
        vi("No friends observed yet. Open Locket History once, then reopen this menu!", "Chưa thấy bạn bè nào. Mở Lịch sử Locket một lần rồi mở lại menu này!");
        vi("★ VIP", "★ VIP");
        vi("Add", "Thêm");
        vi("Off · Using real GPS location", "Tắt · Đang dùng vị trí GPS thật");
        vi("Active · %.4f, %.4f", "Đang bật · %.4f, %.4f");
        vi("Location reset to real GPS", "Đã đặt lại vị trí về GPS thật");
        vi("Enter valid latitude and longitude", "Nhập vĩ độ và kinh độ hợp lệ");
        vi("Off · Showing real streak", "Tắt · Đang hiện chuỗi ngày thật");
        vi("Streak reset to real count", "Đã đặt lại chuỗi ngày về số thật");
        vi("Clock reset to real time", "Đã đặt lại đồng hồ về thời gian thật");
        vi("Saved Drafts", "Bản nháp đã lưu");
        vi("Loading saved drafts…", "Đang tải bản nháp đã lưu…");
        vi("Clear all drafts", "Xoá toàn bộ bản nháp");
        vi("No saved drafts yet", "Chưa có bản nháp nào");
        vi("Moment drafts is OFF", "Tính năng bản nháp khoảnh khắc đang TẮT");
        vi("Video draft thumbnail", "Ảnh thu nhỏ bản nháp video");
        vi("Photo draft thumbnail", "Ảnh thu nhỏ bản nháp ảnh");
        vi("No caption note", "Không có ghi chú chú thích");
        vi("Open draft in composer", "Mở bản nháp trong trình soạn");
        vi("Edit draft note", "Sửa ghi chú bản nháp");
        vi("Delete draft", "Xoá bản nháp");
        vi("Add a note or caption…", "Thêm ghi chú hoặc chú thích…");
        vi("Draft note", "Ghi chú bản nháp");
        vi("Delete draft?", "Xoá bản nháp?");
        vi("Cleared all drafts", "Đã xoá toàn bộ bản nháp");
        vi("Discard unsaved changes?", "Bỏ thay đổi chưa lưu?");
        vi("● LIVE", "● TRỰC TIẾP");
        vi("Custom captions are OFF", "Chú thích tuỳ chỉnh đang TẮT");
        vi("Enable", "Bật");
        vi("Clear all cards", "Xoá toàn bộ thẻ");
        vi("Caption emoji (optional, leave blank for none)", "Emoji chú thích (tuỳ chọn, để trống nếu không)");
        vi("Caption text", "Văn bản chú thích");
        vi("No emoji (text only)", "Không emoji (chỉ văn bản)");
        vi("Customize gradient colors", "Tuỳ chỉnh màu gradient");
        vi("Customize", "Tuỳ chỉnh");
        vi("Flip top and bottom gradient stops", "Đảo điểm dừng gradient trên và dưới");
        vi("TEXT COLOR", "MÀU VĂN BẢN");
        vi("Custom text color", "Màu văn bản tuỳ chỉnh");
        vi("Custom", "Tuỳ chỉnh");
        vi("+ Add card", "+ Thêm thẻ");
        vi("Remove mid", "Bỏ giữa");
        vi("Save changes", "Lưu thay đổi");
        vi("Maximum 16 custom caption cards", "Tối đa 16 thẻ chú thích tuỳ chỉnh");
        vi("Preloaded via patch option (read-only, merged after studio cards up to 16 total).", "Nạp sẵn qua tuỳ chọn bản vá (chỉ đọc, gộp sau thẻ xưởng tối đa 16).");
        vi("No custom cards yet. Design one above and tap + Add card.", "Chưa có thẻ tuỳ chỉnh. Thiết kế ở trên và chạm + Thêm thẻ.");
        vi("Invalid avatar URL", "URL ảnh đại diện không hợp lệ");
        vi("Profile Picture", "Ảnh đại diện");
        vi("Loading full resolution…", "Đang tải độ phân giải đầy đủ…");
        vi("Profile photo preview", "Xem trước ảnh đại diện");
        vi("Loading profile photo", "Đang tải ảnh đại diện");
        vi("Couldn't load profile picture", "Không thể tải ảnh đại diện");
        vi("Copied avatar URL", "Đã sao chép URL ảnh đại diện");
        vi("Saving…", "Đang lưu…");
        vi("OK", "OK");
        vi("Allow", "Cho phép");
        vi("Deny", "Từ chối");
        vi("Continue", "Tiếp tục");
        vi("Close saved drafts", "Đóng bản nháp đã lưu");
        vi("Moment drafts is currently turned OFF or paused. Enable it in Locket Extra settings to save drafts.", "Bản nháp khoảnh khắc hiện đang TẮT hoặc tạm dừng. Bật trong cài đặt Locket Extra để lưu bản nháp.");
        vi("The floating DRAFT pill is turned OFF. Turn on \"Show floating DRAFT pill\" in Locket Extra settings to save moments after capture.", "Nút DRAFT nổi đang TẮT. Bật \"Hiện nút DRAFT nổi\" trong cài đặt Locket Extra để lưu khoảnh khắc sau khi chụp.");
        vi("Tap DRAFT in the top-start of the post-capture screen after taking a photo or video to save it here.", "Chạm DRAFT ở góc trên bên trái màn hình sau chụp để lưu ảnh hoặc video vào đây.");
        vi("Edit note", "Sửa ghi chú");
        vi("Moment drafts is disabled or paused", "Bản nháp khoảnh khắc đang tắt hoặc tạm dừng");
        vi("Could not update note", "Không thể cập nhật ghi chú");
        vi("video draft", "bản nháp video");
        vi("photo draft", "bản nháp ảnh");
        vi("This permanently deletes this %s%s and its local media file.", "Thao tác này xoá vĩnh viễn %s%s này và tệp media cục bộ.");
        vi("This permanently deletes all 1 saved draft and its local media file.", "Thao tác này xoá vĩnh viễn bản nháp đã lưu này và tệp media cục bộ.");
        vi("This permanently deletes all %d saved drafts and their local media files.", "Thao tác này xoá vĩnh viễn tất cả %d bản nháp đã lưu và tệp media cục bộ.");
        vi("Clear all drafts?", "Xoá tất cả bản nháp?");
        vi("This profile picture is no longer available.", "Ảnh đại diện này không còn khả dụng.");
        vi("Couldn't access this profile picture.", "Không thể truy cập ảnh đại diện này.");
        vi("Image server is temporarily unavailable. Try again.", "Máy chủ ảnh tạm thời không khả dụng. Thử lại sau.");
        vi("Couldn't load profile picture. Try again.", "Không thể tải ảnh đại diện. Thử lại sau.");
        vi("Couldn't load profile picture. Check your connection and try again.", "Không thể tải ảnh đại diện. Kiểm tra kết nối và thử lại.");
        vi("Retry", "Thử lại");
        vi("Copy URL", "Sao chép URL");
        vi("Close avatar preview", "Đóng xem trước ảnh đại diện");
        vi("Unsupported image format.", "Định dạng ảnh không được hỗ trợ.");
        vi("Image is too large to preview on this device.", "Ảnh quá lớn để xem trước trên thiết bị này.");
        vi("Request timed out. Check your connection and try again.", "Yêu cầu quá thời gian. Kiểm tra kết nối và thử lại.");
        vi("Image is too large to download.", "Ảnh quá lớn để tải xuống.");
        vi("Invalid profile picture link.", "Liên kết ảnh đại diện không hợp lệ.");
        vi("Invalid redirect from image server.", "Chuyển hướng không hợp lệ từ máy chủ ảnh.");
        vi("Blocked an untrusted image redirect.", "Đã chặn chuyển hướng ảnh không đáng tin cậy.");
        vi("Too many redirects while loading image.", "Quá nhiều chuyển hướng khi tải ảnh.");
        vi("Saved avatar to Pictures/Locket", "Đã lưu ảnh đại diện vào Pictures/Locket");
        vi("Could not save avatar", "Không thể lưu ảnh đại diện");
        vi("Your current caption edits have not been saved yet.", "Các chỉnh sửa chú thích hiện tại chưa được lưu.");
        vi("Discard", "Bỏ");
        vi("Keep editing", "Tiếp tục sửa");
        vi("Close Custom Captions Studio", "Đóng Xưởng chú thích tùy chỉnh");
        vi("Live", "TRỰC TIẾP");
        vi("Custom captions enabled. Updated live.", "Đã bật chú thích tùy chỉnh. Cập nhật trực tiếp.");
        vi("Custom captions enabled. Restart Locket to apply.", "Đã bật chú thích tùy chỉnh. Khởi động lại Locket để áp dụng.");
        vi("Updated live in the caption picker", "Đã cập nhật trực tiếp trong bộ chọn chú thích");
        vi("Restart Locket to refresh the caption picker", "Khởi động lại Locket để làm mới bộ chọn chú thích");
        vi("Clear all custom captions?", "Xóa tất cả chú thích tùy chỉnh?");
        vi("Remove all %d saved custom caption cards?", "Xóa tất cả %d thẻ chú thích tùy chỉnh đã lưu?");
        vi("Use emoji %s", "Dùng emoji %s");
        vi("Presets", "Mẫu sẵn");
        vi("Gradient preset %s", "Mẫu gradient %s");
        vi("Randomize", "Ngẫu nhiên");
        vi("Top", "Trên");
        vi("Mid", "Giữa");
        vi("Bottom", "Dưới");
        vi("%s gradient color stop", "Điểm dừng màu gradient %s");
        vi("+ 3rd stop", "+ Điểm dừng thứ 3");
        vi("Flip", "Đảo ngược");
        vi("Dark", "Tối");
        vi("Card caption (e.g. Coffee date)…", "Nội dung thẻ (vd. Hẹn cà phê)…");
        vi("%s stop, %s", "Điểm dừng %s, %s");
        vi("Custom text color, %s", "Màu chữ tùy chỉnh, %s");
        vi("SAVED CARDS · %d / %d", "THẺ ĐÃ LƯU · %d / %d");
        vi("Editing #%d · Cancel", "Đang sửa #%d · Hủy");
        vi("Characters '|' and ';' are not allowed in captions.", "Không được dùng ký tự '|' và ';' trong chú thích.");
        vi("Please enter caption text.", "Vui lòng nhập nội dung chú thích.");
        vi("Your custom caption", "Chú thích tùy chỉnh của bạn");
        vi("3-stop vertical", "Dọc 3 điểm dừng");
        vi("2-stop vertical", "Dọc 2 điểm dừng");
        vi("Delete caption card?", "Xóa thẻ chú thích?");
        vi("Remove \"%s\" from your custom captions?", "Xóa \"%s\" khỏi chú thích tùy chỉnh của bạn?");
        vi("Delete", "Xóa");
        vi("Updated live in the caption picker.", "Đã cập nhật trực tiếp trong bộ chọn chú thích.");
        vi("Saved. Restart Locket to refresh the caption picker.", "Đã lưu. Khởi động lại Locket để làm mới bộ chọn chú thích.");
        vi("PATCH PRESETS · %d", "MẪU PATCH · %d");
        vi("Edit caption card %s", "Sửa thẻ chú thích %s");
        vi("Move %s up", "Chuyển %s lên");
        vi("Move %s down", "Chuyển %s xuống");
        vi("Delete %s", "Xóa %s");
        vi("Sunset", "Hoàng hôn");
        vi("Aurora", "Cực quang");
        vi("Sakura", "Hoa anh đào");
        vi("Cyber", "Cyber");
        vi("Royal Gold", "Vàng hoàng gia");
        vi("Ocean", "Đại dương");
        vi("Cotton Candy", "Kẹo bông");
        vi("Neon Lime", "Chanh neon");
        vi("Midnight", "Nửa đêm");
        vi("Espresso", "Espresso");
        vi("Peach Fuzz", "Đào mềm");
        vi("Flame", "Ngọn lửa");
        vi("HEX", "MÃ HEX");
        vi("Hex color code", "Mã màu hex");
        vi("Color swatch %s", "Ô màu %s");
        vi("Saturation %d%%, brightness %d%%, %s", "Độ bão hòa %d%%, độ sáng %d%%, %s");
        vi("Color saturation and brightness", "Độ bão hòa và độ sáng màu");
        vi("Color saturation and brightness, %s", "Độ bão hòa và độ sáng màu, %s");
        vi("Hue %d degrees, %s", "Sắc màu %d độ, %s");
        vi("Hue slider", "Thanh trượt sắc màu");
        vi("Hue slider, %s", "Thanh trượt sắc màu, %s");
        vi("Coral Red", "Đỏ san hô");
        vi("Tangerine Orange", "Cam quýt");
        vi("Amber Gold", "Vàng hổ phách");
        vi("Mint Lime", "Chanh bạc hà");
        vi("Cyan Sky", "Xanh da trời");
        vi("Royal Blue", "Xanh hoàng gia");
        vi("Electric Violet", "Tím điện");
        vi("Hot Pink", "Hồng nóng");
        vi("Pure White", "Trắng tinh");
        vi("Midnight Ink", "Mực nửa đêm");
        vi("Friends", "Bạn bè");
        vi("Not friends", "Không phải bạn bè");
        vi("Incoming request", "Lời mời đến");
        vi("Request sent", "Đã gửi lời mời");
        vi("Blocked", "Đã chặn");
        vi("Your account", "Tài khoản của bạn");
        vi("morphe-app-patches · %s", "morphe-app-patches · %s");
        vi("%s · App v%s", "%s · Ứng dụng v%s");
        vi("Settings", "Cài đặt");
        vi("Enter a valid Locket username.", "Nhập tên người dùng Locket hợp lệ.");
        vi("Too many requests. Please wait a moment and try again.", "Quá nhiều yêu cầu. Vui lòng đợi một chút rồi thử lại.");
        vi("Locket is temporarily unavailable. Please try again later.", "Locket tạm thời không khả dụng. Vui lòng thử lại sau.");
        vi("Couldn't reach locket.cam (invalid redirect).", "Không thể truy cập locket.cam (chuyển hướng không hợp lệ).");
        vi("This celebrity page has no invite link yet.", "Trang người nổi tiếng này chưa có liên kết lời mời.");
        vi("Couldn't reach locket.cam. Check your connection.", "Không thể truy cập locket.cam. Kiểm tra kết nối của bạn.");
        vi("Enter a valid @username or user ID.", "Nhập @tênngườidùng hoặc ID người dùng hợp lệ.");
        vi("Sign in to Locket first, then try again.", "Đăng nhập vào Locket trước rồi thử lại.");
        vi("Couldn't look up this user right now. Please try again.", "Không thể tra cứu người dùng này ngay bây giờ. Vui lòng thử lại.");
        vi("Couldn't reach Locket. Check your connection and try again.", "Không thể kết nối tới Locket. Kiểm tra kết nối và thử lại.");
        vi("Value for %s", "Giá trị cho %s");
        vi("Looking up %s…", "Đang tra cứu %s…");
        vi("No public Locket page for @%s.", "Không có trang Locket công khai cho @%s.");
        vi("UID: %s", "UID: %s");
        vi("Saved", "Đã lưu");
        vi("Just now", "Vừa xong");
    }
}
