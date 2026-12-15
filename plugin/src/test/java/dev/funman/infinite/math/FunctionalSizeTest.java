package dev.funman.infinite.math;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FunctionalSizeTest {
    @Test
    void defaultBorderStaysInsideTheFloat32Cap() {
        int max = FunctionalSize.maxAbsCoord(0.0625);
        int half = FunctionalSize.playableHalf(max, 16 * 16, 8);
        assertEquals(524288, max);
        assertEquals(524032, half);
        assertEquals(0, half % 8);
        assertEquals(0, (2 * half) % 16);
        assertEquals(half / 8, FunctionalSize.netherHalf(half, 8));
        assertTrue(half + 16 * 16 <= max);
    }

    @Test
    void playableHalfStaysChunkAlignedWhenNetherScaleIsNotEight() {
        int half = FunctionalSize.playableHalf(100, 0, 2);
        assertEquals(0, half % 2, "nether rim must be an integer");
        assertEquals(0, (2 * half) % 16, "see-through shift must be a whole number of chunks");
        assertTrue(half <= 100);
    }
}
