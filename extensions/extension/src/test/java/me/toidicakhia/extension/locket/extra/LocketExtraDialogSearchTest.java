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
package me.toidicakhia.extension.locket.extra;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.junit.jupiter.api.Test;

class LocketExtraDialogSearchTest {

    @Test
    void normalizeForSearchStripsDiacriticsSymbolsAndCollapsesWhitespace() {
        assertEquals("", LocketExtraDialog.normalizeForSearch(null));
        assertEquals("", LocketExtraDialog.normalizeForSearch("   "));
        assertEquals("0.5x 1x - 3x", LocketExtraDialog.normalizeForSearch("  0.5×   1× – 3×  "));
        assertEquals("cafe resume", LocketExtraDialog.normalizeForSearch("Café   Résumé"));
        assertEquals("dong do", LocketExtraDialog.normalizeForSearch("Đồng Đỏ"));
        assertEquals("a - b", LocketExtraDialog.normalizeForSearch("a — b"));
    }

    @Test
    void multiTokenMatchingMatchesAcrossPrimaryAndSubOptionKeywords() {
        String vipPrimary = LocketExtraDialog.normalizeForSearch(
                "VIP Auto-Save Automatically saves incoming photos and videos from starred VIP friends");
        String vipSub = LocketExtraDialog.normalizeForSearch(
                "Save folder Pictures/image Per-person subfolder Lmao DCIM/Locket");

        String[] vipTokens = LocketExtraDialog.tokenizeQuery(
                LocketExtraDialog.normalizeForSearch("vip folder"));
        assertArrayEquals(new String[]{"vip", "folder"}, vipTokens);
        assertTrue(LocketExtraDialog.matchesAllTokens(vipPrimary, vipSub, vipTokens));
        assertTrue(LocketExtraDialog.matchesAnyToken(vipSub, vipTokens));

        String[] missTokens = LocketExtraDialog.tokenizeQuery(
                LocketExtraDialog.normalizeForSearch("vip biometric"));
        assertFalse(LocketExtraDialog.matchesAllTokens(vipPrimary, vipSub, missTokens));

        String zoomPrimary = LocketExtraDialog.normalizeForSearch(
                "Zoom tap stops Custom zoom cycle on viewfinder");
        String zoomSub = LocketExtraDialog.normalizeForSearch("0.5× · 1× · 2× · 3× ultrawide");
        String[] zoomTokens = LocketExtraDialog.tokenizeQuery(
                LocketExtraDialog.normalizeForSearch("0.5 zoom"));
        assertTrue(LocketExtraDialog.matchesAllTokens(zoomPrimary, zoomSub, zoomTokens));
        assertTrue(LocketExtraDialog.matchesAnyToken(zoomSub, zoomTokens));
    }

    @Test
    void filterCategoriesCoverAllEightOldPatchesTabs() {
        LocketExtraDialog.FilterCategory[] categories = LocketExtraDialog.FilterCategory.values();
        assertEquals(8, categories.length);
        assertEquals("All", categories[0].label);
        assertEquals("Tools", categories[1].label);
        assertEquals("Appearance", categories[2].label);
        assertEquals("Captions", categories[3].label);
        assertEquals("Camera", categories[4].label);
        assertEquals("Privacy", categories[5].label);
        assertEquals("System", categories[6].label);
        assertEquals("Modified", categories[7].label);
    }

    @Test
    void formatVipFolderPreviewShowsPerPersonOrSharedVipPath() {
        assertEquals("Pictures/image/<Friend>",
                LocketExtraDialog.formatVipFolderPreview("Pictures/image", true));
        assertEquals("DCIM/Locket/<Friend>",
                LocketExtraDialog.formatVipFolderPreview("DCIM/Locket", true));
        assertEquals("Movies/Locket/<Friend>",
                LocketExtraDialog.formatVipFolderPreview("Movies", true));
        assertEquals("Pictures/image/VIP",
                LocketExtraDialog.formatVipFolderPreview("Pictures/image", false));
        assertEquals("Pictures/Locket/<Friend>",
                LocketExtraDialog.formatVipFolderPreview("", true));
    }

    @Test
    void normalizeZoomTapStopsForStorageClearsDefaultCycle() {
        assertEquals("", LocketExtraDialog.normalizeZoomTapStopsForStorage(null));
        assertEquals("", LocketExtraDialog.normalizeZoomTapStopsForStorage("   "));
        assertEquals("", LocketExtraDialog.normalizeZoomTapStopsForStorage("0.5, 1, 2, 3, 5"));
        assertEquals("", LocketExtraDialog.normalizeZoomTapStopsForStorage("5, 3, 2, 1, 0.5"));
        assertEquals("", LocketExtraDialog.normalizeZoomTapStopsForStorage("0.5x 1.0 2 3 5"));
        assertEquals("0.5, 1, 3", LocketExtraDialog.normalizeZoomTapStopsForStorage("0.5, 1, 3"));
        assertEquals("1, 2, 3", LocketExtraDialog.normalizeZoomTapStopsForStorage("1, 2, 3"));
    }

    @Test
    void dialogAndThemeIntegrationInvariantsHold() throws Exception {
        String dialogSrc = readSource(
                "src/main/java/me/toidicakhia/extension/locket/extra/LocketExtraDialog.java");
        assertTrue(dialogSrc.contains("extends LocketBaseSheetDialog"),
                "LocketExtraDialog must extend LocketBaseSheetDialog");
        assertTrue(dialogSrc.contains("public LocketExtraDialog(Activity activity)"),
                "LocketExtraDialog must preserve public LocketExtraDialog(Activity) constructor");
        assertTrue(dialogSrc.contains("static void styleDialog(Activity activity, Dialog dialog)"),
                "LocketExtraDialog must preserve styleDialog(Activity, Dialog) compatibility helper");
        assertFalse(dialogSrc.contains("AlertDialog"),
                "LocketExtraDialog should use dark bottom-sheet modals instead of stock AlertDialog");

        String themeSrc = readSource(
                "src/main/java/me/toidicakhia/extension/locket/ui/LocketTheme.java");
        assertTrue(themeSrc.contains("LocketFonts.resolveUiTypeface"),
                "LocketTheme must delegate typography to LocketFonts.resolveUiTypeface");
    }

    private static String readSource(String relPath) throws Exception {
        Path path = Paths.get(relPath);
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8)
                .replace("\r\n", "\n");
    }
}
