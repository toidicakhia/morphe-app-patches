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
package me.toidicakhia.extension.locket.captions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import me.toidicakhia.extension.locket.LocketRuntime;
import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.settings.LocketPreferences;

class LocketCaptionSheetBridgeTest {

    private interface FakeFunction1 {
        Object invoke(Object arg);
    }

    private interface FakeFunction0 {
        Object invoke();
    }

    private InMemorySharedPreferences prefs;

    @BeforeEach
    void setUp() throws Exception {
        prefs = new InMemorySharedPreferences();
        resetState(prefs);
    }

    @AfterEach
    void tearDown() throws Exception {
        resetState(null);
    }

    @Test
    void buildShortcutsSectionIncludesAppliedFeaturesOnly() {
        LocketSettings.markApplied("customCaptionsStudio");
        LocketSettings.markApplied("locationSpoof");

        JSONObject section = LocketCaptionSheetBridge.buildShortcutsSection();
        assertNotNull(section);
        assertEquals(LocketCaptionSheetBridge.SHORTCUT_SECTION_TITLE, section.optString("section"));

        JSONArray items = section.optJSONArray("items");
        assertNotNull(items);
        assertEquals(2, items.length());
        assertEquals(
                LocketCaptionSheetBridge.ID_CUSTOM_CAPTIONS,
                items.optJSONObject(0).optString("overlay_id")
        );
        assertEquals(
                LocketCaptionSheetBridge.ID_SPOOF_LOCATION,
                items.optJSONObject(1).optString("overlay_id")
        );

        JSONObject firstCaption = items.optJSONObject(0).optJSONObject("caption");
        assertNotNull(firstCaption);
        assertEquals("static_content", firstCaption.optString("type"));
        assertEquals(1, firstCaption.optInt("max_lines"));
        assertEquals("emoji", firstCaption.optJSONObject("icon").optString("type"));
        assertEquals(2, firstCaption.optJSONObject("background").optJSONArray("colors").length());
    }

    @Test
    void buildShortcutsSectionReturnsAllFourWhenAllAppliedAndNullWhenNoneOrPaused() {
        assertNull(LocketCaptionSheetBridge.buildShortcutsSection());

        LocketSettings.markApplied("customCaptionsStudio");
        LocketSettings.markApplied("locationSpoof");
        LocketSettings.markApplied("streakSpoof");
        LocketSettings.markApplied("timeSpoof");

        JSONObject section = LocketCaptionSheetBridge.buildShortcutsSection();
        assertNotNull(section);
        JSONArray items = section.optJSONArray("items");
        assertNotNull(items);
        assertEquals(4, items.length());
        assertEquals(LocketCaptionSheetBridge.ID_CUSTOM_CAPTIONS, items.optJSONObject(0).optString("overlay_id"));
        assertEquals(LocketCaptionSheetBridge.ID_SPOOF_LOCATION, items.optJSONObject(1).optString("overlay_id"));
        assertEquals(LocketCaptionSheetBridge.ID_SPOOF_STREAK, items.optJSONObject(2).optString("overlay_id"));
        assertEquals(LocketCaptionSheetBridge.ID_SPOOF_TIME, items.optJSONObject(3).optString("overlay_id"));

        prefs.edit().putBoolean(LocketSettings.PAUSED.key(), true).apply();
        assertNull(LocketCaptionSheetBridge.buildShortcutsSection());
    }

    @Test
    void addOverlayItemsPrependsShortcutsSectionIdempotentlyAndRespectsPause() throws Exception {
        LocketSettings.markApplied("locationSpoof");
        LocketSettings.markApplied("streakSpoof");
        LocketSettings.markApplied("customCaptionsStudio");
        prefs.edit().putString(
                LocketSettings.CUSTOM_CAPTIONS_SPEC.key(),
                "\u2615|Coffee|#111111|#222222"
        ).apply();

        Map<String, String> values = new HashMap<>();
        values.put("overlay_items", "[{\"section\":\"General\",\"items\":[]}]");

        LocketRuntime.addOverlayItemsConfigConstant(values);
        LocketRuntime.addOverlayItemsConfigConstant(values);

        JSONArray catalog = new JSONArray(values.get("overlay_items"));
        assertEquals(LocketCaptionSheetBridge.SHORTCUT_SECTION_TITLE, catalog.getJSONObject(0).getString("section"));
        assertEquals("General", catalog.getJSONObject(1).getString("section"));
        assertEquals(LocketCaptionPresets.CUSTOM_SECTION_TITLE, catalog.getJSONObject(2).getString("section"));
        assertEquals(3, catalog.length());

        // When paused, overlay_items is left untouched.
        prefs.edit().putBoolean(LocketSettings.PAUSED.key(), true).apply();
        Map<String, String> pausedValues = new HashMap<>();
        pausedValues.put("overlay_items", "[{\"section\":\"General\",\"items\":[]}]");
        LocketRuntime.addOverlayItemsConfigConstant(pausedValues);
        assertEquals("[{\"section\":\"General\",\"items\":[]}]", pausedValues.get("overlay_items"));
    }

