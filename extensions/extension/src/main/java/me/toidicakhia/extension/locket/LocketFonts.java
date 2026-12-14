// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "fonts-a7ddf0": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.extension.locket;

import android.graphics.Typeface;

@SuppressWarnings("unused")
public final class LocketFonts {

    private LocketFonts() {
    }

    public static Typeface overrideForResource(Object resourceFont) {
        if (resourceFont == null || !LocketSettings.isCustomFontActive()) {
            return null;
        }
        int style = Typeface.NORMAL;
        try {
            java.lang.reflect.Field weightField = resourceFont.getClass().getDeclaredField("b");
            weightField.setAccessible(true);
            Object weight = weightField.get(resourceFont);
            java.lang.reflect.Field valueField = weight.getClass().getDeclaredField("a");
            valueField.setAccessible(true);
            Object value = valueField.get(weight);
            if (value instanceof Number && ((Number) value).intValue() >= 600) {
                style = Typeface.BOLD;
            }
        } catch (Throwable ignored) {

        }
        try {
            return Typeface.create(LocketSettings.getCustomFont(), style);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    public static Typeface override(int style) {
        if (!LocketSettings.isCustomFontActive()) {
            return null;
        }
        try {
            return Typeface.create(LocketSettings.getCustomFont(), style);
        } catch (RuntimeException ignored) {
            return null;
        }
    }
}
