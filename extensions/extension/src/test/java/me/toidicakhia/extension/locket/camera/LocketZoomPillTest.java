package me.toidicakhia.extension.locket.camera;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class LocketZoomPillTest {
    @Test void acceptsExactlyThreeOrderedFiniteRatios() {
        assertArrayEquals(new float[] {.5f, 1f, 2f}, LocketZoomPill.parseStops("0.5,1,2"));
        for (String invalid : new String[] {"1,2", "1,2,3,4", "1,1,2", "2,1,3",
                "NaN,1,2", "0,1,2", "1,2,Infinity", "1,2,101"}) {
            assertThrows(IllegalArgumentException.class, () -> LocketZoomPill.parseStops(invalid));
        }
    }

    @Test void labelsDropTheLeadingZeroLikeLocketIos() {
        assertEquals(".5×", LocketZoomPill.compactLabel(LocketZoomPill.label(.5f)));
        assertEquals("1×", LocketZoomPill.compactLabel(LocketZoomPill.label(1f)));
        assertEquals("10×", LocketZoomPill.compactLabel(LocketZoomPill.label(10f)));
        assertEquals("3.4×", LocketZoomPill.compactLabel(LocketZoomPill.label(3.4f)));
    }

    @Test void filmButtonAndPillLineUpWithTheDrawerArrow() {
        float d = 3f;
        for (float side : new float[] {390f, 250f, 210f}) {
            float[] arrow = LocketViewfinderDrawer.computeDrawerAnchorRect(side * d, side * d, d);
            float size = LocketViewfinderDrawer.resolveDrawerCollapsedSizeDp(side, 1f);
            float[] insets = LocketViewfinderDrawer.computeMirroredTouchInsetsDp(side);
            float filmLeft = insets[0] + (48f - size) / 2f;
            float filmBottom = insets[1] + (48f - size) / 2f;
            assertEquals(side - arrow[2] / d, filmLeft, .01f, "side inset at " + side);
            assertEquals(side - arrow[3] / d, filmBottom, .01f, "bottom inset at " + side);
            assertEquals(side - (arrow[1] + arrow[3]) / 2f / d,
                    LocketViewfinderDrawer.computeAnchorCenterBottomDp(side), .01f, "center line at " + side);
        }
    }
}
