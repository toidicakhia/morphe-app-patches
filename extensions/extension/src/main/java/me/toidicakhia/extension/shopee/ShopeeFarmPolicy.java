/*
 * Copyright (C) 2026 Nityanantan (https://github.com/nityanantan23/nity-mods)
 * Copyright (C) 2026 toidicakhia
 * Modified 2026-12-20 by toidicakhia (https://github.com/toidicakhia/morphe-app-patches): adapted for Shopee VN (com.shopee.vn), Farm-only scope, Vietnam time (Asia/Ho_Chi_Minh).
 * SPDX-License-Identifier: AGPL-3.0-or-later
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published
 * by the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package me.toidicakhia.extension.shopee;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Pattern;

/** Bilingual EN/VI policy checks, strict Farm URL allowlist, and screen matchers for Shopee VN. */
public final class ShopeeFarmPolicy {
    public static final String PACKAGE_NAME = "com.shopee.vn";
    public static final String COINS_URL = "https://shopee.vn/shopee-coins/";
    public static final String FARM_HOST = "games.shopee.vn";

    private static final String[] ATTENTION_MARKERS = {
            // English markers
            "log in to shopee",
            "login to claim",
            "enter otp",
            "captcha",
            "verify your identity",
            "verification",
            "slide to verify",
            "slide to complete the puzzle",
            "unusual activity",
            // Vietnamese markers
            "đăng nhập",
            "nhập vào mã xác minh",
            "mã xác thực (otp)",
            "mã otp",
            "vui lòng nhập mã để tiếp tục",
            "phát hiện hoạt động bất thường",
            "xác minh danh tính",
            "trượt để xác minh",
            "trượt để hoàn thành",
            "xác nhận bảo mật"
    };

    private static final String[] VN_COINS_CONTEXT_MARKERS = {
            "điểm danh",
            "nông trại",
            "trò chơi",
            "săn xu",
            "kiếm xu",
            "lịch sử xu",
            "xu của tôi",
            "nhiệm vụ",
            "đổi xu",
            "mỗi ngày"
    };

    private static final String[] EN_COINS_CONTEXT_MARKERS = {
            "shopee farm",
            "my coins",
            "earn",
            "rewards",
            "daily",
            "history",
            "plant"
    };

    private static final Pattern ALLOWED_AUTHORITY = Pattern.compile(
            "^games\\.shopee\\.vn(?::443)?$",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern FARM_TILE_PATTERN = Pattern.compile(
            "(?:nông\\s+trại\\s+shopee|shopee\\s+nông\\s+trại|\\bshopee\\s+farm\\b|\\bplant\\s*(?:&|and)\\s*win\\b|trồng\\s+cây\\s+nhận\\s+xu|\\btrồng\\s+cây\\b)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );

    private ShopeeFarmPolicy() {
    }

    public static boolean needsAttention(String page) {
        if (page == null || page.isEmpty()) return false;
        String lower = page.toLowerCase(Locale.ROOT);
        for (String marker : ATTENTION_MARKERS) {
            if (lower.contains(marker)) return true;
        }
        return false;
    }

    public static boolean isCaptchaActivityClass(String className) {
        if (className == null || className.isEmpty()) return false;
        return className.toLowerCase(Locale.ROOT).contains("captcha");
    }

    public static boolean isAllowedFarmUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isEmpty()) return false;
        String trimmed = rawUrl.trim();
        if (trimmed.isEmpty()) return false;
        try {
            URI uri = new URI(trimmed);
            if (!"https".equalsIgnoreCase(uri.getScheme())) return false;
            if (uri.getRawUserInfo() != null) return false;
            String host = uri.getHost();
            if (host == null || !FARM_HOST.equalsIgnoreCase(host)) return false;
            int port = uri.getPort();
            if (port != -1 && port != 443) return false;
            String rawAuthority = uri.getRawAuthority();
            if (rawAuthority == null || !ALLOWED_AUTHORITY.matcher(rawAuthority).matches()) {
                return false;
            }
            String path = uri.getPath();
            String rawPath = uri.getRawPath();
            return isAllowedFarmPath(path) && isAllowedFarmPath(rawPath);
        } catch (Exception ignored) {
            return false;
        }
    }

    public static boolean isCoinsPage(String page) {
        if (page == null || page.isEmpty()) return false;
        String lower = page.toLowerCase(Locale.ROOT);
        if (lower.contains("shopee xu")) {
            for (String marker : VN_COINS_CONTEXT_MARKERS) {
                if (lower.contains(marker)) return true;
            }
        }
        if (lower.contains("shopee coins")) {
            for (String marker : EN_COINS_CONTEXT_MARKERS) {
                if (lower.contains(marker)) return true;
            }
        }
        return false;
    }

    public static boolean isFarmTileText(String text) {
        if (text == null || text.isEmpty()) return false;
        return FARM_TILE_PATTERN.matcher(text).find();
    }

    private static boolean isAllowedFarmPath(String path) {
        return "/farm".equals(path) || "/farm/".equals(path);
    }
}
