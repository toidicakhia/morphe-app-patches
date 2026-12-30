package me.toidicakhia.extension.locket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import me.toidicakhia.extension.locket.settings.FeatureBoolSetting;
import me.toidicakhia.extension.locket.settings.LocketPreferences;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LocketIndependentFeatureGatesTest {
    private InMemorySharedPreferences prefs;

    @BeforeEach
    void setUp() throws Exception {
        prefs = new InMemorySharedPreferences();
        preferences(prefs);
    }

    @AfterEach
    void reset() throws Exception {
        for (FeatureBoolSetting setting : LocketSettings.NATIVE_ENTITLEMENT_SETTINGS) {
            LocketSettings.unmarkApplied(setting.featureId());
        }
        LocketSettings.unmarkApplied("unlockAllGated");
        LocketSettings.unmarkApplied("configEditor");
        LocketSettings.unmarkApplied("gold");
        LocketSettings.unmarkApplied("unlockRollcall");
        LocketSettings.unmarkApplied("unlockSocial");
        LocketSettings.unmarkApplied("musicCaption");
        LocketSettings.unmarkApplied("restorePurchases");
        LocketSettings.unmarkApplied("showGoldSubscribeButton");
        LocketSettings.unmarkApplied("hideGoldButton");
        LocketSettings.unmarkApplied("homeTripTopRefresh");
        preferences(null);
    }

    @Test
    void optionalPatchesLeaveStockDataUntouched() {
        Map<String, String> values = new HashMap<>();
        values.put("feature_gates", "{\"video\":false,\"future\":42}");
        values.put("android_feature_gates_override", "false");
        LocketRuntime.addConfigConstants(values);
        assertEquals("{\"video\":false,\"future\":42}", values.get("feature_gates"));
        assertEquals("false", values.get("android_feature_gates_override"));
    }

    @Test
    void startupAppliesSelectedGatesWithoutChangingUnselectedStockGates() throws Exception {
        LocketSettings.markApplied("unlockAllGated");
        LocketSettings.markAppIconPickerPatchApplied();
        LocketSettings.markVideoEntitlementPatchApplied();
        prefs.edit().putBoolean("locket_extra_unlock_all_gated", true)
                .putBoolean("locket_extra_app_icon_picker", false).apply();
        Map<String, String> values = new HashMap<>();
        values.put("app_icon_picker", "false");
        values.put("video", "false");
        values.put("android_other_enabled", "false");
        values.put("feature_gates", "{\"app_icon_picker\":\"enabled\",\"video\":\"disabled\",\"camera_theme\":\"disabled\",\"future\":42}");
        LocketRuntime.addConfigConstants(values);
        assertEquals("false", values.get("android_feature_gates_override"));
        assertEquals("false", values.get("app_icon_picker"));
        // bt6 (the native FeatureGates registry in Locket 2.6.2) reads these
        // entitlements from the nested feature_gates object, not from opaque
        // top-level scalars with similar names. Preserve an existing scalar
        // untouched rather than modifying an unrelated future config field.
        assertEquals("false", values.get("video"));
        assertEquals("true", values.get("android_other_enabled"));
        JSONObject gates = new JSONObject(values.get("feature_gates"));
        assertEquals("disabled", gates.get("app_icon_picker"));
        assertEquals("enabled", gates.get("video"));
        assertEquals("disabled", gates.get("camera_theme"));
        assertEquals(42, gates.getInt("future"));
        assertFalse(gates.has("camera_roll"));
    }

    @Test
    void cameraRollSwitchWritesNativeStringStates() throws Exception {
        LocketSettings.markCameraRollPatchApplied();
        for (boolean on : new boolean[] {true, false}) {
            prefs.edit().putBoolean("locket_extra_camera_roll_gate", on).apply();
            Map<String, String> values = new HashMap<>();
            values.put("feature_gates", "{\"camera_roll\":\"subscriber\",\"camera_theme\":\"subscriber\"}");
            LocketRuntime.addConfigConstants(values);
            JSONObject gates = new JSONObject(values.get("feature_gates"));
            assertEquals(on ? "enabled" : "disabled", gates.get("camera_roll"));
            assertEquals("subscriber", gates.get("camera_theme"));
        }
    }

    @Test
    void broadGoldEnablesUnselectedGatesButNotIndividualOff() throws Exception {
        LocketSettings.markGoldPatchApplied();
        LocketSettings.markAppIconPickerPatchApplied();
        prefs.edit().putBoolean("locket_extra_unlock_gold", true)
                .putBoolean("locket_extra_app_icon_picker", false).apply();
        Map<String, String> values = new HashMap<>();
        values.put("feature_gates", "{\"remove_ads\":\"disabled\",\"camera_theme\":\"subscriber\",\"app_icon_picker\":\"enabled\",\"future\":42}");
        LocketRuntime.addConfigConstants(values);
        assertEquals("false", values.get("android_feature_gates_override"));
        JSONObject gates = new JSONObject(values.get("feature_gates"));
        for (String key : new String[] {"camera_roll", "camera_theme", "custom_widget_frames",
                "locket_views", "long_captions", "longer_video", "video", "profile_badge",
                "unlimited_friends", "remove_ads"}) {
            assertEquals("enabled", gates.get(key), key);
        }
        assertEquals("disabled", gates.get("app_icon_picker"));
        assertEquals(42, gates.getInt("future"));
    }

    @Test
    void startupSnapshotsUserOverridesAndPreservesStockWhilePaused() {
        LocketSettings.markVideoEntitlementPatchApplied();
        LocketSettings.markConfigEditorPatchApplied();
        String userGates = "{\"video\":false,\"custom\":true}";
        prefs.edit().putString(LocketSettings.CONFIG_OVERRIDES.key(), "feature_gates=" + userGates).apply();
        Map<String, String> stock = Map.of("feature_gates", "{\"video\":false}");
        Map<String, String> values = new HashMap<>(stock);
        LocketRuntime.addConfigConstants(values);
        assertEquals(userGates, values.get("feature_gates"));
        assertEquals("false", values.get("android_feature_gates_override"));
        assertEquals(values, LocketSettings.getLastSnapshot());

        prefs.edit().putBoolean(LocketSettings.PAUSED.key(), true).apply();
        values = new HashMap<>(stock);
        LocketRuntime.addConfigConstants(values);
        assertEquals(stock, values);
        assertEquals(stock, LocketSettings.getLastSnapshot());
    }

    @Test
    void malformedGateJsonIsPreserved() {
        LocketSettings.markAppIconPickerPatchApplied();
        Map<String, String> values = new HashMap<>();
        values.put("feature_gates", "not json");
        LocketRuntime.addConfigConstants(values);
        assertEquals("not json", values.get("feature_gates"));
        assertFalse(values.containsKey("android_feature_gates_override"));
    }

    @Test
    void musicRollcallAndActionsHaveIndependentConfig() {
        LocketSettings.markApplied("unlockSocial");
        LocketSettings.markApplied("unlockRollcall");
        LocketSettings.markApplied("musicCaption");
        LocketSettings.markRestorePurchasesPatchApplied();
        LocketSettings.markHomeTripTopRefreshPatchApplied();
        LocketSettings.markShowGoldSubscribeButtonPatchApplied();
        prefs.edit().putBoolean("locket_extra_unlock_social", true)
                .putBoolean("locket_extra_unlock_rollcall", false)
                .putBoolean("locket_extra_music_caption", false)
                .putBoolean("locket_extra_restore_purchases", true)
                .putBoolean("locket_extra_home_trip_top_refresh", false)
                .putBoolean("locket_extra_show_gold_subscribe_button", true).apply();
        Map<String, String> values = new HashMap<>();
        LocketRuntime.addConfigConstants(values);
        assertEquals("enabled", values.get("groups_feature_mode"),
                "socialApplied=" + LocketSettings.UNLOCK_SOCIAL.isApplied());
        assertEquals("false", values.get("android_rollcall_enabled"));
        assertEquals("false", values.get("android_music_caption_send_enabled"));
        assertEquals("true", values.get("android_restore_purchases_enabled"));
        assertEquals("false", values.get("android_home_trip_top_refresh"));
        assertEquals("true", values.get("android_subscribe_gold_button_enabled"));
        LocketSettings.unmarkApplied("unlockRollcall");
        values.clear();
        LocketRuntime.addConfigConstants(values);
        assertFalse(values.containsKey("android_rollcall_enabled"));
        LocketSettings.markHideGoldButtonPatchApplied();
        prefs.edit().putBoolean(LocketSettings.HIDE_GOLD_BUTTON.key(), true).apply();
        LocketRuntime.addConfigConstants(values);
        assertEquals("false", values.get("android_subscribe_gold_button_enabled"));
    }

    private static void preferences(InMemorySharedPreferences value) throws Exception {
        Field cached = LocketPreferences.class.getDeclaredField("cachedPreferences");
        cached.setAccessible(true);
        cached.set(null, value);
        Field context = LocketPreferences.class.getDeclaredField("appContext");
        context.setAccessible(true);
        context.set(null, null);
    }
}
