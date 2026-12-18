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
// Handles cached custom & brand fonts for Locket with exact weight preservation on API 28+.

package me.toidicakhia.extension.locket;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Build;

import java.lang.reflect.Field;
import java.util.concurrent.ConcurrentHashMap;

@SuppressWarnings("unused")
public final class LocketFonts {

    public static final int WEIGHT_REGULAR = 400;
    public static final int WEIGHT_MEDIUM = 500;
    public static final int WEIGHT_SEMIBOLD = 600;
    public static final int WEIGHT_BOLD = 700;

    private static final ConcurrentHashMap<String, Typeface> TYPEFACE_CACHE =
            new ConcurrentHashMap<>();

    private static volatile boolean assetFontsLoaded;
    private static volatile Typeface cachedProximaRegular;
    private static volatile Typeface cachedProximaMedium;

    private LocketFonts() {
    }

    public static Typeface overrideForResource(Object resourceFont) {
        if (resourceFont == null || !LocketSettings.isCustomFontActive()) {
            return null;
        }
        int weight = extractResourceWeight(resourceFont);
        return overrideForWeight(weight);
    }

    public static Typeface overrideForWeight(int weight) {
        if (!LocketSettings.isCustomFontActive()) {
            return null;
        }
        String family = LocketSettings.getCustomFont();
        if (family == null || family.isEmpty()) {
            return null;
        }
        int clamped = clampWeight(weight);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return getOrCreateWeighted(family, clamped);
        }
        int style = clamped >= WEIGHT_SEMIBOLD ? Typeface.BOLD : Typeface.NORMAL;
        return override(style);
    }

    public static Typeface override(int style) {
        if (!LocketSettings.isCustomFontActive()) {
            return null;
        }
        String family = LocketSettings.getCustomFont();
        if (family == null || family.isEmpty()) {
            return null;
        }
        String key = "s:" + family + ":" + style;
        Typeface cached = TYPEFACE_CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        try {
            Typeface created = Typeface.create(family, style);
            if (created != null) {
                Typeface existing = TYPEFACE_CACHE.putIfAbsent(key, created);
                return existing != null ? existing : created;
            }
            return null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    /** Cached ProximaSoft (or user custom font override) at Regular (400). */
    public static Typeface brandRegular(Context context) {
        Typeface override = overrideForWeight(WEIGHT_REGULAR);
        if (override != null) {
            return override;
        }
        ensureAssetFontsLoaded(context);
        if (cachedProximaRegular != null) {
            return cachedProximaRegular;
        }
        return getCachedSystemFont("sans-serif", Typeface.NORMAL, WEIGHT_REGULAR);
    }

    /** Cached ProximaSoft Medium (or user custom font override) at Medium (500). */
    public static Typeface brandMedium(Context context) {
        Typeface override = overrideForWeight(WEIGHT_MEDIUM);
        if (override != null) {
            return override;
        }
        ensureAssetFontsLoaded(context);
        if (cachedProximaMedium != null) {
            return cachedProximaMedium;
        }
        if (cachedProximaRegular != null) {
            return deriveBrandWeight("proxima_reg", cachedProximaRegular, WEIGHT_MEDIUM);
        }
        return getCachedSystemFont("sans-serif-medium", Typeface.NORMAL, WEIGHT_MEDIUM);
    }

    /** Cached ProximaSoft SemiBold (or user custom font override) at SemiBold (600). */
    public static Typeface brandSemiBold(Context context) {
        Typeface override = overrideForWeight(WEIGHT_SEMIBOLD);
        if (override != null) {
            return override;
        }
        ensureAssetFontsLoaded(context);
        Typeface base = cachedProximaMedium != null ? cachedProximaMedium : cachedProximaRegular;
        if (base != null) {
            return deriveBrandWeight("proxima_med", base, WEIGHT_SEMIBOLD);
        }
        return getCachedSystemFont("sans-serif-medium", Typeface.BOLD, WEIGHT_SEMIBOLD);
    }

    /** Cached ProximaSoft Bold (or user custom font override) at Bold (700). */
    public static Typeface brandBold(Context context) {
        Typeface override = overrideForWeight(WEIGHT_BOLD);
        if (override != null) {
            return override;
        }
        ensureAssetFontsLoaded(context);
        Typeface base = cachedProximaMedium != null ? cachedProximaMedium : cachedProximaRegular;
        if (base != null) {
            return deriveBrandWeight("proxima_med", base, WEIGHT_BOLD);
        }
        return getCachedSystemFont("sans-serif-medium", Typeface.BOLD, WEIGHT_BOLD);
    }

    static int clampWeight(int weight) {
        if (weight <= 0) {
            return WEIGHT_REGULAR;
        }
        return Math.max(100, Math.min(1000, weight));
    }

    static int extractResourceWeight(Object resourceFont) {
        if (resourceFont == null) {
            return WEIGHT_REGULAR;
        }
        try {
            Field weightField = resourceFont.getClass().getDeclaredField("b");
            weightField.setAccessible(true);
            Object weight = weightField.get(resourceFont);
            if (weight == null) {
                return WEIGHT_REGULAR;
            }
            Field valueField = weight.getClass().getDeclaredField("a");
            valueField.setAccessible(true);
            Object value = valueField.get(weight);
            if (value instanceof Number) {
                return clampWeight(((Number) value).intValue());
            }
        } catch (Throwable ignored) {
        }
        return WEIGHT_REGULAR;
    }

    private static Typeface getOrCreateWeighted(String family, int weight) {
        String key = "w:" + family + ":" + weight;
        Typeface cached = TYPEFACE_CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        try {
            Typeface base = getBaseFamily(family);
            if (base == null) {
                return null;
            }
            Typeface created = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                    ? Typeface.create(base, weight, false)
                    : Typeface.create(base, weight >= WEIGHT_SEMIBOLD ? Typeface.BOLD : Typeface.NORMAL);
            if (created != null) {
                Typeface existing = TYPEFACE_CACHE.putIfAbsent(key, created);
                return existing != null ? existing : created;
            }
            return null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static Typeface getBaseFamily(String family) {
        String baseKey = "base:" + family;
        Typeface base = TYPEFACE_CACHE.get(baseKey);
        if (base != null) {
            return base;
        }
        Typeface created = Typeface.create(family, Typeface.NORMAL);
        if (created != null) {
            Typeface existing = TYPEFACE_CACHE.putIfAbsent(baseKey, created);
            return existing != null ? existing : created;
        }
        return null;
    }

    private static Typeface deriveBrandWeight(String prefix, Typeface base, int weight) {
        String key = prefix + ":" + weight;
        Typeface cached = TYPEFACE_CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        try {
            Typeface created = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                    ? Typeface.create(base, weight, false)
                    : Typeface.create(base, weight >= WEIGHT_SEMIBOLD ? Typeface.BOLD : Typeface.NORMAL);
            if (created != null) {
                Typeface existing = TYPEFACE_CACHE.putIfAbsent(key, created);
                return existing != null ? existing : created;
            }
        } catch (RuntimeException ignored) {
        }
        return base;
    }

    private static Typeface getCachedSystemFont(String family, int fallbackStyle, int weight) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Typeface weighted = getOrCreateWeighted(family, weight);
            if (weighted != null) {
                return weighted;
            }
        }
        String key = "sys:" + family + ":" + fallbackStyle;
        Typeface cached = TYPEFACE_CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        try {
            Typeface created = Typeface.create(family, fallbackStyle);
            if (created != null) {
                Typeface existing = TYPEFACE_CACHE.putIfAbsent(key, created);
                return existing != null ? existing : created;
            }
        } catch (RuntimeException ignored) {
        }
        return fallbackStyle == Typeface.BOLD ? Typeface.DEFAULT_BOLD : Typeface.SANS_SERIF;
    }

    private static void ensureAssetFontsLoaded(Context context) {
        if (assetFontsLoaded || context == null) {
            return;
        }
        synchronized (LocketFonts.class) {
            if (assetFontsLoaded) {
                return;
            }
            try {
                cachedProximaRegular = Typeface.createFromAsset(
                        context.getAssets(), "fonts/ProximaSoft.otf");
            } catch (RuntimeException ignored) {
            }
            try {
                cachedProximaMedium = Typeface.createFromAsset(
                        context.getAssets(), "fonts/ProximaSoftMedium.otf");
            } catch (RuntimeException ignored) {
            }
            assetFontsLoaded = true;
        }
    }

    static void clearCacheForTest() {
        TYPEFACE_CACHE.clear();
        assetFontsLoaded = false;
        cachedProximaRegular = null;
        cachedProximaMedium = null;
    }
}
