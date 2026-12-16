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
package me.toidicakhia.extension.shared.settings;

import android.content.SharedPreferences;

/**
 * A single typed preference: its storage key and default value live here,
 * together with the validation applied on every read and write.
 *
 * <p>A {@code null} {@link SharedPreferences} (no context bound yet) reads
 * as the default value and ignores writes, matching the behaviour of the
 * hand-written accessors this class replaces.
 */
public abstract class SettingValue<T> {

    private final String key;
    private final T defaultValue;

    protected SettingValue(String key, T defaultValue) {
        this.key = key;
        this.defaultValue = defaultValue;
    }

    public final String key() {
        return key;
    }

    public final T defaultValue() {
        return defaultValue;
    }

    /** Reads the stored value (already validated). {@code preferences} may be null. */
    public final T get(SharedPreferences preferences) {
        if (preferences == null) {
            return defaultValue;
        }
        return validate(read(preferences));
    }

    /** Validates and stores {@code value}. A null {@code preferences} ignores the write. */
    public final void put(SharedPreferences preferences, T value) {
        if (preferences != null) {
            write(preferences, validate(value));
        }
    }

    /** Clamps/normalizes a value on both read and write. Identity by default. */
    protected T validate(T value) {
        return value;
    }

    protected abstract T read(SharedPreferences preferences);

    protected abstract void write(SharedPreferences preferences, T value);
}
