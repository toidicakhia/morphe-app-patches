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
import me.toidicakhia.extension.locket.settings.LocketPreferences;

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
        assertFalse(LocketSettings.CUSTOM_WIDGET.isApplied());
        assertFalse(LocketSettings.CUSTOM_WIDGET.isActive());

        LocketSettings.markCustomWidgetPatchApplied();

        assertTrue(LocketSettings.CUSTOM_WIDGET.isApplied());
        assertTrue(LocketSettings.CUSTOM_WIDGET.isActive());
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
        assertFalse(LocketSettings.CUSTOM_WIDGET.isActive());
    }

    @Test
    void testAvatarDraftsAndCustomCaptionsActiveGuards() {
        // Inactive when unapplied
        assertFalse(LocketSettings.FULL_RES_AVATAR.isApplied());
        assertFalse(LocketSettings.FULL_RES_AVATAR.isActive());
        assertFalse(LocketSettings.MOMENT_DRAFTS.isApplied());
        assertFalse(LocketSettings.MOMENT_DRAFTS.isActive());
        assertFalse(LocketSettings.CUSTOM_CAPTIONS_STUDIO.isApplied());
        assertFalse(LocketSettings.CUSTOM_CAPTIONS_STUDIO.isActive());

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

        assertTrue(LocketSettings.FULL_RES_AVATAR.isApplied());
        assertTrue(LocketSettings.FULL_RES_AVATAR.isActive());
        assertTrue(LocketSettings.MOMENT_DRAFTS.isApplied());
        assertTrue(LocketSettings.MOMENT_DRAFTS.isActive());
        assertTrue(LocketSettings.CUSTOM_CAPTIONS_STUDIO.isApplied());
        assertTrue(LocketSettings.CUSTOM_CAPTIONS_STUDIO.isActive());

        // Suppressed when disabled individually
        prefs.edit()
                .putBoolean(LocketSettings.FULL_RES_AVATAR.key(), false)
                .putBoolean(LocketSettings.MOMENT_DRAFTS.key(), false)
                .putBoolean(LocketSettings.MOMENT_DRAFTS_SHOW_PILL.key(), false)
                .putBoolean(LocketSettings.CUSTOM_CAPTIONS_STUDIO.key(), false)
                .putString(LocketSettings.CUSTOM_CAPTIONS_SPEC.key(), "[{\"id\":\"1\"}]")
                .apply();

        assertFalse(LocketSettings.FULL_RES_AVATAR.get());
        assertFalse(LocketSettings.FULL_RES_AVATAR.isActive());
        assertFalse(LocketSettings.MOMENT_DRAFTS.get());
        assertFalse(LocketSettings.MOMENT_DRAFTS.isActive());
        assertFalse(LocketSettings.MOMENT_DRAFTS_SHOW_PILL.get());
        assertFalse(LocketSettings.CUSTOM_CAPTIONS_STUDIO.get());
        assertFalse(LocketSettings.CUSTOM_CAPTIONS_STUDIO.isActive());
        assertEquals("[{\"id\":\"1\"}]", LocketSettings.CUSTOM_CAPTIONS_SPEC.get());

        // Re-enable individually, then verify pause-mode suppression
        prefs.edit()
                .putBoolean(LocketSettings.FULL_RES_AVATAR.key(), true)
                .putBoolean(LocketSettings.MOMENT_DRAFTS.key(), true)
                .putBoolean(LocketSettings.CUSTOM_CAPTIONS_STUDIO.key(), true)
                .putBoolean(LocketSettings.PAUSED.key(), true)
                .apply();

        assertTrue(LocketSettings.isPaused());
        assertFalse(LocketSettings.FULL_RES_AVATAR.isActive());
        assertFalse(LocketSettings.MOMENT_DRAFTS.isActive());
        assertFalse(LocketSettings.CUSTOM_CAPTIONS_STUDIO.isActive());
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
}
