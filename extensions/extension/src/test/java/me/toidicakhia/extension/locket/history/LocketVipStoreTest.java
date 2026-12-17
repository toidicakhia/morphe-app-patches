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
package me.toidicakhia.extension.locket.history;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import android.content.SharedPreferences;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.settings.LocketPreferences;

class LocketVipStoreTest {

    @AfterEach
    void tearDown() throws Exception {
        LocketVipStore.initDir(null);
        LocketSettings.unmarkApplied("vipAutoSave");
        LocketSettings.unmarkApplied("friendNickname");
        setPrefs(null);
    }

    @Test
    void resolveSaveFolderAppendsSanitizedFriendNameWhenEnabled() {
        assertEquals("Pictures/image/Lmao",
                LocketVipStore.resolveSaveFolder("Pictures/image", "Lmao", true));
        assertEquals("DCIM/Locket/Lmao",
                LocketVipStore.resolveSaveFolder("DCIM/Locket", "Lmao", true));
        assertEquals("Pictures/image/Lmao",
                LocketVipStore.resolveSaveFolder("image", "Lmao", true));
        assertEquals("Pictures/image/VIP",
                LocketVipStore.resolveSaveFolder("Pictures/image", "Lmao", false));
        assertEquals("Pictures/image/friend",
                LocketVipStore.resolveSaveFolder("Pictures/image", "   ", true));
        assertEquals("Pictures/image/Bad_Name",
                LocketVipStore.resolveSaveFolder("Pictures/image", "../Bad/Name", true));
        assertEquals("Pictures/Locket/Lmao",
                LocketVipStore.resolveSaveFolder("/../Download", "Lmao", true));
    }

    @Test
    void resolveSaveFolderHonorsFriendExtrasCustomNickname() throws Exception {
        InMemoryPrefs prefs = new InMemoryPrefs();
        setPrefs(prefs);
        LocketSettings.markApplied("friendNickname");
        prefs.edit()
                .putBoolean(LocketSettings.FRIEND_NICKNAMES_ENABLED.key(), true)
                .putString(LocketSettings.FRIEND_NICKNAMES.key(), "{\"u1\":\"Lmao\"}")
                .apply();

        String resolvedName = LocketVipStore.resolveFriendDisplayName("u1", "Original Name");
        assertEquals("Lmao", resolvedName);
        assertEquals("Pictures/image/Lmao",
                LocketVipStore.resolveSaveFolderForFriend("Pictures/image", "u1", "Original Name", true));

        // When no nickname is set for u2, falls back to sender display name.
        assertEquals("Pictures/image/Alex",
                LocketVipStore.resolveSaveFolderForFriend("Pictures/image", "u2", "Alex", true));
    }

    @Test
    void selectPendingVipMomentsFiltersAndDeduplicates(@TempDir Path tempDir) {
        File storeDir = tempDir.resolve("vip").toFile();
        LocketVipStore.initDir(storeDir);

        LocketVipStore.setVip(null, "u1", "Lmao", true);
        assertTrue(LocketVipStore.isVip("u1"));
        assertFalse(LocketVipStore.isVip("u2"));

        LocketHistoryMoment vipValid = new LocketHistoryMoment(
                "m1", "u1", "Lmao",
                "https://firebasestorage.googleapis.com/v0/b/locket/o/m1.jpg", "",
                "hi", "", 1_700_000_000L, false, false);
        LocketHistoryMoment vipBadUrl = new LocketHistoryMoment(
                "m2", "u1", "Lmao",
                "http://evil.example.com/m2.jpg", "",
                "evil", "", 1_700_000_001L, false, false);
        LocketHistoryMoment nonVip = new LocketHistoryMoment(
                "m3", "u2", "Alex",
                "https://firebasestorage.googleapis.com/v0/b/locket/o/m3.jpg", "",
                "hey", "", 1_700_000_002L, false, false);
        LocketHistoryMoment ownMoment = new LocketHistoryMoment(
                "m4", "u1", "Lmao",
                "https://firebasestorage.googleapis.com/v0/b/locket/o/m4.jpg", "",
                "own", "", 1_700_000_003L, true, false);

        List<LocketHistoryMoment> pending = LocketVipStore.selectPendingVipMoments(
                Arrays.asList(vipValid, vipValid, vipBadUrl, nonVip, ownMoment));
        assertEquals(1, pending.size());
        assertEquals("m1", pending.get(0).uid);

        LocketVipStore.markSaved("m1");
        assertEquals(1, LocketVipStore.getSavedVipCount());
        assertTrue(LocketVipStore.selectPendingVipMoments(Arrays.asList(vipValid)).isEmpty());

        LocketVipStore.clearVipSavedLedger(null);
        assertEquals(0, LocketVipStore.getSavedVipCount());
        assertEquals(1, LocketVipStore.selectPendingVipMoments(Arrays.asList(vipValid)).size());
    }

