// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "mirror-da5b7e": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.extension.locket;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

@SuppressWarnings("unused")
public final class LocketMirror {

    private LocketMirror() {
    }

    public static void applyToConfig(Object configBuilder) {
        if (configBuilder == null
                || !LocketSettings.isMirrorFrontPatchApplied()
                || LocketSettings.isPaused()
                || LocketSettings.isMirrorFrontActive()) {
            return;
        }
        try {
            Class<?> optionsClass = Class.forName("ry7");
            Field optionField = optionsClass.getDeclaredField("H");
            optionField.setAccessible(true);
            Object mirrorOption = optionField.get(null);
            Method setOption = findSetOption(configBuilder.getClass());
            setOption.invoke(configBuilder, mirrorOption, Integer.valueOf(0));
        } catch (Throwable ignored) {

        }
    }

    private static Method findSetOption(Class<?> builderClass) throws Exception {
        try {
            return builderClass.getMethod("n", Class.forName("k31"), Object.class);
        } catch (NoSuchMethodException ignored) {
            for (Class<?> type = builderClass; type != null; type = type.getSuperclass()) {
                try {
                    Method method = type.getDeclaredMethod(
                            "n", Class.forName("k31"), Object.class);
                    method.setAccessible(true);
                    return method;
                } catch (NoSuchMethodException ignored2) {

                }
            }
            throw new NoSuchMethodException("mirror-mode setter n(k31, Object)");
        }
    }
}
