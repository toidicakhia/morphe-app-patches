// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "camera-settings-3d82ca": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.extension.locket.camera;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import me.toidicakhia.extension.locket.LocketSettings;

@SuppressWarnings("unused")
public final class LocketCameraSettings {

    private LocketCameraSettings() {
    }

    public static Object adjust(Object settings) {
        if (settings == null) {
            return null;
        }
        try {
            Class<?> type = settings.getClass();
            List<Field> fields = new ArrayList<>();
            for (Field field : type.getDeclaredFields()) {
                if (!field.isSynthetic() && !java.lang.reflect.Modifier.isStatic(field.getModifiers())) {
                    field.setAccessible(true);
                    fields.add(field);
                }
            }
            fields.sort(Comparator.comparing(Field::getName));
            if (fields.size() != 13) {
                return settings;
            }

            Object[] values = new Object[fields.size()];
            for (int i = 0; i < fields.size(); i++) {
                values[i] = fields.get(i).get(settings);
            }

            boolean changed = false;
            boolean paused = LocketSettings.isPaused();

            if (!paused && LocketSettings.isSilentShutterPatchApplied() && values[10] != null) {
                Object off = enumConstant(values[10], 2);
                if (off != null && off != values[10]) {
                    values[10] = off;
                    changed = true;
                }
            }

            if (!paused
                    && LocketSettings.isFastCameraPatchApplied()
                    && LocketSettings.isFastCamera()
                    && Boolean.TRUE.equals(values[8])) {
                values[8] = Boolean.FALSE;
                changed = true;
            }

            if (!paused
                    && LocketSettings.isPhotoQualityPatchApplied()
                    && LocketSettings.isPhotoQualityOverridden()
                    && values[7] != null) {
                Object speed = enumConstant(values[7], 0);
                if (speed != null && speed != values[7]) {
                    values[7] = speed;
                    changed = true;
                }
            }

            if (!paused && LocketSettings.isPhotoResolutionPatchApplied() && values[6] != null) {
                Object capped = capResolution(values[6]);
                if (capped != null && capped != values[6]) {
                    values[6] = capped;
                    changed = true;
                }
            }

            if (!paused
                    && LocketSettings.isRecordVideoPatchApplied()
                    && LocketSettings.isRecordVideoActive()
                    && values[5] instanceof Integer) {
                int bitrate = LocketSettings.getVideoBitrateKbps() * 1000;
                if (((Integer) values[5]).intValue() != bitrate) {
                    values[5] = Integer.valueOf(bitrate);
                    changed = true;
                }
            }

            if (!changed) {
                return settings;
            }
            me.toidicakhia.extension.locket.debug.LocketLogger.i(
                    "LocketCameraSettings", "Adjusted resolved camera settings");

            Class<?>[] paramTypes = new Class<?>[fields.size()];
            for (int i = 0; i < fields.size(); i++) {
                paramTypes[i] = fields.get(i).getType();
            }
            Constructor<?> constructor = type.getConstructor(paramTypes);
            constructor.setAccessible(true);
            return constructor.newInstance(values);
        } catch (Throwable ignored) {
            return settings;
        }
    }

    private static Object enumConstant(Object current, int ordinal) {
        try {
            Object[] constants = current.getClass().getEnumConstants();
            if (constants == null || ordinal < 0 || ordinal >= constants.length) {
                return null;
            }
            return constants[ordinal];
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Object capResolution(Object resolution) {
        try {
            Class<?> type = resolution.getClass();
            int width = dimension(type, resolution, "a");
            int height = dimension(type, resolution, "b");
            if (width <= 0 || height <= 0 || Math.max(width, height) <= 1920) {
                return resolution;
            }
            Object[] constants = type.getEnumConstants();
            if (constants == null) {
                return resolution;
            }
            for (Object candidate : constants) {
                if (dimension(type, candidate, "a") == 1920
                        && dimension(type, candidate, "b") == 1440) {
                    return candidate;
                }
            }
            return resolution;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static int dimension(Class<?> type, Object instance, String fieldName) throws Exception {
        Field field = type.getDeclaredField(fieldName);
        field.setAccessible(true);
        return ((Number) field.get(instance)).intValue();
    }
}