    @Test
    void extractOverlayIdSupportsStringsAndCaptionOptionObjects() {
        assertNull(LocketCaptionSheetBridge.extractOverlayId(null));
        assertEquals(
                LocketCaptionSheetBridge.ID_SPOOF_TIME,
                LocketCaptionSheetBridge.extractOverlayId(LocketCaptionSheetBridge.ID_SPOOF_TIME)
        );
        assertEquals(
                LocketCaptionSheetBridge.ID_CUSTOM_CAPTIONS,
                LocketCaptionSheetBridge.extractOverlayId(
                        new FakeCaptionOptionA(LocketCaptionSheetBridge.ID_CUSTOM_CAPTIONS)
                )
        );
        assertEquals(
                LocketCaptionSheetBridge.ID_SPOOF_LOCATION,
                LocketCaptionSheetBridge.extractOverlayId(
                        new FakeCaptionOptionOverlayId(LocketCaptionSheetBridge.ID_SPOOF_LOCATION)
                )
        );
        assertNull(LocketCaptionSheetBridge.extractOverlayId(new Object()));
    }

    @Test
    void interceptSentinelDoesNotForwardToStockOnSelect() {
        AtomicBoolean stockCalled = new AtomicBoolean(false);
        AtomicReference<String> openedAction = new AtomicReference<>();
        FakeFunction1 stockOnSelect = item -> {
            stockCalled.set(true);
            return "stock";
        };
        FakeFunction0 onDismiss = () -> null;
        FakeFunction1 wrapped = (FakeFunction1) LocketCaptionSheetBridge.wrapOnSelect(
                stockOnSelect,
                onDismiss,
                openedAction::set
        );

        wrapped.invoke(LocketCaptionSheetBridge.ID_SPOOF_STREAK);
        assertEquals(LocketCaptionSheetBridge.ID_SPOOF_STREAK, openedAction.get());
        assertFalse(stockCalled.get(), "Sentinel tap must not invoke stock Function1 delegate");

        assertFalse(LocketCaptionSheetBridge.tryHandleSelection("caption:custom_0", openedAction::set));
        assertFalse(LocketCaptionSheetBridge.tryHandleSelection("caption:weather", openedAction::set));
        wrapped.invoke("caption:weather");
        assertTrue(stockCalled.get(), "Non-sentinel caption must invoke stock Function1 delegate");
    }

    @Test
    void wrapOnSelectProxyInterceptsSentinelsInvokesOnDismissAndForwardsNormalCaptions() {
        List<Object> stockReceived = new ArrayList<>();
        AtomicInteger dismissCount = new AtomicInteger(0);
        List<String> dispatchedActions = new ArrayList<>();
        Object stockSentinelReturn = new Object();

        FakeFunction1 stockOnSelect = item -> {
            stockReceived.add(item);
            return stockSentinelReturn;
        };
        FakeFunction0 onDismiss = () -> {
            dismissCount.incrementAndGet();
            return null;
        };

        FakeFunction1 wrapped = (FakeFunction1)
                LocketCaptionSheetBridge.wrapOnSelect(stockOnSelect, onDismiss, dispatchedActions::add);
        assertNotNull(wrapped);

        // 1. Sentinel string tap (2.5.2 Lbf.invoke passes Lfe2.a String)
        Object result1 = wrapped.invoke(LocketCaptionSheetBridge.ID_CUSTOM_CAPTIONS);
        assertSame(LocketCaptionSheetBridge.resolveKotlinUnit(), result1);
        assertEquals(1, dismissCount.get());
        assertEquals(1, dispatchedActions.size());
        assertEquals(LocketCaptionSheetBridge.ID_CUSTOM_CAPTIONS, dispatchedActions.get(0));
        assertTrue(stockReceived.isEmpty(), "Sentinel must never leak to stock onSelect");

        // 2. Sentinel CaptionOption object tap
        Object result2 = wrapped.invoke(new FakeCaptionOptionA(LocketCaptionSheetBridge.ID_SPOOF_LOCATION));
        assertSame(LocketCaptionSheetBridge.resolveKotlinUnit(), result2);
        assertEquals(2, dismissCount.get());
        assertEquals(2, dispatchedActions.size());
        assertEquals(LocketCaptionSheetBridge.ID_SPOOF_LOCATION, dispatchedActions.get(1));
        assertTrue(stockReceived.isEmpty(), "Sentinel object must never leak to stock onSelect");

        // 3. Paused sentinel tap still must NOT leak to stock onSelect
        prefs.edit().putBoolean(LocketSettings.PAUSED.key(), true).apply();
        Object resultPaused = wrapped.invoke(LocketCaptionSheetBridge.ID_SPOOF_TIME);
        assertSame(LocketCaptionSheetBridge.resolveKotlinUnit(), resultPaused);
        assertEquals(3, dismissCount.get());
        assertEquals(2, dispatchedActions.size(), "Paused sentinel should not open dialog");
        assertTrue(stockReceived.isEmpty(), "Paused sentinel must never leak to stock onSelect");
        prefs.edit().putBoolean(LocketSettings.PAUSED.key(), false).apply();

        // 4. Stock caption forwards directly without invoking shortcut dispatcher or extra dismiss
        Object result3 = wrapped.invoke("caption:custom_0");
        assertSame(stockSentinelReturn, result3);
        assertEquals(3, dismissCount.get());
        assertEquals(2, dispatchedActions.size());
        assertEquals(1, stockReceived.size());
        assertEquals("caption:custom_0", stockReceived.get(0));
    }

