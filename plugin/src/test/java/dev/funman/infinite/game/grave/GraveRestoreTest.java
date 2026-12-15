package dev.funman.infinite.game.grave;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GraveRestoreTest {
    @Test
    void quickPickupFillsOnlyEmptyOriginalSlots() {
        boolean[] empty = {true, false, true};
        boolean[] grave = {true, true, false};
        assertEquals(1, GraveRestore.restoredSlots(empty, grave));
        assertTrue(GraveRestore.slotMoves(true, true));
        assertFalse(GraveRestore.slotMoves(false, true));
        assertFalse(GraveRestore.slotMoves(true, false));
    }
}
