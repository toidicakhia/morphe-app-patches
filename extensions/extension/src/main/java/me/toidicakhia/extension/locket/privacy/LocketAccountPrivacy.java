// Masks email and phone number display values on Locket's stock Compose settings rows
// without touching underlying user model fields or click-routing paths.
package me.toidicakhia.extension.locket.privacy;

import android.app.Activity;

import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.ui.LocketComposeBridge;

@SuppressWarnings("unused")
public final class LocketAccountPrivacy {

    static final String MASKED_PLACEHOLDER = "\u2022\u2022\u2022\u2022\u2022\u2022";

    private LocketAccountPrivacy() {
    }

    static boolean isSensitiveRowKind(Object rowKind) {
        if (!(rowKind instanceof Enum<?>)) {
            return false;
        }
        String name = ((Enum<?>) rowKind).name();
        return "PHONE".equals(name) || "EMAIL".equals(name);
    }

    static String maskSettingsRowValue(Object rowKind, String value, boolean active) {
        if (!active || value == null || !isSensitiveRowKind(rowKind)) {
            return value;
        }
        for (int i = 0; i < value.length(); i++) {
            if (!Character.isWhitespace(value.charAt(i))) {
                return MASKED_PLACEHOLDER;
            }
        }
        return value;
    }

    public static String maskSettingsRowValue(Object rowKind, String value) {
        if (!isSensitiveRowKind(rowKind)) {
            return value;
        }
        LocketComposeBridge.observeSettingsTick();
        return maskSettingsRowValue(rowKind, value, LocketSettings.HIDE_ACCOUNT_DETAILS.isActive());
    }

    public static void apply(Activity activity) {
        // Safe no-op kept for compatibility; masking runs directly in the Settings row hook.
    }

    public static void invalidate(Activity activity) {
        LocketComposeBridge.notifySettingsChanged();
    }
}