    @Test
    void isAllowedMediaUrlEnforcesStrictHttpsAllowlist() {
        assertTrue(LocketVipStore.isAllowedMediaUrl("https://firebasestorage.googleapis.com/v0/b/app/o/a.jpg"));
        assertTrue(LocketVipStore.isAllowedMediaUrl("https://my-bucket.firebasestorage.app/x.mp4"));
        assertTrue(LocketVipStore.isAllowedMediaUrl("https://cdn.locketcamera.com/photo.jpg"));
        assertTrue(LocketVipStore.isAllowedMediaUrl("https://lh3.googleusercontent.com/avatar"));
        assertFalse(LocketVipStore.isAllowedMediaUrl("http://firebasestorage.googleapis.com/a.jpg"));
        assertFalse(LocketVipStore.isAllowedMediaUrl("https://evil.com/a.jpg"));
        assertFalse(LocketVipStore.isAllowedMediaUrl("https://user@firebasestorage.googleapis.com/a.jpg"));
        assertFalse(LocketVipStore.isAllowedMediaUrl("file:///etc/passwd"));
        assertFalse(LocketVipStore.isAllowedMediaUrl(null));
    }

    private static void setPrefs(SharedPreferences prefs) throws Exception {
        Field f = LocketPreferences.class.getDeclaredField("cachedPreferences");
        f.setAccessible(true);
        f.set(null, prefs);
    }

    private static final class InMemoryPrefs implements SharedPreferences {
        private final Map<String, Object> map = new HashMap<>();

        @Override public Map<String, ?> getAll() { return new HashMap<>(map); }
        @Override public String getString(String k, String d) { return map.get(k) instanceof String ? (String) map.get(k) : d; }
        @Override @SuppressWarnings("unchecked") public Set<String> getStringSet(String k, Set<String> d) { return map.get(k) instanceof Set ? new HashSet<>((Set<String>) map.get(k)) : d; }
        @Override public int getInt(String k, int d) { return map.get(k) instanceof Integer ? (Integer) map.get(k) : d; }
        @Override public long getLong(String k, long d) { return map.get(k) instanceof Long ? (Long) map.get(k) : d; }
        @Override public float getFloat(String k, float d) { return map.get(k) instanceof Float ? (Float) map.get(k) : d; }
        @Override public boolean getBoolean(String k, boolean d) { return map.get(k) instanceof Boolean ? (Boolean) map.get(k) : d; }
        @Override public boolean contains(String k) { return map.containsKey(k); }
        @Override public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {}
        @Override public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {}

        @Override
        public Editor edit() {
            return new Editor() {
                @Override public Editor putString(String k, String v) { map.put(k, v); return this; }
                @Override public Editor putStringSet(String k, Set<String> v) { map.put(k, v); return this; }
                @Override public Editor putInt(String k, int v) { map.put(k, v); return this; }
                @Override public Editor putLong(String k, long v) { map.put(k, v); return this; }
                @Override public Editor putFloat(String k, float v) { map.put(k, v); return this; }
                @Override public Editor putBoolean(String k, boolean v) { map.put(k, v); return this; }
                @Override public Editor remove(String k) { map.remove(k); return this; }
                @Override public Editor clear() { map.clear(); return this; }
                @Override public boolean commit() { return true; }
                @Override public void apply() {}
            };
        }
    }
}
