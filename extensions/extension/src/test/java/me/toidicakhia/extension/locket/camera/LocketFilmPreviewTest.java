package me.toidicakhia.extension.locket.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.StringReader;
import org.junit.jupiter.api.Test;

final class LocketFilmPreviewTest {

    private static final int[][] COLORS = {
        {128, 128, 128}, {60, 60, 60}, {200, 200, 200}, {225, 180, 160}, {120, 80, 60}, {130, 170, 215}, {90, 120, 70},
    };

    /** The live shader has no branch for these, so a preset using one would preview wrongly. */
    @Test
    void everyPresetOnlyUsesWhatTheLiveShaderDraws() {
        for (LocketFilmStyle.Preset preset : LocketFilmStyle.presets()) {
            assertEquals(0, preset.darkGrain, preset.id);
            assertEquals(0, preset.grainChroma, preset.id);
            assertTrue(preset.posterizeSteps == 0 || "lofi".equals(preset.id), preset.id);
            assertTrue(preset.sharpAmount == 0 || Math.round(preset.sharpRadius) == 1, preset.id);
            assertTrue(preset.pixelTiles == 0 || preset.grain == 0, preset.id);
        }
    }

    @Test
    void shaderCarriesEachPresetsOwnPasses() {
        for (LocketFilmStyle.Preset preset : LocketFilmStyle.presets()) {
            String source = LocketFilmShader.source(preset, null);
            assertEquals(count(source, '{'), count(source, '}'), preset.id);
            assertEquals(count(source, '('), count(source, ')'), preset.id);
            assertFalse(source.contains("NaN") || source.contains("Infinity"), preset.id);
        }
        assertTrue(shader("super_8").contains("uNoise") && shader("super_8").contains("edge"));
        assertTrue(shader("kx_cinestill800t").contains("blurTap"));
        assertTrue(shader("pixel_game_boy").contains("palette"));
        assertFalse(shader("mono").contains("uNoise"));
    }

    private static String shader(String id) {
        return LocketFilmShader.source(LocketFilmStyle.presetFor(id), null);
    }

    private static long count(String text, char wanted) {
        return text.chars().filter(c -> c == wanted).count();
    }

    @Test
    void fittedMatrixStaysCloseToTheCaptureGrade() {
        for (String id : new String[] {"leica_m6", "super_8", "vhs", "kx_portra400", "kx_classic_chrome", "noir", "mono"}) {
            LocketFilmStyle.Preset preset = LocketFilmStyle.presetFor(id);
            float[] m = LocketFilmStyle.fitColorMatrix(preset, null);
            double total = 0;
            for (int[] in : COLORS) {
                double[] want = LocketFilmStyle.gradePixel(preset, in[0], in[1], in[2]);
                for (int c = 0; c < 3; c++) {
                    double got = m[c * 5] * in[0] + m[c * 5 + 1] * in[1] + m[c * 5 + 2] * in[2] + m[c * 5 + 4];
                    total += Math.abs(clamp(got) - clamp(want[c]));
                }
            }
            double mean = total / (COLORS.length * 3);
            assertTrue(mean < 8, id + " is off by " + mean);
        }
    }

    @Test
    void grayPresetsPreviewWithoutColor() {
        float[] m = LocketFilmStyle.fitColorMatrix(LocketFilmStyle.presetFor("mono"), null);
        for (int i = 0; i < 5; i++) {
            assertEquals(m[i], m[5 + i], 0.001f);
            assertEquals(m[i], m[10 + i], 0.001f);
        }
        assertEquals(1f, m[18]);
    }

    private static double clamp(double value) {
        return Math.max(0, Math.min(255, value));
    }

    @Test
    void lutTextureKeepsEveryTableEntry() throws IOException {
        StringBuilder text = new StringBuilder("LUT_3D_SIZE 3\n");
        for (int b = 0; b < 3; b++) {
            for (int g = 0; g < 3; g++) {
                for (int r = 0; r < 3; r++) {
                    text.append(r / 2f).append(' ').append(g / 2f).append(' ').append(b / 2f).append('\n');
                }
            }
        }
        LocketCubeLut lut = LocketCubeLut.parse(new StringReader(text.toString()));
        int[] size = lut.textureSize();
        int[] pixels = lut.texturePixels();
        int[] level = {0, 128, 255};
        for (int b = 0; b < 3; b++) {
            for (int g = 0; g < 3; g++) {
                for (int r = 0; r < 3; r++) {
                    int x = b % lut.textureColumns() * 3 + r;
                    int y = b / lut.textureColumns() * 3 + g;
                    assertEquals(0xFF000000 | (level[r] << 16) | (level[g] << 8) | level[b], pixels[y * size[0] + x]);
                }
            }
        }
    }
}
