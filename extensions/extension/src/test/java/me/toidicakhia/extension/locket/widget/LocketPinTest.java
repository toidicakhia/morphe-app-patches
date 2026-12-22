package me.toidicakhia.extension.locket.widget;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LocketPinTest {
    @Test
    void onlyTheActiveAccountCanRenderItsPinOnTheGeneralWidget() {
        assertTrue(LocketPin.canRender("owner", "owner", "moment", true));
        assertFalse(LocketPin.canRender("owner", "other", "moment", true));
        assertFalse(LocketPin.canRender("owner", "owner", "moment", false));
        assertFalse(LocketPin.canRender("owner", "owner", "", true));
        assertFalse(LocketPin.canRender("owner", "owner", "other/entries/moment", true));
        assertFalse(LocketPin.canRender("owner", "owner", "..", true));
    }
}
