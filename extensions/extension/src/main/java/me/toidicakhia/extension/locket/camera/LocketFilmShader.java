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
// Pure pixel, color-matrix, tone-curve, warp, sharpen, halation, and lofi math
// Runs the capture grade of LocketFilmProcessor on the live camera view.

package me.toidicakhia.extension.locket.camera;

import android.annotation.TargetApi;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.RenderEffect;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.view.View;
import java.util.Locale;
import me.toidicakhia.extension.locket.camera.LocketFilmStyle.Preset;

/**
 * Live twin of {@link LocketFilmProcessor}: the same passes in the same order, written as one AGSL
 * shader per preset with the recipe baked in as constants. Any change to the capture math has to be
 * made here too. Distances that the capture counts in pixels (grain, sharpening, dither, blur) are
 * scaled from the size a photo is graded at to the size of the view. Running a shader on the stock
 * preview TextureView is based on Dino's private locketwidget research.
 *
 * <p>Only dust is left out: its specks land somewhere else in every photo, so none can be predicted.
 */
final class LocketFilmShader {

    /** Blur source spacing, from the capture's sixth-size copy. */
    private static final int BLUR_STEP = 6;
    private static final int MOSAIC_TAPS = 5;
    /** {@code leakDustInPlace} seeds each photo with 0.4..1.0 of the leak; this is the middle. */
    private static final double TYPICAL_LEAK = 0.7;

    private LocketFilmShader() {}

