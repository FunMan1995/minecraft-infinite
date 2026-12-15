package dev.funman.infinite.game;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SafeStandTest {
    @Test
    void airWithNoFloorNeedsARescue() {
        assertTrue(SafeStand.needsRescue(false, false, false));
    }

    @Test
    void solidGroundDoesNot() {
        assertFalse(SafeStand.needsRescue(false, false, true));
    }

    @Test
    void stuckInsideABlockNeedsARescue() {
        assertTrue(SafeStand.needsRescue(true, false, true));
        assertTrue(SafeStand.needsRescue(false, true, true));
    }
}
