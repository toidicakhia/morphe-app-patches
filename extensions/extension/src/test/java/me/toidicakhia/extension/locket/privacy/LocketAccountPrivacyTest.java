package me.toidicakhia.extension.locket.privacy;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import me.toidicakhia.extension.locket.ui.LocketComposeBridge;

class LocketAccountPrivacyTest {

    private enum FakeSettingsRow {
        PHONE, EMAIL, EDIT_NAME, BIRTHDAY
    }

    @Test
    void identifiesOnlyPhoneAndEmailRowKinds() {
        assertTrue(LocketAccountPrivacy.isSensitiveRowKind(FakeSettingsRow.PHONE));
        assertTrue(LocketAccountPrivacy.isSensitiveRowKind(FakeSettingsRow.EMAIL));
        assertFalse(LocketAccountPrivacy.isSensitiveRowKind(FakeSettingsRow.EDIT_NAME));
        assertFalse(LocketAccountPrivacy.isSensitiveRowKind(FakeSettingsRow.BIRTHDAY));
        assertFalse(LocketAccountPrivacy.isSensitiveRowKind("PHONE"));
        assertFalse(LocketAccountPrivacy.isSensitiveRowKind(null));
    }

    @Test
    void masksPhoneAndEmailOnlyWhenActiveAndNonBlank() {
        assertEquals(LocketAccountPrivacy.MASKED_PLACEHOLDER,
                LocketAccountPrivacy.maskSettingsRowValue(FakeSettingsRow.EMAIL, "user@example.com", true));
        assertEquals(LocketAccountPrivacy.MASKED_PLACEHOLDER,
                LocketAccountPrivacy.maskSettingsRowValue(FakeSettingsRow.PHONE, "+84 912 345 678", true));
        assertEquals(LocketAccountPrivacy.MASKED_PLACEHOLDER,
                LocketAccountPrivacy.maskSettingsRowValue(FakeSettingsRow.PHONE, "0912345678", true));

        // Blank/null preserved so "Add email" / "Add phone" rows stay intact
        assertEquals("", LocketAccountPrivacy.maskSettingsRowValue(FakeSettingsRow.EMAIL, "", true));
        assertEquals("   ", LocketAccountPrivacy.maskSettingsRowValue(FakeSettingsRow.PHONE, "   ", true));
        assertNull(LocketAccountPrivacy.maskSettingsRowValue(FakeSettingsRow.EMAIL, null, true));

        // Inactive or non-sensitive rows pass through unchanged
        assertEquals("user@example.com",
                LocketAccountPrivacy.maskSettingsRowValue(FakeSettingsRow.EMAIL, "user@example.com", false));
        assertEquals("Akira",
                LocketAccountPrivacy.maskSettingsRowValue(FakeSettingsRow.EDIT_NAME, "Akira", true));
    }

    @Test
    void invalidateAdvancesSettingsTickAndApplyIsSafeNoOp() {
        assertDoesNotThrow(() -> LocketAccountPrivacy.apply(null));
        int before = LocketComposeBridge.observeSettingsTick();
        LocketAccountPrivacy.invalidate(null);
        assertEquals(before + 1, LocketComposeBridge.observeSettingsTick());
    }
}