    /** Full capture grade. {@code lut} is required for imported tables and ignored otherwise. */
    @TargetApi(33)
    static void apply(View target, Preset preset, LocketCubeLut lut, int width, int height) {
        RuntimeShader shader = new RuntimeShader(source(preset, lut));
        shader.setFloatUniform("uSize", width, height);
        shader.setFloatUniform("uScale", LocketReviewFilter.MAX_EDGE / (float) Math.max(width, height));
        if (usesGrain(preset)) {
            BitmapShader noise = new BitmapShader(
                    LocketFilmProcessor.noiseTile(), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
            shader.setInputBuffer("uNoise", noise);
        }
        if (lut != null) {
            int[] size = lut.textureSize();
            Bitmap table = Bitmap.createBitmap(lut.texturePixels(), size[0], size[1], Bitmap.Config.ARGB_8888);
            BitmapShader entries = new BitmapShader(table, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            entries.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);
            shader.setInputBuffer("uLut", entries);
        }
        target.setRenderEffect(RenderEffect.createRuntimeShaderEffect(shader, "uInput"));
    }

    /** Closest single color matrix, for Android 12 where custom shaders are unavailable. */
    @TargetApi(31)
    static void applyMatrix(View target, Preset preset, LocketCubeLut lut) {
        target.setRenderEffect(RenderEffect.createColorFilterEffect(
                new ColorMatrixColorFilter(LocketFilmProcessor.fitColorMatrix(preset, lut))));
    }

    @TargetApi(31)
    static void clear(View target) {
        target.setRenderEffect(null);
    }

    private static boolean usesGrain(Preset preset) {
        return preset.grain > 0 && !"lofi".equals(preset.id) && !hasPalette(preset);
    }

    private static boolean blurs(Preset preset) {
        return preset.halation > 0 || preset.bloom > 0 || preset.centerBlur > 0 || preset.cornerBlur > 0;
    }

    private static boolean hasPalette(Preset preset) {
        return preset.pixelPalette != null && preset.pixelPalette.length > 0;
    }

    /** AGSL program for one preset. Mirrors the branches of {@link LocketFilmProcessor#applyPreset}. */
    static String source(Preset preset, LocketCubeLut lut) {
        StringBuilder out = new StringBuilder(4096);
        out.append("uniform shader uInput;\nuniform vec2 uSize;\nuniform float uScale;\n");
        out.append("vec3 src(vec2 p) { return uInput.eval(clamp(p, vec2(0.5), uSize - vec2(0.5))).rgb; }\n");
        if (lut != null) {
            out.append("uniform shader uLut;\n").append(lutFunction(lut));
            out.append("vec3 look(vec2 p) { return lut(src(p)); }\n");
        } else if ("lofi".equals(preset.id)) {
            out.append(lofi(preset));
        } else if (hasPalette(preset)) {
            out.append(mosaic(preset, "src")).append(palette(preset.pixelPalette));
            out.append("vec3 look(vec2 p) { return palette(tile(p)); }\n");
        } else {
            film(out, preset);
        }
        out.append("vec4 main(vec2 p) {\n  float a = uInput.eval(p).a;\n")
                .append("  return vec4(clamp(look(p), 0.0, 1.0) * a, a);\n}\n");
        return out.toString();
    }

    private static void film(StringBuilder out, Preset preset) {
        boolean warped = preset.fisheyeK != 0 || preset.barrel != 0 || preset.ca > 0.001;
        out.append(warped ? lens(preset) : "vec3 lens(vec2 p) { return src(p); }\n");
        out.append(grade(preset)).append(vignette(preset));
        if (usesGrain(preset)) {
            out.append("uniform shader uNoise;\n").append(grain(preset));
        }
        if (preset.pixelTiles > 0) {
            out.append(mosaic(preset, "lens"));
        }
        if (blurs(preset)) {
            out.append("vec3 blurTap(vec2 p) { return clamp(vignette(grade(lens(p)), p), 0.0, 1.0); }\n");
        }
        out.append("vec3 look(vec2 p) {\n");
        out.append("  vec3 c = vignette(grade(").append(preset.pixelTiles > 0 ? "tile(p)" : "lens(p)").append("), p);\n");
        if (preset.sharpAmount > 0) {
            // Four bilinear taps reproduce the 3x3 gaussian that the capture subtracts.
            double weight = Math.exp(-0.5 / (preset.sharpRadius * preset.sharpRadius));
            String tap = f(2 * weight / (1 + 2 * weight)) + " / uScale";
            out.append("  float o = ").append(tap).append(";\n")
                    .append("  vec3 soft = 0.25 * (lens(p + vec2(o, o)) + lens(p + vec2(-o, o))")
                    .append(" + lens(p + vec2(o, -o)) + lens(p - vec2(o, o)));\n")
                    .append("  c += ").append(f(preset.sharpAmount)).append(" * (c - vignette(grade(soft), p));\n");
        }
        if (usesGrain(preset)) {
            out.append("  c = grain(c, p);\n");
        }
        out.append("  c = clamp(c, 0.0, 1.0);\n");
        if (blurs(preset)) {
            out.append(blurMix(preset));
        }
        if (preset.leak > 0) {
            out.append("  float edge = max(0.0, 1.0 - dot(p / uSize, vec2(0.7, 0.5)));\n")
                    .append("  c += ").append(f(preset.leak * TYPICAL_LEAK)).append(" * edge * edge * ")
                    .append(vec3(90 / 255.0, 38 / 255.0, 8 / 255.0)).append(";\n");
        }
        out.append("  return c;\n}\n");
    }

    private static String lens(Preset preset) {
        double k = Math.max(preset.fisheyeK, -0.45);
        String scale = preset.fisheyeK != 0
                ? "(1.0 + " + f(k) + " * r2) / " + f(1 + 2 * k)
                : "1.0 + " + f(preset.barrel) + " * r2";
        return "vec3 lens(vec2 p) {\n"
                + "  vec2 d = p - 0.5 * uSize;\n"
                + "  vec2 q = d / min(uSize.x, uSize.y);\n"
                + "  float r2 = 4.0 * dot(q, q);\n"
                + "  vec2 at = 0.5 * uSize + d * (" + scale + ");\n"
                + "  vec2 shift = " + f(preset.ca) + " * d;\n"
                + "  return vec3(src(at + shift).r, src(at).g, src(at - shift).b);\n"
                + "}\n";
    }

    /** {@link LocketFilmProcessor#gradePixelInto}, in 0..1. The result may leave that range. */
    private static String grade(Preset preset) {
        double exposure = Math.pow(2.0, preset.exposureEv + preset.postExposure);
        StringBuilder out = new StringBuilder();
        if (preset.tones != null && preset.tonePositions != null) {
            out.append(tone(preset.tones, preset.tonePositions));
        }
        out.append("vec3 grade(vec3 c) {\n  c *= ").append(vec3((1 + 0.14 * preset.warmth) * exposure,
                (1 + 0.02 * preset.warmth) * exposure, (1 - 0.16 * preset.warmth) * exposure)).append(";\n");
        if (preset.colorMode == 3) {
            out.append("  vec3 o = vec3(dot(c, vec3(0.25, 0.65, 0.10)));\n");
        } else {
            out.append("  float y = dot(c, vec3(0.2126, 0.7152, 0.0722));\n")
                    .append("  vec3 s = mix(vec3(y), c, ").append(f(preset.saturation)).append(");\n")
                    .append("  float low = 1.0 - smoothstep(0.10, 0.55, y);\n")
                    .append("  float high = smoothstep(0.45, 0.90, y);\n")
                    .append("  float mid = 4.0 * y * (1.0 - y);\n")
                    .append("  float mask = smoothstep(0.0, 0.08, y) * (1.0 - smoothstep(0.9, 1.0, y));\n")
                    .append("  float redDom = max(0.0, s.r - max(s.g, s.b));\n")
                    .append("  float greenDom = max(0.0, s.g - max(s.r, s.b));\n")
                    .append("  float blueDom = max(0.0, s.b - max(s.r, s.g));\n")
                    .append(mode(preset));
        }
        out.append("  o = (o - 128.0 / 255.0) * ").append(f(preset.contrast)).append(" + ")
                .append(f((128 + preset.brightness + preset.fade * 42) / 255)).append(";\n")
                .append("  o = min(o, vec3(").append(f(preset.clip)).append(")) + 0.3 * max(o - ")
                .append(f(preset.clip)).append(", 0.0);\n");
        if (preset.tones != null && preset.tonePositions != null) {
            out.append("  o = vec3(tone(o.r), tone(o.g), tone(o.b));\n");
        }
        return out.append("  return o;\n}\n").toString();
    }

    private static String mode(Preset preset) {
        switch (preset.colorMode) {
            case 2:
                return "  float cyan = max(0.0, min(s.g, s.b) - s.r);\n"
                        + "  float magenta = max(0.0, min(s.r, s.b) - s.g);\n"
                        + "  vec3 o = s + vec3(0.02 * redDom - 0.05 * magenta, -0.04 * cyan, 0.10 * (magenta + cyan));\n";
            case 4:
                return "  s += low * mask * vec3(-0.0105, 0.0, -0.007);\n"
                        + "  float warm = smoothstep(0.02, 0.15, s.r - s.b) * (1.0 - smoothstep(0.12, 0.35, s.r - s.g))"
                        + " * smoothstep(0.3, 0.7, y);\n"
                        + "  vec3 o = s + mask * warm * vec3(0.018, -0.006, 0.01);\n";
            case 5:
                return "  vec3 o = s + mask * ((low + 0.5 * mid) * vec3(0.035, 0.012, -0.028)"
                        + " + high * vec3(0.016, -0.012, -0.018)) + low * blueDom * vec3(0.20, -0.08, 0.02);\n";
            case 6:
                return "  vec3 o = s + mask * low * vec3(-0.0035, 0.0, -0.0075) + blueDom * vec3(-0.02, 0.10, 0.0);\n";
            case 7:
                return "  s += low * vec3(-0.04, 0.02, 0.06) + high * vec3(0.06, -0.01, 0.02);\n"
                        + (preset.warmth < 0
                                ? "  vec3 o = mix(s, 0.5 + (s - 0.5) * 0.85 + low * vec3(-0.04, 0.015, 0.05), "
                                        + f(-preset.warmth) + ");\n"
                                : "  vec3 o = s + mid * " + f(preset.warmth) + " * vec3(0.06, 0.02, -0.06);\n");
            case 8:
                return "  vec3 o = s * (1.0 - 0.3 * blueDom) + mid * vec3(0.02, -0.02, 0.02);\n";
            case 10:
                return "  vec3 o = mix(vec3(y), s + mask * vec3(-0.025, 0.0, 0.03), 1.0 - 0.15 * low);\n";
            case 11:
                return "  vec3 o = s * vec3(1.02, 1.0, 0.98) + blueDom * vec3(-0.02, 0.02, 0.01)"
                        + " + redDom * vec3(0.01, 0.005, -0.01) + greenDom * vec3(0.02, -0.015, -0.01)"
                        + " + low * mask * vec3(0.01, 0.0, -0.01);\n"
                        + "  o *= mix(vec3(1.0), vec3(1.0, 0.99, 0.965), high);\n";
            case 12:
                return "  vec3 o = (s - 0.5) * 1.06 + 0.5 + blueDom * vec3(-0.01, 0.0, 0.02);\n";
            default:
                return "  vec3 o = s;\n";
        }
    }

    private static String tone(double[] tones, double[] positions) {
        StringBuilder out = new StringBuilder("float tone(float v) {\n  if (v <= ")
                .append(f(positions[0])).append(") return ").append(f(tones[0])).append(";\n");
        for (int i = 1; i < positions.length; i++) {
            out.append("  if (v <= ").append(f(positions[i])).append(") return mix(").append(f(tones[i - 1]))
                    .append(", ").append(f(tones[i])).append(", (v - ").append(f(positions[i - 1])).append(") / ")
                    .append(f(positions[i] - positions[i - 1])).append(");\n");
        }
        return out.append("  return ").append(f(tones[tones.length - 1])).append(";\n}\n").toString();
    }

    private static String vignette(Preset preset) {
        if (preset.vignette <= 0) {
            return "vec3 vignette(vec3 c, vec2 p) { return c; }\n";
        }
        String center = preset.colorMode == 7 ? "vec2(0.47, 0.53)" : "vec2(0.5)";
        return "vec3 vignette(vec3 c, vec2 p) {\n"
                + "  float r = length(p - " + center + " * uSize) / min(uSize.x, uSize.y);\n"
                + "  return c * (1.0 - " + f(preset.vignette) + " * smoothstep(0.20, 0.72, r));\n"
                + "}\n";
    }

    private static String grain(Preset preset) {
        String weight;
        if (preset.colorMode == 1 || preset.colorMode == 2) {
            weight = "0.25 + 0.75 * smoothstep(0.55, 1.0, y)";
        } else if (preset.colorMode == 3 || preset.colorMode == 5 || preset.colorMode == 6) {
            weight = "0.35 + 2.6 * y * (1.0 - y)";
        } else {
            weight = "1.0 - 0.6 * y";
        }
        // Sharpening runs after the grain in the capture and makes it coarser by this much.
        double gain = 1 + (preset.sharpAmount > 0 ? 0.8 * preset.sharpAmount : 0);
        return "vec3 grain(vec3 c, vec2 p) {\n"
                + "  float y = dot(clamp(c, 0.0, 1.0), vec3(0.2126, 0.7152, 0.0722));\n"
                + "  float n = uNoise.eval(floor(floor(p * uScale) / " + f(Math.max(1, preset.grainSize))
                + ") + 0.5).r * 2.0 - 1.0;\n"
                + "  return c + n * " + f(preset.grain * gain / 255) + " * (" + weight + ");\n"
                + "}\n";
    }

    /** The capture blurs by shrinking to a sixth and back, which is four taps on a six pixel grid. */
    private static String blurMix(Preset preset) {
        return "  float unit = " + f(BLUR_STEP) + " / uScale;\n"
                + "  vec2 cell = p / unit - 0.5;\n"
                + "  vec2 i = (floor(cell) + 0.5) * unit;\n"
                + "  vec2 t = fract(cell);\n"
                + "  vec2 j = i + unit;\n"
                + "  vec3 b = mix(mix(blurTap(i), blurTap(vec2(j.x, i.y)), t.x),"
                + " mix(blurTap(vec2(i.x, j.y)), blurTap(j), t.x), t.y);\n"
                + "  float y = dot(c, vec3(0.2126, 0.7152, 0.0722));\n"
                + "  float r = min(2.0 * length(p - 0.5 * uSize) / min(uSize.x, uSize.y), 1.0);\n"
                + "  float hal = " + f(preset.halation) + " * smoothstep(0.70, 1.0, y);\n"
                + "  float w = min(1.0, hal + " + f(preset.bloom) + " * smoothstep(" + f(preset.bloomThreshold)
                + ", 1.0, y) + mix(" + f(preset.centerBlur) + ", " + f(preset.cornerBlur) + ", r));\n"
                + "  b = clamp(b * (1.0 + min(1.0, hal * 2.0) * vec3(0.5, -0.1, -0.15)), 0.0, 1.0);\n"
                + "  c = mix(c, b, w);\n";
    }

    /** {@link LocketFilmProcessor#mosaicPixels} with the tile average taken from a grid of taps. */
    private static String mosaic(Preset preset, String source) {
        return "vec3 tile(vec2 p) {\n"
                + "  float side = max(1.0 / uScale, min(uSize.x, uSize.y) / " + f(preset.pixelTiles) + ");\n"
                + "  vec2 corner = floor(p / side) * side;\n"
                + "  vec3 sum = vec3(0.0);\n"
                + "  for (int y = 0; y < " + MOSAIC_TAPS + "; y++) {\n"
                + "    for (int x = 0; x < " + MOSAIC_TAPS + "; x++) {\n"
                + "      sum += " + source + "(corner + (vec2(float(x), float(y)) + 0.5) * side / " + f(MOSAIC_TAPS) + ");\n"
                + "    }\n"
                + "  }\n"
                + "  return sum / " + f(MOSAIC_TAPS * MOSAIC_TAPS) + ";\n"
                + "}\n";
    }

    private static String palette(int[] colors) {
        StringBuilder out = new StringBuilder("vec3 palette(vec3 c) {\n  float best = 100.0;\n  vec3 o = c;\n  vec3 d;\n  float n;\n");
        for (int rgb : colors) {
            String color = vec3(((rgb >> 16) & 0xFF) / 255.0, ((rgb >> 8) & 0xFF) / 255.0, (rgb & 0xFF) / 255.0);
            out.append("  d = c - ").append(color).append("; n = dot(d * d, vec3(2.0, 4.0, 3.0));")
                    .append(" if (n < best) { best = n; o = ").append(color).append("; }\n");
        }
        return out.append("  return o;\n}\n").toString();
    }

    private static String lofi(Preset preset) {
        double steps = Math.max(1, preset.posterizeSteps);
        return "float bayer2(vec2 a) { a = floor(a); return fract(a.x / 2.0 + a.y * a.y * 0.75); }\n"
                + "vec3 look(vec2 p) {\n"
                + "  vec2 at = floor(p * uScale);\n"
                + "  vec2 m = mod(at, 4.0);\n"
                + "  float threshold = bayer2(0.5 * m) * 0.25 + bayer2(m) + 0.03125;\n"
                + "  p = (at + 0.5) / uScale;\n"
                + "  float e = 1.0 / uScale;\n"
                + "  vec3 near = src(p + vec2(e, 0.0)) + src(p - vec2(e, 0.0)) + src(p + vec2(0.0, e)) + src(p - vec2(0.0, e));\n"
                + "  vec3 c = src(p);\n"
                + "  c += 0.35 * (c - 0.25 * near);\n"
                + "  c = clamp((c - 0.5) * " + f(preset.contrast) + " + " + f(0.5 + preset.brightness / 255)
                + ", 0.0, 1.0);\n"
                + "  c = floor(c * " + f(steps) + " + threshold) / " + f(steps) + ";\n"
                + "  return 0.06 + 0.9 * clamp(c, 0.0, 1.0);\n"
                + "}\n";
    }

    private static String lutFunction(LocketCubeLut lut) {
        float[] low = lut.domainMin();
        float[] scale = lut.domainScale();
        String size = f(lut.size());
        String position = "  c = clamp((c - " + vec3(low[0], low[1], low[2]) + ") * " + vec3(scale[0], scale[1], scale[2])
                + ", 0.0, " + f(lut.size() - 1) + ");\n";
        if (!lut.isCube()) {
            return "vec3 lut(vec3 c) {\n  c = c * 255.0 + 0.5;\n"
                    + "  return vec3(uLut.eval(vec2(c.r, 0.5)).r, uLut.eval(vec2(c.g, 0.5)).g, uLut.eval(vec2(c.b, 0.5)).b);\n}\n";
        }
        // The GPU interpolates red and green within a slice; blue runs across two slices.
        return "vec3 slice(vec2 at, float z) {\n"
                + "  return uLut.eval(vec2(mod(z, " + f(lut.textureColumns()) + "), floor(z / " + f(lut.textureColumns())
                + ")) * " + size + " + at + 0.5).rgb;\n}\n"
                + "vec3 lut(vec3 c) {\n" + position
                + "  float z = min(floor(c.b), " + f(lut.size() - 2) + ");\n"
                + "  return mix(slice(c.rg, z), slice(c.rg, z + 1.0), c.b - z);\n}\n";
    }

    private static String vec3(double r, double g, double b) {
        return "vec3(" + f(r) + ", " + f(g) + ", " + f(b) + ")";
    }

    private static String f(double value) {
        return String.format(Locale.US, "%.7f", value);
    }
}
