/*
 * Copyright (C) 2026 toidicakhia
 * Copyright (C) 2026 RyuuseiAkira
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
package me.toidicakhia.extension.locket.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

class LocketThemeTest {

    @Test
    void paletteTokensMatchLocketDesignSystem() {
        assertEquals(0x99000000, LocketTheme.COLOR_BACKDROP);
        assertEquals(0xFF171717, LocketTheme.COLOR_SHEET_BG);
        assertEquals(0xFF1B1A1D, LocketTheme.COLOR_SUBCARD_BG);
        assertEquals(0xFF242326, LocketTheme.COLOR_CARD_BG);
        assertEquals(0xFFFFB800, LocketTheme.COLOR_GOLD);
        assertEquals(0xFFFFE399, LocketTheme.COLOR_GOLD_LIGHT);
        assertEquals(0x1AFFB800, LocketTheme.COLOR_GOLD_TINT);
        assertEquals(0x4DFFB800, LocketTheme.COLOR_GOLD_STROKE);
        assertEquals(0xFF4ADE80, LocketTheme.COLOR_LIVE_TEXT);
        assertEquals(0x264ADE80, LocketTheme.COLOR_LIVE_BG);
        assertEquals(0xFFFF453A, LocketTheme.COLOR_DANGER);
        assertEquals(0x1AFF453A, LocketTheme.COLOR_DANGER_TINT);
        assertEquals(0xFFFFFFFF, LocketTheme.COLOR_WHITE);
    }

    @Test
    void proximaSoftFontResourceNamesMatchBundledAssets() {
        assertEquals("proxima_soft_bold", LocketTheme.FONT_RES_BOLD);
        assertEquals("proxima_soft_semibold", LocketTheme.FONT_RES_SEMIBOLD);
        assertEquals("proxima_soft_medium", LocketTheme.FONT_RES_MEDIUM);
    }

    @Test
    void toggleModesHaveExpectedBadgeColorsAndRestartFlags() {
        assertEquals("LIVE", LocketSheetComponents.ToggleMode.LIVE.label);
        assertEquals(LocketTheme.COLOR_LIVE_TEXT, LocketSheetComponents.ToggleMode.LIVE.textColor);
        assertFalse(LocketSheetComponents.ToggleMode.LIVE.needsRestart);

        assertEquals("RESTART", LocketSheetComponents.ToggleMode.RESTART.label);
        assertEquals(LocketTheme.COLOR_GOLD, LocketSheetComponents.ToggleMode.RESTART.textColor);
        assertTrue(LocketSheetComponents.ToggleMode.RESTART.needsRestart);

        assertEquals("PATCH-TIME", LocketSheetComponents.ToggleMode.PATCH_TIME.label);
        assertFalse(LocketSheetComponents.ToggleMode.PATCH_TIME.needsRestart);
    }

    @Test
    void numericValidatorEnforcesBoundsAndWholeNumbers() {
        assertNull(LocketOptionPickerDialog.validateNumeric("80", 50, 100));
        assertNull(LocketOptionPickerDialog.validateNumeric("50", 50, 100));
        assertNull(LocketOptionPickerDialog.validateNumeric("100", 50, 100));
        assertNull(LocketOptionPickerDialog.validateNumeric("  -2 ", -2, 2));

        assertNotNull(LocketOptionPickerDialog.validateNumeric(null, 50, 100));
        assertNotNull(LocketOptionPickerDialog.validateNumeric("   ", 50, 100));
        assertNotNull(LocketOptionPickerDialog.validateNumeric("49", 50, 100));
        assertNotNull(LocketOptionPickerDialog.validateNumeric("101", 50, 100));
        assertNotNull(LocketOptionPickerDialog.validateNumeric("80.5", 50, 100));
        assertNotNull(LocketOptionPickerDialog.validateNumeric("abc", 50, 100));
    }

    @Test
    void zoomStopsParserValidatesSortsDeduplicatesAndFormats() {
        assertEquals(
                Arrays.asList(0.5d, 1.0d, 2.0d, 3.0d),
                LocketOptionPickerDialog.parseZoomStops("3x, 0.5×, 1, 2.0, 1.0")
        );
        assertEquals(
                "0.5× · 1× · 3×",
                LocketOptionPickerDialog.formatZoomStopsDisplay("0.5, 1, 3")
        );
        assertEquals(
                "0.5, 1, 2, 3",
                LocketOptionPickerDialog.formatZoomStopsEditable("[0.5x; 1x; 2x; 3x]")
        );
        assertNull(LocketOptionPickerDialog.validateZoomStops("0.5, 1, 2, 3, 5"));

        // Edge cases & rejections
        assertNotNull(LocketOptionPickerDialog.validateZoomStops(""));
        assertNotNull(LocketOptionPickerDialog.validateZoomStops("1"));
        assertNotNull(LocketOptionPickerDialog.validateZoomStops("1, 1.0"));
        assertNotNull(LocketOptionPickerDialog.validateZoomStops("0.4, 1, 2"));
        assertNotNull(LocketOptionPickerDialog.validateZoomStops("0.5, 1, 10.5"));
        assertNotNull(LocketOptionPickerDialog.validateZoomStops("0.5, 1, 2, 3, 4, 5, 6, 7, 8"));
        assertNotNull(LocketOptionPickerDialog.validateZoomStops("0.5, foo, 2"));
        assertThrows(
                IllegalArgumentException.class,
                () -> LocketOptionPickerDialog.parseZoomStops("invalid")
        );
    }

    @Test
    void emojiParserHandlesGraphemeClustersAndCounts() {
        assertEquals(20, LocketOptionPickerDialog.MAX_EMOJIS);

        List<String> parsed = LocketOptionPickerDialog.parseEmojis("❤️ 🔥 😂 😭 💀", 1, 20);
        assertEquals(5, parsed.size());
        assertEquals("❤️", parsed.get(0));
        assertEquals("💀", parsed.get(4));

        // Up to 20 quick-reaction emojis are allowed (matching LocketSettings.setCustomQuickReactions)
        String twentyEmojis = "😀 😁 😂 🤣 😃 😄 😅 😆 😉 😊 😋 😎 😍 😘 🥰 😗 😙 😚 🙂 🤗";
        String twentyOneTokens = "a b c d e f g h i j k l m n o p q r s t u";
        assertEquals(20, LocketOptionPickerDialog.parseEmojis(twentyEmojis, 1, 20).size());
        assertNull(LocketOptionPickerDialog.validateEmojis(twentyEmojis, 1, 20));
        assertNotNull(LocketOptionPickerDialog.validateEmojis(twentyOneTokens, 1, 20));

        // Unspaced & ZWJ sequences stay intact
        List<String> zwj = LocketOptionPickerDialog.parseEmojis("👨‍👩‍👧‍👦 👍🏽 ✨", 1, 5);
        assertEquals(3, zwj.size());
        assertEquals("👨‍👩‍👧‍👦", zwj.get(0));
        assertEquals("👍🏽", zwj.get(1));

        assertEquals("❤️ 🔥", LocketOptionPickerDialog.formatEmojisDisplay("❤️|🔥", 1, 20));
        assertNull(LocketOptionPickerDialog.validateEmojis("❤️", 1, 1));

        assertNotNull(LocketOptionPickerDialog.validateEmojis("", 1, 20));
        assertNotNull(LocketOptionPickerDialog.validateEmojis("❤️ 🔥", 1, 1));
        assertNotNull(LocketOptionPickerDialog.validateEmojis("1 2 3 4 5 6 7 8 9 0", 1, 9));
    }

    @Test
    void folderPathValidatorNormalizesPicturesDcimMoviesAndRejectsTraversal() {
        assertEquals("Pictures/image", LocketOptionPickerDialog.normalizeFolderPath("Pictures/image/"));
        assertEquals("Pictures/image", LocketOptionPickerDialog.normalizeFolderPath("Pictures/image"));
        assertEquals("DCIM/Locket", LocketOptionPickerDialog.normalizeFolderPath("dcim\\Locket"));
        assertEquals("Movies/Locket", LocketOptionPickerDialog.normalizeFolderPath("Movies/Locket"));
        assertEquals("Movies/Clips", LocketOptionPickerDialog.normalizeFolderPath("movies\\Clips/"));
        assertEquals("Pictures/Locket/VIP", LocketOptionPickerDialog.normalizeFolderPath("Locket/VIP"));
        assertEquals("Pictures/Locket", LocketOptionPickerDialog.normalizeFolderPath("Pictures"));
        assertEquals("Pictures/Locket", LocketOptionPickerDialog.normalizeFolderPath("pictures/"));
        assertEquals("DCIM/Locket", LocketOptionPickerDialog.normalizeFolderPath("DCIM"));
        assertEquals("Movies/Locket", LocketOptionPickerDialog.normalizeFolderPath("Movies"));
        assertNull(LocketOptionPickerDialog.validateFolderPath("Pictures/image"));
        assertNull(LocketOptionPickerDialog.validateFolderPath("DCIM/Locket"));
        assertNull(LocketOptionPickerDialog.validateFolderPath("Movies/Locket"));
        assertNull(LocketOptionPickerDialog.validateFolderPath("image"));
        assertNull(LocketOptionPickerDialog.validateFolderPath("Pictures/a/b/c/d"));

        assertNotNull(LocketOptionPickerDialog.validateFolderPath(null));
        assertNotNull(LocketOptionPickerDialog.validateFolderPath("   "));
        assertNotNull(LocketOptionPickerDialog.validateFolderPath("../etc/passwd"));
        assertNotNull(LocketOptionPickerDialog.validateFolderPath("Pictures/../Download"));
        assertNotNull(LocketOptionPickerDialog.validateFolderPath("Pictures/a..b"));
        assertNotNull(LocketOptionPickerDialog.validateFolderPath("Pictures/bad*name"));
        assertNotNull(LocketOptionPickerDialog.validateFolderPath("/"));
        assertNotNull(LocketOptionPickerDialog.validateFolderPath("Pictures/a/b/c/d/e"));
        assertNotNull(LocketOptionPickerDialog.validateFolderPath("a/b/c/d/e"));
    }

    @Test
    void uiComponentsUseDynamicPackageNameWeakRefsAndDisableHapticsSetting() throws Exception {
        String themeSrc = readSource("LocketTheme.java");
        assertTrue(themeSrc.contains("context.getPackageName()"),
                "LocketTheme must resolve resources via context.getPackageName()");
        assertFalse(themeSrc.contains("\"com.locket.Locket\""),
                "LocketTheme must never hardcode com.locket.Locket");

        String baseSrc = readSource("LocketBaseSheetDialog.java");
        assertTrue(baseSrc.contains("WeakReference<Activity>"),
                "LocketBaseSheetDialog must guard Activity with WeakReference");
        assertTrue(baseSrc.contains("isFinishing()") && baseSrc.contains("isDestroyed()"),
                "LocketBaseSheetDialog must guard against finishing/destroyed host activities");
        assertTrue(baseSrc.contains("private boolean dismissed;")
                        && baseSrc.contains("private boolean isDismissing;"),
                "LocketBaseSheetDialog must guard against duplicate dismiss and touch races");

        String toggleSrc = readSource("LocketToggleView.java");
        assertTrue(toggleSrc.contains("LocketSettings.DISABLE_HAPTICS"),
                "LocketToggleView must check LocketSettings.DISABLE_HAPTICS");

        String componentsSrc = readSource("LocketSheetComponents.java");
        assertTrue(componentsSrc.contains("LocketSettings.DISABLE_HAPTICS"),
                "LocketSheetComponents must check LocketSettings.DISABLE_HAPTICS");
        assertFalse(componentsSrc.contains("showChoiceSheet"),
                "Dead showChoiceSheet should be removed from LocketSheetComponents");
        assertFalse(componentsSrc.contains("return 48f;"),
                "LocketModalSheetDialog must use theme.dp(48) rather than raw pixels");
    }

    private static String readSource(String fileName) throws Exception {
        Path path = Paths.get(
                "src/main/java/me/toidicakhia/extension/locket/ui/" + fileName);
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8)
                .replace("\r\n", "\n");
    }
}
