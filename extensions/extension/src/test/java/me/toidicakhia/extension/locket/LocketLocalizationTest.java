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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import me.toidicakhia.extension.locket.settings.LocketPreferences;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LocketLocalizationTest {

    private InMemorySharedPreferences prefs;
    private InMemorySharedPreferences flutterPrefs;

    @BeforeEach
    void setUp() throws Exception {
        prefs = new InMemorySharedPreferences();
        flutterPrefs = new InMemorySharedPreferences();
        setStaticField("appContext", null);
        setStaticField("cachedPreferences", prefs);
        LocketSettings.setFlutterPrefsForTest(flutterPrefs);
        LocketStrings.resetForTest();
    }

    @AfterEach
    void tearDown() throws Exception {
        LocketSettings.resetFlutterPrefsForTest();
        LocketStrings.resetForTest();
        setStaticField("appContext", null);
        setStaticField("cachedPreferences", null);
    }

    @Test
    void explicitLanguageWinsOverFlutterPref() {
        prefs.edit().putString(LocketSettings.DISPLAY_LANGUAGE.key(), "vi").commit();
        flutterPrefs.edit().putString("flutter.APP_LANGUAGE_CODE", "en-US").commit();
        assertEquals("vi", LocketSettings.resolveEffectiveLanguage());

        prefs.edit().putString(LocketSettings.DISPLAY_LANGUAGE.key(), "en").commit();
        flutterPrefs.edit().putString("flutter.APP_LANGUAGE_CODE", "vi-VN").commit();
        assertEquals("en", LocketSettings.resolveEffectiveLanguage());
    }

    @Test
    void autoFollowsHostFlutterLanguageOrFallsBackToEnglish() {
        prefs.edit().putString(LocketSettings.DISPLAY_LANGUAGE.key(), "auto").commit();

        flutterPrefs.edit().putString("flutter.APP_LANGUAGE_CODE", "vi").commit();
        assertEquals("vi", LocketSettings.resolveEffectiveLanguage());

        flutterPrefs.edit().putString("flutter.APP_LANGUAGE_CODE", "vi_VN").commit();
        assertEquals("vi", LocketSettings.resolveEffectiveLanguage());

        flutterPrefs.edit().putString("flutter.APP_LANGUAGE_CODE", "en-GB").commit();
        assertEquals("en", LocketSettings.resolveEffectiveLanguage());

        flutterPrefs.edit().remove("flutter.APP_LANGUAGE_CODE").commit();
        assertEquals("en", LocketSettings.resolveEffectiveLanguage());

        LocketSettings.resetFlutterPrefsForTest();
        assertEquals("en", LocketSettings.resolveEffectiveLanguage());
    }

    @Test
    void vietnameseTranslatesDictionaryAndFormats() {
        LocketStrings.setLanguage(LocketStrings.LANG_VI);
        assertTrue(LocketStrings.isVietnamese());
        assertEquals("Tiếng Việt", LocketStrings.languageLabel("vi"));
        assertEquals("English", LocketStrings.languageLabel("en"));
        assertEquals("Tự động", LocketStrings.languageLabel("auto"));
        assertEquals("Tất cả", LocketStrings.t("All"));
        assertEquals("Chính", LocketStrings.t("Master"));
        assertEquals("Tải thêm (3 còn lại)", LocketStrings.t("Load more (%d remaining)", 3));
        assertEquals("Phải từ 5 đến 10.", LocketStrings.t("Must be between 5 and 10."));
        assertEquals("Chính · Công cụ", LocketStrings.t("Master · Tools"));
        assertEquals("Đang bật · Đang hiện 3 ngày", LocketStrings.t("Active · Showing 3 days"));
        assertEquals("Bật · Chọn thành phố hoặc nhập toạ độ",
                LocketStrings.t("On · Pick a city or enter coordinates"));
        assertEquals("Tắt · Đồng hồ thiết bị thật", LocketStrings.t("Off · Real device clock"));
        assertEquals("Không có trang công khai cho @foo.", LocketStrings.t("No public page for @foo."));
        assertEquals("Không tìm thấy người dùng Locket cho @bar.",
                LocketStrings.t("No Locket user found for @bar."));
        assertEquals("Đang tra cứu @foo…", LocketStrings.t("Looking up %s…", "@foo"));
        assertEquals("Giá trị cho key", LocketStrings.t("Value for %s", "key"));
        assertEquals("Không có trang công khai cho @baz.",
                LocketStrings.t("No public page for @baz."));
        assertEquals("Không có trong từ điển", LocketStrings.t("Không có trong từ điển"));
        assertEquals("", LocketStrings.t(""));
        assertEquals(null, LocketStrings.t((String) null));
    }

    @Test
    void englishModeLeavesTextUnchanged() {
        LocketStrings.setLanguage(LocketStrings.LANG_EN);
        assertFalse(LocketStrings.isVietnamese());
        assertEquals("All", LocketStrings.t("All"));
        assertEquals("Load more (3 remaining)", LocketStrings.t("Load more (%d remaining)", 3));
        assertEquals("Must be between 5 and 10.", LocketStrings.t("Must be between 5 and 10."));
        assertEquals("Master · Tools", LocketStrings.t("Master · Tools"));
    }

    @Test
    void coreSettingsStringsHaveVietnameseEntries() {
        String[] keys = {
            "Locket Extra", "Search patches & options...", "Settings", "Display language",
            "Pause Locket Extra", "Viewfinder icons", "Quick-action pill",
            "Restart Locket", "Reset settings", "Clean now",
            "Bookmarks Vault", "Saved Drafts", "Custom Captions Studio", "Profile Picture",
            "Location Spoofer", "Streak Spoofer", "Time Spoofer", "VIP Friends Auto-Save"
        };
        for (String key : keys) {
            assertTrue(LocketStrings.hasTranslationForTest(key), "Missing translation key: " + key);
        }
        assertTrue(LocketStrings.dictionarySizeForTest() > 800);
        LocketStrings.setLanguage(LocketStrings.LANG_VI);
        assertNotEquals("All", LocketStrings.t("All"));
        String[] settingsKeys = {"Display language", "Settings", "Search patches & options..."};
        LocketStrings.setLanguage(LocketStrings.LANG_VI);
        for (String key : settingsKeys) {
            assertNotEquals(key, LocketStrings.t(key), "Expected Vietnamese for: " + key);
        }
    }

    @Test
    void displayLanguageChoicesAndLiveRebuildAreWired() throws Exception {
        assertEquals("auto", LocketSettings.DISPLAY_LANGUAGE.defaultValue());
        assertEquals(3, LocketSettings.DISPLAY_LANGUAGE.choices().size());
        assertTrue(LocketSettings.DISPLAY_LANGUAGE.choices().contains("auto"));
        assertTrue(LocketSettings.DISPLAY_LANGUAGE.choices().contains("vi"));
        assertTrue(LocketSettings.DISPLAY_LANGUAGE.choices().contains("en"));

        String dialogSrc = Files.readString(
                Path.of("src/main/java/me/toidicakhia/extension/locket/extra/LocketExtraDialog.java"));
        int masterStart = dialogSrc.indexOf("private void buildMasterAndPillSection(");
        int toolsStart = dialogSrc.indexOf("private void buildToolsSection(", masterStart);
        assertTrue(masterStart >= 0 && toolsStart > masterStart);
        assertTrue(dialogSrc.substring(masterStart, toolsStart).contains("addDisplayLanguageRow(host, card);"));
        int helperStart = dialogSrc.indexOf("private void addDisplayLanguageRow(");
        int pickerStart = dialogSrc.indexOf("private void showDisplayLanguagePicker(", helperStart);
        int applyStart = dialogSrc.indexOf("private void applyDisplayLanguage(", pickerStart);
        assertTrue(helperStart > toolsStart && pickerStart > helperStart && applyStart > pickerStart);
        String applyBody = dialogSrc.substring(applyStart, dialogSrc.indexOf("private void showLogLevelPicker(", applyStart));
        assertTrue(applyBody.contains("LocketSettings.DISPLAY_LANGUAGE.set(host, value);"));
        assertTrue(applyBody.contains("LocketStrings.setLanguage(LocketSettings.resolveEffectiveLanguage());"));
        assertTrue(applyBody.contains("buildUi(host);"));
    }

    private static void setStaticField(String name, Object value) throws Exception {
        Field field = LocketPreferences.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(null, value);
    }
}
