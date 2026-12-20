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

import org.junit.jupiter.api.Test;

import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShopeeFarmPolicyTest {
    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private static long vnMillis(int year, int month, int day, int hour, int minute, int second) {
        return ZonedDateTime.of(year, month, day, hour, minute, second, 0, VN_ZONE)
                .toInstant()
                .toEpochMilli();
    }

    @Test
    void dailyPolicyUsesVietnamTimezone() {
        assertEquals("Asia/Ho_Chi_Minh", ShopeeFarmDailyPolicy.ZONE.getID());

        // 2026-12-19 17:00:00 UTC is 2026-12-20 00:00:00 in Asia/Ho_Chi_Minh (UTC+7).
        long vnMidnight = vnMillis(2026, 12, 20, 0, 0, 0);
        assertEquals("2026-12-20", ShopeeFarmDailyPolicy.day(vnMidnight));

        long beforeDue = vnMillis(2026, 12, 20, 8, 59, 59);
        long atDue = vnMillis(2026, 12, 20, 9, 0, 0);
        long nextDay = vnMillis(2026, 12, 21, 9, 0, 0);

        assertFalse(ShopeeFarmDailyPolicy.due(beforeDue, null));
        assertTrue(ShopeeFarmDailyPolicy.due(atDue, null));
        assertFalse(ShopeeFarmDailyPolicy.due(atDue, "2026-12-20"));
        assertTrue(ShopeeFarmDailyPolicy.due(nextDay, "2026-12-20"));
    }

    @Test
    void dailyPolicySupportsCustomTimeAndNextComputation() {
        long beforeCustom = vnMillis(2026, 12, 20, 15, 29, 59);
        long atCustom = vnMillis(2026, 12, 20, 15, 30, 0);
        long afterCustom = vnMillis(2026, 12, 20, 15, 30, 1);

        assertFalse(ShopeeFarmDailyPolicy.due(beforeCustom, "2026-12-19", 15, 30));
        assertTrue(ShopeeFarmDailyPolicy.due(atCustom, "2026-12-19", 15, 30));
        assertFalse(ShopeeFarmDailyPolicy.due(afterCustom, "2026-12-20", 15, 30));

        long beforeDefault = vnMillis(2026, 12, 20, 8, 59, 59);
        long atDefault = vnMillis(2026, 12, 20, 9, 0, 0);
        long afterDefault = vnMillis(2026, 12, 20, 9, 0, 1);

        assertEquals(vnMillis(2026, 12, 20, 9, 0, 0), ShopeeFarmDailyPolicy.next(beforeDefault));
        assertEquals(vnMillis(2026, 12, 21, 9, 0, 0), ShopeeFarmDailyPolicy.next(atDefault));
        assertEquals(vnMillis(2026, 12, 21, 9, 0, 0), ShopeeFarmDailyPolicy.next(afterDefault));

        assertEquals(vnMillis(2026, 12, 20, 15, 30, 0), ShopeeFarmDailyPolicy.next(beforeCustom, 15, 30));
        assertEquals(vnMillis(2026, 12, 21, 15, 30, 0), ShopeeFarmDailyPolicy.next(atCustom, 15, 30));
        assertEquals(vnMillis(2026, 12, 21, 15, 30, 0), ShopeeFarmDailyPolicy.next(afterCustom, 15, 30));
    }

    @Test
    void dailyPolicyRejectsInvalidTimes() {
        long now = vnMillis(2026, 12, 20, 10, 0, 0);

        assertFalse(ShopeeFarmDailyPolicy.due(now, null, 24, 0));
        assertFalse(ShopeeFarmDailyPolicy.due(now, null, 9, 60));
        assertFalse(ShopeeFarmDailyPolicy.due(now, null, -1, 0));
        assertFalse(ShopeeFarmDailyPolicy.due(now, null, 9, -1));

        assertThrows(IllegalArgumentException.class, () -> ShopeeFarmDailyPolicy.next(now, 24, 0));
        assertThrows(IllegalArgumentException.class, () -> ShopeeFarmDailyPolicy.next(now, 9, 60));
        assertThrows(IllegalArgumentException.class, () -> ShopeeFarmDailyPolicy.next(now, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> ShopeeFarmDailyPolicy.next(now, 9, -1));
    }

    @Test
    void needsAttentionDetectsEnglishAndVietnameseMarkersOnly() {
        String[] attentionPages = {
                "Verification",
                "Please slide to complete the puzzle",
                "ENTER OTP",
                "Log in to Shopee",
                "Access restricted due to unusual activity",
                "Đăng nhập bằng mã OTP",
                "Nhập vào mã xác minh",
                "Mã xác thực (OTP)",
                "Vui lòng nhập mã để tiếp tục",
                "Phát hiện hoạt động bất thường",
                "Shopee Captcha",
                "Trượt để xác minh"
        };
        for (String page : attentionPages) {
            assertTrue(ShopeeFarmPolicy.needsAttention(page), "Expected attention for: " + page);
        }

        assertFalse(ShopeeFarmPolicy.needsAttention(null));
        assertFalse(ShopeeFarmPolicy.needsAttention(""));
        assertFalse(ShopeeFarmPolicy.needsAttention("Shopee Xu\nNông Trại Shopee\n5 Xu"));
        assertFalse(ShopeeFarmPolicy.needsAttention("Harvest Now\n5 Coins"));
    }

    @Test
    void captchaActivityClassMatchesCaptchaActivities() {
        assertTrue(ShopeeFarmPolicy.isCaptchaActivityClass(
                "com.shopee.app.biz.user.ui.auth2.captcha.WebCaptchaPopupActivity"));
        assertTrue(ShopeeFarmPolicy.isCaptchaActivityClass("com.example.CAPTCHAOverlay"));
        assertFalse(ShopeeFarmPolicy.isCaptchaActivityClass("com.shopee.app.ui.webview.WebPageActivity"));
        assertFalse(ShopeeFarmPolicy.isCaptchaActivityClass(""));
        assertFalse(ShopeeFarmPolicy.isCaptchaActivityClass(null));
    }

    @Test
    void allowedFarmUrlAcceptsOnlyCanonicalShopeeVnFarmUrls() {
        assertTrue(ShopeeFarmPolicy.isAllowedFarmUrl("https://games.shopee.vn/farm/"));
        assertTrue(ShopeeFarmPolicy.isAllowedFarmUrl("https://games.shopee.vn/farm"));
        assertTrue(ShopeeFarmPolicy.isAllowedFarmUrl("https://games.shopee.vn/farm/?foo=bar"));
        assertTrue(ShopeeFarmPolicy.isAllowedFarmUrl("HTTPS://GAMES.SHOPEE.VN/farm/"));
        assertTrue(ShopeeFarmPolicy.isAllowedFarmUrl("https://games.shopee.vn:443/farm/"));

        assertFalse(ShopeeFarmPolicy.isAllowedFarmUrl(null));
        assertFalse(ShopeeFarmPolicy.isAllowedFarmUrl(""));
        assertFalse(ShopeeFarmPolicy.isAllowedFarmUrl("http://games.shopee.vn/farm/"));
        assertFalse(ShopeeFarmPolicy.isAllowedFarmUrl("https://games.shopee.com.my/farm/"));
        assertFalse(ShopeeFarmPolicy.isAllowedFarmUrl("https://games.shopee.vn.evil.com/farm/"));
        assertFalse(ShopeeFarmPolicy.isAllowedFarmUrl("https://games.shopee.vn/other/"));
        assertFalse(ShopeeFarmPolicy.isAllowedFarmUrl("https://games.shopee.vn/farm/extra"));
        assertFalse(ShopeeFarmPolicy.isAllowedFarmUrl("https://user@games.shopee.vn/farm/"));
        assertFalse(ShopeeFarmPolicy.isAllowedFarmUrl("https://games.shopee.vn:8443/farm/"));
    }

    @Test
    void isCoinsPageMatchesVnAndEnCoinsHomeScreens() {
        assertTrue(ShopeeFarmPolicy.isCoinsPage("Shopee Xu\nĐiểm danh nhận xu\nNông Trại Shopee"));
        assertTrue(ShopeeFarmPolicy.isCoinsPage("Shopee Xu\nNông Trại Shopee\n5 Xu"));
        assertTrue(ShopeeFarmPolicy.isCoinsPage("Shopee Coins\nDaily Check-in\nShopee Farm"));
        assertTrue(ShopeeFarmPolicy.isCoinsPage("Shopee Coins\nMy Coins\nEarn Rewards"));

        assertFalse(ShopeeFarmPolicy.isCoinsPage(null));
        assertFalse(ShopeeFarmPolicy.isCoinsPage(""));
        assertFalse(ShopeeFarmPolicy.isCoinsPage("Trang chủ\nFlash Sale\nShopeePay"));
        assertFalse(ShopeeFarmPolicy.isCoinsPage("Giỏ hàng\nDùng Shopee Xu"));
        assertFalse(ShopeeFarmPolicy.isCoinsPage("Cart\nApply Shopee Coins"));
    }

    @Test
    void isFarmTileTextMatchesShopeeFarmAndRejectsFarma() {
        assertTrue(ShopeeFarmPolicy.isFarmTileText("Nông Trại Shopee"));
        assertTrue(ShopeeFarmPolicy.isFarmTileText("Shopee Nông Trại"));
        assertTrue(ShopeeFarmPolicy.isFarmTileText("Shopee Farm"));
        assertTrue(ShopeeFarmPolicy.isFarmTileText("Plant & Win 500 Shopee Coins"));
        assertTrue(ShopeeFarmPolicy.isFarmTileText("Trồng cây nhận xu"));

        assertFalse(ShopeeFarmPolicy.isFarmTileText("Shopee Farma Vouchers"));
        assertFalse(ShopeeFarmPolicy.isFarmTileText("ShopeePay"));
        assertFalse(ShopeeFarmPolicy.isFarmTileText(""));
        assertFalse(ShopeeFarmPolicy.isFarmTileText(null));
    }

    @Test
    void isMainProcessNameAcceptsOnlyExactShopeeVnProcess() {
        assertTrue(ShopeeFarmFeatures.isMainProcessName("com.shopee.vn", "com.shopee.vn"));
        assertFalse(ShopeeFarmFeatures.isMainProcessName("com.shopee.vn:phoenix", "com.shopee.vn"));
        assertFalse(ShopeeFarmFeatures.isMainProcessName("com.shopee.vn:CoreService", "com.shopee.vn"));
        assertFalse(ShopeeFarmFeatures.isMainProcessName("com.shopee.my", "com.shopee.my"));
        assertFalse(ShopeeFarmFeatures.isMainProcessName("com.shopee.my", "com.shopee.vn"));
        assertFalse(ShopeeFarmFeatures.isMainProcessName(null, "com.shopee.vn"));
        assertFalse(ShopeeFarmFeatures.isMainProcessName("com.shopee.vn", null));
        assertFalse(ShopeeFarmFeatures.isMainProcessName("", "com.shopee.vn"));
    }
}
