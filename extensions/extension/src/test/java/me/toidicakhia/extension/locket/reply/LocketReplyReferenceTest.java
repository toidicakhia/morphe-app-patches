/*
 * Copyright (C) 2026 toidicakhia
 * This file is part of morphe-app-patches, under GPLv3 or later.
 */
package me.toidicakhia.extension.locket.reply;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

final class LocketReplyReferenceTest {
    @Test
    void letterboxedPreviewAndExportUseTheSamePhotoCoordinates() {
        assertPreviewMatchesExport(600, 300, 300f, 150f);
        assertPreviewMatchesExport(300, 600, 150f, 300f);
    }

    private static void assertPreviewMatchesExport(int width, int height, float fittedWidth, float fittedHeight) {
        LocketReplyReference state = new LocketReplyReference(0.2f, -0.1f, 1.3f, 35f, 0.45f, true);
        LocketReplyReference.Frame frame = LocketReplyReference.frame(width, height, 300, 300);
        assertEquals(fittedWidth, frame.width, 0.001f);
        assertEquals(fittedHeight, frame.height, 0.001f);
        assertEquals((300f - frame.width) / 2, frame.left, 0.001f);
        assertEquals((300f - frame.height) / 2, frame.top, 0.001f);

        float[] preview = LocketReplyReference.mapping(100, 180, frame.width, frame.height, state).matrix.values();
        float[] export = LocketReplyReference.mapping(100, 180, width, height, state).matrix.values();
        for (int i = 0; i < preview.length; i++) {
            assertEquals(export[i] * 0.5f, preview[i], 0.001f);
        }
    }

    @Test
    void fitsWholeImageAndCentersMapping() {
        assertEquals(2f, LocketReplyReference.fitScale(200, 100, 400, 400));
        LocketReplyReference.Mapping mapping = LocketReplyReference.mapping(200, 100, 400, 400,
                new LocketReplyReference());
        assertArrayEquals(new float[] {2f, 0f, 0f, 0f, 2f, 100f},
                mapping.matrix.values(), 0.0001f);
        assertEquals(200f, mapping.pivotX);
        assertEquals(200f, mapping.pivotY);
    }

    @Test
    void androidMatrixUsesNineCanonicalValues() {
        LocketReplyReference.Mapping mapping = LocketReplyReference.mapping(200, 100, 400, 400,
                new LocketReplyReference());
        assertArrayEquals(new float[] {2f, 0f, 0f, 0f, 2f, 100f, 0f, 0f, 1f},
                LocketReplyCompositor.androidMatrixValues(mapping.matrix), 0.0001f);
    }

    @Test
    void translatedRotatedImageKeepsIndependentCenter() {
        LocketReplyReference.Mapping mapping = LocketReplyReference.mapping(100, 200, 400, 400,
                new LocketReplyReference(.25f, -.25f, 2f, 90f, .8f, true));
        assertArrayEquals(new float[] {0f, -4f, 700f, 4f, 0f, -100f},
                mapping.matrix.values(), 0.0001f);
        assertEquals(300f, mapping.pivotX);
        assertEquals(100f, mapping.pivotY);
    }

    @Test
    void invalidDimensionsNeverProduceInvalidMapping() {
        LocketReplyReference.Mapping mapping = LocketReplyReference.mapping(0, 100, 400, 400,
                new LocketReplyReference());
        assertArrayEquals(new float[] {1f, 0f, 0f, 0f, 1f, 0f}, mapping.matrix.values());
        assertEquals(0f, mapping.pivotX);
        assertEquals(0f, LocketReplyReference.fitScale(5, 0, 10, 10));
    }

    @Test
    void clampsTransformsAndHandlesNonFiniteGestures() {
        LocketReplyReference value = new LocketReplyReference(100f, -100f,
                100f, 725f, 5f, false);
        assertEquals(4f, value.panX);
        assertEquals(-4f, value.panY);
        assertEquals(8f, value.scale);
        assertEquals(5f, value.rotationDegrees);
        assertEquals(1f, value.opacity);
        assertEquals(.5f, value.withScale(Float.NEGATIVE_INFINITY).scale);
        assertEquals(.5f, value.withScale(Float.NaN).scale);
        assertEquals(0f, value.rotatedBy(Float.POSITIVE_INFINITY).rotationDegrees);
    }

    @Test
    void zeroOpacityHidesCompositeWithoutChangingDefault() {
        LocketReplyReference hidden = new LocketReplyReference().withOpacity(0f);
        assertEquals(0f, hidden.opacity);
        assertTrue(hidden.visible);
        assertEquals(.45f, new LocketReplyReference().opacity);
        assertFalse(LocketReplyReference.ExportMode.NEW_PHOTO
                .equals(LocketReplyReference.ExportMode.NEW_PHOTO_WITH_REFERENCE));
    }

    @Test
    void rejectsUnknownMalformedOrNonFiniteSerializedState() {
        LocketReplyReference value = new LocketReplyReference(.2f, -.3f, 2f, 45f, .6f, false);
        assertEquals(value.serialize(), LocketReplyReference.deserialize(value.serialize()).serialize());
        assertEquals(new LocketReplyReference().serialize(), LocketReplyReference.deserialize(null).serialize());
        assertEquals(new LocketReplyReference().serialize(), LocketReplyReference.deserialize("1,2").serialize());
        assertEquals(new LocketReplyReference().serialize(),
                LocketReplyReference.deserialize("NaN,NaN,NaN,NaN,NaN,nope").serialize());
        assertEquals(new LocketReplyReference().serialize(),
                LocketReplyReference.deserialize("Infinity,0,1,0,.4,true").serialize());
    }

    @Test
    void sampledDecodeIsBoundedForAllDimensions() {
        assertEquals(1, LocketReplyReference.decodeSampleSize(2048, 2048));
        assertEquals(2, LocketReplyReference.decodeSampleSize(4096, 100));
        assertEquals(4, LocketReplyReference.decodeSampleSize(4097, 1));
        assertEquals(1, LocketReplyReference.decodeSampleSize(0, Integer.MAX_VALUE));
        for (int width : new int[] {1, 2, 3, 4096, 16384, 32768, Integer.MAX_VALUE}) {
            for (int height : new int[] {1, 4097, 12345, Integer.MAX_VALUE}) {
                int sample = LocketReplyReference.decodeSampleSize(width, height);
                assertTrue(sample > 0 && (sample & (sample - 1)) == 0);
                assertTrue(LocketReplyReference.decodedDimension(width, sample) <= 2048);
                assertTrue(LocketReplyReference.decodedDimension(height, sample) <= 2048);
            }
        }
    }
}
