package me.toidicakhia.extension.locket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import android.content.SharedPreferences;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LocketNewFeatureSettingsTest {

    private InMemorySharedPreferences prefs;

    @BeforeEach
    void setUp() throws Exception {
        prefs = new InMemorySharedPreferences();
        resetSettingsState(prefs);
    }

    @AfterEach
    void tearDown() throws Exception {
        resetSettingsState(null);
    }

    @Test
    void testCustomWidgetDefaultsAndClamping() {
        assertFalse(LocketSettings.isApplied("customWidget"));
        assertFalse(LocketSettings.isCustomWidgetActive());

        LocketSettings.markCustomWidgetPatchApplied();

        assertTrue(LocketSettings.isApplied("customWidget"));
        assertTrue(LocketSettings.isCustomWidgetActive());
        assertTrue(LocketSettings.WIDGET_HIDE_CAPTIONS.get());
        assertTrue(LocketSettings.WIDGET_HIDE_BADGES.get());
        assertFalse(LocketSettings.WIDGET_HIDE_SENDER_AVATAR.get());
        assertFalse(LocketSettings.WIDGET_HIDE_FRAME.get());
        assertFalse(LocketSettings.WIDGET_PRIVACY_BLUR.get());
        assertEquals(70, LocketSettings.WIDGET_BLUR_STRENGTH.get());

        assertEquals(20, LocketSettings.clampWidgetBlurStrength(5));
        assertEquals(100, LocketSettings.clampWidgetBlurStrength(200));
        assertEquals(65, LocketSettings.clampWidgetBlurStrength(65));

        prefs.edit().putInt(LocketSettings.WIDGET_BLUR_STRENGTH.key(), 5).apply();
        assertEquals(20, LocketSettings.WIDGET_BLUR_STRENGTH.get());
        prefs.edit().putInt(LocketSettings.WIDGET_BLUR_STRENGTH.key(), 200).apply();
        assertEquals(100, LocketSettings.WIDGET_BLUR_STRENGTH.get());
        prefs.edit().putInt(LocketSettings.WIDGET_BLUR_STRENGTH.key(), 65).apply();
        assertEquals(65, LocketSettings.WIDGET_BLUR_STRENGTH.get());

        prefs.edit().putBoolean(LocketSettings.PAUSED.key(), true).apply();
        assertTrue(LocketSettings.isPaused());
        assertFalse(LocketSettings.isCustomWidgetActive());
    }

    @Test
    void testAvatarDraftsAndCustomCaptionsActiveGuards() {
        // Inactive when unapplied
        assertFalse(LocketSettings.isApplied("fullResAvatar"));
        assertFalse(LocketSettings.isActive("fullResAvatar", LocketSettings.FULL_RES_AVATAR));
        assertFalse(LocketSettings.isApplied("momentDrafts"));
        assertFalse(LocketSettings.isActive("momentDrafts", LocketSettings.MOMENT_DRAFTS));
        assertFalse(LocketSettings.isApplied("customCaptionsStudio"));
        assertFalse(LocketSettings.isActive("customCaptionsStudio", LocketSettings.CUSTOM_CAPTIONS_STUDIO));

        // Defaults before toggling
        assertTrue(LocketSettings.FULL_RES_AVATAR.get());
        assertTrue(LocketSettings.MOMENT_DRAFTS.get());
        assertTrue(LocketSettings.MOMENT_DRAFTS_SHOW_PILL.get());
        assertTrue(LocketSettings.CUSTOM_CAPTIONS_STUDIO.get());
        assertEquals("", LocketSettings.CUSTOM_CAPTIONS_SPEC.get());

        // Active when applied and unpaused
        LocketSettings.markFullResAvatarPatchApplied();
        LocketSettings.markMomentDraftsPatchApplied();
        LocketSettings.markCustomCaptionsStudioPatchApplied();

        assertTrue(LocketSettings.isApplied("fullResAvatar"));
        assertTrue(LocketSettings.isActive("fullResAvatar", LocketSettings.FULL_RES_AVATAR));
        assertTrue(LocketSettings.isApplied("momentDrafts"));
        assertTrue(LocketSettings.isActive("momentDrafts", LocketSettings.MOMENT_DRAFTS));
        assertTrue(LocketSettings.isApplied("customCaptionsStudio"));
        assertTrue(LocketSettings.isActive("customCaptionsStudio", LocketSettings.CUSTOM_CAPTIONS_STUDIO));

        // Suppressed when disabled individually
        prefs.edit()
                .putBoolean(LocketSettings.FULL_RES_AVATAR.key(), false)
                .putBoolean(LocketSettings.MOMENT_DRAFTS.key(), false)
                .putBoolean(LocketSettings.MOMENT_DRAFTS_SHOW_PILL.key(), false)
                .putBoolean(LocketSettings.CUSTOM_CAPTIONS_STUDIO.key(), false)
                .putString(LocketSettings.CUSTOM_CAPTIONS_SPEC.key(), "[{\"id\":\"1\"}]")
                .apply();

        assertFalse(LocketSettings.FULL_RES_AVATAR.get());
        assertFalse(LocketSettings.isActive("fullResAvatar", LocketSettings.FULL_RES_AVATAR));
        assertFalse(LocketSettings.MOMENT_DRAFTS.get());
        assertFalse(LocketSettings.isActive("momentDrafts", LocketSettings.MOMENT_DRAFTS));
        assertFalse(LocketSettings.MOMENT_DRAFTS_SHOW_PILL.get());
        assertFalse(LocketSettings.CUSTOM_CAPTIONS_STUDIO.get());
        assertFalse(LocketSettings.isActive("customCaptionsStudio", LocketSettings.CUSTOM_CAPTIONS_STUDIO));
        assertEquals("[{\"id\":\"1\"}]", LocketSettings.CUSTOM_CAPTIONS_SPEC.get());

        // Re-enable individually, then verify pause-mode suppression
        prefs.edit()
                .putBoolean(LocketSettings.FULL_RES_AVATAR.key(), true)
                .putBoolean(LocketSettings.MOMENT_DRAFTS.key(), true)
                .putBoolean(LocketSettings.CUSTOM_CAPTIONS_STUDIO.key(), true)
                .putBoolean(LocketSettings.PAUSED.key(), true)
                .apply();

        assertTrue(LocketSettings.isPaused());
        assertFalse(LocketSettings.isActive("fullResAvatar", LocketSettings.FULL_RES_AVATAR));
        assertFalse(LocketSettings.isActive("momentDrafts", LocketSettings.MOMENT_DRAFTS));
        assertFalse(LocketSettings.isActive("customCaptionsStudio", LocketSettings.CUSTOM_CAPTIONS_STUDIO));
    }

    private static void resetSettingsState(SharedPreferences mockPrefs) throws Exception {
        setStaticField("appContext", null);
        setStaticField("cachedPreferences", mockPrefs);
        LocketSettings.unmarkApplied("customWidget");
        LocketSettings.unmarkApplied("fullResAvatar");
        LocketSettings.unmarkApplied("momentDrafts");
        LocketSettings.unmarkApplied("customCaptionsStudio");
    }

    private static void setStaticField(String name, Object value) throws Exception {
        Field field = LocketPreferences.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(null, value);
    }

    private static final class InMemorySharedPreferences implements SharedPreferences {
        private final Map<String, Object> values = new HashMap<>();

        @Override
        public Map<String, ?> getAll() {
            return new HashMap<>(values);
        }

        @Override
        public String getString(String key, String defValue) {
            Object v = values.get(key);
            return v instanceof String ? (String) v : defValue;
        }

        @Override
        @SuppressWarnings("unchecked")
        public Set<String> getStringSet(String key, Set<String> defValues) {
            Object v = values.get(key);
            return v instanceof Set ? new HashSet<>((Set<String>) v) : defValues;
        }

        @Override
        public int getInt(String key, int defValue) {
            Object v = values.get(key);
            return v instanceof Integer ? (Integer) v : defValue;
        }

        @Override
        public long getLong(String key, long defValue) {
            Object v = values.get(key);
            return v instanceof Long ? (Long) v : defValue;
        }

        @Override
        public float getFloat(String key, float defValue) {
            Object v = values.get(key);
            return v instanceof Float ? (Float) v : defValue;
        }

        @Override
        public boolean getBoolean(String key, boolean defValue) {
            Object v = values.get(key);
            return v instanceof Boolean ? (Boolean) v : defValue;
        }

        @Override
        public boolean contains(String key) {
            return values.containsKey(key);
        }

        @Override
        public Editor edit() {
            return new InMemoryEditor(values);
        }

        @Override
        public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {
        }

        @Override
        public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {
        }
    }

    private static final class InMemoryEditor implements SharedPreferences.Editor {
        private final Map<String, Object> target;
        private final Map<String, Object> staged = new HashMap<>();
        private final Set<String> removals = new HashSet<>();
        private boolean clear;

        InMemoryEditor(Map<String, Object> target) {
            this.target = target;
        }

        @Override
        public SharedPreferences.Editor putString(String key, String value) {
            if (value == null) {
                removals.add(key);
            } else {
                staged.put(key, value);
                removals.remove(key);
            }
            return this;
        }

        @Override
        public SharedPreferences.Editor putStringSet(String key, Set<String> values) {
            if (values == null) {
                removals.add(key);
            } else {
                staged.put(key, new HashSet<>(values));
                removals.remove(key);
            }
            return this;
        }

        @Override
        public SharedPreferences.Editor putInt(String key, int value) {
            staged.put(key, value);
            removals.remove(key);
            return this;
        }

        @Override
        public SharedPreferences.Editor putLong(String key, long value) {
            staged.put(key, value);
            removals.remove(key);
            return this;
        }

        @Override
        public SharedPreferences.Editor putFloat(String key, float value) {
            staged.put(key, value);
            removals.remove(key);
            return this;
        }

        @Override
        public SharedPreferences.Editor putBoolean(String key, boolean value) {
            staged.put(key, value);
            removals.remove(key);
            return this;
        }

        @Override
        public SharedPreferences.Editor remove(String key) {
            removals.add(key);
            staged.remove(key);
            return this;
        }

        @Override
        public SharedPreferences.Editor clear() {
            clear = true;
            return this;
        }

        @Override
        public boolean commit() {
            apply();
            return true;
        }

        @Override
        public void apply() {
            if (clear) {
                target.clear();
            }
            for (String key : removals) {
                target.remove(key);
            }
            target.putAll(staged);
        }
    }
}