    @Test
    void wrapOnSelectPreservesComposeStabilityAvoidsDoubleWrappingAndUnwrapsExceptions() {
        FakeFunction1 stockOnSelect = item -> {
            if ("boom".equals(item)) {
                throw new IllegalStateException("stock-error");
            }
            return "ok";
        };
        AtomicInteger firstDismiss = new AtomicInteger(0);
        AtomicInteger secondDismiss = new AtomicInteger(0);
        FakeFunction0 dismiss1 = () -> {
            firstDismiss.incrementAndGet();
            return null;
        };
        FakeFunction0 dismiss2 = () -> {
            secondDismiss.incrementAndGet();
            return null;
        };

        Object wrapped1 = LocketCaptionSheetBridge.wrapOnSelect(stockOnSelect, dismiss1, id -> {});
        Object wrapped2 = LocketCaptionSheetBridge.wrapOnSelect(stockOnSelect, dismiss1, id -> {});
        Object wrappedDifferentDismiss =
                LocketCaptionSheetBridge.wrapOnSelect(stockOnSelect, dismiss2, id -> {});

        // Compose stability & symmetric equals: equal only to self or another OnSelectHandler proxy
        // with equal delegate AND equal onDismiss
        assertEquals(stockOnSelect.hashCode(), wrapped1.hashCode());
        assertTrue(wrapped1.equals(wrapped1));
        assertTrue(wrapped1.equals(wrapped2));
        assertTrue(wrapped2.equals(wrapped1));
        assertFalse(wrapped1.equals(wrappedDifferentDismiss));
        assertFalse(wrappedDifferentDismiss.equals(wrapped1));
        assertFalse(wrapped1.equals(stockOnSelect));
        assertFalse(stockOnSelect.equals(wrapped1));
        assertFalse(wrapped1.equals(null));

        // Recomposition passes already-wrapped proxy back into Lst2.h -> no nested proxies
        Object rewrapped = LocketCaptionSheetBridge.wrapOnSelect(wrapped1, dismiss2, id -> {});
        assertSame(wrapped1, rewrapped);

        ((FakeFunction1) rewrapped).invoke(LocketCaptionSheetBridge.ID_SPOOF_STREAK);
        assertEquals(0, firstDismiss.get());
        assertEquals(1, secondDismiss.get());

        // Exception unwrapping
        IllegalStateException thrown = assertThrows(
                IllegalStateException.class,
                () -> ((FakeFunction1) wrapped1).invoke("boom")
        );
        assertEquals("stock-error", thrown.getMessage());
    }

    private static final class FakeCaptionOptionA {
        @SuppressWarnings("unused")
        final String a;

        FakeCaptionOptionA(String a) {
            this.a = a;
        }
    }

    private static final class FakeCaptionOptionOverlayId {
        @SuppressWarnings("unused")
        final String overlay_id;

        FakeCaptionOptionOverlayId(String overlayId) {
            this.overlay_id = overlayId;
        }
    }

    private static void resetState(SharedPreferences mockPrefs) throws Exception {
        LocketCaptionPresets.setPatchCustomPresets("");
        setStaticField("appContext", null);
        setStaticField("cachedPreferences", mockPrefs);
        LocketSettings.unmarkApplied("presetCaptions");
        LocketSettings.unmarkApplied("keepHolidayCaptions");
        LocketSettings.unmarkApplied("customCaptionsStudio");
        LocketSettings.unmarkApplied("locationSpoof");
        LocketSettings.unmarkApplied("streakSpoof");
        LocketSettings.unmarkApplied("timeSpoof");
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
